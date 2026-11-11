package com.bibliomind.review.dto;

public record RatingSummaryResponse(
        Long bookId,
        double averageRating,
        long reviewCount
) implements java.io.Serializable {
}
