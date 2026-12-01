package io.github.lynceus.ingestion.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RunEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${rabbitmq.exchange:lynceus.direct}")
    private String exchange;

    @Value("${rabbitmq.routing-key:run.discovered}")
    private String routingKey;

    public RunEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(RunDiscoveredEvent event) {
        rabbitTemplate.convertAndSend(exchange, routingKey, event);
    }
}
