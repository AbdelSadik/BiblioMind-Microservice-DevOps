package com.bibliomind.notification.repository;

import com.bibliomind.notification.entity.Notification;
import com.bibliomind.notification.entity.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Optional<Notification> findByEventId(String eventId);

    List<Notification> findAllByOrderByCreatedAtDesc();

    List<Notification> findByStatusOrderByCreatedAtDesc(NotificationStatus status);

    List<Notification> findByRecipientOrderByCreatedAtDesc(String recipient);

    List<Notification> findByStatusAndRecipientOrderByCreatedAtDesc(NotificationStatus status, String recipient);
}