package com.example.fintech.paymentreview;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PaymentReviewService {
    private final InfraiGateway infrai;

    public PaymentReviewService(InfraiGateway infrai) {
        this.infrai = infrai;
    }

    public ReviewDecision review(PaymentEvent event) {
        JsonNode userData = infrai.auth.user.get(event.userId());
        String resolvedUserId = userData.path("user_id").asText(event.userId());

        JsonNode flagData = infrai.flags.get_value("payment_review_policy");
        String bucket = readBucket(flagData, resolvedUserId);

        ReviewDecision decision = decide(event, resolvedUserId, bucket);
        writeAudit(event, decision);
        return decision;
    }

    ReviewDecision decide(PaymentEvent event, String resolvedUserId, String bucket) {
        boolean largeTransfer = event.amountCents() >= 200_000L;
        boolean payroll = "salary".equalsIgnoreCase(event.category());

        ReviewAction action;
        String reason;
        if ("strict-review".equals(bucket) && largeTransfer) {
            action = ReviewAction.MANUAL_REVIEW;
            reason = "large-transfer";
        } else if ("strict-review".equals(bucket)) {
            action = ReviewAction.HOLD_AND_NOTIFY;
            reason = "treatment-check";
        } else if (largeTransfer && !payroll) {
            action = ReviewAction.HOLD_AND_NOTIFY;
            reason = "non-payroll-large-transfer";
        } else {
            action = ReviewAction.APPROVE;
            reason = "low-risk-path";
        }

        String notification = switch (action) {
            case APPROVE -> "Payment " + event.paymentId() + " approved under experiment " + bucket + ".";
            case MANUAL_REVIEW -> "Payment " + event.paymentId() + " sent to manual review for " + reason + ".";
            case HOLD_AND_NOTIFY -> "Payment " + event.paymentId() + " held and customer notice queued for " + reason + ".";
        };

        return new ReviewDecision(resolvedUserId, bucket, action, notification, reason);
    }

    private String readBucket(JsonNode flagData, String resolvedUserId) {
        if (flagData.isTextual()) {
            return flagData.asText();
        }
        if (flagData.hasNonNull("default_value")) {
            return flagData.get("default_value").asText();
        }
        int mod = Math.floorMod(resolvedUserId.hashCode(), 100);
        return mod < 50 ? "fast-lane" : "strict-review";
    }

    private void writeAudit(PaymentEvent event, ReviewDecision decision) {
        Map<String, Object> log = new LinkedHashMap<>();
        log.put("event", "payment_review_decided");
        log.put("payment_id", event.paymentId());
        log.put("user_id", decision.resolvedUserId());
        log.put("bucket", decision.bucket());
        log.put("action", decision.action().name());
        log.put("reason", decision.notificationReason());
        log.put("message", decision.notificationMessage());
        log.put("occurred_at", Instant.now().toString());
        log.put("request_id", UUID.nameUUIDFromBytes(event.paymentId().getBytes()).toString());
        infrai.logs.ingest(Map.of(
                "entries", List.of(log),
                "idempotency_key", "payment-review-" + event.paymentId()
        ));
    }
}
