package com.bibliomind.review.client;

import com.bibliomind.review.dto.BookInfoResponse;
import com.bibliomind.review.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// Adaptateur protégé vers book-service : Retry (extérieur) puis Circuit Breaker (intérieur),
// donc chaque tentative est comptée par le circuit breaker.
// - Réessayées et comptées : ServiceUnavailableException (injoignable, délai dépassé, 5xx)
// - Ignorées : ResourceNotFoundException (404) et BusinessRuleException (409)
// Les paramètres sont lus dans review-service.yml (instance "bookService").
@Component
public class BookServiceAdapter {

    private static final Logger log = LoggerFactory.getLogger(BookServiceAdapter.class);

    private final BookClient bookClient;

    public BookServiceAdapter(BookClient bookClient) {
        this.bookClient = bookClient;
    }

    @Retry(name = RemoteServices.BOOK_CIRCUIT)
    @CircuitBreaker(name = RemoteServices.BOOK_CIRCUIT)
    public BookInfoResponse getBookById(Long bookId) {
        try {
            return bookClient.getBookById(bookId);
        } catch (FeignException e) {
            // connexion refusée, délai dépassé, réponse illisible
            log.warn("Appel à {} échoué (livre {}) : {}", RemoteServices.BOOK_SERVICE, bookId, e.getMessage());
            throw new ServiceUnavailableException(RemoteServices.BOOK_SERVICE);
        } catch (ServiceUnavailableException e) {
            // réponse 5xx déjà traduite par FeignErrorDecoder : on la journalise à chaque tentative
            log.warn("{} a répondu en erreur (livre {}) : {}", RemoteServices.BOOK_SERVICE, bookId, e.getMessage());
            throw e;
        }
    }
}
