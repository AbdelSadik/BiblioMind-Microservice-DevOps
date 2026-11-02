package com.bibliomind.bookservice.client;

import com.bibliomind.bookservice.dto.CategoryDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "category-service")
public interface CategoryClient {

    @GetMapping("/categories/{id}")
    CategoryDTO getCategoryById(@PathVariable("id") Long id);
}
