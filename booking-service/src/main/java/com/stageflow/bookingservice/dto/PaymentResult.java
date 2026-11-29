package com.stageflow.bookingservice.dto;

import java.math.BigDecimal;

/** Outcome of a test-mode payment attempt. */
public record PaymentResult(
        boolean success,
        String message,
        String reference,
        BigDecimal amount,
        String currency,
        String method,
        BookingResponse booking) {
}
