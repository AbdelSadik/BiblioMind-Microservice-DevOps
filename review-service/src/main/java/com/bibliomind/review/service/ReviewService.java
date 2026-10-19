package com.bibliomind.review.service;

import com.bibliomind.review.dto.RatingSummaryResponse;
import com.bibliomind.review.dto.ReviewRequest;
import com.bibliomind.review.dto.ReviewResponse;
import com.bibliomind.review.entity.Review;
import com.bibliomind.review.entity.Sentiment;
import com.bibliomind.review.exception.DuplicateResourceException;
import com.bibliomind.review.exception.ResourceNotFoundException;
import com.bibliomind.review.repository.ReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;

    public ReviewService(ReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    @Transactional
    public ReviewResponse create(ReviewRequest request) {
        if (reviewRepository.existsByUserIdAndBookId(request.userId(), request.bookId())) {
            throw new DuplicateResourceException(
                    "L'adhérent " + request.userId() + " a déjà laissé un avis pour le livre " + request.bookId());
        }

        Review review = toEntity(request);
        review.setDate(LocalDateTime.now());           // fixée par le serveur
        review.setSentiment(Sentiment.NOT_ANALYZED);   // l'analyse viendra plus tard

        return toResponse(reviewRepository.save(review));
    }

    @Transactional(readOnly = true)
    public ReviewResponse getById(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Avis introuvable avec l'id " + id));
        return toResponse(review);
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getByBookId(Long bookId) {
        return reviewRepository.findByBookIdOrderByDateDesc(bookId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RatingSummaryResponse getRatingSummary(Long bookId) {
        long count = reviewRepository.countByBookId(bookId);
        if (count == 0) {
            return new RatingSummaryResponse(bookId, 0.0, 0);
        }
        Double average = reviewRepository.findAverageRatingByBookId(bookId);
        double rounded = BigDecimal.valueOf(average).setScale(1, RoundingMode.HALF_UP).doubleValue();
        return new RatingSummaryResponse(bookId, rounded, count);
    }

    // ---------- Conversions DTO <-> entité (jamais dans le contrôleur) ----------

    private Review toEntity(ReviewRequest request) {
        Review review = new Review();
        review.setUserId(request.userId());
        review.setBookId(request.bookId());
        review.setRating(request.rating());
        review.setComment(request.comment());
        return review;
    }

    private ReviewResponse toResponse(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getUserId(),
                review.getBookId(),
                review.getRating(),
                review.getComment(),
                review.getDate(),
                review.getSentiment()
        );
    }
}
