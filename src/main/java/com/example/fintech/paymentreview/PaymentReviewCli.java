package com.example.fintech.paymentreview;

public class PaymentReviewCli {
    public static void main(String[] args) {
        if (args.length != 5) {
            System.err.println("usage: <userId> <paymentId> <amountCents> <category> <counterpartyEmail>");
            System.exit(1);
        }

        PaymentEvent event = new PaymentEvent(
                args[1],
                args[0],
                Long.parseLong(args[2]),
                args[3],
                args[4]
        );

        InfraiGateway infrai = new InfraiGateway(new InfraiClient());
        PaymentReviewService service = new PaymentReviewService(infrai);
        ReviewDecision decision = service.review(event);

        System.out.println("userId=" + decision.resolvedUserId());
        System.out.println("bucket=" + decision.bucket());
        System.out.println("action=" + decision.action());
        System.out.println("notification=" + decision.notificationMessage());
    }
}
