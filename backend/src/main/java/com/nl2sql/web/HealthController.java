package com.nl2sql.web;

import com.nl2sql.dto.Dto.ComponentStatus;
import com.nl2sql.dto.Dto.HealthResponse;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Health endpoint. Every status is the result of a REAL check:
 * database = open connection + "SELECT 1".
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    private final DataSource appDs;
    private final DataSource readOnlyDs;

    public HealthController(DataSource appDs, @Qualifier("readOnlyDataSource") DataSource readOnlyDs) {
        this.appDs = appDs;
        this.readOnlyDs = readOnlyDs;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        ComponentStatus db = checkDb(appDs, "application account");
        ComponentStatus ro = checkDb(readOnlyDs, "read-only account");
        boolean up = "UP".equals(db.status()) && "UP".equals(ro.status());
        return new HealthResponse(up ? "UP" : "DEGRADED",
                new ComponentStatus("UP", "Spring Boot backend is running"),
                db, ro, Instant.now());
    }

    private static ComponentStatus checkDb(DataSource ds, String label) {
        try (Connection c = ds.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1")) {
            rs.next();
            String product = c.getMetaData().getDatabaseProductName() + " " + c.getMetaData().getDatabaseProductVersion();
            return new ComponentStatus("UP", "Connected to " + product + " (" + label + ", database '" + c.getCatalog() + "')");
        } catch (SQLException e) {
            return new ComponentStatus("DOWN", label + " cannot connect: " + e.getMessage());
        }
    }
}
