package com.bibliomind.review.dto;

// Résumé enrichi : bloc « livre » + note moyenne + nombre d'avis.
// degraded = true : book-service est injoignable (ou son circuit est ouvert) ; le bloc livre est alors vide.
public record ReviewSummaryResponse(
        BookInfoResponse book,
        double averageRating,
        long reviewCount,
        boolean degraded
) implements java.io.Serializable {
}
