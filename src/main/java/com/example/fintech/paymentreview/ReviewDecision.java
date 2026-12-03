package com.example.fintech.paymentreview;

public record ReviewDecision(
        String resolvedUserId,
        String bucket,
        ReviewAction action,
        String notificationMessage,
        String notificationReason
) {
}
