package com.nl2sql.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** All request / response objects of the REST API. */
public final class Dto {
    private Dto() {}

    // ---------- requests ----------
    public record GenerateRequest(
            @NotBlank(message = "question must not be empty") @Size(max = 500, message = "question must be at most 500 characters") String question) {}

    public record RegisterRequest(
            @NotBlank(message = "username must not be empty")
            @Size(max = 100, message = "Email must be at most 100 characters")
            @Pattern(regexp = "[A-Za-z0-9_.]{3,30}|[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+",
                    message = "Enter a valid email, or a username of 3-30 letters, numbers, _ or .") String username,
            @NotBlank(message = "password must not be empty")
            @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters") String password) {}

    public record ExecuteRequest(
            Long historyId,
            @Size(max = 500) String question,
            @NotBlank(message = "sql must not be empty") @Size(max = 5000, message = "sql must be at most 5000 characters") String sql,
            boolean confirmed) {}

    public record ExportRequest(
            @Size(max = 500) String question,
            @NotBlank(message = "sql must not be empty") @Size(max = 5000) String sql) {}

    // ---------- responses ----------
    public record GenerateResponse(
            Long historyId, String question, String sql, String mode, boolean valid, List<String> errors) {}

    public record ChartSpec(String type, String labelColumn, String valueColumn, List<String> labels, List<Double> values) {}

    public record QueryResult(
            List<String> columns,
            List<String> columnTypes,
            List<List<Object>> rows,
            int rowCount,
            boolean truncated,
            long executionMs,
            String summary,
            ChartSpec chart) {}

    public record ExecuteResponse(Long historyId, String question, String sql, QueryResult result) {}

    public record HistoryItem(
            Long id,
            String question,
            String generatedSql,
            String executedSql,
            String mode,
            String status,
            Integer rowCount,
            Long executionMs,
            String errorMessage,
            Instant createdAt,
            Instant executedAt) {}

    public record ErrorResponse(String error, String message, List<String> details) {}

    // ---------- schema ----------
    public record ColumnInfo(String name, String type, boolean nullable, boolean primaryKey) {}

    public record ForeignKeyInfo(String column, String refTable, String refColumn) {}

    public record TableInfo(
            String name,
            List<ColumnInfo> columns,
            List<ForeignKeyInfo> foreignKeys,
            List<Map<String, Object>> sampleRows) {}

    public record SchemaInfo(String database, List<TableInfo> tables) {}

    // ---------- health ----------
    public record ComponentStatus(String status, String detail) {}

    public record HealthResponse(
            String status,
            ComponentStatus backend,
            ComponentStatus database,
            ComponentStatus readOnlyDatabase,
            Instant timestamp) {}
}
