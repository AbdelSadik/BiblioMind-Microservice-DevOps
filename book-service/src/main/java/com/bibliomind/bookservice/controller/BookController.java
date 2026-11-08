package com.bibliomind.bookservice.controller;

import com.bibliomind.bookservice.dto.BookDetailsResponse;
import com.bibliomind.bookservice.dto.BookRequest;
import com.bibliomind.bookservice.dto.BookResponse;
import com.bibliomind.bookservice.dto.BookPageResponse;
import com.bibliomind.bookservice.exception.BookNotFoundException;
import com.bibliomind.bookservice.service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/books")
@Tag(name = "Books", description = "Book management APIs")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @PostMapping
    @Operation(summary = "Create a new book", description = "Add a new book to the library")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Book created successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid input"),
        @ApiResponse(responseCode = "409", description = "Duplicate ISBN or idempotency key conflict")
    })
    public ResponseEntity<BookResponse> addBook(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody BookRequest bookRequest) {
        String trimmedKey = (idempotencyKey != null && !idempotencyKey.isBlank()) ? idempotencyKey.trim() : null;
        if (trimmedKey != null && trimmedKey.length() > 255) {
            throw new IllegalArgumentException("L'en-tête Idempotency-Key ne doit pas dépasser 255 caractères");
        }
        BookResponse bookResponse = bookService.addBook(trimmedKey, bookRequest);
        return new ResponseEntity<>(bookResponse, HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get book by ID", description = "Retrieve a book by its ID")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Book found"),
        @ApiResponse(responseCode = "404", description = "Book not found")
    })
    public ResponseEntity<BookResponse> getBookById(@Parameter(description = "Book ID") @PathVariable Long id) {
        return ResponseEntity.ok(bookService.getBookById(id)
                .orElseThrow(() -> new BookNotFoundException("Book not found with id: " + id)));
    }

    @GetMapping("/{id}/details")
    @Operation(summary = "Get book with category details", description = "Retrieve a book with its category information")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Book with category found"),
        @ApiResponse(responseCode = "404", description = "Book or category not found"),
        @ApiResponse(responseCode = "503", description = "Category service unavailable")
    })
    public ResponseEntity<BookDetailsResponse> getBookWithDetails(@Parameter(description = "Book ID") @PathVariable Long id) {
        return ResponseEntity.ok(bookService.getBookWithDetails(id)
                .orElseThrow(() -> new BookNotFoundException("Book not found with id: " + id)));
    }

    @GetMapping
    @Operation(summary = "Get all books", description = "Retrieve all books in the library")
    @ApiResponse(responseCode = "200", description = "List of books retrieved successfully")
    public ResponseEntity<BookPageResponse> getAllBooks(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new IllegalArgumentException("page doit être >= 0 et size doit être compris entre 1 et 50");
        }
        return ResponseEntity.ok(BookPageResponse.from(
                bookService.getAllBooks(PageRequest.of(page, size,
                        Sort.by("title").ascending().and(Sort.by("id").ascending())))));
    }

    @GetMapping("/search/title")
    @Operation(summary = "Search books by title", description = "Search for books by title (case-insensitive)")
    @ApiResponse(responseCode = "200", description = "Search results retrieved successfully")
    public ResponseEntity<BookPageResponse> searchByTitle(
            @Parameter(description = "Title to search for") @RequestParam String title,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(BookPageResponse.from(
                bookService.searchByTitle(title, pageable(page, size))));
    }

    @GetMapping("/search/author")
    @Operation(summary = "Search books by author", description = "Search for books by author (case-insensitive)")
    @ApiResponse(responseCode = "200", description = "Search results retrieved successfully")
    public ResponseEntity<BookPageResponse> searchByAuthor(
            @Parameter(description = "Author to search for") @RequestParam String author,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(BookPageResponse.from(
                bookService.searchByAuthor(author, pageable(page, size))));
    }

    @GetMapping("/search")
    @Operation(summary = "Search books by title or author", description = "Search for books by title or author (case-insensitive)")
    @ApiResponse(responseCode = "200", description = "Search results retrieved successfully")
    public ResponseEntity<BookPageResponse> searchByTitleOrAuthor(
            @Parameter(description = "Title to search for") @RequestParam(required = false) String title,
            @Parameter(description = "Author to search for") @RequestParam(required = false) String author,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if ((title == null || title.isBlank()) && (author == null || author.isBlank())) {
            throw new IllegalArgumentException("title ou author doit être renseigné");
        }
        return ResponseEntity.ok(BookPageResponse.from(
                bookService.searchByTitleOrAuthor(title, author, pageable(page, size))));
    }

    private PageRequest pageable(int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new IllegalArgumentException("page doit être >= 0 et size doit être compris entre 1 et 50");
        }
        return PageRequest.of(page, size,
                Sort.by("title").ascending().and(Sort.by("id").ascending()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a book", description = "Update an existing book's information")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Book updated successfully"),
        @ApiResponse(responseCode = "404", description = "Book not found"),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<BookResponse> updateBook(
            @Parameter(description = "Book ID") @PathVariable Long id,
            @Valid @RequestBody BookRequest bookRequest) {
        BookResponse bookResponse = bookService.updateBook(id, bookRequest);
        return new ResponseEntity<>(bookResponse, HttpStatus.OK);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a book", description = "Delete a book by its ID")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "Book deleted successfully"),
        @ApiResponse(responseCode = "404", description = "Book not found")
    })
    public ResponseEntity<Void> deleteBook(@Parameter(description = "Book ID") @PathVariable Long id) {
        bookService.deleteBook(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PatchMapping("/{id}/stock")
    @Operation(summary = "Update book stock", description = "Update the stock quantity of a book")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Stock updated successfully"),
        @ApiResponse(responseCode = "404", description = "Book not found")
    })
    public ResponseEntity<BookResponse> updateStock(
            @Parameter(description = "Book ID") @PathVariable Long id,
            @Parameter(description = "New stock quantity") @RequestParam Integer quantity) {
        BookResponse bookResponse = bookService.updateStock(id, quantity);
        return new ResponseEntity<>(bookResponse, HttpStatus.OK);
    }

    @PutMapping("/{id}/restore")
    @Operation(summary = "Restore archived book", description = "Restore an archived book (optional)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Book restored successfully"),
        @ApiResponse(responseCode = "404", description = "Book not found")
    })
    public ResponseEntity<BookResponse> restoreBook(@Parameter(description = "Book ID") @PathVariable Long id) {
        BookResponse bookResponse = bookService.restoreBook(id);
        return new ResponseEntity<>(bookResponse, HttpStatus.OK);
    }
}
