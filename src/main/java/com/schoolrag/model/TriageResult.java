package com.schoolrag.model;

/**
 * Result from the Triage Agent.
 * category: "general_question" | "out_of_scope" | "data_question"
 */
public class TriageResult {
    private String category;
    private String reasoning;

    public TriageResult() {}

    public TriageResult(String category, String reasoning) {
        this.category = category;
        this.reasoning = reasoning;
    }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getReasoning() { return reasoning; }
    public void setReasoning(String reasoning) { this.reasoning = reasoning; }

    @Override
    public String toString() {
        return "TriageResult{category='" + category + "', reasoning='" + reasoning + "'}";
    }
}
