package io.github.lynceus.auth.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class MetricsClient {

    private static final Logger log = LoggerFactory.getLogger(MetricsClient.class);

    private final RestTemplate rest;
    private final String metricsUrl;

    public MetricsClient(RestTemplate rest,
                         @Value("${app.metrics-url:http://localhost:8083}") String metricsUrl) {
        this.rest = rest;
        this.metricsUrl = metricsUrl;
    }

    @CircuitBreaker(name = "metricsService", fallbackMethod = "fallback")
    public MetricsSummary getSummary() {
        return rest.getForObject(metricsUrl + "/api/metrics/summary", MetricsSummary.class);
    }

    public MetricsSummary fallback(Throwable t) {
        log.warn("build-metrics circuit open: {}", t.getMessage());
        MetricsSummary summary = new MetricsSummary();
        summary.setHealthy(false);
        return summary;
    }
}
