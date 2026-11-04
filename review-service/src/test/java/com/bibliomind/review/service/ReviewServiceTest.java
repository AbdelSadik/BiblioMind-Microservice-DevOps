package com.bibliomind.review.service;

import com.bibliomind.review.client.BookClient;
import com.bibliomind.review.client.LoanClient;
import com.bibliomind.review.dto.BookInfoResponse;
import com.bibliomind.review.dto.ReviewRequest;
import com.bibliomind.review.entity.Review;
import com.bibliomind.review.exception.BusinessRuleException;
import com.bibliomind.review.exception.ServiceUnavailableException;
import com.bibliomind.review.repository.IdempotencyKeyRepository;
import com.bibliomind.review.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;

class ReviewServiceTest {

    private ReviewRepository reviewRepository;
    private IdempotencyKeyRepository idempotencyKeyRepository;
    private BookClient bookClient;
    private LoanClient loanClient;
    private TransactionTemplate transactionTemplate;
    private ReviewService reviewService;

    @BeforeEach
    void setUp() {
        reviewRepository = mock(ReviewRepository.class);
        idempotencyKeyRepository = mock(IdempotencyKeyRepository.class);
        bookClient = mock(BookClient.class);
        loanClient = mock(LoanClient.class);
        transactionTemplate = mock(TransactionTemplate.class);
        reviewService = new ReviewService(
                reviewRepository,
                idempotencyKeyRepository,
                bookClient,
                loanClient,
                transactionTemplate
        );

        when(idempotencyKeyRepository.findByIdempotencyKey("review-key"))
                .thenReturn(Optional.empty());
        when(reviewRepository.existsByUserIdAndBookId(12L, 7L)).thenReturn(false);
    }

    @Test
    void rejectsReviewForArchivedBookBeforeCheckingLoan() {
        when(bookClient.getBookById(7L))
                .thenReturn(new BookInfoResponse(7L, "Dune", "Frank Herbert", true));

        assertThrows(BusinessRuleException.class, () ->
                reviewService.create("review-key", new ReviewRequest(12L, 7L, 5, "Excellent")));

        verify(loanClient, never()).checkLoan(anyLong(), anyLong());
        verify(transactionTemplate, never()).execute(any());
    }

    @Test
    void rejectsReviewWhenArchiveStateIsMissing() {
        when(bookClient.getBookById(7L))
                .thenReturn(new BookInfoResponse(7L, "Dune", "Frank Herbert", null));

        assertThrows(ServiceUnavailableException.class, () ->
                reviewService.create("review-key", new ReviewRequest(12L, 7L, 5, "Excellent")));

        verify(loanClient, never()).checkLoan(anyLong(), anyLong());
        verify(transactionTemplate, never()).execute(any());
    }

    @Test
    void hidesReviewInsteadOfDeletingIt() {
        Review review = new Review();
        review.setId(9L);
        review.setVisible(true);
        when(reviewRepository.findById(9L)).thenReturn(Optional.of(review));

        reviewService.delete(9L);

        assertFalse(review.isVisible());
        verify(reviewRepository).save(review);
    }

    @Test
    void deletingMissingReviewReturnsNotFound() {
        when(reviewRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> reviewService.delete(404L));
        verify(reviewRepository, never()).save(any());
    }
}
