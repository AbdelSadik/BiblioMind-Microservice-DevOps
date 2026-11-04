package com.bibliomind.category.service;

import com.bibliomind.category.entity.Category;
import com.bibliomind.category.exception.ResourceNotFoundException;
import com.bibliomind.category.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private CategoryService categoryService;

    @Test
    void deleteArchivesCategoryWithoutDeletingIt() {
        Category category = category(1L, false);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

        categoryService.delete(1L);

        assertThat(category.isArchived()).isTrue();
        assertThat(category.getArchivedAt()).isNotNull();
        verify(categoryRepository).save(category);
        verify(categoryRepository, never()).deleteById(anyLong());
    }

    @Test
    void findAllExcludesArchivedCategories() {
        Category active = category(1L, false);
        when(categoryRepository.findByArchivedFalse()).thenReturn(List.of(active));

        var result = categoryService.findAll();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().isArchived()).isFalse();
        verify(categoryRepository).findByArchivedFalse();
        verify(categoryRepository, never()).findAll();
    }

    @Test
    void findByIdReturnsArchivedCategory() {
        Category archived = category(1L, true);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(archived));

        var result = categoryService.findById(1L);

        assertThat(result.isArchived()).isTrue();
        assertThat(result.getArchivedAt()).isNotNull();
    }

    @Test
    void deleteUnknownCategoryReturnsNotFound() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(categoryRepository, never()).save(any());
        verify(categoryRepository, never()).deleteById(anyLong());
    }

    @Test
    void restoreClearsArchiveState() {
        Category archived = category(1L, true);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(archived));

        categoryService.restore(1L);

        assertThat(archived.isArchived()).isFalse();
        assertThat(archived.getArchivedAt()).isNull();
        verify(categoryRepository).save(archived);
    }

    private Category category(Long id, boolean archived) {
        Category category = new Category(id, "Roman", "Description");
        category.setArchived(archived);
        category.setArchivedAt(archived ? LocalDateTime.now() : null);
        return category;
    }
}
