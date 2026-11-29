package com.stageflow.bookingservice.controller;

import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.dto.CheckInResponse;
import com.stageflow.bookingservice.dto.PaymentRequest;
import com.stageflow.bookingservice.dto.PaymentResult;
import com.stageflow.bookingservice.dto.SeatResponse;
import com.stageflow.bookingservice.entity.BookingStatus;
import com.stageflow.bookingservice.exception.ResourceNotFoundException;
import com.stageflow.bookingservice.security.AuthenticatedUser;
import com.stageflow.bookingservice.security.CurrentUser;
import com.stageflow.bookingservice.service.BookingService;
import com.stageflow.bookingservice.service.PaymentService;
import com.stageflow.bookingservice.service.TicketService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Booking CRUD. The acting user always comes from the verified JWT
 * (CurrentUser), never from a request parameter, so nobody can act as
 * another user by changing a userId in the URL.
 *
 *  Create -> POST /api/bookings/hold?eventId=&seatId=   (hold a seat, PENDING)
 *  Read   -> GET  /api/bookings/my                      (own bookings)
 *            GET  /api/bookings/{id}                    (owner or admin)
 *            GET  /api/bookings/user/{userId}           (self or admin)
 *            GET  /api/bookings                         (admin: all bookings)
 *  Update -> POST /api/bookings/{id}/confirm            (owner; response carries the QR ticket)
 *  Pay    -> POST /api/bookings/{id}/pay                (owner; paid events, test mode)
 *  Cancel -> POST /api/bookings/{id}/cancel             (owner; refunds a test payment)
 *  Entry  -> POST /api/bookings/check-in {"ticket":...} (admin scans the QR)
 *
 * Confirmed bookings include "ticketCode", the signed text shown as a QR code.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final TicketService ticketService;
    private final PaymentService paymentService;

    public BookingController(BookingService bookingService, TicketService ticketService, PaymentService paymentService) {
        this.bookingService = bookingService;
        this.ticketService = ticketService;
        this.paymentService = paymentService;
    }

    // ---------- Seats (created automatically from event capacity) ----------

    @GetMapping("/seats/event/{eventId}")
    public ResponseEntity<List<SeatResponse>> getSeatsByEvent(@PathVariable Long eventId) {
        return ResponseEntity.ok(bookingService.getSeatsByEvent(eventId));
    }

    @PostMapping("/seats/generate/{eventId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SeatResponse>> generateSeats(@PathVariable Long eventId) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(bookingService.generateSeats(eventId));
    }

    // ---------- Create ----------

    @PostMapping("/hold")
    public ResponseEntity<BookingResponse> holdSeat(
            @RequestParam Long eventId,
            @RequestParam Long seatId) {

        AuthenticatedUser me = CurrentUser.require();
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(bookingService.holdSeat(eventId, seatId, me.id()));
    }

    // ---------- Update ----------

    @PostMapping("/{bookingId}/confirm")
    public ResponseEntity<BookingResponse> confirmBooking(@PathVariable Long bookingId) {
        AuthenticatedUser me = CurrentUser.require();
        return ResponseEntity.ok(withTicket(bookingService.confirmBooking(bookingId, me.id())));
    }

    /**
     * TEST-MODE payment for a paid event: charges the (fake) card / UPI and confirms the booking.
     * 200 with success=true and the confirmed booking (incl. QR ticket), or 402 with success=false
     * when the test card / UPI is declined (the seat stays held).
     */
    @PostMapping("/{bookingId}/pay")
    public ResponseEntity<PaymentResult> pay(@PathVariable Long bookingId, @RequestBody PaymentRequest request) {
        AuthenticatedUser me = CurrentUser.require();
        PaymentResult result = paymentService.pay(bookingId, me.id(), request);
        if (result.booking() != null) {
            ticketService.attach(result.booking());
        }
        return ResponseEntity.status(result.success() ? HttpStatus.OK : HttpStatus.PAYMENT_REQUIRED).body(result);
    }

    @PostMapping("/{bookingId}/cancel")
    public ResponseEntity<BookingResponse> cancelBooking(@PathVariable Long bookingId) {
        AuthenticatedUser me = CurrentUser.require();
        BookingResponse cancelled = bookingService.cancelBooking(bookingId, me.id());
        paymentService.refundIfPaid(bookingId); // test mode: marks the payment refunded
        paymentService.attach(cancelled);
        return ResponseEntity.ok(cancelled);
    }

    // ---------- Read ----------

    @GetMapping("/my")
    public ResponseEntity<List<BookingResponse>> getMyBookings() {
        AuthenticatedUser me = CurrentUser.require();
        return ResponseEntity.ok(withTickets(bookingService.getUserBookings(me.id())));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<BookingResponse>> getUserBookings(@PathVariable Long userId) {
        AuthenticatedUser me = CurrentUser.require();
        if (!me.isAdmin() && !me.id().equals(userId)) {
            throw new AccessDeniedException("You can only view your own bookings");
        }
        return ResponseEntity.ok(withTickets(bookingService.getUserBookings(userId)));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<BookingResponse>> getAllBookings() {
        List<BookingResponse> all = bookingService.getAllBookings();
        paymentService.attachAll(all);
        return ResponseEntity.ok(all);
    }

    @GetMapping("/{bookingId}")
    public ResponseEntity<BookingResponse> getBooking(@PathVariable Long bookingId) {
        AuthenticatedUser me = CurrentUser.require();
        BookingResponse booking = bookingService.getBooking(bookingId);
        if (!me.isAdmin() && !me.id().equals(booking.getUserId())) {
            throw new AccessDeniedException("You can only view your own bookings");
        }
        return ResponseEntity.ok(withTicket(booking));
    }

    // ---------- Entry check-in (admin scans the QR) ----------

    @PostMapping("/check-in")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CheckInResponse> checkIn(@RequestBody Map<String, String> body) {
        String ticket = body == null ? null : body.get("ticket");

        Optional<Long> bookingId = ticketService.parseBookingId(ticket);
        if (bookingId.isEmpty()) {
            return ResponseEntity.ok(new CheckInResponse("INVALID", false,
                    "This is not a StageFlow ticket.", null));
        }

        BookingResponse booking;
        try {
            booking = bookingService.getBooking(bookingId.get());
        } catch (ResourceNotFoundException e) {
            return ResponseEntity.ok(new CheckInResponse("INVALID", false,
                    "No booking exists for this ticket.", null));
        }

        // Check the signature against the booking as it was confirmed
        BookingResponse asConfirmed = copyWithStatus(booking, BookingStatus.CONFIRMED);
        if (!ticketService.matches(ticket, asConfirmed)) {
            return ResponseEntity.ok(new CheckInResponse("INVALID", false,
                    "Ticket signature is not valid (forged or altered).", null));
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            return ResponseEntity.ok(new CheckInResponse("NOT_CONFIRMED", false,
                    "Booking is " + booking.getStatus() + ". Do not admit.", booking));
        }

        boolean firstScan = bookingService.markCheckedIn(booking.getId());
        BookingResponse latest = withTicket(bookingService.getBooking(booking.getId()));
        if (!firstScan) {
            return ResponseEntity.ok(new CheckInResponse("ALREADY_CHECKED_IN", false,
                    latest.getCheckedInAt() == null
                            ? "Ticket was already used."
                            : "Ticket was already used at " + latest.getCheckedInAt().format(
                                    java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm")) + ".",
                    latest));
        }
        return ResponseEntity.ok(new CheckInResponse("ADMITTED", true,
                "Valid ticket. Seat " + latest.getSeatNumber() + ".", latest));
    }

    // ---------- helpers ----------

    private BookingResponse withTicket(BookingResponse booking) {
        paymentService.attach(booking);
        return ticketService.attach(booking);
    }

    private List<BookingResponse> withTickets(List<BookingResponse> bookings) {
        paymentService.attachAll(bookings);
        bookings.forEach(ticketService::attach);
        return bookings;
    }

    private static BookingResponse copyWithStatus(BookingResponse b, BookingStatus status) {
        return new BookingResponse(b.getId(), b.getEventId(), b.getUserId(), b.getSeatId(),
                b.getSeatNumber(), b.getEventName(), status, b.getCreatedAt(), b.getUpdatedAt());
    }
}
