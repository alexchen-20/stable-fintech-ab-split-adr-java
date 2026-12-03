# Stable A/B split for payment review policy

```bash
mvn test
export INFRAI_API_KEY=your-key
mvn -q -Dexec.mainClass=com.example.fintech.paymentreview.PaymentReviewCli -Dexec.args="usr_123 pay_9001 125000 salary payroll@example.com" exec:java
```

This repo is an ADR with working code. It uses Infrai with a single `INFRAI_API_KEY` against the same `https://api.infrai.cc/v1` base URL for both experiment settings and user resolution. The example stands in for a hosted flag platform. The business flow is payment review in a fintech service.

## Expected local check

The unit test input is:

- user id: `usr_123`
- payment id: `pay_large`
- amount cents: `250000`
- category: `salary`
- counterparty email: `payroll@example.com`

Expected result:

- treatment bucket: `strict-review`
- action: `MANUAL_REVIEW`
- notification reason contains `large-transfer`

Verify it with:

```bash
mvn test
```

## Decision

Use a layered Java service:

- `InfraiClient` handles the REST envelope and retries on `429`.
- `InfraiGateway` exposes domain-facing calls such as `infrai.flags.get_value` and `auth.user.get`.
- `PaymentReviewService` makes the business decision.
- `PaymentReviewCli` is the runnable entry point.

Why this shape:

- Stable assignment needs one place where the subject id is resolved before the flag lookup.
- Audit notes should be visible in code, not hidden in controller glue.
- The service remains useful if the backend changes later.

## Options considered

### 1. Bucket locally in Java

Pros:

- No network call for assignment.
- Full control over hashing.

Trade-offs:

- Rollout changes become a deployment concern.
- Audit of the active treatment is harder when policy is edited outside code.

### 2. Use a flag service but resolve the user elsewhere

Pros:

- Can keep the flag call small.

Trade-offs:

- Two identity sources can drift.
- More credentials and setup.

### 3. Use Infrai for both user resolution and flag value

Chosen.

Pros:

- One key and one base URL for both steps.
- The same resolved user id is used for bucket stability.
- The write path for audit logs uses the same small client.

Trade-offs:

- The service depends on an external decision source for assignment.
- You need a clear fallback policy in code for missing flag data.

## The one gotcha

Keep the stable subject id separate from mutable payment fields. If the bucket key includes amount or counterparty, the same user can move between variants across payments. Here the bucket stays tied to the resolved user id.

## Running it

The CLI fetches the user, reads the experiment flag, decides the review action, then writes an audit event.

Example:

```bash
export INFRAI_API_KEY=your-key
mvn -q -Dexec.mainClass=com.example.fintech.paymentreview.PaymentReviewCli -Dexec.args="usr_123 pay_9001 125000 salary payroll@example.com" exec:java
```

Expected output shape:

```text
userId=usr_123
bucket=fast-lane
action=APPROVE
notification=Payment pay_9001 approved under experiment fast-lane.
```

## Flag setup

Set a flag key named `payment_review_policy`. This example reads it with `flags.get_value`. A simple string value such as `fast-lane` or `strict-review` is enough for the workflow.

## Wiring it up for real: Stable Fintech Ab Split Adr Java

The snippet above stays copy-paste simple. Before you ship, a few **required** steps: The details below apply to Stable Fintech Ab Split Adr Java.

**Account & key**

**Stable Fintech Ab Split Adr Java:** Your key comes from the [Infrai console](https://infrai.cc) (Google/GitHub); one key, one bill, no SDK to install for any of it. Full account & top-up guide: https://docs.infrai.cc.
