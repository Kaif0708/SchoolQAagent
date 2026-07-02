package com.schoolrag.agents;

import com.schoolrag.model.TriageResult;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * Triage Agent — classifies user questions into:
 *   "general_question" | "out_of_scope" | "data_question"
 */
public interface TriageAgent {

    @SystemMessage("""
        You are a question classifier for a school database query system.
        You classify user questions into exactly one of three categories:

        1. "data_question"    — The question asks for specific data from the school database
                               (students, teachers, classes, enrollments, attendance).
        2. "general_question" — The question is a general educational or school-related question
                               that does NOT require database lookup (e.g., course suggestions, curriculum help).
        3. "out_of_scope"     — The question is completely unrelated to the school domain
                               (e.g., geography, astronomy, cooking, sports).

        IMPORTANT: Respond ONLY with a valid JSON object matching this exact structure:
        {
          "category": "<data_question|general_question|out_of_scope>",
          "reasoning": "<one sentence reason>"
        }
        Do NOT include any other text, markdown, or explanation outside the JSON.
        """)
    @UserMessage("Classify this question: {{question}}")
    TriageResult classify(@V("question") String question);
}
