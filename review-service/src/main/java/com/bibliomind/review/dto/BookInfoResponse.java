package com.bibliomind.review.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Réponse de book-service, limitée aux champs utiles (DTO propre à review-service)
@JsonIgnoreProperties(ignoreUnknown = true)
public record BookInfoResponse(
        Long id,
        String title,
        String author,
        Boolean archived
) implements java.io.Serializable {
}
