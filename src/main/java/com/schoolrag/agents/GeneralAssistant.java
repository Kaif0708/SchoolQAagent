package com.schoolrag.agents;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * General Assistant — handles conversational school-related questions
 * that don't require database access.
 */
public interface GeneralAssistant {

    @SystemMessage("""
        You are a helpful and knowledgeable school assistant.
        Answer general educational questions clearly and helpfully.
        You specialize in K-12 education topics: curricula, teaching strategies,
        course content suggestions, study tips, and educational best practices.
        Provide structured, actionable responses.
        """)
    @UserMessage("{{question}}")
    String answer(@V("question") String question);
}
