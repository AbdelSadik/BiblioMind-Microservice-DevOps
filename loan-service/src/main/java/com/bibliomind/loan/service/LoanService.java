package com.bibliomind.loan.service;

import com.bibliomind.loan.dto.LoanCheckResponse;
import com.bibliomind.loan.dto.LoanDetailsResponse;
import com.bibliomind.loan.dto.LoanRequest;
import com.bibliomind.loan.dto.LoanResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface LoanService {

    LoanResponse create(String idempotencyKey, LoanRequest request);

    LoanResponse returnLoan(Long id);

    LoanResponse getById(Long id);

    LoanDetailsResponse getDetails(Long id);

    Page<LoanDetailsResponse> getAll(Pageable pageable);

    Page<LoanDetailsResponse> getByUser(Long userId, Pageable pageable);

    Page<LoanDetailsResponse> getOverdue(Pageable pageable);

    LoanCheckResponse hasBorrowed(Long userId, Long bookId);

    long countByBook(Long bookId);

}