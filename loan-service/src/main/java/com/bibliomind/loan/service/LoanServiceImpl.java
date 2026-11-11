package com.bibliomind.loan.service;

import com.bibliomind.loan.client.BookServiceAdapter;
import com.bibliomind.loan.dto.*;
import com.bibliomind.loan.entity.IdempotencyRecord;
import com.bibliomind.loan.entity.Loan;
import com.bibliomind.loan.entity.LoanItem;
import com.bibliomind.loan.entity.LoanStatus;
import com.bibliomind.loan.exception.BadRequestException;
import com.bibliomind.loan.exception.BusinessRuleException;
import com.bibliomind.loan.exception.ResourceNotFoundException;
import com.bibliomind.loan.exception.ServiceUnavailableException;
import com.bibliomind.loan.repository.IdempotencyRepository;
import com.bibliomind.loan.repository.LoanRepository;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import com.bibliomind.loan.messaging.LoanDomainEvent;
import com.bibliomind.loan.messaging.LoanEventMessage;

import org.springframework.context.ApplicationEventPublisher;
import java.time.Instant;
import java.util.UUID;

@Service
@RefreshScope
public class LoanServiceImpl implements LoanService {

    @Value("${loan.duration-days:14}")
    private int loanDurationDays;

    @Value("${loan.max-active-per-user:3}")
    private int maxActivePerUser;

    private final LoanRepository loanRepository;
    private final IdempotencyRepository idempotencyRepository;
    private final BookServiceAdapter bookService;
    private final ApplicationEventPublisher eventPublisher;


    public LoanServiceImpl(LoanRepository loanRepository,
                           IdempotencyRepository idempotencyRepository,
                           BookServiceAdapter bookService,
                           ApplicationEventPublisher eventPublisher) {
        this.loanRepository = loanRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.bookService = bookService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "loans", allEntries = true)
    public LoanResponse create(String idempotencyKey, LoanRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BadRequestException("L'en-tête Idempotency-Key est obligatoire");
        }
        String key = idempotencyKey.trim();
        String hash = hash(request);

