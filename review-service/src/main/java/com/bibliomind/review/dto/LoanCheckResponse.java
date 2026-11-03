package com.bibliomind.review.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Réponse de GET /loans/check de loan-service : { "borrowed": true | false }
@JsonIgnoreProperties(ignoreUnknown = true)
public record   LoanCheckResponse(
        Boolean borrowed
) {
}
