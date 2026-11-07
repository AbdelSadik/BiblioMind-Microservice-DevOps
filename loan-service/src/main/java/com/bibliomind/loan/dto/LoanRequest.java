package com.bibliomind.loan.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record LoanRequest(
        @NotNull(message = "userId est obligatoire")
        Long userId,

        @NotEmpty(message = "bookIds est obligatoire et ne doit pas être vide")
        List<@NotNull(message = "bookId ne peut pas être null") Long> bookIds,


        @NotBlank(message = "userEmail est obligatoire")
        @Email(message = "userEmail invalide") String userEmail
) {
    public LoanRequest(Long userId, Long bookId, String userEmail) {
        this(userId, List.of(bookId), userEmail);
    }
}