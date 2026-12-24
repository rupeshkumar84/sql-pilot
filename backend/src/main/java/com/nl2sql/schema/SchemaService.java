package com.nl2sql.schema;

import com.nl2sql.config.AppProperties;
import com.nl2sql.dto.Dto.ColumnInfo;
import com.nl2sql.dto.Dto.ForeignKeyInfo;
import com.nl2sql.dto.Dto.SchemaInfo;
import com.nl2sql.dto.Dto.TableInfo;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Reads the REAL database structure (tables, columns, keys and a few sample rows)
 * from MySQL through JDBC metadata, using the read-only account.
 */
@Service
public class SchemaService {

    private static final long CACHE_MILLIS = 5 * 60 * 1000L;
    private static final int SAMPLE_ROWS = 6;

    private final DataSource readOnlyDataSource;
    private final Set<String> excluded = new HashSet<>();

    private volatile SchemaInfo cached;
    private volatile long cachedAt;

    public SchemaService(@Qualifier("readOnlyDataSource") DataSource readOnlyDataSource, AppProperties props) {
        this.readOnlyDataSource = readOnlyDataSource;
        if (props.schema() != null && props.schema().excludeTables() != null) {
            props.schema().excludeTables().forEach(t -> excluded.add(t.trim().toLowerCase(Locale.ROOT)));
        }
    }

    public SchemaInfo getSchema() {
        SchemaInfo c = cached;
        if (c != null && System.currentTimeMillis() - cachedAt < CACHE_MILLIS) {
            return c;
        }
        synchronized (this) {
            SchemaInfo fresh = load();
            cached = fresh;
            cachedAt = System.currentTimeMillis();
            return fresh;
        }
    }

    public void clearCache() {
        cached = null;
    }

    /** Lower-case names of tables that generated SQL may reference. */
    public Set<String> tableNames() {
        Set<String> names = new HashSet<>();
        for (TableInfo t : getSchema().tables()) {
            names.add(t.name().toLowerCase(Locale.ROOT));
        }
        return names;
    }

    public String databaseName() {
        return getSchema().database();
    }

    private SchemaInfo load() {
        try (Connection c = readOnlyDataSource.getConnection()) {
            DatabaseMetaData md = c.getMetaData();
            String catalog = c.getCatalog();
            String schema = c.getSchema();
            List<TableInfo> tables = new ArrayList<>();

            List<String> tableNames = new ArrayList<>();
            try (ResultSet rs = md.getTables(catalog, schema, "%", null)) {
                while (rs.next()) {
                    String type = rs.getString("TABLE_TYPE");
                    String name = rs.getString("TABLE_NAME");
                    String tSchema = rs.getString("TABLE_SCHEM");
                    boolean isTable = "TABLE".equalsIgnoreCase(type) || "BASE TABLE".equalsIgnoreCase(type);
                    boolean system = tSchema != null && tSchema.equalsIgnoreCase("INFORMATION_SCHEMA");
                    if (isTable && !system && !excluded.contains(name.toLowerCase(Locale.ROOT))) {
                        tableNames.add(name);
                    }
                }
            }
            tableNames.sort(String.CASE_INSENSITIVE_ORDER);

            for (String table : tableNames) {
                Set<String> pks = new HashSet<>();
                try (ResultSet rs = md.getPrimaryKeys(catalog, schema, table)) {
                    while (rs.next()) pks.add(rs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
                }
                List<ColumnInfo> cols = new ArrayList<>();
                try (ResultSet rs = md.getColumns(catalog, schema, table, "%")) {
                    while (rs.next()) {
                        String col = rs.getString("COLUMN_NAME");
                        cols.add(new ColumnInfo(col, rs.getString("TYPE_NAME"),
                                "YES".equalsIgnoreCase(rs.getString("IS_NULLABLE")),
                                pks.contains(col.toLowerCase(Locale.ROOT))));
                    }
                }
                List<ForeignKeyInfo> fks = new ArrayList<>();
                try (ResultSet rs = md.getImportedKeys(catalog, schema, table)) {
                    while (rs.next()) {
                        fks.add(new ForeignKeyInfo(rs.getString("FKCOLUMN_NAME"),
                                rs.getString("PKTABLE_NAME"), rs.getString("PKCOLUMN_NAME")));
                    }
                }
                tables.add(new TableInfo(table, cols, fks, sampleRows(c, table)));
            }
            return new SchemaInfo(catalog != null ? catalog : "database", tables);
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read database schema: " + e.getMessage(), e);
        }
    }

    private List<Map<String, Object>> sampleRows(Connection c, String table) {
        List<Map<String, Object>> rows = new ArrayList<>();
        // table name comes from JDBC metadata, not from user input
        try (Statement st = c.createStatement()) {
            st.setMaxRows(SAMPLE_ROWS);
            try (ResultSet rs = st.executeQuery("SELECT * FROM `" + table.replace("`", "") + "`")) {
                int n = rs.getMetaData().getColumnCount();
                while (rs.next() && rows.size() < SAMPLE_ROWS) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= n; i++) {
                        Object v = rs.getObject(i);
                        row.put(rs.getMetaData().getColumnLabel(i), v == null ? null : v.toString());
                    }
                    rows.add(row);
                }
            }
        } catch (SQLException ignored) {
            // sample rows are optional context
        }
        return rows;
    }

}
