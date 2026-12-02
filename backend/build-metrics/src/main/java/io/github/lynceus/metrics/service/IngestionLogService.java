package io.github.lynceus.metrics.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class IngestionLogService {

    private final JdbcClient jdbc;

    public IngestionLogService(JdbcClient jdbc) { this.jdbc = jdbc; }

    public void recordIngestion(String repo, String fetchedAt, int workflowCount) {
        jdbc.sql("INSERT INTO PIPELINE_DB_INGESTION_LOG (REPO, FETCHED_AT, WORKFLOW_COUNT) VALUES (?, ?, ?)")
            .params(repo, fetchedAt, workflowCount)
            .update();
    }

    public long totalIngestions() {
        return jdbc.sql("SELECT COUNT(*) FROM PIPELINE_DB_INGESTION_LOG").query(Long.class).single();
    }

    public long distinctRepos() {
        return jdbc.sql("SELECT COUNT(DISTINCT REPO) FROM PIPELINE_DB_INGESTION_LOG").query(Long.class).single();
    }
}
