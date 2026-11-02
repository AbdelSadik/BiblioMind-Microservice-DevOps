package com.bibliomind.review.exception;

// Requête invalide hors validation du corps (ex. en-tête obligatoire absent) -> 400
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
