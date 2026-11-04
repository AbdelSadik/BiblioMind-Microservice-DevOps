package com.bibliomind.bookservice.dto;

import java.time.LocalDateTime;
import java.util.List;

public class BookDetailsResponse {
    private Long id;
    private String title;
    private String author;
    private String isbn;
    private String description;
    private Double price;
    private Integer stock;
    private Boolean available;
    private Long categoryId;
    private CategoryDTO category;
    private Boolean archived;
    private LocalDateTime archivedAt;
    private List<BookReviewResponse> reviews;
    private long loanCount;

    public BookDetailsResponse() {}

    public BookDetailsResponse(Long id, String title, String author, String isbn, String description, Double price, Integer stock, Boolean available, Long categoryId, CategoryDTO category, Boolean archived, LocalDateTime archivedAt) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.isbn = isbn;
        this.description = description;
        this.price = price;
        this.stock = stock;
        this.available = available;
        this.categoryId = categoryId;
        this.category = category;
        this.archived = archived;
        this.archivedAt = archivedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    public Integer getStock() {
        return stock;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public Boolean getAvailable() {
        return available;
    }

    public void setAvailable(Boolean available) {
        this.available = available;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public CategoryDTO getCategory() {
        return category;
    }

    public void setCategory(CategoryDTO category) {
        this.category = category;
    }

    public Boolean getArchived() {
        return archived;
    }

    public void setArchived(Boolean archived) {
        this.archived = archived;
    }

    public LocalDateTime getArchivedAt() {
        return archivedAt;
    }

    public void setArchivedAt(LocalDateTime archivedAt) {
        this.archivedAt = archivedAt;
    }

    public List<BookReviewResponse> getReviews() {
        return reviews;
    }

    public void setReviews(List<BookReviewResponse> reviews) {
        this.reviews = reviews;
    }

    public long getLoanCount() {
        return loanCount;
    }

    public void setLoanCount(long loanCount) {
        this.loanCount = loanCount;
    }
}
