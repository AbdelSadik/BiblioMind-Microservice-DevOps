package com.bibliomind.review.exception;

// Règle métier violée -> 409
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
