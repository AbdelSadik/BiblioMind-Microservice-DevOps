package com.bibliomind.review.exception;

import java.time.LocalDateTime;

// Format d'erreur commun : timestamp, status, error, message, path
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path
) {
}
