package com.stageflow.bookingservice.service;

import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.entity.BookingStatus;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

/**
 * Builds and checks the text inside a ticket QR code.
 *
 * Format:  STAGEFLOW-TICKET:<bookingId>:<signature>
 * The signature is an HMAC-SHA256 of the booking's id, event, user and seat, made with a
 * server-side secret. Anyone can read the QR, but nobody can create a valid one for a
 * booking they don't own or change the booking id without the signature breaking.
 */
@Service
public class TicketService {

    public static final String PREFIX = "STAGEFLOW-TICKET";

    private final SecretKeySpec key;

    public TicketService(@Value("${stageflow.ticket.secret}") String secret) {
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** Ticket text for a confirmed booking; null for any other status. */
    public String ticketFor(BookingResponse booking) {
        if (booking == null || booking.getStatus() != BookingStatus.CONFIRMED) {
            return null;
        }
        return PREFIX + ":" + booking.getId() + ":" + signature(booking);
    }

    /** Adds the ticket text to a response (only when CONFIRMED). Returns the same object. */
    public BookingResponse attach(BookingResponse booking) {
        if (booking != null) {
            booking.setTicketCode(ticketFor(booking));
        }
        return booking;
    }

    /** Extracts the booking id from ticket text, or empty if the format is wrong. */
    public Optional<Long> parseBookingId(String ticket) {
        if (ticket == null) {
            return Optional.empty();
        }
        String[] parts = ticket.trim().split(":");
        if (parts.length != 3 || !PREFIX.equals(parts[0])) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.parseLong(parts[1]));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** True if the ticket text carries a valid signature for this booking. */
    public boolean matches(String ticket, BookingResponse booking) {
        if (ticket == null || booking == null) {
            return false;
        }
        String[] parts = ticket.trim().split(":");
        if (parts.length != 3) {
            return false;
        }
        return MessageDigest.isEqual(
                parts[2].getBytes(StandardCharsets.UTF_8),
                signature(booking).getBytes(StandardCharsets.UTF_8));
    }

    private String signature(BookingResponse b) {
        String data = b.getId() + "|" + b.getEventId() + "|" + b.getUserId() + "|" + b.getSeatId();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            byte[] full = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            // 16 bytes (128 bits) keeps the QR small while staying unguessable
            return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(full, 16));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot sign ticket", e);
        }
    }
}
