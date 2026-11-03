package com.bibliomind.review.client;

// Noms des services tels qu'enregistrés dans Eureka (jamais d'adresse ni de port en dur)
public final class RemoteServices {

    public static final String BOOK_SERVICE = "book-service";
    public static final String LOAN_SERVICE = "loan-service";

    private RemoteServices() {
    }
}
