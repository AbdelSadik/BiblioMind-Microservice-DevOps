package com.bibliomind.bookservice.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record BookPageResponse(
        List<BookResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    public static BookPageResponse from(Page<BookResponse> result) {
        return new BookPageResponse(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast()
        );
    }
}
