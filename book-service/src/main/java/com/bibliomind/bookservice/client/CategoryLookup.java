package com.bibliomind.bookservice.client;

import com.bibliomind.bookservice.dto.CategoryDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class CategoryLookup {

    private final CategoryClient categoryClient;

    public CategoryLookup(CategoryClient categoryClient) {
        this.categoryClient = categoryClient;
    }

    @Cacheable(cacheNames = "categories", key = "#id", unless = "#result == null")
    public CategoryDTO getCategory(Long id) {
        log.info("Cache miss : appel de category-service pour la catégorie {}", id);
        return categoryClient.getCategoryById(id);
    }
}
