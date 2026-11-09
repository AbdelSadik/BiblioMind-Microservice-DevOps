package com.bibliomind.review.client;

import com.bibliomind.review.exception.BusinessRuleException;
import com.bibliomind.review.exception.InvalidRequestException;
import com.bibliomind.review.exception.ResourceNotFoundException;
import com.bibliomind.review.exception.ServiceUnavailableException;
import feign.Response;
import feign.codec.ErrorDecoder;

// Traduit les réponses d'erreur des services distants en exceptions métier de review-service :
// 4xx fonctionnels -> erreurs non retryables, 408/429 et 5xx -> indisponibilité
// temporaire ou serveur, donc retryables.
public class FeignErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        String service = serviceName(methodKey);
        int status = response.status();

        if (status == 404) {
            return new ResourceNotFoundException("Ressource introuvable dans " + service);
        }
        if (status == 409) {
            return new BusinessRuleException("Refus métier du service " + service);
        }
        if (status == 408 || status == 429 || status >= 500) {
            return new ServiceUnavailableException(service);
        }
        if (status >= 400 && status < 500) {
            return new InvalidRequestException("Requête refusée par " + service);
        }
        return new ServiceUnavailableException(service);
    }

    // methodKey a la forme "BookClient#getBookById(Long)"
    private String serviceName(String methodKey) {
        if (methodKey.startsWith("BookClient")) {
            return RemoteServices.BOOK_SERVICE;
        }
        if (methodKey.startsWith("LoanClient")) {
            return RemoteServices.LOAN_SERVICE;
        }
        return "service distant";
    }
}
