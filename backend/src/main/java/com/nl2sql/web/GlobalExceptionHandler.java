package com.nl2sql.web;

import com.nl2sql.dto.Dto.ErrorResponse;
import com.nl2sql.exception.Exceptions.BadRequestException;
import com.nl2sql.exception.Exceptions.GenerationException;
import com.nl2sql.exception.Exceptions.NotFoundException;
import com.nl2sql.exception.Exceptions.QueryExecutionException;
import com.nl2sql.exception.Exceptions.SqlValidationException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message, List<String> details) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message, details));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException e) {
        List<String> details = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage()).toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid request", details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> unreadable(HttpMessageNotReadableException e) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Malformed JSON request body", List.of());
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorResponse> badRequest(BadRequestException e) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", e.getMessage(), List.of());
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(NotFoundException e) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", e.getMessage(), List.of());
    }

    @ExceptionHandler(SqlValidationException.class)
    public ResponseEntity<ErrorResponse> sqlInvalid(SqlValidationException e) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, "SQL_REJECTED", "The SQL was rejected by the security validator", e.getErrors());
    }

    @ExceptionHandler(GenerationException.class)
    public ResponseEntity<ErrorResponse> generation(GenerationException e) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, "GENERATION_FAILED", e.getMessage(), List.of());
    }

    @ExceptionHandler(QueryExecutionException.class)
    public ResponseEntity<ErrorResponse> execution(QueryExecutionException e) {
        log.warn("Query execution failed: {}", e.getMessage());
        return build(HttpStatus.BAD_REQUEST, "QUERY_FAILED", e.getMessage(), List.of());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> illegalState(IllegalStateException e) {
        log.error("Server error", e);
        return build(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_ERROR", e.getMessage(), List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> other(Exception e) {
        log.error("Unexpected error", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Unexpected server error", List.of());
    }
}
