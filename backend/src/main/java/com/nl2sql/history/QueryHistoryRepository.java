package com.nl2sql.history;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface QueryHistoryRepository extends JpaRepository<QueryHistory, Long> {

    List<QueryHistory> findTop50ByOwnerOrderByCreatedAtDesc(String owner);

    Optional<QueryHistory> findByIdAndOwner(Long id, String owner);

    @Transactional
    void deleteByOwner(String owner);

    /** Rows saved before accounts existed belong to the administrator. */
    @Transactional
    @Modifying
    @Query("update QueryHistory h set h.owner = :owner where h.owner is null")
    void claimUnowned(@Param("owner") String owner);
}
