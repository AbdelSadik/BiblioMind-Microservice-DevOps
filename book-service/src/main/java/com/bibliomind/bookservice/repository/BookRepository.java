package com.bibliomind.bookservice.repository;

import com.bibliomind.bookservice.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

@Repository
public interface BookRepository extends JpaRepository<Book, Long> {

    List<Book> findByTitleContainingIgnoreCase(String title);
    List<Book> findByAuthorContainingIgnoreCase(String author);
    List<Book> findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCase(String title, String author);

    List<Book> findByArchivedFalse();
    List<Book> findByTitleContainingIgnoreCaseAndArchivedFalse(String title);
    List<Book> findByAuthorContainingIgnoreCaseAndArchivedFalse(String author);
    List<Book> findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCaseAndArchivedFalse(String title, String author);
    Page<Book> findByTitleContainingIgnoreCaseAndArchivedFalse(String title, Pageable pageable);
    Page<Book> findByAuthorContainingIgnoreCaseAndArchivedFalse(String author, Pageable pageable);
    Page<Book> findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCaseAndArchivedFalse(
            String title, String author, Pageable pageable);

    boolean existsByIsbn(String isbn);

    Page<Book> findByArchivedFalse(Pageable pageable);
}
