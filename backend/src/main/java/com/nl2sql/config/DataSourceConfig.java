package com.nl2sql.config;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Two connection pools:
 *  - primary   : application account (JPA, query history)
 *  - readOnly  : dedicated read-only MySQL account, the only one that runs generated SQL
 */
@Configuration
public class DataSourceConfig {

    @Bean
    @Primary
    public DataSource dataSource(DataSourceProperties properties) {
        HikariDataSource ds = properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
        ds.setPoolName("app-pool");
        ds.setConnectionTimeout(30000); // a small free host needs more than 5 s for the TLS handshake
        return ds;
    }

    @Bean(name = "readOnlyDataSource")
    public DataSource readOnlyDataSource(AppProperties props) {
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName("readonly-pool");
        ds.setJdbcUrl(props.readonly().url());
        ds.setUsername(props.readonly().username());
        ds.setPassword(props.readonly().password());
        ds.setReadOnly(true);
        ds.setMaximumPoolSize(4);
        ds.setConnectionTimeout(30000); // a small free host needs more than 5 s for the TLS handshake
        return ds;
    }
}
