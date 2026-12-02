package io.github.lynceus.metrics.controller;

import io.github.lynceus.metrics.service.IngestionLogService;
import io.github.lynceus.metrics.service.ReleaseGroupService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/metrics")
public class MetricsSummaryController {

    private final IngestionLogService ingestionLog;
    private final ReleaseGroupService releaseGroups;

    public MetricsSummaryController(IngestionLogService ingestionLog, ReleaseGroupService releaseGroups) {
        this.ingestionLog = ingestionLog;
        this.releaseGroups = releaseGroups;
    }

    @GetMapping("/summary")
    public Map<String, Object> summary() {
        return Map.of(
            "totalIngestions", ingestionLog.totalIngestions(),
            "distinctRepos",   ingestionLog.distinctRepos(),
            "releaseGroups",   releaseGroups.getAll().size(),
            "healthy",         true
        );
    }
}
