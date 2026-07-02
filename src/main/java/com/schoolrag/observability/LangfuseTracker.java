package com.schoolrag.observability;

/**
 * Simple no-op implementation of LangfuseTracker used to satisfy compilation when the real
 * observability library is not present. All methods are harmless and perform no external
 * communication.
 */
public class LangfuseTracker {

    /**
     * Starts a new trace for the given operation name and input.
     */
    public Trace trace(String name, String input) {
        return new Trace(name, input);
    }

    /**
     * Represents a trace of an operation. Provides a method to create spans.
     */
    public static class Trace {
        private final String name;
        private final String input;

        public Trace(String name, String input) {
            this.name = name;
            this.input = input;
        }

        /**
         * Starts a new span within this trace.
         */
        public Span span(String spanName, Object data) {
            return new Span(spanName, data);
        }
    }

    /**
     * Represents a span of work within a trace. The {@code end} methods are no-ops.
     */
    public static class Span {
        private final String name;
        private final Object data;

        public Span(String name, Object data) {
            this.name = name;
            this.data = data;
        }

        public void end(Object result) {
            // No-op: In a real implementation this would report the span result.
        }
    }
}
