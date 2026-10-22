package com.bibliomind.review.repository;

import com.bibliomind.review.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    // avis d'un livre, du plus récent au plus ancien
    List<Review> findByBookIdOrderByDateDesc(Long bookId);

    // détection du doublon (userId, bookId)
    boolean existsByUserIdAndBookId(Long userId, Long bookId);

    // nombre d'avis d'un livre
    long countByBookId(Long bookId);

    // note moyenne d'un livre (null s'il n'y a aucun avis)
    @Query("select avg(r.rating) from Review r where r.bookId = :bookId")
    Double findAverageRatingByBookId(@Param("bookId") Long bookId);
}
