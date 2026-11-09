package com.bibliomind.bookservice.client;

import com.bibliomind.bookservice.dto.CategoryDTO;
import com.bibliomind.bookservice.exception.CategoryNotFoundException;
import com.bibliomind.bookservice.exception.CategoryServiceUnavailableException;
import feign.FeignException;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;

@FeignClient(name = "category-service")
public interface CategoryClient {

    @GetMapping("/categories/{id}")
    @CircuitBreaker(name = "categoryService", fallbackMethod = "categoryFallback")
    @Retry(name = "categoryService")
    CategoryDTO getCategoryById(@PathVariable("id") Long id);

    default CategoryDTO categoryFallback(Long id, Exception e) {
        if (e instanceof FeignException.NotFound) {
            throw new CategoryNotFoundException("Category not found with id " + id);
        }
        throw new CategoryServiceUnavailableException("Category service unavailable");
    }
}
