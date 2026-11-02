package com.bibliomind.loan.repository;

import com.bibliomind.loan.entity.Loan;
import com.bibliomind.loan.entity.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    Page<Loan> findByUserId(Long userId, Pageable pageable);

    Page<Loan> findByStatusAndExpectedReturnDateBefore(LoanStatus status, LocalDate date, Pageable pageable);

    long countByUserIdAndStatus(Long userId, LoanStatus status);

    boolean existsByUserIdAndBookIdAndStatus(Long userId, Long bookId, LoanStatus status);

    boolean existsByUserIdAndBookId(Long userId, Long bookId);

}