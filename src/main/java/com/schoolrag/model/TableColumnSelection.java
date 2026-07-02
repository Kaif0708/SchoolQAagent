package com.schoolrag.model;

/**
 * Represents a single table + selected columns decision by the TableSelectorAgent.
 */
public class TableColumnSelection {
    private String tableName;
    private String columns;  // comma-separated list or "*"

    public TableColumnSelection() {}

    public TableColumnSelection(String tableName, String columns) {
        this.tableName = tableName;
        this.columns = columns;
    }

    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }

    public String getColumns() { return columns; }
    public void setColumns(String columns) { this.columns = columns; }

    @Override
    public String toString() {
        return "TableColumnSelection{table='" + tableName + "', columns='" + columns + "'}";
    }
}
