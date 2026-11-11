package com.bibliomind.bookservice.service;

import com.bibliomind.bookservice.client.CategoryLookup;
import com.bibliomind.bookservice.client.LoanClient;
import com.bibliomind.bookservice.client.ReviewClient;
import com.bibliomind.bookservice.entity.Book;
import com.bibliomind.bookservice.repository.BookIdempotencyRepository;
import com.bibliomind.bookservice.repository.BookRepository;
import feign.FeignException;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookServiceTest {

    @Test
    void returnsBookDetailsWithoutReviewsWhenReviewServiceIsUnavailable() {
        BookRepository bookRepository = mock(BookRepository.class);
        CategoryLookup categoryLookup = mock(CategoryLookup.class);
        ReviewClient reviewClient = mock(ReviewClient.class);
        LoanClient loanClient = mock(LoanClient.class);
        Book book = new Book(2L, "Title", "Author", "ISBN", null, 10.0, 3,
                true, 1L, false, null);

        when(bookRepository.findById(2L)).thenReturn(Optional.of(book));
        when(loanClient.countByBook(2L)).thenReturn(4L);
        when(reviewClient.getReviewsByBook(2L)).thenThrow(mock(FeignException.class));

        BookService service = new BookService(
                bookRepository,
                categoryLookup,
                mock(BookIdempotencyRepository.class),
                reviewClient,
                loanClient
        );

        var result = service.getBookWithDetails(2L).orElseThrow();

        assertTrue(result.getReviews().isEmpty());
        assertEquals(4L, result.getLoanCount());
        assertEquals(2L, result.getId());
    }
}
