package com.bibliomind.bookservice.client;

import com.bibliomind.bookservice.dto.BookReviewResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "review-service")
public interface ReviewClient {

    @GetMapping("/reviews/book/{bookId}")
    List<BookReviewResponse> getReviewsByBook(@PathVariable("bookId") Long bookId);
}
