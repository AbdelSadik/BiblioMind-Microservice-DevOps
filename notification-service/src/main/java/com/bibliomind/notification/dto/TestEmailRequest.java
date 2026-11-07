package com.bibliomind.notification.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record TestEmailRequest(
        @NotBlank(message = "to est obligatoire") @Email(message = "to invalide") String to,
        @NotBlank(message = "subject est obligatoire") String subject,
        @NotBlank(message = "message est obligatoire") String message
) {
}