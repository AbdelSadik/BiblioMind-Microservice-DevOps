package com.bibliomind.loan.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "loans")
@Getter
@Setter
@NoArgsConstructor
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    // Kept during the transition from the one-book schema; it is populated with
    // the first item so existing databases remain compatible.
    @Column(name = "book_id", nullable = false)
    private Long legacyBookId;

    @OneToMany(mappedBy = "loan", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LoanItem> items = new ArrayList<>();

    @Deprecated
    public Long getBookId() {
        return items.isEmpty() ? legacyBookId : items.getFirst().getBookId();
    }

    @Deprecated
    public void setBookId(Long bookId) {
        LoanItem item = new LoanItem();
        item.setLoan(this);
        item.setBookId(bookId);
        legacyBookId = bookId;
        items.clear();
        items.add(item);
    }

    @Column(nullable = false)
    private LocalDate loanDate;

    @Column(nullable = false)
    private LocalDate expectedReturnDate;

    private LocalDate actualReturnDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoanStatus status;

    @Column(length = 150)
    private String userEmail;
}