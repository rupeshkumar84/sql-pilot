package com.nl2sql.sql;

import com.nl2sql.config.AppProperties;
import com.nl2sql.dto.Dto.ChartSpec;
import com.nl2sql.dto.Dto.QueryResult;
import com.nl2sql.exception.Exceptions.QueryExecutionException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Runs an already-validated SELECT on the READ-ONLY MySQL account
 * with a row cap and a timeout, and builds summary + chart from the real rows.
 */
@Component
public class QueryExecutor {

    private static final Pattern NOT_A_MEASURE = Pattern.compile("(?i)(^id$|_id$|roll|year|semester|code|phone)");

    private final DataSource readOnlyDataSource;
    private final AppProperties props;

    public QueryExecutor(@Qualifier("readOnlyDataSource") DataSource readOnlyDataSource, AppProperties props) {
        this.readOnlyDataSource = readOnlyDataSource;
        this.props = props;
    }

    public QueryResult execute(String sql) {
        int maxRows = props.query().maxRows();
        long start = System.nanoTime();
        try (Connection c = readOnlyDataSource.getConnection(); Statement st = c.createStatement()) {
            st.setQueryTimeout(props.query().timeoutSeconds());
            st.setMaxRows(maxRows + 1);
            try (ResultSet rs = st.executeQuery(sql)) {
                ResultSetMetaData md = rs.getMetaData();
                int n = md.getColumnCount();
                List<String> columns = new ArrayList<>();
                List<String> types = new ArrayList<>();
                for (int i = 1; i <= n; i++) {
                    columns.add(md.getColumnLabel(i));
                    types.add(typeName(md.getColumnType(i)));
                }
                List<List<Object>> rows = new ArrayList<>();
                boolean truncated = false;
                while (rs.next()) {
                    if (rows.size() >= maxRows) {
                        truncated = true;
                        break;
                    }
                    List<Object> row = new ArrayList<>(n);
                    for (int i = 1; i <= n; i++) {
                        row.add(convert(rs.getObject(i)));
                    }
                    rows.add(row);
                }
                long ms = (System.nanoTime() - start) / 1_000_000;
                return new QueryResult(columns, types, rows, rows.size(), truncated, ms,
                        summarize(columns, types, rows, ms, truncated), chartFor(columns, types, rows));
            }
        } catch (SQLException e) {
            throw new QueryExecutionException("Query failed: " + e.getMessage(), e);
        }
    }

    // ---------- helpers ----------
    private static String typeName(int sqlType) {
        return switch (sqlType) {
            case Types.TINYINT, Types.SMALLINT, Types.INTEGER, Types.BIGINT, Types.DECIMAL, Types.NUMERIC,
                    Types.FLOAT, Types.DOUBLE, Types.REAL -> "number";
            case Types.DATE, Types.TIME, Types.TIMESTAMP, Types.TIMESTAMP_WITH_TIMEZONE, Types.TIME_WITH_TIMEZONE -> "date";
            default -> "text";
        };
    }

    private static Object convert(Object v) {
        if (v == null || v instanceof Number || v instanceof Boolean || v instanceof String) return v;
        if (v instanceof byte[]) return "[binary]";
        return v.toString(); // dates, times, enums, ...
    }

    private static String summarize(List<String> cols, List<String> types, List<List<Object>> rows, long ms, boolean truncated) {
        StringBuilder sb = new StringBuilder();
        sb.append("Returned ").append(rows.size()).append(" row(s) in ").append(ms).append(" ms.");
        if (truncated) sb.append(" Result was limited to the first ").append(rows.size()).append(" rows.");
        int m = measureColumn(cols, types);
        if (m >= 0 && !rows.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO, min = null, max = null;
            int count = 0;
            for (List<Object> r : rows) {
                if (r.get(m) instanceof Number num) {
                    BigDecimal b = new BigDecimal(num.toString());
                    sum = sum.add(b);
                    min = min == null || b.compareTo(min) < 0 ? b : min;
                    max = max == null || b.compareTo(max) > 0 ? b : max;
                    count++;
                }
            }
            if (count > 0) {
                BigDecimal avg = sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
                sb.append(" ").append(cols.get(m)).append(": min ").append(fmt(min)).append(", max ").append(fmt(max))
                        .append(", average ").append(fmt(avg)).append(", total ").append(fmt(sum)).append(".");
            }
        }
        return sb.toString();
    }

    private static String fmt(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static int measureColumn(List<String> cols, List<String> types) {
        for (int i = 0; i < cols.size(); i++) {
            if ("number".equals(types.get(i)) && !NOT_A_MEASURE.matcher(cols.get(i)).find()) return i;
        }
        return -1;
    }

    private static ChartSpec chartFor(List<String> cols, List<String> types, List<List<Object>> rows) {
        if (rows.size() < 2 || rows.size() > 30) return null;
        int value = measureColumn(cols, types);
        if (value < 0) return null;
        int label = -1;
        for (int i = 0; i < cols.size(); i++) {
            if (i != value && !"number".equals(types.get(i))) { label = i; break; }
        }
        if (label < 0) return null;
        List<String> labels = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        for (List<Object> r : rows) {
            if (!(r.get(value) instanceof Number num)) return null;
            labels.add(String.valueOf(r.get(label)));
            values.add(num.doubleValue());
        }
        return new ChartSpec("bar", cols.get(label), cols.get(value), labels, values);
    }
}
