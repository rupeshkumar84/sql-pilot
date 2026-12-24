package com.nl2sql.web;

import com.nl2sql.dto.Dto.ExecuteRequest;
import com.nl2sql.dto.Dto.ExecuteResponse;
import com.nl2sql.dto.Dto.ExportRequest;
import com.nl2sql.dto.Dto.GenerateRequest;
import com.nl2sql.dto.Dto.GenerateResponse;
import com.nl2sql.dto.Dto.HistoryItem;
import com.nl2sql.dto.Dto.SchemaInfo;
import com.nl2sql.exception.Exceptions.BadRequestException;
import com.nl2sql.export.ReportExporter;
import com.nl2sql.export.ReportExporter.ReportData;
import com.nl2sql.schema.SchemaService;
import com.nl2sql.service.QueryService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final QueryService queryService;
    private final SchemaService schemaService;
    private final ReportExporter exporter;

    public ApiController(QueryService queryService, SchemaService schemaService, ReportExporter exporter) {
        this.queryService = queryService;
        this.schemaService = schemaService;
        this.exporter = exporter;
    }

    @GetMapping("/auth/me")
    public Map<String, String> me(Principal principal) {
        return Map.of("username", principal.getName());
    }

    @GetMapping("/schema")
    public SchemaInfo schema() {
        return schemaService.getSchema();
    }

    @PostMapping("/query/generate")
    public GenerateResponse generate(@Valid @RequestBody GenerateRequest req) {
        return queryService.generate(req.question().trim());
    }

    @PostMapping("/query/execute")
    public ExecuteResponse execute(@Valid @RequestBody ExecuteRequest req) {
        return queryService.execute(req);
    }

    @GetMapping("/history")
    public List<HistoryItem> history() {
        return queryService.recentHistory();
    }

    @DeleteMapping("/history/{id}")
    public ResponseEntity<Void> deleteHistory(@PathVariable Long id) {
        queryService.deleteHistory(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/history")
    public ResponseEntity<Void> clearHistory() {
        queryService.clearHistory();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/export/{format}")
    public ResponseEntity<byte[]> export(@PathVariable String format, @Valid @RequestBody ExportRequest req) {
        String f = format.toLowerCase(Locale.ROOT);
        if (!List.of("csv", "xlsx", "pdf").contains(f)) {
            throw new BadRequestException("Unsupported export format '" + format + "' (use csv, xlsx or pdf)");
        }
        ExecuteResponse run = queryService.runForExport(req.question(), req.sql());
        ReportData data = ReportData.of(run.question(), run.sql(), run.result());

        byte[] bytes;
        MediaType type;
        switch (f) {
            case "csv" -> { bytes = exporter.csv(data); type = new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8); }
            case "xlsx" -> { bytes = exporter.excel(data); type = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"); }
            default -> { bytes = exporter.pdf(data); type = MediaType.APPLICATION_PDF; }
        }
        String name = "sql-pilot-report-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "." + f;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(type)
                .body(bytes);
    }
}
