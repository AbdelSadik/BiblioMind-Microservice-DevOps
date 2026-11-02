package com.bibliomind.review.dto;

// Résumé enrichi : bloc « livre » + note moyenne + nombre d'avis
public record ReviewSummaryResponse(
        BookInfoResponse book,
        double averageRating,
        long reviewCount
) {
}
