package com.bibliomind.review.exception;

// Service distant injoignable, trop lent ou en erreur -> 503
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String serviceName) {
        super("Le service " + serviceName + " est indisponible");
    }
}
