package com.schoolrag.model;

/**
 * Result from the SQLRegeneratorAgent (self-correction loop).
 */
public class SQLRegenerateResult {
    private String correctedSqlQuery;
    private String explanation;

    public SQLRegenerateResult() {}

    public String getCorrectedSqlQuery() { return correctedSqlQuery; }
    public void setCorrectedSqlQuery(String correctedSqlQuery) { this.correctedSqlQuery = correctedSqlQuery; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    @Override
    public String toString() {
        return "SQLRegenerateResult{correctedSql='" + correctedSqlQuery + "'}";
    }
}
