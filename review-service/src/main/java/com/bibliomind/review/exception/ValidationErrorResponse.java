package com.bibliomind.review.exception;

import java.time.LocalDateTime;
import java.util.List;

// Même format que ErrorResponse + liste des champs en erreur (400 de validation)
public record ValidationErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors
) {

    public record FieldErrorDetail(String field, String message) {
    }
}
