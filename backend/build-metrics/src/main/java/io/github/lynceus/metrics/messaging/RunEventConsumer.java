package io.github.lynceus.metrics.messaging;

import io.github.lynceus.metrics.service.IngestionLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class RunEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(RunEventConsumer.class);

    private final IngestionLogService ingestionLogService;

    public RunEventConsumer(IngestionLogService ingestionLogService) {
        this.ingestionLogService = ingestionLogService;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void onRunDiscovered(RunDiscoveredEvent event) {
        try {
            log.info("Received run.discovered for repo={} workflows={}", event.getRepo(), event.getWorkflowCount());
            ingestionLogService.recordIngestion(event.getRepo(), event.getFetchedAt(), event.getWorkflowCount());
        } catch (Exception e) {
            log.error("Failed to process run.discovered event: {}", e.getMessage(), e);
        }
    }
}
