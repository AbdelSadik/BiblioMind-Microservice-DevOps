package com.bibliomind.loan.service;

import com.bibliomind.loan.dto.LoanRequest;
import com.bibliomind.loan.dto.LoanResponse;

import java.util.List;

public interface LoanService {

    LoanResponse create(LoanRequest request);

    LoanResponse returnLoan(Long id);

    LoanResponse getById(Long id);

    List<LoanResponse> getAll();

    List<LoanResponse> getByUser(Long userId);

    List<LoanResponse> getOverdue();
}