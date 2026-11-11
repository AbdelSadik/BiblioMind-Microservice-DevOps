package com.bibliomind.review.controller;

import com.bibliomind.review.dto.RatingSummaryResponse;
import com.bibliomind.review.dto.ReviewRequest;
import com.bibliomind.review.dto.ReviewResponse;
import com.bibliomind.review.dto.ReviewSummaryResponse;
import com.bibliomind.review.exception.InvalidRequestException;
import com.bibliomind.review.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/reviews")
public class ReviewController {

    private static final int MAX_KEY_LENGTH = 255;

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping
    public ResponseEntity<ReviewResponse> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ReviewRequest request) {
        // l'en-tête est lu et validé ici ; toute la logique d'idempotence est dans le service
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new InvalidRequestException("L'en-tête Idempotency-Key est obligatoire");
        }
        if (idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new InvalidRequestException(
                    "L'en-tête Idempotency-Key ne doit pas dépasser " + MAX_KEY_LENGTH + " caractères");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.create(idempotencyKey.trim(), request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReviewResponse> getById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(reviewService.getById(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        reviewService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/restore")
    public ResponseEntity<ReviewResponse> restore(@PathVariable("id") Long id) {
        return ResponseEntity.ok(reviewService.restore(id));
    }

    @GetMapping("/book/{bookId}")
    public ResponseEntity<List<ReviewResponse>> getByBook(@PathVariable("bookId") Long bookId) {
        return ResponseEntity.ok(reviewService.getByBookId(bookId));
    }

    @GetMapping("/book/{bookId}/average")
    public ResponseEntity<RatingSummaryResponse> getAverage(@PathVariable("bookId") Long bookId) {
        return ResponseEntity.ok(reviewService.getRatingSummary(bookId));
    }

    @GetMapping("/book/{bookId}/summary")
    public ResponseEntity<ReviewSummaryResponse> getSummary(@PathVariable("bookId") Long bookId) {
        return ResponseEntity.ok(reviewService.getEnrichedSummary(bookId));
    }
}
