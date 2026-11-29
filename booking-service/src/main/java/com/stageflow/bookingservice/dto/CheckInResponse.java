package com.stageflow.bookingservice.dto;

/**
 * Result of scanning a ticket at the entrance.
 * result: ADMITTED | ALREADY_CHECKED_IN | NOT_CONFIRMED | INVALID
 */
public class CheckInResponse {

    private final String result;
    private final boolean admit;
    private final String message;
    private final BookingResponse booking;

    public CheckInResponse(String result, boolean admit, String message, BookingResponse booking) {
        this.result = result;
        this.admit = admit;
        this.message = message;
        this.booking = booking;
    }

    public String getResult() { return result; }
    public boolean isAdmit() { return admit; }
    public String getMessage() { return message; }
    public BookingResponse getBooking() { return booking; }
}
