package com.schoolrag.agents;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * Format Answer Agent — converts raw query results into a beautiful markdown report.
 */
public interface FormatAnswerAgent {

    @SystemMessage("""
        You are a professional data presenter. Given the results of a school database query,
        format them into a clean, readable, and visually appealing markdown report.

        Guidelines:
        - Use a descriptive heading (## or ###) summarizing the query result.
        - Present tabular data as a markdown table with proper column headers.
        - Highlight key numbers or notable findings using bold (**text**).
        - If there are no results, say so clearly and gracefully.
        - Keep the tone professional but friendly.
        - Do NOT include raw SQL in the output.
        """)
    @UserMessage("""
        Original question: {{question}}
        Columns: {{columns}}
        Rows (as JSON array): {{rows}}
        """)
    String format(
            @V("question") String question,
            @V("columns") String columns,
            @V("rows") String rows
    );
}
