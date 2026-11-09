package com.bibliomind.review.client;

import com.bibliomind.review.exception.ResourceNotFoundException;
import com.bibliomind.review.exception.ServiceUnavailableException;
import feign.FeignException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Vérifie la traduction des erreurs dans les adaptateurs (sans contexte Spring : les annotations
// Resilience4j ne sont pas actives ici, elles se contrôlent avec Actuator et Postman).
class RemoteAdaptersTest {

    @Test
    void bookAdapterTurnsFeignFailureIntoServiceUnavailable() {
        BookClient client = mock(BookClient.class);
        when(client.getBookById(1L)).thenThrow(FeignException.class);

        assertThrows(ServiceUnavailableException.class, () -> new BookServiceAdapter(client).getBookById(1L));
    }

    @Test
    void bookAdapterLetsNotFoundPassUnchanged() {
        BookClient client = mock(BookClient.class);
        when(client.getBookById(1L)).thenThrow(new ResourceNotFoundException("introuvable"));

        assertThrows(ResourceNotFoundException.class, () -> new BookServiceAdapter(client).getBookById(1L));
    }

    @Test
    void loanAdapterTurnsFeignFailureIntoServiceUnavailable() {
        LoanClient client = mock(LoanClient.class);
        when(client.checkLoan(1L, 2L)).thenThrow(FeignException.class);

        assertThrows(ServiceUnavailableException.class, () -> new LoanServiceAdapter(client).checkLoan(1L, 2L));
    }
}
