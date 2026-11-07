package com.bibliomind.notification.messaging;

import com.bibliomind.notification.dto.LoanEventMessage;
import com.bibliomind.notification.service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class LoanEventListener {

    private final NotificationService notificationService;

    public LoanEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = "${app.messaging.queue}")
    public void onMessage(LoanEventMessage message) {
        log.info("Message reçu : {}", message == null ? null : message.eventId());
        notificationService.processEvent(message);
    }
}