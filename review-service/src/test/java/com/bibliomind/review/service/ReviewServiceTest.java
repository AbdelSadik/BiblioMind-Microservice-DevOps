package com.bibliomind.review.service;

import com.bibliomind.review.client.BookServiceAdapter;
import com.bibliomind.review.client.LoanServiceAdapter;
import com.bibliomind.review.dto.BookInfoResponse;
import com.bibliomind.review.dto.LoanCheckResponse;
import com.bibliomind.review.dto.ReviewRequest;
import com.bibliomind.review.dto.ReviewSummaryResponse;
import com.bibliomind.review.entity.IdempotencyKey;
import com.bibliomind.review.entity.Review;
import com.bibliomind.review.exception.BusinessRuleException;
import com.bibliomind.review.exception.ResourceNotFoundException;
import com.bibliomind.review.exception.ServiceUnavailableException;
import com.bibliomind.review.repository.IdempotencyKeyRepository;
import com.bibliomind.review.repository.ReviewRepository;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class ReviewServiceTest {

    private ReviewRepository reviewRepository;
    private IdempotencyKeyRepository idempotencyKeyRepository;
    private BookServiceAdapter bookAdapter;
    private LoanServiceAdapter loanAdapter;
    private TransactionTemplate transactionTemplate;
    private ReviewService reviewService;

    @BeforeEach
    void setUp() {
        reviewRepository = mock(ReviewRepository.class);
        idempotencyKeyRepository = mock(IdempotencyKeyRepository.class);
        bookAdapter = mock(BookServiceAdapter.class);
        loanAdapter = mock(LoanServiceAdapter.class);
        transactionTemplate = mock(TransactionTemplate.class);
        reviewService = new ReviewService(
                reviewRepository,
                idempotencyKeyRepository,
                bookAdapter,
                loanAdapter,
                transactionTemplate
        );

        when(idempotencyKeyRepository.findByIdempotencyKey("review-key"))
                .thenReturn(Optional.empty());
        when(reviewRepository.existsByUserIdAndBookId(12L, 7L)).thenReturn(false);
    }

    // ---------- Règles existantes (livre archivé, suppression logique) ----------

    @Test
    void rejectsReviewForArchivedBookBeforeCheckingLoan() {
        when(bookAdapter.getBookById(7L))
                .thenReturn(new BookInfoResponse(7L, "Dune", "Frank Herbert", true));

        assertThrows(BusinessRuleException.class, () ->
                reviewService.create("review-key", new ReviewRequest(12L, 7L, 5, "Excellent")));

        verify(loanAdapter, never()).checkLoan(anyLong(), anyLong());
        verify(transactionTemplate, never()).execute(any());
    }

    @Test
    void rejectsReviewWhenArchiveStateIsMissing() {
        when(bookAdapter.getBookById(7L))
                .thenReturn(new BookInfoResponse(7L, "Dune", "Frank Herbert", null));

        assertThrows(ServiceUnavailableException.class, () ->
                reviewService.create("review-key", new ReviewRequest(12L, 7L, 5, "Excellent")));

        verify(loanAdapter, never()).checkLoan(anyLong(), anyLong());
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

    // ---------- Jalon 6 : création jamais dégradée ----------

    @Test
    void creationFailsWhenLoanServiceIsUnavailable() {
        when(bookAdapter.getBookById(7L))
                .thenReturn(new BookInfoResponse(7L, "Dune", "Frank Herbert", false));
        when(loanAdapter.checkLoan(12L, 7L)).thenThrow(new ServiceUnavailableException("loan-service"));

        assertThrows(ServiceUnavailableException.class, () ->
                reviewService.create("review-key", new ReviewRequest(12L, 7L, 5, "Excellent")));

        verify(transactionTemplate, never()).execute(any());   // aucun avis créé
    }

    @Test
    void creationIsRefusedWhenNeverBorrowedWithoutRetry() {
        when(bookAdapter.getBookById(7L))
                .thenReturn(new BookInfoResponse(7L, "Dune", "Frank Herbert", false));
        when(loanAdapter.checkLoan(12L, 7L)).thenReturn(new LoanCheckResponse(false));

        assertThrows(BusinessRuleException.class, () ->
                reviewService.create("review-key", new ReviewRequest(12L, 7L, 5, "Excellent")));

        verify(loanAdapter, times(1)).checkLoan(12L, 7L);
        verify(transactionTemplate, never()).execute(any());
    }

    @Test
    void unknownBookIsNotFoundWithoutCallingLoanService() {
        when(bookAdapter.getBookById(7L)).thenThrow(new ResourceNotFoundException("Ressource introuvable"));

        assertThrows(ResourceNotFoundException.class, () ->
                reviewService.create("review-key", new ReviewRequest(12L, 7L, 5, "Excellent")));

        verify(loanAdapter, never()).checkLoan(anyLong(), anyLong());
    }

    // ---------- Jalon 6 : idempotence, aucune panne distante ne bloque le rejeu ----------

    @Test
    void knownKeyIsCheckedBeforeAnyRemoteCall() {
        IdempotencyKey record = new IdempotencyKey();
        record.setIdempotencyKey("known-key");
        record.setRequestHash("autre-empreinte");
        record.setReviewId(1L);
        when(idempotencyKeyRepository.findByIdempotencyKey("known-key")).thenReturn(Optional.of(record));

        assertThrows(BusinessRuleException.class, () ->
                reviewService.create("known-key", new ReviewRequest(12L, 7L, 5, "Excellent")));

        verifyNoInteractions(bookAdapter, loanAdapter);
    }

    // ---------- Jalon 6 : résumé dégradé ----------

    @Test
    void summaryIsDegradedWhenBookServiceIsUnavailable() {
        when(bookAdapter.getBookById(7L)).thenThrow(new ServiceUnavailableException("book-service"));
        when(reviewRepository.countByBookIdAndVisibleTrue(7L)).thenReturn(2L);
        when(reviewRepository.findAverageRatingByBookId(7L)).thenReturn(4.0);

        ReviewSummaryResponse summary = reviewService.getEnrichedSummary(7L);

        assertTrue(summary.degraded());
        assertNull(summary.book());
        assertEquals(4.0, summary.averageRating());
        assertEquals(2L, summary.reviewCount());
    }

    @Test
    void summaryIsDegradedWhenCircuitIsOpen() {
        when(bookAdapter.getBookById(7L)).thenThrow(CallNotPermittedException.class);
        when(reviewRepository.countByBookIdAndVisibleTrue(7L)).thenReturn(0L);

        ReviewSummaryResponse summary = reviewService.getEnrichedSummary(7L);

        assertTrue(summary.degraded());
        assertNull(summary.book());
        assertEquals(0L, summary.reviewCount());
    }

    @Test
    void summaryIsNotDegradedWhenBookServiceAnswers() {
        when(bookAdapter.getBookById(7L))
                .thenReturn(new BookInfoResponse(7L, "Dune", "Frank Herbert", false));
        when(reviewRepository.countByBookIdAndVisibleTrue(7L)).thenReturn(0L);

        ReviewSummaryResponse summary = reviewService.getEnrichedSummary(7L);

        assertFalse(summary.degraded());
        assertNotNull(summary.book());
    }

    @Test
    void summaryOfUnknownBookStaysNotFound() {
        when(bookAdapter.getBookById(7L)).thenThrow(new ResourceNotFoundException("Ressource introuvable"));

        assertThrows(ResourceNotFoundException.class, () -> reviewService.getEnrichedSummary(7L));
    }
}
