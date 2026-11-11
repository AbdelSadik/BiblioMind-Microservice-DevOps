package com.bibliomind.loan.dto;

import java.io.Serializable;

public record BookInfo(
        Long id,
        String title,
        String author,
        String isbn,
        String description,
        Double price,
        Integer stock,
        Boolean available,
        Boolean archived
) implements Serializable {
}