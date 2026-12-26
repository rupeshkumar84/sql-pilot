package com.nl2sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nl2sql.dto.Dto.QueryResult;
import com.nl2sql.dto.Dto.SchemaInfo;
import com.nl2sql.schema.SchemaService;
import com.nl2sql.sql.QueryExecutor;
import com.nl2sql.exception.Exceptions.QueryExecutionException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class ApiIntegrationTest extends IntegrationTestBase {

    private static final String CSE_SQL = "SELECT s.roll_no, s.name, m.marks_obtained FROM students s "
            + "JOIN departments d ON d.id = s.department_id JOIN marks m ON m.student_id = s.id "
            + "WHERE d.code = 'CSE' AND m.marks_obtained > 80 ORDER BY m.marks_obtained DESC";

    private final ObjectMapper json = new ObjectMapper();

    @Autowired SchemaService schemaService;
    @Autowired QueryExecutor executor;
    @Autowired com.nl2sql.user.AppUserRepository users;

    private String body(String... kv) throws Exception {
        var m = new java.util.LinkedHashMap<String, Object>();
        for (int i = 0; i < kv.length; i += 2) {
            String v = kv[i + 1];
            m.put(kv[i], "true".equals(v) ? Boolean.TRUE : "false".equals(v) ? Boolean.FALSE : v.matches("\\d+") && kv[i].endsWith("Id") ? Long.valueOf(v) : v);
        }
        return json.writeValueAsString(m);
    }

    private JsonNode generate(String question) throws Exception {
        MvcResult r = mvc.perform(post("/api/query/generate").with(user()).contentType(MediaType.APPLICATION_JSON)
                .content(body("question", question))).andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }

    // ---------------- database connectivity & schema ----------------
    @Test
    void healthEndpointIsPublicAndReportsRealDatabaseStatus() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.backend.status").value("UP"))
                .andExpect(jsonPath("$.database.status").value("UP"))
                .andExpect(jsonPath("$.readOnlyDatabase.status").value("UP"));
    }

    @Test
    void schemaIsReadFromTheDatabaseAndHidesHistoryTable() {
        SchemaInfo schema = schemaService.getSchema();
        var names = schemaService.tableNames();
        assertTrue(names.containsAll(java.util.Set.of("students", "departments", "marks", "subjects", "faculty", "fee_payments")), names.toString());
        assertFalse(names.contains("query_history"));
        var students = schema.tables().stream().filter(t -> t.name().equals("students")).findFirst().orElseThrow();
        assertFalse(students.foreignKeys().isEmpty());
        assertEquals(5, students.sampleRows().size());
    }

    // ---------------- execution ----------------
    @Test
    void executorReadsRealRowsAndCapsResultSize() {
        QueryResult r = executor.execute("SELECT roll_no, name FROM students ORDER BY roll_no");
        assertEquals(5, r.rowCount());
        assertFalse(r.truncated());
        assertEquals("24CSE001", r.rows().get(0).get(0));

        QueryResult capped = executor.execute("SELECT * FROM marks m CROSS JOIN students s"); // 25 rows, max-rows = 5
        assertEquals(5, capped.rowCount());
        assertTrue(capped.truncated());
    }

    @Test
    void executorBuildsSummaryAndChartFromRealNumbers() {
        QueryResult r = executor.execute("SELECT d.code AS department, COUNT(*) AS total FROM students s "
                + "JOIN departments d ON d.id = s.department_id GROUP BY d.code ORDER BY d.code");
        assertEquals(2, r.rowCount());
        assertNotNull(r.chart());
        assertEquals("department", r.chart().labelColumn());
        assertEquals(java.util.List.of(3.0, 2.0), r.chart().values());
        assertTrue(r.summary().contains("total 5"), r.summary());
    }

    @Test
    void executorWrapsDatabaseErrors() {
        var e = org.junit.jupiter.api.Assertions.assertThrows(QueryExecutionException.class,
                () -> executor.execute("SELECT nonexistent FROM students"));
        assertTrue(e.getMessage().startsWith("Query failed"));
    }

    // ---------------- security / API ----------------
    @Test
    void apiRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/history")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/query/generate").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/history").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic("tester", "wrong")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").with(user())).andExpect(jsonPath("$.username").value("tester"));
    }

    @Test
    void requestValidationReturns400() throws Exception {
        mvc.perform(post("/api/query/generate").with(user()).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"  \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/query/generate").with(user()).contentType(MediaType.APPLICATION_JSON).content("not json"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/query/generate").with(user()).contentType(MediaType.APPLICATION_JSON)
                .content(body("question", "x".repeat(600)))).andExpect(status().isBadRequest());
    }

    // ---------------- accounts ----------------
    @Test
    void registeredUserCanSignInAndSeesOnlyOwnHistory() throws Exception {
        long adminItem = generate("all students").get("historyId").asLong();
        register("Ravi_1", "my-pass-123").andExpect(status().isCreated()).andExpect(jsonPath("$.username").value("ravi_1"));
        var ravi = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .httpBasic("ravi_1", "my-pass-123");

        String hash = users.findByUsername("ravi_1").orElseThrow().getPasswordHash();
        assertTrue(hash.startsWith("$2"), "password must be stored as a BCrypt hash");
        assertFalse(hash.contains("my-pass-123"));

        mvc.perform(get("/api/history").with(ravi)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/api/history/" + adminItem).with(ravi)).andExpect(status().isNotFound());
        mvc.perform(post("/api/query/execute").with(ravi).contentType(MediaType.APPLICATION_JSON)
                        .content(body("historyId", String.valueOf(adminItem), "sql", CSE_SQL, "confirmed", "true")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/history").with(ravi)).andExpect(status().isNoContent());
        mvc.perform(get("/api/history").with(user())).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void registrationRejectsTakenNamesAndWeakInput() throws Exception {
        register("meena", "my-pass-123").andExpect(status().isCreated());
        register("MEENA", "other-pass-123").andExpect(status().isBadRequest());
        register("tester", "my-pass-123").andExpect(status().isBadRequest());
        register("short", "1234").andExpect(status().isBadRequest());
        register("bad:name", "my-pass-123").andExpect(status().isBadRequest());
    }

    @Test
    void userCanRegisterAndSignInWithEmail() throws Exception {
        register("Asha.K@Example.com", "my-pass-123").andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("asha.k@example.com"));
        mvc.perform(get("/api/auth/me").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                        .httpBasic("ASHA.K@example.com", "my-pass-123")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("asha.k@example.com"));
        register("not-an@email", "my-pass-123").andExpect(status().isBadRequest());
    }

    private org.springframework.test.web.servlet.ResultActions register(String name, String password) throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body("username", name, "password", password)));
    }

    // ---------------- generation ----------------
    @Test
    void generateReturnsValidatedSql() throws Exception {
        JsonNode r = generate("Show all CSE students who scored more than 80 marks.");
        assertTrue(r.get("valid").asBoolean(), r.toString());
        assertTrue(r.get("sql").asText().contains("d.code = 'CSE'"));
    }

    @Test
    void unknownQuestionGives422() throws Exception {
        mvc.perform(post("/api/query/generate").with(user()).contentType(MediaType.APPLICATION_JSON).content(body("question", "weather?")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.error").value("GENERATION_FAILED"));
    }

    @Test
    void editedDangerousSqlIsNeverExecuted() throws Exception {
        mvc.perform(post("/api/query/execute").with(user()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("sql", "DROP TABLE students", "confirmed", "true")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.error").value("SQL_REJECTED"));
        assertEquals(5, executor.execute("SELECT * FROM students").rowCount()); // table still there
    }

    // ---------------- execution via API + history ----------------
    @Test
    void executionRequiresExplicitConfirmation() throws Exception {
        mvc.perform(post("/api/query/execute").with(user()).contentType(MediaType.APPLICATION_JSON)
                .content(body("sql", "SELECT * FROM students", "confirmed", "false")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("confirmed")));
    }

    @Test
    void executeReturnsActualRowsAndUpdatesHistory() throws Exception {
        JsonNode g = generate("Show all CSE students who scored more than 80 marks.");
        long id = g.get("historyId").asLong();

        mvc.perform(post("/api/query/execute").with(user()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("historyId", String.valueOf(id), "sql", CSE_SQL, "confirmed", "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.rowCount").value(2))
                .andExpect(jsonPath("$.result.columns[0]").value("roll_no"))
                .andExpect(jsonPath("$.result.rows[0][1]").value("Aarav Sharma"))
                .andExpect(jsonPath("$.result.rows[1][1]").value("Priya Verma"));

        mvc.perform(get("/api/history").with(user()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].status").value("EXECUTED"))
                .andExpect(jsonPath("$[0].rowCount").value(2))
                .andExpect(jsonPath("$[0].question").value("Show all CSE students who scored more than 80 marks."));
    }

    @Test
    void failedQueryIsRecordedInHistory() throws Exception {
        mvc.perform(post("/api/query/execute").with(user()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("question", "bad column", "sql", "SELECT nope FROM students", "confirmed", "true")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("QUERY_FAILED"));
        mvc.perform(get("/api/history").with(user())).andExpect(jsonPath("$[0].status").value("FAILED"))
                .andExpect(jsonPath("$[0].errorMessage").exists());
    }

    @Test
    void historyCanBeDeletedAndCleared() throws Exception {
        long a = generate("all students").get("historyId").asLong();
        generate("all faculty");
        mvc.perform(delete("/api/history/" + a).with(user())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/history/" + a).with(user())).andExpect(status().isNotFound());
        mvc.perform(get("/api/history").with(user())).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(delete("/api/history").with(user())).andExpect(status().isNoContent());
        mvc.perform(get("/api/history").with(user())).andExpect(jsonPath("$.length()").value(0));
    }

    // ---------------- exports ----------------
    private byte[] export(String format) throws Exception {
        return mvc.perform(post("/api/export/" + format).with(user()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("question", "Students by department, count", "sql",
                                "SELECT d.code AS department, COUNT(*) AS total FROM students s JOIN departments d ON d.id = s.department_id GROUP BY d.code ORDER BY d.code")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("." + format)))
                .andReturn().getResponse().getContentAsByteArray();
    }

    @Test
    void csvExportContainsRealData() throws Exception {
        String csv = new String(export("csv"), StandardCharsets.UTF_8);
        assertTrue(csv.contains("department,total"), csv);
        assertTrue(csv.contains("CSE,3"), csv);
        assertTrue(csv.contains("ECE,2"), csv);
    }

    @Test
    void excelExportContainsRealDataAndReportSheet() throws Exception {
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(export("xlsx")))) {
            assertEquals("Results", wb.getSheet("Results").getSheetName());
            assertEquals("department", wb.getSheet("Results").getRow(0).getCell(0).getStringCellValue());
            assertEquals("CSE", wb.getSheet("Results").getRow(1).getCell(0).getStringCellValue());
            assertEquals(3.0, wb.getSheet("Results").getRow(1).getCell(1).getNumericCellValue());
            assertEquals("Students by department, count", wb.getSheet("Report").getRow(0).getCell(1).getStringCellValue());
        }
    }

    @Test
    void pdfExportContainsQuestionSqlDataAndChart() throws Exception {
        byte[] pdf = export("pdf");
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
        PdfReader reader = new PdfReader(pdf);
        StringBuilder all = new StringBuilder();
        for (int p = 1; p <= reader.getNumberOfPages(); p++) {
            all.append(new PdfTextExtractor(reader).getTextFromPage(p)).append(' ');
        }
        String text = all.toString().replaceAll("\\s+", " ");
        assertTrue(text.contains("Students by department, count"), text);
        assertTrue(text.contains("SELECT d.code AS department"), text);
        assertTrue(text.contains("Report date"), text);
        assertTrue(text.contains("Execution time"), text);
        assertTrue(text.contains("CSE"), text);
        assertTrue(text.contains("Chart:"), text);
        reader.close();
    }

    @Test
    void exportRejectsBadFormatAndUnsafeSql() throws Exception {
        mvc.perform(post("/api/export/docx").with(user()).contentType(MediaType.APPLICATION_JSON)
                .content(body("sql", "SELECT * FROM students"))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/export/csv").with(user()).contentType(MediaType.APPLICATION_JSON)
                .content(body("sql", "DELETE FROM students"))).andExpect(status().isUnprocessableEntity());
    }

    // ---------------- complete end-to-end workflow ----------------
    @Test
    void endToEndWorkflow() throws Exception {
        // steps 1-8: question -> validated SQL
        JsonNode g = generate("Show all CSE students who scored more than 80 marks.");
        assertTrue(g.get("valid").asBoolean());
        String sql = g.get("sql").asText();

        // steps 9-11: confirmed execution -> real rows
        MvcResult ex = mvc.perform(post("/api/query/execute").with(user()).contentType(MediaType.APPLICATION_JSON)
                .content(body("historyId", g.get("historyId").asText(), "sql", sql, "confirmed", "true")))
                .andExpect(status().isOk()).andReturn();
        JsonNode exec = json.readTree(ex.getResponse().getContentAsString());
        assertEquals(2, exec.get("result").get("rowCount").asInt());
        assertTrue(exec.get("result").get("summary").asText().startsWith("Returned 2 row(s)"));

        // step 12: history saved
        mvc.perform(get("/api/history").with(user())).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("EXECUTED"));

        // step 14: export all formats from the same query
        for (String f : new String[] {"csv", "xlsx", "pdf"}) {
            byte[] bytes = mvc.perform(post("/api/export/" + f).with(user()).contentType(MediaType.APPLICATION_JSON)
                            .content(body("question", "Show all CSE students who scored more than 80 marks.", "sql", sql)))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
            assertTrue(bytes.length > 50, f);
        }
    }
}
