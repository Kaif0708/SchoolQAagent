package com.schoolrag.model;

import java.util.List;

/**
 * Result from the TableSelectorAgent.
 * in_scope: false when the question references data not tracked in the database.
 */
public class TableSelectionResult {
    private boolean inScope;
    private List<TableColumnSelection> selections;
    private String reasoning;

    public TableSelectionResult() {}

    public boolean isInScope() { return inScope; }
    public void setInScope(boolean inScope) { this.inScope = inScope; }

    public List<TableColumnSelection> getSelections() { return selections; }
    public void setSelections(List<TableColumnSelection> selections) { this.selections = selections; }

    public String getReasoning() { return reasoning; }
    public void setReasoning(String reasoning) { this.reasoning = reasoning; }

    @Override
    public String toString() {
        return "TableSelectionResult{inScope=" + inScope + ", selections=" + selections + "}";
    }
}
