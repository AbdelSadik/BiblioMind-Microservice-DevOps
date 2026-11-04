package com.bibliomind.bookservice.repository;

import com.bibliomind.bookservice.entity.BookIdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BookIdempotencyRepository extends JpaRepository<BookIdempotencyRecord, Long> {
    Optional<BookIdempotencyRecord> findByIdempotencyKey(String idempotencyKey);
}
