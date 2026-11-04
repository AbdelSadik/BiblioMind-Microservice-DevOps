package com.bibliomind.loan.repository;

import com.bibliomind.loan.entity.Loan;
import com.bibliomind.loan.entity.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    Page<Loan> findByUserId(Long userId, Pageable pageable);

    Page<Loan> findByStatusAndExpectedReturnDateBefore(LoanStatus status, LocalDate date, Pageable pageable);

    long countByUserIdAndStatus(Long userId, LoanStatus status);

    @Query("select count(distinct i.bookId) from Loan l join l.items i where l.userId = :userId and l.status = :status")
    long countDistinctBooksByUserIdAndStatus(@Param("userId") Long userId, @Param("status") LoanStatus status);

    boolean existsByUserIdAndItemsBookIdAndStatus(Long userId, Long bookId, LoanStatus status);

    @Deprecated
    @Query("select count(l) > 0 from Loan l join l.items i where l.userId = :userId and i.bookId = :bookId and l.status = :status")
    boolean existsByUserIdAndBookIdAndStatus(Long userId, Long bookId, LoanStatus status);

    boolean existsByUserIdAndItemsBookId(Long userId, Long bookId);

    @Query("select count(distinct l.id) from Loan l join l.items i where i.bookId = :bookId")
    long countByBookId(@Param("bookId") Long bookId);

}