        // 1. Rejeu d'une requête déjà traitée avec succès
        Optional<IdempotencyRecord> existing = idempotencyRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            return replay(existing.get(), hash);
        }

        // 2. Règles métier locales
        if (request.bookIds().stream().distinct().count() != request.bookIds().size()) {
            throw new BadRequestException("La liste des livres ne doit pas contenir de doublons");
        }
        for (Long bookId : request.bookIds()) {
            if (loanRepository.existsByUserIdAndItemsBookIdAndStatus(
                    request.userId(), bookId, LoanStatus.ONGOING)) {
                throw new BusinessRuleException("L'adhérent a déjà un emprunt en cours pour le livre " + bookId);
            }
        }
        long activeBooks = loanRepository.countDistinctBooksByUserIdAndStatus(
                request.userId(), LoanStatus.ONGOING)
                ;
        if (activeBooks + request.bookIds().size() > maxActivePerUser) {
            throw new BusinessRuleException("Limite de " + maxActivePerUser + " emprunts en cours atteinte pour cet adhérent");
        }

        // 3. Enregistrement de l'emprunt puis de la clé d'idempotence
        LocalDate today = LocalDate.now();
        Loan loan = new Loan();
        loan.setUserId(request.userId());
        for (Long bookId : request.bookIds()) {
            LoanItem item = new LoanItem();
            item.setLoan(loan);
            item.setBookId(bookId);
            loan.getItems().add(item);
        }
        loan.setLegacyBookId(request.bookIds().getFirst());
        loan.setLoanDate(today);
        loan.setExpectedReturnDate(today.plusDays(loanDurationDays));
        loan.setStatus(LoanStatus.ONGOING);
        loan.setUserEmail(request.userEmail());
        Loan saved = loanRepository.saveAndFlush(loan);

        IdempotencyRecord record = new IdempotencyRecord();
        record.setIdempotencyKey(key);
        record.setRequestHash(hash);
        record.setLoanId(saved.getId());
        record.setCreatedAt(LocalDateTime.now());
        idempotencyRepository.saveAndFlush(record);

        // 4. Le stock est vérifié puis ajusté par book-service ; un échec annule la transaction locale.
        request.bookIds().forEach(bookId -> bookService.updateStock(bookId, -1));

        List<LoanEventMessage.BookInfo> books = request.bookIds()
                .stream()
                .map(bookId -> {
                    var book = bookService.getBook(bookId);

                    return new LoanEventMessage.BookInfo(
                            bookId,
                            book.title(),
                            book.author(),
                            book.isbn(),
                            book.description(),
                            book.price()
                    );
                })
                .toList();

        publishEvent("loan.created", saved, books);
        return toResponse(saved);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "loans", allEntries = true)
    public LoanResponse returnLoan(Long id) {
        Loan loan = findOrThrow(id);

        if (loan.getStatus() == LoanStatus.RETURNED) {
            throw new BusinessRuleException("L'emprunt " + id + " est déjà retourné");
        }

        loan.setActualReturnDate(LocalDate.now());
        loan.setStatus(LoanStatus.RETURNED);
        Loan saved = loanRepository.saveAndFlush(loan);


        List<Long> ids = bookIds(saved);

        ids.forEach(bookId -> bookService.updateStock(bookId, 1));

        List<LoanEventMessage.BookInfo> books = ids.stream()
                .map(bookId -> {
                    var book = bookService.getBook(bookId);

                    return new LoanEventMessage.BookInfo(
                            bookId,
                            book.title(),
                            book.author(),
                            book.isbn(),
                            book.description(),
                            book.price()
                    );
                })
                .toList();

        publishEvent("loan.returned", saved, books);

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "loans", key = "'id:' + #id")
    public LoanResponse getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "loans", key = "'details:' + #id")
    public LoanDetailsResponse getDetails(Long id) {
        return toDetailsResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "loans",
            key = "'all:' + #pageable.pageNumber + ':' + #pageable.pageSize + ':' + #pageable.sort")
    public Page<LoanDetailsResponse> getAll(Pageable pageable) {
        return loanRepository.findAll(pageable).map(this::toDetailsResponse);
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "loans",
            key = "'user:' + #userId + ':' + #pageable.pageNumber + ':' + #pageable.pageSize + ':' + #pageable.sort")
    public Page<LoanDetailsResponse> getByUser(Long userId, Pageable pageable) {
        return loanRepository.findByUserId(userId, pageable).map(this::toDetailsResponse);
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "loans",
            key = "'overdue:' + #pageable.pageNumber + ':' + #pageable.pageSize + ':' + #pageable.sort")
    public Page<LoanDetailsResponse> getOverdue(Pageable pageable) {
        return loanRepository
                .findByStatusAndExpectedReturnDateBefore(LoanStatus.ONGOING, LocalDate.now(), pageable)
                .map(this::toDetailsResponse);
    }

    // Not cached: review-service uses this check to authorize review creation.
    @Override
    @Transactional(readOnly = true)
    public LoanCheckResponse hasBorrowed(Long userId, Long bookId) {
        return new LoanCheckResponse(loanRepository.existsByUserIdAndItemsBookId(userId, bookId));
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "loans", key = "'count:' + #bookId")
    public long countByBook(Long bookId) {
        return loanRepository.countByBookId(bookId);
    }

    // ---------- méthodes privées ----------

    private LoanResponse replay(IdempotencyRecord record, String hash) {
        if (!record.getRequestHash().equals(hash)) {
            throw new BusinessRuleException("Cette clé d'idempotence a déjà été utilisée pour une autre demande");
        }
        Loan loan = findOrThrow(record.getLoanId());
        // Réponse initiale reconstruite à l'identique (état à la création)
        return new LoanResponse(
                loan.getId(),
                loan.getUserId(),
                bookIds(loan),
                loan.getLoanDate(),
                loan.getExpectedReturnDate(),
                null,
                LoanStatus.ONGOING
        );
    }

    private String hash(LoanRequest request) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String content = request.userId() + ":" + request.bookIds() + ":" + request.userEmail();
            return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }


    private Loan findOrThrow(Long id) {
        return loanRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Emprunt introuvable avec l'id " + id));
    }

    private LoanResponse toResponse(Loan loan) {
        return new LoanResponse(
                loan.getId(),
                loan.getUserId(),
                bookIds(loan),
                loan.getLoanDate(),
                loan.getExpectedReturnDate(),
                loan.getActualReturnDate(),
                loan.getStatus()
        );
    }

    private LoanDetailsResponse toDetailsResponse(Loan loan) {

        LoanResponse loanResponse = toResponse(loan);

        try {
            List<BookInfo> books = bookIds(loan)
                    .stream()
                    .map(bookService::getBook)
                    .toList();

            return new LoanDetailsResponse(
                    loanResponse,
                    books,
                    false,
                    null
            );

        } catch (ServiceUnavailableException | CallNotPermittedException e) {

            return new LoanDetailsResponse(
                    loanResponse,
                    List.of(),
                    true,
                    "Informations des livres indisponibles : book-service ne répond pas"
            );
        }
    }

    private java.util.List<Long> bookIds(Loan loan) {
        if (loan.getItems().isEmpty() && loan.getBookId() != null) {
            return java.util.List.of(loan.getBookId());
        }
        return loan.getItems().stream().map(LoanItem::getBookId).toList();
    }


    private void publishEvent(
            String type,
            Loan loan,
            List<LoanEventMessage.BookInfo> books
    ) {
        if (loan.getUserEmail() == null || loan.getUserEmail().isBlank()) {
            return;
        }

        LoanEventMessage.Payload payload = new LoanEventMessage.Payload(
                loan.getId(),
                loan.getUserId(),
                loan.getUserEmail(),
                books,
                String.valueOf(loan.getLoanDate()),
                String.valueOf(loan.getExpectedReturnDate()),
                loan.getActualReturnDate() == null
                        ? null
                        : loan.getActualReturnDate().toString()
        );

        LoanEventMessage message = new LoanEventMessage(
                UUID.randomUUID().toString(),
                type,
                "1",
                Instant.now().toString(),
                payload
        );

        eventPublisher.publishEvent(new LoanDomainEvent(type, message));
    }

}