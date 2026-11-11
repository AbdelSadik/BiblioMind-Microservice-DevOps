package com.bibliomind.loan.dto;

import java.io.Serializable;
import java.util.List;

public record LoanDetailsResponse(
        LoanResponse loan,
        List<BookInfo> books,
        boolean degraded,
        String message
) implements Serializable {
    public LoanDetailsResponse {
        books = books == null ? List.of() : List.copyOf(books);
    }

    public BookInfo book() {
        return books.isEmpty() ? null : books.getFirst();
    }
}