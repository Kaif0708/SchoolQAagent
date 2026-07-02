package com.schoolrag.model;

/**
 * Simple request DTO accepted by POST /api/query.
 */
public class QueryRequest {
    private String question;

    public QueryRequest() {}

    public QueryRequest(String question) {
        this.question = question;
    }

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }
}
