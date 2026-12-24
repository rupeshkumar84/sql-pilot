package com.nl2sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nl2sql.sql.SqlValidator;
import com.nl2sql.sql.SqlValidator.ValidationResult;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SqlValidatorTest {

    private final SqlValidator validator = new SqlValidator();
    private final Set<String> tables = Set.of("students", "departments", "marks", "subjects");

    private ValidationResult check(String sql) {
        return validator.validate(sql, tables, "nl2sql_db");
    }

    @Test
    void acceptsSimpleSelect() {
        ValidationResult r = check("SELECT * FROM students WHERE semester = 3");
        assertTrue(r.valid(), r.errors().toString());
        assertEquals(Set.of("students"), r.tables());
    }

    @Test
    void acceptsJoinAggregateSubqueryAndTrailingSemicolon() {
        ValidationResult r = check("SELECT d.name, COUNT(s.id) AS n FROM departments d JOIN students s ON s.department_id = d.id "
                + "WHERE s.id IN (SELECT student_id FROM marks WHERE marks_obtained > 80) GROUP BY d.name;");
        assertTrue(r.valid(), r.errors().toString());
        assertEquals(Set.of("departments", "students", "marks"), r.tables());
        assertFalse(r.sql().endsWith(";"));
    }

    @Test
    void acceptsQualifiedTableOfOwnDatabaseAndBackticks() {
        assertTrue(check("SELECT * FROM `nl2sql_db`.`students`").valid());
    }

    @Test
    void acceptsDangerousWordsInsideStringLiterals() {
        assertTrue(check("SELECT * FROM students WHERE name = 'drop; -- sleep(5) into'").valid());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "DROP TABLE students",
            "DELETE FROM students",
            "UPDATE students SET name = 'x'",
            "INSERT INTO students (name) VALUES ('x')",
            "TRUNCATE TABLE students",
            "ALTER TABLE students ADD COLUMN x INT",
            "CREATE TABLE t (id INT)",
            "GRANT ALL ON *.* TO 'x'@'%'",
            "SHOW TABLES",
            "SET @a = 1"})
    void rejectsNonSelectStatements(String sql) {
        ValidationResult r = check(sql);
        assertFalse(r.valid(), sql);
        assertFalse(r.errors().isEmpty());
    }

    @Test
    void rejectsMultipleStatements() {
        assertFalse(check("SELECT * FROM students; DROP TABLE students").valid());
    }

    @Test
    void rejectsComments() {
        assertFalse(check("SELECT * FROM students -- hide").valid());
        assertFalse(check("SELECT * FROM students /* x */").valid());
        assertFalse(check("SELECT * FROM students # x").valid());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT SLEEP(10)",
            "SELECT * FROM students WHERE id = 1 AND BENCHMARK(1000000, MD5('a'))",
            "SELECT LOAD_FILE('/etc/passwd') FROM students",
            "SELECT * FROM students INTO OUTFILE '/tmp/x'",
            "SELECT * FROM students FOR UPDATE",
            "SELECT @@version FROM students"})
    void rejectsDangerousFunctionsAndClauses(String sql) {
        assertFalse(check(sql).valid(), sql);
    }

    @Test
    void rejectsUnknownTablesAndForeignSchemas() {
        ValidationResult unknown = check("SELECT * FROM query_history");
        assertFalse(unknown.valid());
        assertTrue(unknown.errors().get(0).contains("query_history"));
        assertFalse(check("SELECT * FROM information_schema.tables").valid());
        assertFalse(check("SELECT * FROM mysql.user").valid());
        assertFalse(check("SELECT * FROM other_db.students").valid());
    }

    @Test
    void rejectsUnknownTableInsideSubquery() {
        assertFalse(check("SELECT * FROM students WHERE id IN (SELECT id FROM secrets)").valid());
    }

    @Test
    void rejectsEmptyUnparsableAndTooLongSql() {
        assertFalse(check("").valid());
        assertFalse(check(null).valid());
        assertFalse(check("SELEC * FORM students").valid());
        assertFalse(check("SELECT * FROM students WHERE name = '" + "a".repeat(6000) + "'").valid());
    }
}
