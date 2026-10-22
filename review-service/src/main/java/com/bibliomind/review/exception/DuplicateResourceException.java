package com.bibliomind.review.exception;

// Doublon -> 409
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
