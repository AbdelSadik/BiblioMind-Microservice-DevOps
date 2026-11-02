package com.bibliomind.review.client;

import com.bibliomind.review.dto.BookInfoResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = RemoteServices.BOOK_SERVICE)
public interface BookClient {

    // Consultation d'un livre par identifiant (404 si le livre n'existe pas)
    @GetMapping("/books/{id}")
    BookInfoResponse getBookById(@PathVariable("id") Long id);
}
