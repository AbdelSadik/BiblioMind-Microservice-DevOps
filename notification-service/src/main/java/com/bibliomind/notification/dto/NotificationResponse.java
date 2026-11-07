package com.bibliomind.notification.dto;

import com.bibliomind.notification.entity.NotificationStatus;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        String eventId,
        String type,
        String recipient,
        String subject,
        NotificationStatus status,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime sentAt
) {
}