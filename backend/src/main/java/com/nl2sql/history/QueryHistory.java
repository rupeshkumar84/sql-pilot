package com.nl2sql.history;

import com.nl2sql.dto.Dto.HistoryItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "query_history")
public class QueryHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Username of the person who asked; each user only sees their own history. */
    @Column(length = 100)
    private String owner;

    @Column(nullable = false, length = 500)
    private String question;

    @Column(name = "generated_sql", length = 5000)
    private String generatedSql;

    @Column(name = "executed_sql", length = 5000)
    private String executedSql;

    @Column(nullable = false, length = 40)
    private String mode;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "row_count")
    private Integer rowCount;

    @Column(name = "execution_ms")
    private Long executionMs;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "executed_at")
    private Instant executedAt;

    protected QueryHistory() {}

    public QueryHistory(String owner, String question, String generatedSql, String mode, String status) {
        this.owner = owner;
        this.question = question;
        this.generatedSql = generatedSql;
        this.mode = mode;
        this.status = status;
    }

    public Long getId() { return id; }
    public String getQuestion() { return question; }
    public String getStatus() { return status; }
    public String getExecutedSql() { return executedSql; }
    public String getGeneratedSql() { return generatedSql; }

    public void setErrorMessage(String message) {
        this.errorMessage = message == null ? null : (message.length() > 1000 ? message.substring(0, 1000) : message);
    }

    public void markRejected(String sql, String error) {
        this.executedSql = sql;
        this.status = "REJECTED";
        setErrorMessage(error);
    }

    public void markExecuted(String sql, int rows, long ms) {
        this.executedSql = sql;
        this.status = "EXECUTED";
        this.rowCount = rows;
        this.executionMs = ms;
        this.errorMessage = null;
        this.executedAt = Instant.now();
    }

    public void markFailed(String sql, String error) {
        this.executedSql = sql;
        this.status = "FAILED";
        setErrorMessage(error);
        this.executedAt = Instant.now();
    }

    public HistoryItem toItem() {
        return new HistoryItem(id, question, generatedSql, executedSql, mode, status, rowCount, executionMs,
                errorMessage, createdAt, executedAt);
    }
}
