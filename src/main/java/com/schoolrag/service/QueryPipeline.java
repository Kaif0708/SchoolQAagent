package com.schoolrag.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.schoolrag.agents.*;
import com.schoolrag.db.DatabaseManager;
import com.schoolrag.model.*;
import com.schoolrag.observability.LangfuseTracker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.google.common.util.concurrent.RateLimiter;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * QueryPipeline — orchestrates the 5-phase agentic workflow:
 *
 *  Phase 1: (Startup) — schema ingestion handled by VectorIngestionService @PostConstruct
 *  Phase 2: Triage    — classify question type
 *  Phase 3: Schema Linker — RAG retrieval + table selection
 *  Phase 4: SQL Generation
 *  Phase 5: Self-correction loop (max 3 retries) + markdown formatting
 */
@Service
public class QueryPipeline {

    private static final Logger log = LoggerFactory.getLogger(QueryPipeline.class);
    private static final int MAX_RETRIES = 3;
private final RateLimiter rateLimiter;

    private final TriageAgent triageAgent;
    private final TableSelectorAgent tableSelectorAgent;
    private final SQLGeneratorAgent sqlGeneratorAgent;
    private final SQLRegeneratorAgent sqlRegeneratorAgent;
    private final FormatAnswerAgent formatAnswerAgent;
    private final GeneralAssistant generalAssistant;
    private final VectorIngestionService vectorIngestionService;
    private final DatabaseManager databaseManager;
    private final LangfuseTracker langfuseTracker;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public QueryPipeline(
        TriageAgent triageAgent,
        TableSelectorAgent tableSelectorAgent,
        SQLGeneratorAgent sqlGeneratorAgent,
        SQLRegeneratorAgent sqlRegeneratorAgent,
        FormatAnswerAgent formatAnswerAgent,
        GeneralAssistant generalAssistant,
        VectorIngestionService vectorIngestionService,
        DatabaseManager databaseManager,
        LangfuseTracker langfuseTracker,
        RateLimiter rateLimiter) {
    this.triageAgent            = triageAgent;
    this.tableSelectorAgent     = tableSelectorAgent;
    this.sqlGeneratorAgent      = sqlGeneratorAgent;
    this.sqlRegeneratorAgent    = sqlRegeneratorAgent;
    this.formatAnswerAgent      = formatAnswerAgent;
    this.generalAssistant       = generalAssistant;
    this.vectorIngestionService = vectorIngestionService;
    this.databaseManager        = databaseManager;
    this.langfuseTracker        = langfuseTracker;
    this.rateLimiter            = rateLimiter;
}


