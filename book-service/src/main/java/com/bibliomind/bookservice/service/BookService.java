package com.bibliomind.bookservice.service;

import com.bibliomind.bookservice.client.CategoryLookup;
import com.bibliomind.bookservice.client.LoanClient;
import com.bibliomind.bookservice.client.ReviewClient;
import com.bibliomind.bookservice.dto.BookPageResponse;
import com.bibliomind.bookservice.dto.BookReviewResponse;
import com.bibliomind.bookservice.dto.BookDetailsResponse;
import com.bibliomind.bookservice.dto.BookRequest;
import com.bibliomind.bookservice.dto.BookResponse;
import com.bibliomind.bookservice.dto.CategoryDTO;
import com.bibliomind.bookservice.entity.Book;
import com.bibliomind.bookservice.entity.BookIdempotencyRecord;
import com.bibliomind.bookservice.exception.DuplicateResourceException;
import com.bibliomind.bookservice.repository.BookIdempotencyRepository;
import com.bibliomind.bookservice.exception.CategoryNotFoundException;
import com.bibliomind.bookservice.exception.CategoryServiceUnavailableException;
import com.bibliomind.bookservice.repository.BookRepository;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class BookService {

    private static final Logger log = LoggerFactory.getLogger(BookService.class);

    private final BookRepository bookRepository;
    private final CategoryLookup categoryLookup;
    private final BookIdempotencyRepository idempotencyRepository;
    private final ReviewClient reviewClient;
    private final LoanClient loanClient;

    public BookService(BookRepository bookRepository, CategoryLookup categoryLookup,
                       BookIdempotencyRepository idempotencyRepository,
                       ReviewClient reviewClient, LoanClient loanClient) {
        this.bookRepository = bookRepository;
        this.categoryLookup = categoryLookup;
        this.idempotencyRepository = idempotencyRepository;
        this.reviewClient = reviewClient;
        this.loanClient = loanClient;
    }

    @Transactional
    public BookResponse addBook(String idempotencyKey, BookRequest bookRequest) {
        // Sans clé d'idempotence : création normale avec vérification ISBN unique
        if (idempotencyKey == null) {
            return addBookWithoutIdempotency(bookRequest);
        }

        // Avec clé d'idempotence : logique d'idempotence
        return addBookWithIdempotency(idempotencyKey, bookRequest);
    }

    @Transactional
    private BookResponse addBookWithIdempotency(String idempotencyKey, BookRequest bookRequest) {
        String requestHash = hash(bookRequest);
        var existing = idempotencyRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            if (!existing.get().getRequestHash().equals(requestHash)) {
                throw new DuplicateResourceException(
                        "Cette clé d'idempotence a déjà été utilisée pour une autre demande");
            }
            return bookRepository.findById(existing.get().getBookId())
                    .map(this::mapToResponse)
                    .orElseThrow(() -> new IllegalStateException("Enregistrement d'idempotence incohérent"));
        }
        if (bookRepository.existsByIsbn(bookRequest.getIsbn())) {
            throw new DuplicateResourceException(
                    "Un livre avec l'ISBN '" + bookRequest.getIsbn() + "' existe déjà");
        }
        verifyCategoryExists(bookRequest.getCategoryId());

        Book book = new Book();
        book.setTitle(bookRequest.getTitle());
        book.setAuthor(bookRequest.getAuthor());
        book.setIsbn(bookRequest.getIsbn());
        book.setDescription(bookRequest.getDescription());
        book.setPrice(bookRequest.getPrice());
        book.setStock(bookRequest.getStock());
        book.setAvailable(bookRequest.getAvailable());
        book.setCategoryId(bookRequest.getCategoryId());

        Book savedBook = bookRepository.save(book);
        BookIdempotencyRecord record = new BookIdempotencyRecord();
        record.setIdempotencyKey(idempotencyKey);
        record.setRequestHash(requestHash);
        record.setBookId(savedBook.getId());
        record.setCreatedAt(java.time.LocalDateTime.now());
        idempotencyRepository.saveAndFlush(record);
        return mapToResponse(savedBook);
    }

    @Transactional
    private BookResponse addBookWithoutIdempotency(BookRequest bookRequest) {
        if (bookRepository.existsByIsbn(bookRequest.getIsbn())) {
            throw new DuplicateResourceException(
                    "Un livre avec l'ISBN '" + bookRequest.getIsbn() + "' existe déjà");
        }
        verifyCategoryExists(bookRequest.getCategoryId());

        Book book = new Book();
        book.setTitle(bookRequest.getTitle());
        book.setAuthor(bookRequest.getAuthor());
        book.setIsbn(bookRequest.getIsbn());
        book.setDescription(bookRequest.getDescription());
        book.setPrice(bookRequest.getPrice());
        book.setStock(bookRequest.getStock());
        book.setAvailable(bookRequest.getAvailable());
        book.setCategoryId(bookRequest.getCategoryId());

        Book savedBook = bookRepository.save(book);
        return mapToResponse(savedBook);
    }

    private String hash(BookRequest request) {
        String content = String.valueOf(request.getTitle()) + "|" + request.getAuthor() + "|"
                + request.getIsbn() + "|" + request.getDescription() + "|" + request.getPrice() + "|"
                + request.getStock() + "|" + request.getAvailable() + "|" + request.getCategoryId();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    public Optional<BookResponse> getBookById(Long id) {
        return bookRepository.findById(id)
                .map(book -> {
                    BookResponse response = mapToResponse(book);
                    response.setCategory(categoryLookup.getCategory(book.getCategoryId()));
                    return response;
                });
    }

    public Optional<BookDetailsResponse> getBookWithDetails(Long id) {
        return bookRepository.findById(id)
                .map(book -> {
                    CategoryDTO category = categoryLookup.getCategory(book.getCategoryId());
                    BookDetailsResponse response = mapToDetailsResponse(book, category);
                    try {
                        response.setReviews(reviewClient.getReviewsByBook(id));
                    } catch (FeignException | CallNotPermittedException e) {
                        log.warn("review-service is unavailable; returning book details without reviews for book {}",
                                id, e);
                        response.setReviews(List.of());
                    }
                    try {
                        response.setLoanCount(loanClient.countByBook(id));
                    } catch (FeignException e) {
                        throw new CategoryServiceUnavailableException(
                                "loan-service is unavailable while loading book details");
                    }
                    return response;
                });
    }

    public Page<BookResponse> getAllBooks(Pageable pageable) {
        return bookRepository.findByArchivedFalse(pageable).map(this::mapToResponse);
    }

    public Page<BookResponse> searchByTitle(String title, Pageable pageable) {
        return bookRepository.findByTitleContainingIgnoreCaseAndArchivedFalse(title, pageable)
                .map(this::mapToResponse);
    }

    public Page<BookResponse> searchByAuthor(String author, Pageable pageable) {
        return bookRepository.findByAuthorContainingIgnoreCaseAndArchivedFalse(author, pageable)
                .map(this::mapToResponse);
    }

    public Page<BookResponse> searchByTitleOrAuthor(String title, String author, Pageable pageable) {
        return bookRepository
                .findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCaseAndArchivedFalse(title, author, pageable)
                .map(this::mapToResponse);
    }

    public BookResponse updateBook(Long id, BookRequest bookRequest) {
        verifyCategoryExists(bookRequest.getCategoryId());

        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Book not found with id: " + id));

        book.setTitle(bookRequest.getTitle());
        book.setAuthor(bookRequest.getAuthor());
        book.setIsbn(bookRequest.getIsbn());
        book.setDescription(bookRequest.getDescription());
        book.setPrice(bookRequest.getPrice());
        book.setStock(bookRequest.getStock());
        book.setAvailable(bookRequest.getAvailable());
        book.setCategoryId(bookRequest.getCategoryId());

        Book updatedBook = bookRepository.save(book);
        return mapToResponse(updatedBook);
    }

    public void deleteBook(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Book not found with id: " + id));
        book.setArchived(true);
        book.setArchivedAt(LocalDateTime.now());
        bookRepository.save(book);
    }

    public BookResponse updateStock(Long id, Integer quantity) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Book not found with id: " + id));

        book.setStock(quantity);
        book.setAvailable(quantity > 0);

        Book updatedBook = bookRepository.save(book);
        return mapToResponse(updatedBook);
    }

    public BookResponse restoreBook(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Book not found with id: " + id));

        book.setArchived(false);
        book.setArchivedAt(null);

        Book restoredBook = bookRepository.save(book);
        return mapToResponse(restoredBook);
    }

    private BookResponse mapToResponse(Book book) {
        return new BookResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getIsbn(),
                book.getDescription(),
                book.getPrice(),
                book.getStock(),
                book.getAvailable(),
                book.getCategoryId(),
                book.getArchived(),
                book.getArchivedAt()
        );
    }

    private BookDetailsResponse mapToDetailsResponse(Book book, CategoryDTO category) {
        return new BookDetailsResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getIsbn(),
                book.getDescription(),
                book.getPrice(),
                book.getStock(),
                book.getAvailable(),
                book.getCategoryId(),
                category,
                book.getArchived(),
                book.getArchivedAt()
        );
    }

    private void verifyCategoryExists(Long categoryId) {
        try {
            CategoryDTO category = categoryLookup.getCategoryForWrite(categoryId);
            if (category == null) {
                throw new CategoryNotFoundException("Category not found with id " + categoryId);
            }
        } catch (FeignException.NotFound e) {
            throw new CategoryNotFoundException("Category not found with id " + categoryId);
        } catch (FeignException e) {
            throw new CategoryServiceUnavailableException("category-service is unavailable");
        }
    }
}
