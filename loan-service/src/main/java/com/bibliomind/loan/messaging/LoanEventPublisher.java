package com.bibliomind.loan.messaging;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
public class LoanEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.messaging.exchange}")
    private String exchange;

    public LoanEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(LoanDomainEvent event) {
        try {
            rabbitTemplate.convertAndSend(exchange, event.routingKey(), event.message());
            log.info("Événement {} publié ({})", event.message().eventId(), event.routingKey());
        } catch (AmqpException e) {
            log.error("Échec de publication de l'événement {} ({}) : {}",
                    event.message().eventId(), event.routingKey(), e.getMessage());
        }
    }
}