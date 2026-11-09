package com.bibliomind.review.client;

import com.bibliomind.review.dto.LoanCheckResponse;
import com.bibliomind.review.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// Adaptateur protégé vers loan-service (instance "loanService", indépendante de "bookService").
// Le résultat « jamais emprunté » est une réponse normale (borrowed=false) : la décision métier (409)
// est prise dans ReviewService, donc elle n'est ni réessayée ni comptée comme un échec.
@Component
public class LoanServiceAdapter {

    private static final Logger log = LoggerFactory.getLogger(LoanServiceAdapter.class);

    private final LoanClient loanClient;

    public LoanServiceAdapter(LoanClient loanClient) {
        this.loanClient = loanClient;
    }

    @Retry(name = RemoteServices.LOAN_CIRCUIT)
    @CircuitBreaker(name = RemoteServices.LOAN_CIRCUIT)
    public LoanCheckResponse checkLoan(Long userId, Long bookId) {
        try {
            return loanClient.checkLoan(userId, bookId);
        } catch (FeignException e) {
            log.warn("Appel à {} échoué (adhérent {}, livre {}) : {}",
                    RemoteServices.LOAN_SERVICE, userId, bookId, e.getMessage());
            throw new ServiceUnavailableException(RemoteServices.LOAN_SERVICE);
        } catch (ServiceUnavailableException e) {
            log.warn("{} a répondu en erreur (adhérent {}, livre {}) : {}",
                    RemoteServices.LOAN_SERVICE, userId, bookId, e.getMessage());
            throw e;
        }
    }
}
