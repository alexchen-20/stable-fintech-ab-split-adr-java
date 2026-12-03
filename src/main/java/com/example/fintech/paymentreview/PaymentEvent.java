package com.example.fintech.paymentreview;

public record PaymentEvent(
        String paymentId,
        String userId,
        long amountCents,
        String category,
        String counterpartyEmail
) {
}
