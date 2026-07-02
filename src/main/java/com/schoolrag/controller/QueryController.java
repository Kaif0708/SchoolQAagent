package com.schoolrag.controller;

import com.schoolrag.model.QueryRequest;
import com.schoolrag.model.QueryResponse;
import com.schoolrag.service.QueryPipeline;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * QueryController — exposes the REST endpoint POST /api/query.
 *
 * Request:  { "question": "..." }
 * Response: { "status": "...", "answer": "...", "sql_query": "...",
 *             "columns": [...], "rows": [...], "retries": N }
 */
@RestController
@RequestMapping("/api")
public class QueryController {

    private static final Logger log = LoggerFactory.getLogger(QueryController.class);

    private final QueryPipeline queryPipeline;

    public QueryController(QueryPipeline queryPipeline) {
        this.queryPipeline = queryPipeline;
    }

    @PostMapping("/query")
    public ResponseEntity<QueryResponse> query(@RequestBody QueryRequest request) {
        String question = request.getQuestion();
        if (question == null || question.isBlank()) {
            QueryResponse error = new QueryResponse();
            error.setStatus("error");
            error.setAnswer("Question cannot be empty.");
            return ResponseEntity.badRequest().body(error);
        }

        log.info("Received question: {}", question);
        QueryResponse response = queryPipeline.execute(question);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("{\"status\": \"ok\", \"service\": \"School RAG\"}");
    }
}
