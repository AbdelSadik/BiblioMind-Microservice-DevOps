package com.bibliomind.loan.dto;

import com.bibliomind.loan.entity.LoanStatus;

import java.time.LocalDate;

public record LoanResponse(
        Long id,
        Long userId,
        Long bookId,
        LocalDate loanDate,
        LocalDate expectedReturnDate,
        LocalDate actualReturnDate,
        LoanStatus status
) {
}