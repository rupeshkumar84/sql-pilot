package com.nl2sql.service;

import com.nl2sql.dto.Dto.ExecuteRequest;
import com.nl2sql.dto.Dto.ExecuteResponse;
import com.nl2sql.dto.Dto.GenerateResponse;
import com.nl2sql.dto.Dto.HistoryItem;
import com.nl2sql.dto.Dto.QueryResult;
import com.nl2sql.exception.Exceptions.BadRequestException;
import com.nl2sql.exception.Exceptions.NotFoundException;
import com.nl2sql.exception.Exceptions.QueryExecutionException;
import com.nl2sql.exception.Exceptions.SqlValidationException;
import com.nl2sql.history.QueryHistory;
import com.nl2sql.history.QueryHistoryRepository;
import com.nl2sql.nlq.SqlGenerator;
import com.nl2sql.schema.SchemaService;
import com.nl2sql.sql.QueryExecutor;
import com.nl2sql.sql.SqlValidator;
import com.nl2sql.sql.SqlValidator.ValidationResult;
import java.util.List;
import org.springframework.stereotype.Service;

/** Orchestrates: question -> SQL generator -> validation -> confirmed execution -> history. */
@Service
public class QueryService {

    private final SchemaService schemaService;
    private final SqlGenerator generator;
    private final SqlValidator validator;
    private final QueryExecutor executor;
    private final QueryHistoryRepository history;

    public QueryService(SchemaService schemaService, SqlGenerator generator, SqlValidator validator,
                        QueryExecutor executor, QueryHistoryRepository history) {
        this.schemaService = schemaService;
        this.generator = generator;
        this.validator = validator;
        this.executor = executor;
        this.history = history;
    }

    // ---------- Step 5-8: generate ----------
    public GenerateResponse generate(String question, String owner) {
        String sql = generator.generate(question);

        ValidationResult v = validator.validate(sql, schemaService.tableNames(), schemaService.databaseName());
        QueryHistory h = new QueryHistory(owner, question, sql, "AUTO", v.valid() ? "GENERATED" : "REJECTED");
        if (!v.valid()) {
            h.setErrorMessage(String.join("; ", v.errors()));
        }
        h = history.save(h);
        return new GenerateResponse(h.getId(), question, sql, "AUTO", v.valid(), v.errors());
    }

    // ---------- Step 9-12: execute after explicit confirmation ----------
    public ExecuteResponse execute(ExecuteRequest req, String owner) {
        if (!req.confirmed()) {
            throw new BadRequestException("Execution must be explicitly confirmed by the user (confirmed=true).");
        }
        QueryHistory h;
        if (req.historyId() != null) {
            h = history.findByIdAndOwner(req.historyId(), owner)
                    .orElseThrow(() -> new NotFoundException("History entry " + req.historyId() + " not found"));
        } else {
            String q = req.question() == null || req.question().isBlank() ? "(manually written SQL)" : req.question();
            h = new QueryHistory(owner, q, req.sql(), "MANUAL", "GENERATED");
        }

        ValidationResult v = validator.validate(req.sql(), schemaService.tableNames(), schemaService.databaseName());
        if (!v.valid()) {
            h.markRejected(req.sql(), String.join("; ", v.errors()));
            history.save(h);
            throw new SqlValidationException(v.errors());
        }
        try {
            QueryResult result = executor.execute(v.sql());
            h.markExecuted(v.sql(), result.rowCount(), result.executionMs());
            h = history.save(h);
            return new ExecuteResponse(h.getId(), h.getQuestion(), v.sql(), result);
        } catch (QueryExecutionException e) {
            h.markFailed(v.sql(), e.getMessage());
            history.save(h);
            throw e;
        }
    }

    /** Re-validates and re-runs SQL to build an export from the actual current data. */
    public ExecuteResponse runForExport(String question, String sql) {
        ValidationResult v = validator.validate(sql, schemaService.tableNames(), schemaService.databaseName());
        if (!v.valid()) {
            throw new SqlValidationException(v.errors());
        }
        QueryResult result = executor.execute(v.sql());
        return new ExecuteResponse(null, question == null || question.isBlank() ? "(manually written SQL)" : question,
                v.sql(), result);
    }

    // ---------- history ----------
    public List<HistoryItem> recentHistory(String owner) {
        return history.findTop50ByOwnerOrderByCreatedAtDesc(owner).stream().map(QueryHistory::toItem).toList();
    }

    public void deleteHistory(Long id, String owner) {
        QueryHistory h = history.findByIdAndOwner(id, owner)
                .orElseThrow(() -> new NotFoundException("History entry " + id + " not found"));
        history.delete(h);
    }

    public void clearHistory(String owner) {
        history.deleteByOwner(owner);
    }
}
