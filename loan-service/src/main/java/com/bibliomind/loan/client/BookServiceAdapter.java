package com.bibliomind.loan.client;

import com.bibliomind.loan.dto.BookInfo;
import com.bibliomind.loan.exception.BadGatewayException;
import com.bibliomind.loan.exception.BadRequestException;
import com.bibliomind.loan.exception.BusinessRuleException;
import com.bibliomind.loan.exception.ResourceNotFoundException;
import com.bibliomind.loan.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class BookServiceAdapter {

    private static final String UNAVAILABLE = "Le service book-service est indisponible";

    private final BookClient bookClient;

    public BookServiceAdapter(BookClient bookClient) {
        this.bookClient = bookClient;
    }

    @CircuitBreaker(name = "bookService")
    @Retry(name = "bookService")
    public BookInfo getBook(Long id) {
        try {
            BookInfo book = bookClient.getBook(id);
            if (book == null) {
                throw new ResourceNotFoundException("Livre introuvable avec l'id " + id);
            }
            return book;
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Livre introuvable avec l'id " + id);
        } catch (FeignException e) {
            log.warn("Appel getBook({}) vers book-service en échec : {}", id, e.getClass().getSimpleName());
            throw translate(e, id, false);
        }
    }

    @CircuitBreaker(name = "bookService")
    public void updateStock(Long id, int delta) {
        BookInfo book = getBook(id);
        if (book.archived() == null) {
            throw new BadGatewayException(
                    "Réponse invalide reçue de book-service : état d'archivage absent pour le livre " + id);
        }
        if (book.archived()) {
            throw new BusinessRuleException("Le livre " + id + " est archivé et ne peut pas être emprunté");
        }
        Integer current = book.stock();
        if (current == null) {
            throw new BadGatewayException("Réponse invalide reçue de book-service pour le livre " + id);
        }
        if (delta < 0 && current <= 0) {
            throw new BusinessRuleException("Aucun exemplaire disponible pour le livre " + id);
        }
        int newStock = current + delta;
        if (newStock < 0) {
            throw new BusinessRuleException("Stock insuffisant pour le livre " + id);
        }
        try {
            bookClient.updateStock(id, newStock);
        } catch (FeignException e) {
            throw translate(e, id, true);
        }
    }

    private RuntimeException translate(FeignException exception, Long id, boolean stockUpdate) {
        return switch (exception.status()) {
            case 404 -> new ResourceNotFoundException("Livre introuvable avec l'id " + id);
            case 400 -> stockUpdate
                    ? new BusinessRuleException("Mise à jour du stock refusée par book-service pour le livre " + id)
                    : new BadRequestException("Requête refusée par book-service pour le livre " + id);
            case 409 -> new BusinessRuleException("Mise à jour du stock refusée par book-service pour le livre " + id);
                case 408, 429 -> new ServiceUnavailableException(UNAVAILABLE);
            default -> exception.status() < 0 || exception.status() >= 500
                    ? new ServiceUnavailableException(UNAVAILABLE)
                    : new BadGatewayException("Réponse inattendue reçue de book-service");
        };
    }
}