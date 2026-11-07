package com.bibliomind.notification.dto;



import java.util.List;

public record LoanEventMessage(
        String eventId,
        String eventType,
        String version,
        String timestamp,
        Payload payload
) {
    public record Payload(
            Long loanId,
            Long userId,
            String userEmail,
            List<BookInfo> books,
            String loanDate,
            String expectedReturnDate,
            String actualReturnDate
    ) {}

    public record BookInfo(
            Long bookId,
            String title,
            String author,
            String isbn,
            String description,
            Double price
    ) {}
}