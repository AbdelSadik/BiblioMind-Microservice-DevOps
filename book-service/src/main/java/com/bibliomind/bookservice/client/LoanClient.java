package com.bibliomind.bookservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "loan-service")
public interface LoanClient {

    @GetMapping("/loans/book/{bookId}/count")
    long countByBook(@PathVariable("bookId") Long bookId);
}
