package com.nl2sql.web;

import com.nl2sql.dto.Dto.ExecuteRequest;
import com.nl2sql.dto.Dto.ExecuteResponse;
import com.nl2sql.dto.Dto.ExportRequest;
import com.nl2sql.dto.Dto.GenerateRequest;
import com.nl2sql.dto.Dto.GenerateResponse;
import com.nl2sql.dto.Dto.HistoryItem;
import com.nl2sql.dto.Dto.RegisterRequest;
import com.nl2sql.dto.Dto.SchemaInfo;
import com.nl2sql.exception.Exceptions.BadRequestException;
import com.nl2sql.export.ReportExporter;
import com.nl2sql.export.ReportExporter.ReportData;
import com.nl2sql.schema.SchemaService;
import com.nl2sql.service.QueryService;
import com.nl2sql.user.UserService;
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

    private final UserService userService;

    public ApiController(QueryService queryService, SchemaService schemaService, ReportExporter exporter,
                         UserService userService) {
        this.userService = userService;
        this.queryService = queryService;
        this.schemaService = schemaService;
        this.exporter = exporter;
    }

    @GetMapping("/auth/me")
    public Map<String, String> me(Principal principal) {
        return Map.of("username", principal.getName());
    }

    @PostMapping("/auth/register")
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody RegisterRequest req) {
        String name = userService.register(req.username(), req.password());
        return ResponseEntity.status(201).body(Map.of("username", name));
    }

    @GetMapping("/schema")
    public SchemaInfo schema() {
        return schemaService.getSchema();
    }

    @PostMapping("/query/generate")
    public GenerateResponse generate(@Valid @RequestBody GenerateRequest req, Principal principal) {
        return queryService.generate(req.question().trim(), principal.getName());
    }

    @PostMapping("/query/execute")
    public ExecuteResponse execute(@Valid @RequestBody ExecuteRequest req, Principal principal) {
        return queryService.execute(req, principal.getName());
    }

    @GetMapping("/history")
    public List<HistoryItem> history(Principal principal) {
        return queryService.recentHistory(principal.getName());
    }

    @DeleteMapping("/history/{id}")
    public ResponseEntity<Void> deleteHistory(@PathVariable Long id, Principal principal) {
        queryService.deleteHistory(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/history")
    public ResponseEntity<Void> clearHistory(Principal principal) {
        queryService.clearHistory(principal.getName());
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
