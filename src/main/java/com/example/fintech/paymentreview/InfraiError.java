package com.example.fintech.paymentreview;

public final class InfraiError extends RuntimeException {
    private final int statusCode;
    private final String code;

    public InfraiError(String code, String message, int statusCode) {
        super(message == null ? code : message);
        this.code = code;
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getCode() {
        return code;
    }
}
