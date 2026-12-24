package com.nl2sql.exception;

import java.util.List;

/** Application exceptions (one holder class to keep the project compact). */
public final class Exceptions {
    private Exceptions() {}

    /** The question could not be turned into SQL. */
    public static class GenerationException extends RuntimeException {
        public GenerationException(String message) { super(message); }
    }

    /** SQL failed the security validation. */
    public static class SqlValidationException extends RuntimeException {
        private final List<String> errors;
        public SqlValidationException(List<String> errors) {
            super("SQL validation failed: " + String.join("; ", errors));
            this.errors = errors;
        }
        public List<String> getErrors() { return errors; }
    }

    /** MySQL rejected / failed the (already validated) query. */
    public static class QueryExecutionException extends RuntimeException {
        public QueryExecutionException(String message, Throwable cause) { super(message, cause); }
    }

    public static class BadRequestException extends RuntimeException {
        public BadRequestException(String message) { super(message); }
    }

    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String message) { super(message); }
    }
}
