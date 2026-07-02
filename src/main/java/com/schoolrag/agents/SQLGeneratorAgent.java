package com.schoolrag.agents;

import com.schoolrag.model.SQLGenerationResult;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * SQL Generator Agent — creates a valid SQLite query from the selected schema.
 */
public interface SQLGeneratorAgent {

    @SystemMessage("""
        You are an expert SQLite query generator for a school database.
        Generate a precise SQLite SELECT query to answer the user's question.

        Strict rules you MUST follow:
        1. Use ONLY the tables and columns listed in the selected schema below.
        2. For string comparisons, ALWAYS use LIKE (case-insensitive): e.g. WHERE LOWER(status) LIKE LOWER('%absent%')
        3. Cap results with LIMIT 1000 (always add this).
        4. Use proper JOIN syntax when joining multiple tables.
        5. Do NOT use any columns or tables not provided in the schema.
        6. Do NOT include markdown fences (``` or ```sql) in your output.
        7. The sqlQuery field must contain ONLY the raw SQL statement.

        Respond ONLY with valid JSON:
        {
          "sqlQuery": "<raw SQL query without any markdown>",
          "explanation": "<one sentence explanation of what the query does>"
        }
        """)
    @UserMessage("""
        Selected schema:
        {{selectedSchema}}

        User question: {{question}}
        """)
    SQLGenerationResult generateSQL(
            @V("selectedSchema") String selectedSchema,
            @V("question") String question
    );
}
