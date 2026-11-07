package com.bibliomind.loan.messaging;

public record LoanDomainEvent(String routingKey, LoanEventMessage message) {
}