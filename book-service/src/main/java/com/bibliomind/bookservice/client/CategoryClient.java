package com.bibliomind.bookservice.client;

import com.bibliomind.bookservice.dto.CategoryDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;

@FeignClient(name = "category-service")
public interface CategoryClient {

    @GetMapping("/categories/{id}")
    @CircuitBreaker(name = "categoryService", fallbackMethod = "categoryFallback")
    @Retry(name = "categoryService")
    @TimeLimiter(name = "categoryService")
    default CategoryDTO categoryFallback(Long id, Exception e) {
        throw new CategoryServiceUnavailableException("Category service unavailable");
    }
}
