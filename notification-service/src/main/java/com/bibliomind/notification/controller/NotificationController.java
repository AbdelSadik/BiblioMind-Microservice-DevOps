package com.bibliomind.notification.controller;

import com.bibliomind.notification.dto.NotificationResponse;
import com.bibliomind.notification.dto.TestEmailRequest;
import com.bibliomind.notification.entity.NotificationStatus;
import com.bibliomind.notification.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    // Endpoint de test : réservé au développement
    @PostMapping("/test")
    public ResponseEntity<NotificationResponse> test(@Valid @RequestBody TestEmailRequest request) {
        return ResponseEntity.ok(service.sendTest(request));
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getAll(
            @RequestParam(required = false) NotificationStatus status,
            @RequestParam(required = false) String recipient) {
        return ResponseEntity.ok(service.getAll(status, recipient));
    }

    @GetMapping("/{id}")
    public ResponseEntity<NotificationResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }
}