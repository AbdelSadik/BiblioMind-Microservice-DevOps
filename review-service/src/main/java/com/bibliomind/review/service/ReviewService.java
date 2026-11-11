package com.bibliomind.review.service;

import com.bibliomind.review.client.BookServiceAdapter;
import com.bibliomind.review.client.LoanServiceAdapter;
import com.bibliomind.review.client.RemoteServices;
import com.bibliomind.review.dto.BookInfoResponse;
import com.bibliomind.review.dto.LoanCheckResponse;
import com.bibliomind.review.dto.RatingSummaryResponse;
import com.bibliomind.review.dto.ReviewRequest;
import com.bibliomind.review.dto.ReviewResponse;
import com.bibliomind.review.dto.ReviewSummaryResponse;
import com.bibliomind.review.entity.IdempotencyKey;
import com.bibliomind.review.entity.Review;
import com.bibliomind.review.entity.Sentiment;
import com.bibliomind.review.exception.BusinessRuleException;
import com.bibliomind.review.exception.DuplicateResourceException;
import com.bibliomind.review.exception.ResourceNotFoundException;
import com.bibliomind.review.exception.ServiceUnavailableException;
import com.bibliomind.review.repository.IdempotencyKeyRepository;
import com.bibliomind.review.repository.ReviewRepository;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);

    private final ReviewRepository reviewRepository;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final BookServiceAdapter bookAdapter;
    private final LoanServiceAdapter loanAdapter;
    private final TransactionTemplate transactionTemplate;

    public ReviewService(ReviewRepository reviewRepository,
                         IdempotencyKeyRepository idempotencyKeyRepository,
                         BookServiceAdapter bookAdapter,
                         LoanServiceAdapter loanAdapter,
                         TransactionTemplate transactionTemplate) {
        this.reviewRepository = reviewRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.bookAdapter = bookAdapter;
        this.loanAdapter = loanAdapter;
        this.transactionTemplate = transactionTemplate;
    }

    // Pas de @Transactional ici : on ne garde pas une transaction ouverte pendant les appels distants.
    // L'écriture (avis + clé d'idempotence) se fait dans une transaction courte, après tous les contrôles.
    @CacheEvict(cacheNames = "reviews", allEntries = true)
    public ReviewResponse create(String idempotencyKey, ReviewRequest request) {
        String requestHash = hash(request);

        // 1. Clé déjà connue : rejeu identique ou refus si le corps est différent
        Optional<IdempotencyKey> existing = idempotencyKeyRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), requestHash);
        }

        // 2. Première requête : tous les contrôles avant toute écriture
        validateCreation(request);

        // 3. Écriture atomique de l'avis ET de la clé (tout ou rien)
        try {
            return transactionTemplate.execute(status -> persist(idempotencyKey, requestHash, request));
        } catch (DataIntegrityViolationException e) {
            // Contrainte d'unicité violée : requête simultanée avec la même clé, ou avis déjà créé entre-temps
            return idempotencyKeyRepository.findByIdempotencyKey(idempotencyKey)
                    .map(record -> replay(record, requestHash))
                    .orElseThrow(() -> new DuplicateResourceException(
                            "L'adhérent " + request.userId() + " a déjà laissé un avis pour le livre "
                                    + request.bookId()));
        }
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "reviews", key = "'id:' + #id")
    public ReviewResponse getById(Long id) {
        Review review = reviewRepository.findByIdAndVisibleTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Avis introuvable avec l'id " + id));
        return toResponse(review);
    }

    @Transactional
    @CacheEvict(cacheNames = "reviews", allEntries = true)
    public void delete(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Avis introuvable avec l'id " + id));
        if (review.isVisible()) {
            review.setVisible(false);
            reviewRepository.save(review);
        }
    }

    @Transactional
    @CacheEvict(cacheNames = "reviews", allEntries = true)
    public ReviewResponse restore(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Avis introuvable avec l'id " + id));
        if (!review.isVisible()) {
            review.setVisible(true);
            review = reviewRepository.save(review);
        }
        return toResponse(review);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "reviews", key = "'book:' + #bookId")
    public List<ReviewResponse> getByBookId(Long bookId) {
        return reviewRepository.findByBookIdAndVisibleTrueOrderByDateDesc(bookId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "reviews", key = "'rating:' + #bookId")
    public RatingSummaryResponse getRatingSummary(Long bookId) {
        long count = reviewRepository.countByBookIdAndVisibleTrue(bookId);
        if (count == 0) {
            return new RatingSummaryResponse(bookId, 0.0, 0);
        }
        Double average = reviewRepository.findAverageRatingByBookId(bookId);
        double rounded = BigDecimal.valueOf(average).setScale(1, RoundingMode.HALF_UP).doubleValue();
        return new RatingSummaryResponse(bookId, rounded, count);
    }

    // Résumé enrichi. Un livre introuvable reste une erreur 404.
    // Si book-service est injoignable ou son circuit ouvert : réponse dégradée signalée (degraded=true,
    // bloc livre vide) avec la note moyenne et le nombre d'avis, qui viennent de la base locale.
    @Cacheable(cacheNames = "reviews", key = "'summary:' + #bookId")
    public ReviewSummaryResponse getEnrichedSummary(Long bookId) {
        BookInfoResponse book = null;
        boolean degraded = false;
        try {
            book = fetchBook(bookId);
        } catch (ServiceUnavailableException | CallNotPermittedException e) {
            degraded = true;
            log.warn("Résumé dégradé pour le livre {} : {}", bookId, e.getMessage());
        }
        RatingSummaryResponse summary = getRatingSummary(bookId);
        return new ReviewSummaryResponse(book, summary.averageRating(), summary.reviewCount(), degraded);
    }

    // ---------- Création : contrôles, écriture, rejeu ----------

    // Aucun effet en base : seulement des vérifications
    private void validateCreation(ReviewRequest request) {
        // Règle locale (peu coûteuse) : un seul avis par adhérent et par livre
        if (reviewRepository.existsByUserIdAndBookId(request.userId(), request.bookId())) {
            throw new DuplicateResourceException(
                    "L'adhérent " + request.userId() + " a déjà laissé un avis pour le livre " + request.bookId());
        }
        // Le livre existe-t-il ? (404 sinon, 503 si book-service est indisponible)
        BookInfoResponse book = fetchBook(request.bookId());
        if (book.archived() == null) {
            throw new ServiceUnavailableException(
                    "book-service (état d'archivage absent dans la réponse)");
        }
        if (book.archived()) {
            throw new BusinessRuleException(
                    "Le livre " + request.bookId() + " est archivé et ne peut pas recevoir d'avis");
        }
        // L'adhérent a-t-il déjà emprunté ce livre ? (409 sinon, 503 si loan-service est indisponible)
        checkBorrowed(request.userId(), request.bookId());
    }

    // Exécuté dans une transaction : si la clé existe déjà, tout est annulé (aucun avis orphelin)
    private ReviewResponse persist(String idempotencyKey, String requestHash, ReviewRequest request) {
        Review review = toEntity(request);
        review.setDate(LocalDateTime.now());           // fixée par le serveur
        review.setSentiment(Sentiment.NOT_ANALYZED);   // l'analyse viendra plus tard
        Review saved = reviewRepository.saveAndFlush(review);

        IdempotencyKey record = new IdempotencyKey();
        record.setIdempotencyKey(idempotencyKey);
        record.setRequestHash(requestHash);
        record.setReviewId(saved.getId());
        record.setCreatedAt(LocalDateTime.now());
        idempotencyKeyRepository.saveAndFlush(record);

        return toResponse(saved);
    }

    private ReviewResponse replay(IdempotencyKey record, String requestHash) {
        if (!record.getRequestHash().equals(requestHash)) {
            throw new BusinessRuleException(
                    "La clé d'idempotence a déjà été utilisée pour une autre demande");
        }
        return getById(record.getReviewId());
    }

    // Empreinte SHA-256 des champs du corps de la requête
    private String hash(ReviewRequest request) {
        String content = request.userId() + "|" + request.bookId() + "|" + request.rating() + "|"
                + request.comment();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    // ---------- Appels vers les autres services (via les adaptateurs protégés) ----------
    // Les exceptions techniques (ServiceUnavailableException, CallNotPermittedException) sont traitées
    // par GlobalExceptionHandler (503). La création d'un avis n'est jamais dégradée.

    private BookInfoResponse fetchBook(Long bookId) {
        BookInfoResponse book;
        try {
            book = bookAdapter.getBookById(bookId);
        } catch (ResourceNotFoundException e) {
            throw new ResourceNotFoundException("Livre introuvable avec l'id " + bookId);
        }
        if (book == null) {
            throw new ServiceUnavailableException(RemoteServices.BOOK_SERVICE);
        }
        return book;
    }

    private void checkBorrowed(Long userId, Long bookId) {
        LoanCheckResponse result = loanAdapter.checkLoan(userId, bookId);
        if (result == null || result.borrowed() == null) {
            // réponse inexploitable : on ne devine pas, on signale le service
            throw new ServiceUnavailableException(RemoteServices.LOAN_SERVICE);
        }
        if (!result.borrowed()) {
            // refus métier : ni réessayé, ni compté comme échec par le circuit breaker
            throw new BusinessRuleException("L'adhérent doit avoir emprunté ce livre pour le noter");
        }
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
                review.getSentiment(),
                review.isVisible()
        );
    }
}
