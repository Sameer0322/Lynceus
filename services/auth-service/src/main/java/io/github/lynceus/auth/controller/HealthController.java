package io.github.lynceus.auth.controller;

import io.github.lynceus.auth.client.MetricsClient;
import io.github.lynceus.auth.client.MetricsSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    private final MetricsClient metricsClient;

    public HealthController(MetricsClient metricsClient) {
        this.metricsClient = metricsClient;
    }

    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "auth-service");
    }

    @GetMapping("/api/health/full")
    public Map<String, Object> fullHealth() {
        MetricsSummary metrics = metricsClient.getSummary();
        return Map.of(
            "status", "UP",
            "service", "auth-service",
            "buildMetrics", Map.of(
                "healthy",          metrics.isHealthy(),
                "totalIngestions",  metrics.getTotalIngestions(),
                "distinctRepos",    metrics.getDistinctRepos(),
                "releaseGroups",    metrics.getReleaseGroups()
            )
        );
    }
}
