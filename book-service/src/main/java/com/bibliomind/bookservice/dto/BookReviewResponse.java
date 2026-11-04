package com.bibliomind.bookservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BookReviewResponse(
        Long id,
        Long userId,
        Long bookId,
        Integer rating,
        String comment,
        LocalDateTime date,
        String sentiment
) {
}
