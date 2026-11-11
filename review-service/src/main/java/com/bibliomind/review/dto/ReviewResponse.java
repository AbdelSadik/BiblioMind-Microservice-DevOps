package com.bibliomind.review.dto;

import com.bibliomind.review.entity.Sentiment;

import java.time.LocalDateTime;

public record ReviewResponse(
        Long id,
        Long userId,
        Long bookId,
        Integer rating,
        String comment,
        LocalDateTime date,
        Sentiment sentiment,
        boolean visible
) implements java.io.Serializable {
}
