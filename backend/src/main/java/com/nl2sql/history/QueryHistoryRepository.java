package com.nl2sql.history;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QueryHistoryRepository extends JpaRepository<QueryHistory, Long> {

    List<QueryHistory> findTop50ByOrderByCreatedAtDesc();
}
