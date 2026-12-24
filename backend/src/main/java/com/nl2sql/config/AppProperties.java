package com.nl2sql.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Query query,
        Schema schema,
        Auth auth,
        Cors cors,
        Readonly readonly) {

    public record Query(int maxRows, int timeoutSeconds) {}

    public record Schema(List<String> excludeTables) {}

    public record Auth(String username, String password) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Readonly(String url, String username, String password) {}
}
