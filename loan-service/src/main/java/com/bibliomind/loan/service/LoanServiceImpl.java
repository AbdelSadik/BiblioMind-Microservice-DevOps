package com.bibliomind.loan.service;

import com.bibliomind.loan.dto.LoanRequest;
import com.bibliomind.loan.dto.LoanResponse;
import com.bibliomind.loan.entity.Loan;
import com.bibliomind.loan.entity.LoanStatus;
import com.bibliomind.loan.exception.BusinessRuleException;
import com.bibliomind.loan.exception.ResourceNotFoundException;
import com.bibliomind.loan.repository.LoanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import java.time.LocalDate;
import java.util.List;

@Service
public class LoanServiceImpl implements LoanService {


    @Value("${loan.duration-days:14}")
    private int loanDurationDays;

    private final LoanRepository loanRepository;

    public LoanServiceImpl(LoanRepository loanRepository) {
        this.loanRepository = loanRepository;
    }

    @Override
    @Transactional
    public LoanResponse create(LoanRequest request) {
        LocalDate today = LocalDate.now();

        Loan loan = new Loan();
        loan.setUserId(request.userId());
        loan.setBookId(request.bookId());
        loan.setLoanDate(today);
        loan.setExpectedReturnDate(today.plusDays(loanDurationDays));
        loan.setStatus(LoanStatus.ONGOING);

        return toResponse(loanRepository.save(loan));
    }

    @Override
    @Transactional
    public LoanResponse returnLoan(Long id) {
        Loan loan = findOrThrow(id);

        if (loan.getStatus() == LoanStatus.RETURNED) {
            throw new BusinessRuleException("L'emprunt " + id + " est déjà retourné");
        }

        loan.setActualReturnDate(LocalDate.now());
        loan.setStatus(LoanStatus.RETURNED);

        return toResponse(loanRepository.save(loan));
    }

    @Override
    @Transactional(readOnly = true)
    public LoanResponse getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LoanResponse> getAll() {
        return loanRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LoanResponse> getByUser(Long userId) {
        return loanRepository.findByUserIdOrderByLoanDateDescIdDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LoanResponse> getOverdue() {
        return loanRepository
                .findByStatusAndExpectedReturnDateBefore(LoanStatus.ONGOING, LocalDate.now())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private Loan findOrThrow(Long id) {
        return loanRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Emprunt introuvable avec l'id " + id));
    }

    private LoanResponse toResponse(Loan loan) {
        return new LoanResponse(
                loan.getId(),
                loan.getUserId(),
                loan.getBookId(),
                loan.getLoanDate(),
                loan.getExpectedReturnDate(),
                loan.getActualReturnDate(),
                loan.getStatus()
        );
    }
}