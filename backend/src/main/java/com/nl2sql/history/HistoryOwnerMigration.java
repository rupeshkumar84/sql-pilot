package com.nl2sql.history;

import com.nl2sql.config.AppProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class HistoryOwnerMigration implements ApplicationRunner {

    private final QueryHistoryRepository history;
    private final AppProperties props;

    public HistoryOwnerMigration(QueryHistoryRepository history, AppProperties props) {
        this.history = history;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        history.claimUnowned(props.auth().username());
    }
}
