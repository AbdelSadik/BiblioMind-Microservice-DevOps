package com.bibliomind.loan.dto;

import java.util.List;

public record LoanDetailsResponse(
        LoanResponse loan,
        List<BookInfo> books,
        boolean degraded,
        String message
) {
    public LoanDetailsResponse {
        books = books == null ? List.of() : List.copyOf(books);
    }

    public BookInfo book() {
        return books.isEmpty() ? null : books.getFirst();
    }
}