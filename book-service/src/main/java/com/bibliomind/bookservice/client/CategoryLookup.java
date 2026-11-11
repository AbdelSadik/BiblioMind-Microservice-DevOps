package com.bibliomind.bookservice.client;

import com.bibliomind.bookservice.dto.CategoryDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

@Component
public class CategoryLookup {

    private static final Logger log = LoggerFactory.getLogger(CategoryLookup.class);
    private final CategoryClient categoryClient;

    public CategoryLookup(CategoryClient categoryClient) {
        this.categoryClient = categoryClient;
    }

    @Cacheable(cacheNames = "categories", key = "#id", unless = "#result == null")
    public CategoryDTO getCategory(Long id) {
        log.info("Cache miss : appel de category-service pour la catégorie {}", id);
        return categoryClient.getCategoryById(id);
    }

    public CategoryDTO getCategoryForWrite(Long id) {
        log.info("Validation d'écriture : appel direct de category-service pour la catégorie {}", id);
        return categoryClient.getCategoryById(id);
    }
}
