package com.bibliomind.loan.client;

import com.bibliomind.loan.dto.BookInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "book-service")
public interface BookClient {

    @GetMapping("/books/{id}")
    BookInfo getBook(@PathVariable("id") Long id);

    @PatchMapping("/books/{id}/stock")
    BookInfo updateStock(@PathVariable("id") Long id, @RequestParam("quantity") Integer quantity);
}