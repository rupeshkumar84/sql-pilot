package com.nl2sql.sql;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.stereotype.Component;

/**
 * Security gate for every SQL statement before it reaches MySQL.
 * Allows exactly ONE read-only SELECT that touches only known tables.
 * (The read-only MySQL account is the second, independent line of defence.)
 */
@Component
public class SqlValidator {

    public record ValidationResult(boolean valid, String sql, List<String> errors, Set<String> tables) {}

    private static final int MAX_LENGTH = 5000;

    private static final Pattern LITERALS =
            Pattern.compile("'(?:[^'\\\\]|\\\\.|'')*'|\"(?:[^\"\\\\]|\\\\.|\"\")*\"", Pattern.DOTALL);

    private static final Pattern FORBIDDEN = Pattern.compile(
            "\\b(sleep|benchmark|load_file|get_lock|release_lock|master_pos_wait|into|outfile|dumpfile|procedure)\\b"
                    + "|\\bfor\\s+update\\b|\\block\\s+in\\s+share\\s+mode\\b"
                    + "|\\b(information_schema|performance_schema|mysql|sys)\\s*\\.");

    public ValidationResult validate(String rawSql, Set<String> allowedTables, String databaseName) {
        List<String> errors = new ArrayList<>();
        if (rawSql == null || rawSql.isBlank()) {
            return fail("SQL is empty");
        }
        String sql = rawSql.trim();
        while (sql.endsWith(";")) {
            sql = sql.substring(0, sql.length() - 1).trim();
        }
        if (sql.length() > MAX_LENGTH) {
            return fail("SQL is longer than " + MAX_LENGTH + " characters");
        }

        String stripped = LITERALS.matcher(sql).replaceAll("''").toLowerCase(Locale.ROOT);
        if (stripped.contains(";")) {
            errors.add("Multiple statements are not allowed (found ';')");
        }
        if (stripped.contains("--") || stripped.contains("/*") || stripped.contains("#")) {
            errors.add("SQL comments are not allowed");
        }
        if (stripped.contains("@")) {
            errors.add("User/system variables (@) are not allowed");
        }
        var forbidden = FORBIDDEN.matcher(stripped);
        if (forbidden.find()) {
            errors.add("Forbidden keyword/function: " + forbidden.group().trim());
        }
        if (!errors.isEmpty()) {
            return new ValidationResult(false, sql, errors, Set.of());
        }

        Statement stmt;
        try {
            stmt = CCJSqlParserUtil.parse(sql);
        } catch (JSQLParserException e) {
            return new ValidationResult(false, sql, List.of("SQL could not be parsed: " + firstLine(e)), Set.of());
        }
        if (!(stmt instanceof Select select)) {
            String kind = stmt.getClass().getSimpleName();
            return new ValidationResult(false, sql, List.of("Only SELECT statements are allowed (found " + kind + ")"), Set.of());
        }
        if (select.getWithItemsList() != null && !select.getWithItemsList().isEmpty()) {
            return new ValidationResult(false, sql, List.of("WITH (CTE) queries are not supported"), Set.of());
        }

        Set<String> used = new TreeSet<>();
        for (String raw : new TablesNamesFinder().getTables(stmt)) {
            String name = raw.replace("`", "").replace("\"", "").toLowerCase(Locale.ROOT);
            int dot = name.lastIndexOf('.');
            if (dot >= 0) {
                String prefix = name.substring(0, dot);
                if (databaseName == null || !prefix.equalsIgnoreCase(databaseName)) {
                    errors.add("Access to schema '" + prefix + "' is not allowed");
                    continue;
                }
                name = name.substring(dot + 1);
            }
            used.add(name);
            if (!allowedTables.contains(name)) {
                errors.add("Unknown or not permitted table: " + name);
            }
        }
        if (used.isEmpty() && errors.isEmpty()) {
            errors.add("Query must read from at least one table");
        }
        return new ValidationResult(errors.isEmpty(), sql, errors, used);
    }

    private static ValidationResult fail(String message) {
        return new ValidationResult(false, "", List.of(message), Set.of());
    }

    private static String firstLine(Exception e) {
        String m = e.getMessage() == null ? e.toString() : e.getMessage();
        int nl = m.indexOf('\n');
        return nl > 0 ? m.substring(0, nl) : m;
    }
}
