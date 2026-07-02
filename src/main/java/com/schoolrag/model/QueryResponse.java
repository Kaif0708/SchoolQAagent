package com.schoolrag.model;

/**
 * Final query response returned by the REST endpoint.
 */
public class QueryResponse {
    private String status;
    private String answer;
    private String sqlQuery;
    private java.util.List<String> columns;
    private java.util.List<java.util.List<Object>> rows;
    private int retries;

    public QueryResponse() {}

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }

    public String getSqlQuery() { return sqlQuery; }
    public void setSqlQuery(String sqlQuery) { this.sqlQuery = sqlQuery; }

    public java.util.List<String> getColumns() { return columns; }
    public void setColumns(java.util.List<String> columns) { this.columns = columns; }

    public java.util.List<java.util.List<Object>> getRows() { return rows; }
    public void setRows(java.util.List<java.util.List<Object>> rows) { this.rows = rows; }

    public int getRetries() { return retries; }
    public void setRetries(int retries) { this.retries = retries; }
}
