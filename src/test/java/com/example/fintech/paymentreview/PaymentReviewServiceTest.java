package com.example.fintech.paymentreview;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentReviewServiceTest {
    @Test
    void auditUsesContractRequestEnvelope() {
        ObjectMapper mapper = new ObjectMapper();
        InfraiClient client = new InfraiClient(null, mapper, "test") {
            @Override
            public JsonNode request(String method, String path, Map<String, Object> payload) {
                if (path.startsWith("/auth/")) {
                    return mapper.createObjectNode().put("user_id", "usr_123");
                }
                if (path.startsWith("/flags/")) {
                    return mapper.getNodeFactory().textNode("strict-review");
                }
                assertEquals("POST", method);
                assertEquals("/logs/ingest", path);
                assertEquals(Set.of("entries", "idempotency_key"), payload.keySet());
                assertEquals("payment-review-pay_large", payload.get("idempotency_key"));
                List<?> entries = (List<?>) payload.get("entries");
                assertEquals(1, entries.size());
                Map<?, ?> entry = (Map<?, ?>) entries.get(0);
                assertEquals("pay_large", entry.get("payment_id"));
                assertEquals("MANUAL_REVIEW", entry.get("action"));
                assertTrue(!entry.containsKey("idempotency_key"));
                return mapper.createObjectNode();
            }
        };
        new PaymentReviewService(new InfraiGateway(client)).review(
                new PaymentEvent("pay_large", "usr_123", 250_000L, "salary", "payroll@example.com"));
    }

    @Test
    void largeSalaryInStrictReviewGoesToManualReview() {
        PaymentReviewService service = new PaymentReviewService(null);
        PaymentEvent event = new PaymentEvent(
                "pay_large",
                "usr_123",
                250_000L,
                "salary",
                "payroll@example.com"
        );

        ReviewDecision decision = service.decide(event, "usr_123", "strict-review");

        assertEquals("strict-review", decision.bucket());
        assertEquals(ReviewAction.MANUAL_REVIEW, decision.action());
        assertTrue(decision.notificationReason().contains("large-transfer"));
    }
}
