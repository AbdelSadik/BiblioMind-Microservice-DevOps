package com.bibliomind.loan.dto;

import java.util.List;

public record LoanDetailsResponse(LoanResponse loan, List<BookInfo> books) {
    public BookInfo book() {
        return books.isEmpty() ? null : books.getFirst();
    }
}