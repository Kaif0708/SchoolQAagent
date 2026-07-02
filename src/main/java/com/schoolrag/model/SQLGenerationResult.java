package com.schoolrag.model;

/**
 * Result from the SQLGeneratorAgent.
 */
public class SQLGenerationResult {
    private String sqlQuery;
    private String explanation;

    public SQLGenerationResult() {}

    public String getSqlQuery() { return sqlQuery; }
    public void setSqlQuery(String sqlQuery) { this.sqlQuery = sqlQuery; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    @Override
    public String toString() {
        return "SQLGenerationResult{sql='" + sqlQuery + "'}";
    }
}
