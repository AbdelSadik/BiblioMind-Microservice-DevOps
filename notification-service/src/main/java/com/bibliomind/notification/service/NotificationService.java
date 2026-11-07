package com.bibliomind.notification.service;

import com.bibliomind.notification.dto.LoanEventMessage;
import com.bibliomind.notification.dto.NotificationResponse;
import com.bibliomind.notification.dto.TestEmailRequest;
import com.bibliomind.notification.entity.Notification;
import com.bibliomind.notification.entity.NotificationStatus;
import com.bibliomind.notification.exception.ResourceNotFoundException;
import com.bibliomind.notification.repository.NotificationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
public class NotificationService {

    private final NotificationRepository repository;
    private final EmailSender emailSender;

    public NotificationService(NotificationRepository repository, EmailSender emailSender) {
        this.repository = repository;
        this.emailSender = emailSender;
    }

    public NotificationResponse sendTest(TestEmailRequest request) {
        Notification notification = create(null, "test", request.to(), request.subject());
        deliver(notification, request.message());
        return toResponse(notification);
    }

    public void processEvent(LoanEventMessage message) {
        if (message == null || message.eventId() == null || message.eventType() == null
                || message.payload() == null || message.payload().userEmail() == null
                || message.payload().books() == null || message.payload().books().isEmpty()) {
            throw new AmqpRejectAndDontRequeueException(
                    "Message invalide : champs obligatoires manquants"
            );
        }

        Optional<Notification> existing = repository.findByEventId(message.eventId());

        if (existing.isPresent() && existing.get().getStatus() == NotificationStatus.SENT) {
            log.info("Événement {} déjà traité : ignoré", message.eventId());
            return;
        }

        LoanEventMessage.Payload p = message.payload();

        String booksList = p.books().stream()
                .map(this::formatBook)
                .collect(java.util.stream.Collectors.joining("\n"));

        String subject;
        String body;

        switch (message.eventType()) {

            case "loan.created" -> {
                subject = "BiblioMind : confirmation de votre emprunt";

                body = """
                    Bonjour,

                    Votre emprunt n° %s est enregistré.

                    Livres empruntés :
                    %s

                    Date d'emprunt : %s
                    Date de retour prévue : %s

                    Cordialement,
                    BiblioMind
                    """.formatted(
                        p.loanId(),
                        booksList,
                        p.loanDate(),
                        p.expectedReturnDate()
                );
            }

            case "loan.returned" -> {
                subject = "BiblioMind : retour enregistré";

                body = """
                    Bonjour,

                    Le retour de votre emprunt n° %s est enregistré.

                    Livres retournés :
                    %s

                    Date de retour : %s

                    Cordialement,
                    BiblioMind
                    """.formatted(
                        p.loanId(),
                        booksList,
                        p.actualReturnDate()
                );
            }

            default -> throw new AmqpRejectAndDontRequeueException(
                    "Type d'événement inconnu : " + message.eventType()
            );
        }

        Notification notification = existing.orElseGet(
                () -> create(
                        message.eventId(),
                        message.eventType(),
                        p.userEmail(),
                        subject
                )
        );

        deliver(notification, body);
    }

    private String formatBook(LoanEventMessage.BookInfo book) {
        StringBuilder details = new StringBuilder()
                .append("- ").append(valueOrFallback(book.title(), "Titre inconnu"))
                .append(" (ID : ").append(book.bookId()).append(")");

        appendDetail(details, "Auteur", book.author());
        appendDetail(details, "ISBN", book.isbn());
        appendDetail(details, "Description", book.description());
        if (book.price() != null) {
            appendDetail(details, "Prix", String.format(java.util.Locale.ROOT, "%.2f EUR", book.price()));
        }
        return details.toString();
    }

    private void appendDetail(StringBuilder details, String label, String value) {
        if (value != null && !value.isBlank()) {
            details.append("\n  ").append(label).append(" : ").append(value);
        }
    }

    private String valueOrFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public List<NotificationResponse> getAll(NotificationStatus status, String recipient) {
        List<Notification> list;
        if (status != null && recipient != null) {
            list = repository.findByStatusAndRecipientOrderByCreatedAtDesc(status, recipient);
        } else if (status != null) {
            list = repository.findByStatusOrderByCreatedAtDesc(status);
        } else if (recipient != null) {
            list = repository.findByRecipientOrderByCreatedAtDesc(recipient);
        } else {
            list = repository.findAllByOrderByCreatedAtDesc();
        }
        return list.stream().map(this::toResponse).toList();
    }

    public NotificationResponse getById(Long id) {
        return repository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Notification introuvable avec l'id " + id));
    }

    private Notification create(String eventId, String type, String recipient, String subject) {
        Notification n = new Notification();
        n.setEventId(eventId);
        n.setType(type);
        n.setRecipient(recipient);
        n.setSubject(subject);
        n.setStatus(NotificationStatus.PENDING);
        n.setCreatedAt(LocalDateTime.now());
        return repository.save(n);
    }

    private void deliver(Notification n, String body) {
        try {
            emailSender.send(n.getRecipient(), n.getSubject(), body);
            n.setStatus(NotificationStatus.SENT);
            n.setSentAt(LocalDateTime.now());
            n.setErrorMessage(null);
            repository.save(n);
        } catch (MailException e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            n.setStatus(NotificationStatus.FAILED);
            n.setErrorMessage(msg.length() > 900 ? msg.substring(0, 900) : msg);
            repository.save(n);
            throw e;
        }
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(n.getId(), n.getEventId(), n.getType(), n.getRecipient(),
                n.getSubject(), n.getStatus(), n.getErrorMessage(), n.getCreatedAt(), n.getSentAt());
    }
}