    /**
     * Execute the full agentic pipeline for a user question.
     */
    public QueryResponse execute(String question) {
        log.info("=== Pipeline START: '{}' ===", question);

        // Start Langfuse trace
        LangfuseTracker.Trace trace = langfuseTracker.trace("school-rag-query", question);

        // ──────────────────────────────────────────────────────────
        // PHASE 2: Triage
        // ──────────────────────────────────────────────────────────
        LangfuseTracker.Span triageSpan = trace.span("triage", question);
        TriageResult triage;
        try {
            rateLimiter.acquire();
            triage = triageAgent.classify(question);
            log.info("[Triage] category='{}', reasoning='{}'", triage.getCategory(), triage.getReasoning());
        } catch (Exception e) {
            log.error("[Triage] Agent error: {}", e.getMessage(), e);
            triageSpan.end("error: " + e.getMessage());
            return buildErrorResponse("Triage agent failed: " + e.getMessage());
        }
        triageSpan.end(triage.getCategory());

        // ── Route: general_question ───────────────────────────────
        if ("general_question".equalsIgnoreCase(triage.getCategory())) {
            LangfuseTracker.Span chatSpan = trace.span("general-chat", question);
            rateLimiter.acquire();
            String answer = generalAssistant.answer(question);
            chatSpan.end(answer);
            log.info("[GeneralChat] Answered conversational question.");

            QueryResponse response = new QueryResponse();
            response.setStatus("general_question");
            response.setAnswer(answer);
            response.setSqlQuery(null);
            response.setColumns(List.of());
            response.setRows(List.of());
            response.setRetries(0);
            return response;
        }

        // ── Route: out_of_scope ───────────────────────────────────
        if ("out_of_scope".equalsIgnoreCase(triage.getCategory())) {
            log.info("[Triage] Out of scope — returning friendly refusal.");
            QueryResponse response = new QueryResponse();
            response.setStatus("out_of_scope");
            response.setAnswer("I'm sorry, this tool only answers school data queries. " +
                               "Your question appears to be outside the scope of the school database system.");
            response.setSqlQuery(null);
            response.setColumns(List.of());
            response.setRows(List.of());
            response.setRetries(0);
            return response;
        }

        // ──────────────────────────────────────────────────────────
        // PHASE 3: Schema Linker — Vector RAG + Table Selection
        // ──────────────────────────────────────────────────────────
        LangfuseTracker.Span schemaSpan = trace.span("schema-linker", question);

        List<String> retrievedSchemas = vectorIngestionService.querySchema(question, 3);
        String schemaContext = String.join("\n\n---\n\n", retrievedSchemas);
        log.info("[SchemaLinker] Retrieved {} schema chunk(s).", retrievedSchemas.size());

        TableSelectionResult tableSelection;
        try {
            rateLimiter.acquire();
            tableSelection = tableSelectorAgent.selectTables(schemaContext, question);
            log.info("[TableSelector] inScope={}, selections={}",
                    tableSelection.isInScope(), tableSelection.getSelections());
        } catch (Exception e) {
            log.error("[TableSelector] Agent error: {}", e.getMessage(), e);
            schemaSpan.end("error: " + e.getMessage());
            return buildErrorResponse("Table selector failed: " + e.getMessage());
        }
        schemaSpan.end(tableSelection.toString());

        // ── Out of scope per schema linker ────────────────────────
        if (!tableSelection.isInScope()) {
            log.info("[TableSelector] Data not tracked in DB — returning friendly message.");
            QueryResponse response = new QueryResponse();
            response.setStatus("out_of_scope");
            response.setAnswer("I'm sorry, the school database doesn't track that type of information. " +
                               "This system only has data on students, teachers, classes, enrollments, and attendance.");
            response.setSqlQuery(null);
            response.setColumns(List.of());
            response.setRows(List.of());
            response.setRetries(0);
            return response;
        }

        // Build selected schema text for SQL generator
        String selectedSchema = buildSelectedSchemaDescription(tableSelection);

        // ──────────────────────────────────────────────────────────
        // PHASE 4: SQL Generation
        // ──────────────────────────────────────────────────────────
        LangfuseTracker.Span sqlGenSpan = trace.span("sql-generation", question);

        SQLGenerationResult sqlResult;
        try {
            rateLimiter.acquire();
            sqlResult = sqlGeneratorAgent.generateSQL(selectedSchema, question);
            log.info("[SQLGenerator] Generated SQL: {}", sqlResult.getSqlQuery());
        } catch (Exception e) {
            log.error("[SQLGenerator] Agent error: {}", e.getMessage(), e);
            sqlGenSpan.end("error: " + e.getMessage());
            return buildErrorResponse("SQL generator failed: " + e.getMessage());
        }
        sqlGenSpan.end(sqlResult.getSqlQuery());

        // Strip any markdown code fences the model may have included
        String currentSql = stripMarkdownFences(sqlResult.getSqlQuery());

        // ──────────────────────────────────────────────────────────
        // PHASE 5: Self-Correction Loop + Formatting
        // ──────────────────────────────────────────────────────────
        int retries = 0;
        DatabaseManager.QueryResult queryResult = databaseManager.executeQuery(currentSql);

        while (queryResult.hasError() && retries < MAX_RETRIES) {
            retries++;
            log.warn("[SelfCorrection] Attempt {}/{} — Error: {}",
                    retries, MAX_RETRIES, queryResult.errorMessage());

            Map<String, Object> retryInput = new LinkedHashMap<>();
            retryInput.put("failedSql", currentSql);
            retryInput.put("error", queryResult.errorMessage());

            LangfuseTracker.Span retrySpan = trace.span(
                    "sql-regeneration-attempt-" + retries, retryInput);

            SQLRegenerateResult regenResult;
            try {
                rateLimiter.acquire();
                regenResult = sqlRegeneratorAgent.regenerate(
                        question, currentSql, queryResult.errorMessage());
                currentSql = stripMarkdownFences(regenResult.getCorrectedSqlQuery());
                log.info("[SQLRegenerator] Corrected SQL (attempt {}): {}", retries, currentSql);
            } catch (Exception e) {
                log.error("[SQLRegenerator] Agent error on attempt {}: {}", retries, e.getMessage());
                retrySpan.end("error: " + e.getMessage());
                break;
            }
            retrySpan.end(currentSql);
            queryResult = databaseManager.executeQuery(currentSql);
        }

        // Final error after all retries exhausted
        if (queryResult.hasError()) {
            log.error("[Pipeline] All retries exhausted. Final error: {}", queryResult.errorMessage());
            QueryResponse response = new QueryResponse();
            response.setStatus("error");
            response.setAnswer("Unable to retrieve data after " + retries + " correction attempt(s). " +
                               "Error: " + queryResult.errorMessage());
            response.setSqlQuery(currentSql);
            response.setColumns(List.of());
            response.setRows(List.of());
            response.setRetries(retries);
            return response;
        }

        // ── Format answer ─────────────────────────────────────────
        LangfuseTracker.Span formatSpan = trace.span("format-answer",
                "rows=" + queryResult.rows().size());

        String columnsStr = String.join(", ", queryResult.columns());
        String rowsJson;
        try {
            rowsJson = objectMapper.writeValueAsString(queryResult.rows());
        } catch (Exception e) {
            rowsJson = queryResult.rows().toString();
        }

        rateLimiter.acquire();
        String formattedAnswer = formatAnswerAgent.format(question, columnsStr, rowsJson);
        formatSpan.end(formattedAnswer);

        log.info("[Pipeline] SUCCESS — {} rows returned, {} retries.", queryResult.rows().size(), retries);

        QueryResponse response = new QueryResponse();
        response.setStatus("success");
        response.setAnswer(formattedAnswer);
        response.setSqlQuery(currentSql);
        response.setColumns(queryResult.columns());
        response.setRows(queryResult.rows());
        response.setRetries(retries);
        return response;
    }

    // ── Helpers ───────────────────────────────────────────────────

    private String buildSelectedSchemaDescription(TableSelectionResult selection) {
        if (selection.getSelections() == null || selection.getSelections().isEmpty()) {
            return "No specific tables selected.";
        }
        StringBuilder sb = new StringBuilder();
        for (var s : selection.getSelections()) {
            sb.append("Table: ").append(s.getTableName())
              .append(" | Columns: ").append(s.getColumns())
              .append("\n");
        }
        return sb.toString().trim();
    }

    private String stripMarkdownFences(String sql) {
        if (sql == null) return "";
        String cleaned = sql.strip();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceAll("(?s)^```(?:sql)?\\s*", "");
            cleaned = cleaned.replaceAll("(?s)\\s*```$", "");
            cleaned = cleaned.strip();
        }
        return cleaned;
    }

    private QueryResponse buildErrorResponse(String message) {
        QueryResponse response = new QueryResponse();
        response.setStatus("error");
        response.setAnswer(message);
        response.setSqlQuery(null);
        response.setColumns(List.of());
        response.setRows(List.of());
        response.setRetries(0);
        return response;
    }

    private void sleepForRateLimit() {
    // Deprecated: rate limiting now handled by Guava RateLimiter.
}
}
