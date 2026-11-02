package com.bibliomind.bookservice.controller;

import com.bibliomind.bookservice.dto.BookDetailsResponse;
import com.bibliomind.bookservice.dto.BookRequest;
import com.bibliomind.bookservice.dto.BookResponse;
import com.bibliomind.bookservice.service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<BookResponse> addBook(@Valid @RequestBody BookRequest bookRequest) {
        BookResponse bookResponse = bookService.addBook(bookRequest);
        return new ResponseEntity<>(bookResponse, HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get book by ID", description = "Retrieve a book by its ID")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Book found"),
        @ApiResponse(responseCode = "404", description = "Book not found")
    })
    public ResponseEntity<BookResponse> getBookById(@Parameter(description = "Book ID") @PathVariable Long id) {
        return bookService.getBookById(id)
                .map(bookResponse -> new ResponseEntity<>(bookResponse, HttpStatus.OK))
                .orElse(new ResponseEntity<>(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/{id}/details")
    @Operation(summary = "Get book with category details", description = "Retrieve a book with its category information")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Book with category found"),
        @ApiResponse(responseCode = "404", description = "Book or category not found"),
        @ApiResponse(responseCode = "503", description = "Category service unavailable")
    })
    public ResponseEntity<BookDetailsResponse> getBookWithDetails(@Parameter(description = "Book ID") @PathVariable Long id) {
        return bookService.getBookWithDetails(id)
                .map(bookDetailsResponse -> new ResponseEntity<>(bookDetailsResponse, HttpStatus.OK))
                .orElse(new ResponseEntity<>(HttpStatus.NOT_FOUND));
    }

    @GetMapping
    @Operation(summary = "Get all books", description = "Retrieve all books in the library")
    @ApiResponse(responseCode = "200", description = "List of books retrieved successfully")
    public ResponseEntity<List<BookResponse>> getAllBooks() {
        List<BookResponse> books = bookService.getAllBooks();
        return new ResponseEntity<>(books, HttpStatus.OK);
    }

    @GetMapping("/search/title")
    @Operation(summary = "Search books by title", description = "Search for books by title (case-insensitive)")
    @ApiResponse(responseCode = "200", description = "Search results retrieved successfully")
    public ResponseEntity<List<BookResponse>> searchByTitle(@Parameter(description = "Title to search for") @RequestParam String title) {
        List<BookResponse> books = bookService.searchByTitle(title);
        return new ResponseEntity<>(books, HttpStatus.OK);
    }

    @GetMapping("/search/author")
    @Operation(summary = "Search books by author", description = "Search for books by author (case-insensitive)")
    @ApiResponse(responseCode = "200", description = "Search results retrieved successfully")
    public ResponseEntity<List<BookResponse>> searchByAuthor(@Parameter(description = "Author to search for") @RequestParam String author) {
        List<BookResponse> books = bookService.searchByAuthor(author);
        return new ResponseEntity<>(books, HttpStatus.OK);
    }

    @GetMapping("/search")
    @Operation(summary = "Search books by title or author", description = "Search for books by title or author (case-insensitive)")
    @ApiResponse(responseCode = "200", description = "Search results retrieved successfully")
    public ResponseEntity<List<BookResponse>> searchByTitleOrAuthor(
            @Parameter(description = "Title to search for") @RequestParam(required = false) String title,
            @Parameter(description = "Author to search for") @RequestParam(required = false) String author) {
        List<BookResponse> books = bookService.searchByTitleOrAuthor(title, author);
        return new ResponseEntity<>(books, HttpStatus.OK);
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
