package io.github.lynceus.metrics.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.*;

@JdbcTest
@Import(IngestionLogService.class)
class IngestionLogServiceTest {

    @Autowired
    IngestionLogService service;

    @Test
    void totalIngestions_onEmptyDb_returnsZero() {
        assertThat(service.totalIngestions()).isZero();
    }

    @Test
    void recordIngestion_incrementsTotal() {
        service.recordIngestion("org/repo", "2024-01-01T00:00:00Z", 5);
        assertThat(service.totalIngestions()).isEqualTo(1);
    }

    @Test
    void distinctRepos_countsUniqueRepos() {
        service.recordIngestion("org/repo-a", "2024-01-01T00:00:00Z", 3);
        service.recordIngestion("org/repo-a", "2024-01-02T00:00:00Z", 4);
        service.recordIngestion("org/repo-b", "2024-01-01T00:00:00Z", 2);
        assertThat(service.distinctRepos()).isEqualTo(2);
        assertThat(service.totalIngestions()).isEqualTo(3);
    }
}
