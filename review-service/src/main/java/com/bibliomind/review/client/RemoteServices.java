package com.bibliomind.review.client;

// Noms des services tels qu'enregistrés dans Eureka (jamais d'adresse ni de port en dur)
// et noms des instances Resilience4j définies dans review-service.yml (dépôt de configuration)
public final class RemoteServices {

    public static final String BOOK_SERVICE = "book-service";
    public static final String LOAN_SERVICE = "loan-service";

    public static final String BOOK_CIRCUIT = "bookService";
    public static final String LOAN_CIRCUIT = "loanService";

    private RemoteServices() {
    }
}
