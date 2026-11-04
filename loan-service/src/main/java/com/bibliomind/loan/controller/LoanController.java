package com.bibliomind.loan.controller;

import com.bibliomind.loan.dto.LoanCheckResponse;
import com.bibliomind.loan.dto.LoanDetailsResponse;
import com.bibliomind.loan.dto.PageResponse;
import com.bibliomind.loan.dto.LoanRequest;
import com.bibliomind.loan.dto.LoanResponse;
import com.bibliomind.loan.exception.BadRequestException;
import com.bibliomind.loan.service.LoanService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/loans")
public class LoanController {

    private static final int MAX_PAGE_SIZE = 50;

    private final LoanService loanService;

    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }



    @PostMapping
    public ResponseEntity<LoanResponse> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody LoanRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(loanService.create(idempotencyKey, request));
    }

    @PutMapping("/{id}/return")
    public ResponseEntity<LoanResponse> returnLoan(@PathVariable Long id) {
        return ResponseEntity.ok(loanService.returnLoan(id));
    }


    @GetMapping
    public ResponseEntity<PageResponse<LoanDetailsResponse>> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = createPageable(page, size,
                Sort.by("loanDate").descending().and(Sort.by("id").descending()));
        return ResponseEntity.ok(PageResponse.from(loanService.getAll(pageable)));
    }

    //V
    @GetMapping("/check")
    public ResponseEntity<LoanCheckResponse> check(@RequestParam Long userId,
                                                   @RequestParam Long bookId) {
        return ResponseEntity.ok(loanService.hasBorrowed(userId, bookId));
    }

    @GetMapping("/book/{bookId}/count")
    public ResponseEntity<Long> countByBook(@PathVariable Long bookId) {
        return ResponseEntity.ok(loanService.countByBook(bookId));
    }

    @GetMapping("/{id}/details")
    public ResponseEntity<LoanDetailsResponse> getDetails(@PathVariable Long id) {
        return ResponseEntity.ok(loanService.getDetails(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<LoanResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(loanService.getById(id));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<PageResponse<LoanDetailsResponse>> getByUser(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = createPageable(page, size,
                Sort.by("loanDate").descending().and(Sort.by("id").descending()));
        return ResponseEntity.ok(PageResponse.from(loanService.getByUser(userId, pageable)));
    }

    @GetMapping("/overdue")
    public ResponseEntity<PageResponse<LoanDetailsResponse>> getOverdue(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = createPageable(page, size,
                Sort.by("expectedReturnDate").ascending().and(Sort.by("id").ascending()));
        return ResponseEntity.ok(PageResponse.from(loanService.getOverdue(pageable)));
    }

    private Pageable createPageable(int page, int size, Sort sort) {
        if (page < 0) {
            throw new BadRequestException("Le numéro de page doit être supérieur ou égal à 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("La taille de page doit être comprise entre 1 et " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(page, size, sort);
    }
}