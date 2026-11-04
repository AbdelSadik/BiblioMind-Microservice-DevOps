package com.bibliomind.category.service;

import com.bibliomind.category.dto.CategoryRequest;
import com.bibliomind.category.dto.CategoryResponse;
import com.bibliomind.category.entity.Category;
import com.bibliomind.category.entity.CategoryIdempotencyRecord;
import com.bibliomind.category.exception.DuplicateResourceException;
import com.bibliomind.category.exception.ResourceNotFoundException;
import com.bibliomind.category.repository.CategoryRepository;
import com.bibliomind.category.repository.CategoryIdempotencyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryIdempotencyRepository idempotencyRepository;

    public CategoryService(CategoryRepository categoryRepository,
                           CategoryIdempotencyRepository idempotencyRepository) {
        this.categoryRepository = categoryRepository;
        this.idempotencyRepository = idempotencyRepository;
    }

    @Transactional
    public CategoryResponse create(String idempotencyKey, CategoryRequest request) {
        String requestHash = hash(request);
        var existing = idempotencyRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            if (!existing.get().getRequestHash().equals(requestHash)) {
                throw new DuplicateResourceException(
                        "Cette clé d'idempotence a déjà été utilisée pour une autre demande");
            }
            return findById(existing.get().getCategoryId());
        }
        if (categoryRepository.existsByNameIgnoreCase(request.getName())) {
            throw new DuplicateResourceException(
                    "A category with the name '" + request.getName() + "' already exists");
        }

        Category category = mapToEntity(request);
        Category saved = categoryRepository.save(category);
        CategoryIdempotencyRecord record = new CategoryIdempotencyRecord();
        record.setIdempotencyKey(idempotencyKey);
        record.setRequestHash(requestHash);
        record.setCategoryId(saved.getId());
        record.setCreatedAt(LocalDateTime.now());
        idempotencyRepository.save(record);
        return mapToResponse(saved);
    }

    private String hash(CategoryRequest request) {
        String content = String.valueOf(request.getName()) + "|" + request.getDescription();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    public CategoryResponse findById(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category not found with id: " + id));
        return mapToResponse(category);
    }

    public List<CategoryResponse> findAll() {
        return categoryRepository.findByArchivedFalse()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category not found with id: " + id));

        // Check if another category already has this name (case-insensitive)
        if (!category.getName().equalsIgnoreCase(request.getName())
                && categoryRepository.existsByNameIgnoreCase(request.getName())) {
            throw new DuplicateResourceException(
                    "A category with the name '" + request.getName() + "' already exists");
        }

        category.setName(request.getName());
        category.setDescription(request.getDescription());

        Category updated = categoryRepository.save(category);
        return mapToResponse(updated);
    }

    public void delete(Long id) {
        Category category = findCategory(id);
        if (!category.isArchived()) {
            category.setArchived(true);
            category.setArchivedAt(LocalDateTime.now());
            categoryRepository.save(category);
        }
    }

    public void restore(Long id) {
        Category category = findCategory(id);
        if (category.isArchived()) {
            category.setArchived(false);
            category.setArchivedAt(null);
            categoryRepository.save(category);
        }
    }

    // --- Mapping methods (conversion in Service, never in Controller) ---

    private Category mapToEntity(CategoryRequest request) {
        Category category = new Category();
        category.setName(request.getName());
        category.setDescription(request.getDescription());
        return category;
    }

    private CategoryResponse mapToResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.isArchived(),
                category.getArchivedAt()
        );
    }

    private Category findCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category not found with id: " + id));
    }
}
