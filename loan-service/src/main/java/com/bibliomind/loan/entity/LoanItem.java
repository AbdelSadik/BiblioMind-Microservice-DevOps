package com.bibliomind.loan.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "loan_items", uniqueConstraints = @UniqueConstraint(columnNames = {"loan_id", "book_id"}))
@Getter
@Setter
@NoArgsConstructor
public class LoanItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_id", nullable = false)
    private Loan loan;

    @Column(name = "book_id", nullable = false)
    private Long bookId;
}
