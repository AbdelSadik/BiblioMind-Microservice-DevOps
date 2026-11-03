package com.bibliomind.bookservice.service;

import com.bibliomind.bookservice.client.CategoryClient;
import com.bibliomind.bookservice.dto.BookDetailsResponse;
import com.bibliomind.bookservice.dto.BookRequest;
import com.bibliomind.bookservice.dto.BookResponse;
import com.bibliomind.bookservice.dto.CategoryDTO;
import com.bibliomind.bookservice.entity.Book;
import com.bibliomind.bookservice.exception.CategoryNotFoundException;
import com.bibliomind.bookservice.exception.CategoryServiceUnavailableException;
import com.bibliomind.bookservice.repository.BookRepository;
import feign.FeignException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class BookService {

    private final BookRepository bookRepository;
    private final CategoryClient categoryClient;

    public BookService(BookRepository bookRepository, CategoryClient categoryClient) {
        this.bookRepository = bookRepository;
        this.categoryClient = categoryClient;
    }

    public BookResponse addBook(BookRequest bookRequest) {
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

    public Optional<BookResponse> getBookById(Long id) {
        return bookRepository.findById(id)
                .map(this::mapToResponse);
    }

    public Optional<BookDetailsResponse> getBookWithDetails(Long id) {
        return bookRepository.findById(id)
                .map(book -> {
                    try {
                        CategoryDTO category = categoryClient.getCategoryById(book.getCategoryId());
                        return mapToDetailsResponse(book, category);
                    } catch (FeignException.NotFound e) {
                        throw new CategoryNotFoundException("Category not found with id " + book.getCategoryId());
                    } catch (FeignException e) {
                        throw new CategoryServiceUnavailableException("category-service is unavailable");
                    }
                });
    }

    public List<BookResponse> getAllBooks() {
        return bookRepository.findByArchivedFalse().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<BookResponse> searchByTitle(String title) {
        return bookRepository.findByTitleContainingIgnoreCaseAndArchivedFalse(title).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<BookResponse> searchByAuthor(String author) {
        return bookRepository.findByAuthorContainingIgnoreCaseAndArchivedFalse(author).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<BookResponse> searchByTitleOrAuthor(String title, String author) {
        return bookRepository.findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCaseAndArchivedFalse(title, author).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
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
            CategoryDTO category = categoryClient.getCategoryById(categoryId);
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
