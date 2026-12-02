package io.github.lynceus.ingestion.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE   = "lynceus.direct";
    public static final String QUEUE      = "run.discovered.queue";
    public static final String ROUTING_KEY = "run.discovered";

    @Bean DirectExchange lynceusDirect() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean Queue runDiscoveredQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    @Bean Binding runDiscoveredBinding(Queue runDiscoveredQueue, DirectExchange lynceusDirect) {
        return BindingBuilder.bind(runDiscoveredQueue).to(lynceusDirect).with(ROUTING_KEY);
    }

    @Bean Jackson2JsonMessageConverter jsonConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean RabbitTemplate rabbitTemplate(ConnectionFactory cf) {
        RabbitTemplate rt = new RabbitTemplate(cf);
        rt.setMessageConverter(jsonConverter());
        return rt;
    }
}
