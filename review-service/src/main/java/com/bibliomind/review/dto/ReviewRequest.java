package com.bibliomind.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(

        @NotNull(message = "userId est obligatoire")
        Long userId,

        @NotNull(message = "bookId est obligatoire")
        Long bookId,

        @NotNull(message = "rating est obligatoire")
        @Min(value = 1, message = "rating doit être au minimum 1")
        @Max(value = 5, message = "rating doit être au maximum 5")
        Integer rating,

        @NotBlank(message = "comment est obligatoire")
        @Size(max = 1000, message = "comment ne doit pas dépasser 1000 caractères")
        String comment
) {
}
