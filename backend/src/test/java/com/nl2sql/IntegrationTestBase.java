package com.nl2sql;

import com.nl2sql.history.QueryHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

/** Boots the full Spring context against an in-memory H2 database in MySQL mode. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

    @Autowired protected MockMvc mvc;
    @Autowired protected QueryHistoryRepository historyRepo;

    @BeforeEach
    void resetState() {
        historyRepo.deleteAll();
    }

    protected static RequestPostProcessor user() {
        return SecurityMockMvcRequestPostProcessors.httpBasic("tester", "secret");
    }
}
