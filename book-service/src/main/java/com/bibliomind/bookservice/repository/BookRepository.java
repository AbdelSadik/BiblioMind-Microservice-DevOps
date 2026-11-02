package com.bibliomind.bookservice.repository;

import com.bibliomind.bookservice.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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
}
