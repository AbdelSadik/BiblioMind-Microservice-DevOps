package com.bibliomind.bookservice.exception;

public class CategoryServiceUnavailableException extends RuntimeException {
    public CategoryServiceUnavailableException(String message) {
        super(message);
    }
}
