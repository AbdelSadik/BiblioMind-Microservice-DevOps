package com.bibliomind.loan.dto;

import jakarta.validation.constraints.NotNull;

public record LoanRequest(
        @NotNull(message = "userId est obligatoire")
        Long userId,

        @NotNull(message = "bookId est obligatoire")
        Long bookId
) {
}