package com.bibliomind.category.repository;

import com.bibliomind.category.entity.CategoryIdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CategoryIdempotencyRepository extends JpaRepository<CategoryIdempotencyRecord, Long> {
    Optional<CategoryIdempotencyRecord> findByIdempotencyKey(String idempotencyKey);
}
