package com.bibliomind.loan.dto;

import com.bibliomind.loan.entity.LoanStatus;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

public record LoanResponse(
        Long id,
        Long userId,
        List<Long> bookIds,
        LocalDate loanDate,
        LocalDate expectedReturnDate,
        LocalDate actualReturnDate,
        LoanStatus status
) implements Serializable {
    public Long bookId() {
        return bookIds.size() == 1 ? bookIds.getFirst() : null;
    }
}