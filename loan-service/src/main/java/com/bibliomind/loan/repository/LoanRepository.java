package com.bibliomind.loan.repository;

import com.bibliomind.loan.entity.Loan;
import com.bibliomind.loan.entity.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    List<Loan> findByUserIdOrderByLoanDateDescIdDesc(Long userId);

    List<Loan> findByStatusAndExpectedReturnDateBefore(LoanStatus status, LocalDate date);
}