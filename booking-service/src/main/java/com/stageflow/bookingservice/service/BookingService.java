package com.stageflow.bookingservice.service;

import com.stageflow.bookingservice.client.EventServiceClient;
import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.dto.EventResponse;
import com.stageflow.bookingservice.dto.SeatResponse;
import com.stageflow.bookingservice.entity.Booking;
import com.stageflow.bookingservice.entity.BookingStatus;
import com.stageflow.bookingservice.entity.Seat;
import com.stageflow.bookingservice.entity.SeatStatus;
import com.stageflow.bookingservice.exception.ResourceNotFoundException;
import com.stageflow.bookingservice.repository.BookingRepository;
import com.stageflow.bookingservice.repository.SeatRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final SeatRepository seatRepository;
    private final EventServiceClient eventServiceClient;

    public BookingService(
            BookingRepository bookingRepository,
            SeatRepository seatRepository,
            EventServiceClient eventServiceClient) {

        this.bookingRepository = bookingRepository;
        this.seatRepository = seatRepository;
        this.eventServiceClient = eventServiceClient;
    }

    // =====================================================
    // AUTOMATIC SEAT ALLOCATION
    // =====================================================

    static final int SEATS_PER_ROW = 10;

    /**
     * Seat label for a 0-based position: 10 seats per row, rows A..Z then AA, AB, ...
     * e.g. 0 -> A1, 9 -> A10, 10 -> B1, 260 -> AA1.
     */
    static String seatLabel(int index) {
        int row = index / SEATS_PER_ROW;
        int col = index % SEATS_PER_ROW + 1;
        StringBuilder rowName = new StringBuilder();
        for (int r = row; r >= 0; r = r / 26 - 1) {
            rowName.insert(0, (char) ('A' + r % 26));
        }
        return rowName.toString() + col;
    }

    /**
     * Makes the seat map match the event capacity, automatically.
     * - New event: creates all seats.
     * - Capacity increased by the admin: adds the missing seats.
     * - Capacity decreased: removes free (AVAILABLE) seats from the back.
     *   Held and booked seats are never removed (event-service already refuses a
     *   capacity below the number of occupied seats).
     * Runs under a per-event database lock so concurrent viewers cannot create duplicates.
     */
    private List<Seat> syncSeatsWithCapacity(Long eventId, int capacity) {
        List<Seat> seats = seatRepository.findByEventIdOrderByIdAsc(eventId);
        if (seats.size() == capacity) {
            return seats;
        }

        seatRepository.lockEventSeats(eventId);
        seats = seatRepository.findByEventIdOrderByIdAsc(eventId); // re-read under the lock

        if (seats.size() < capacity) {
            java.util.Set<String> taken = seats.stream()
                    .map(Seat::getSeatNumber)
                    .collect(Collectors.toSet());
            List<String> labels = new ArrayList<>();
            for (int i = 0; seats.size() + labels.size() < capacity; i++) {
                String label = seatLabel(i);
                if (!taken.contains(label)) {
                    labels.add(label);
                }
            }
            seatRepository.insertAvailableSeats(eventId, String.join(",", labels));
            log.info("Auto-created {} seats for event {} (capacity {})", labels.size(), eventId, capacity);

        } else if (seats.size() > capacity) {
            int excess = seats.size() - capacity;
            List<Seat> toRemove = new ArrayList<>();
            for (int i = seats.size() - 1; i >= 0 && toRemove.size() < excess; i--) {
                if (seats.get(i).getStatus() == SeatStatus.AVAILABLE) {
                    toRemove.add(seats.get(i));
                }
            }
            seatRepository.deleteAllInBatch(toRemove); // one DELETE statement
            log.info("Removed {} free seats from event {} (capacity {})", toRemove.size(), eventId, capacity);
        }

        return seatRepository.findByEventIdOrderByIdAsc(eventId);
    }

    private static int capacityOf(EventResponse event) {
        return (event.getCapacity() != null && event.getCapacity() > 0) ? event.getCapacity() : 0;
    }

    /** Admin re-sync action. Seats are normally created automatically when an event is viewed. */
    @Transactional
    public List<SeatResponse> generateSeats(Long eventId) {
        EventResponse event = eventServiceClient.getEvent(eventId);
        if (event == null) {
            throw new ResourceNotFoundException("Event not found with id: " + eventId);
        }
        return syncSeatsWithCapacity(eventId, capacityOf(event)).stream()
                .map(SeatResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /** Seat map for an event, created/resized automatically from the event capacity. */
    @Transactional
    public List<SeatResponse> getSeatsByEvent(Long eventId) {
        List<Seat> seats;
        try {
            EventResponse event = eventServiceClient.getEvent(eventId);
            seats = (event != null)
                    ? syncSeatsWithCapacity(eventId, capacityOf(event))
                    : seatRepository.findByEventIdOrderByIdAsc(eventId);
        } catch (feign.FeignException.NotFound e) {
            return java.util.Collections.emptyList();
        }

        LocalDateTime now = LocalDateTime.now();
        boolean changed = false;
        for (Seat seat : seats) {
            if (seat.getStatus() == SeatStatus.HELD
                    && seat.getHoldExpiresAt() != null
                    && seat.getHoldExpiresAt().isBefore(now)) {
                changed |= expireIfStillExpired(seat.getId(), now);
            }
        }

        if (changed) {
            seats = seatRepository.findByEventIdOrderByIdAsc(eventId);
        }
        return seats.stream()
                .map(SeatResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Frees an expired hold. Re-reads the seat under a row lock first, so when several
     * booking-service instances (or a viewer and the scheduler) race, only one of them
     * frees the seat and gives the capacity back.
     */
    private boolean expireIfStillExpired(Long seatId, LocalDateTime now) {
        Seat seat = seatRepository.findWithLockById(seatId).orElse(null);
        if (seat == null
                || seat.getStatus() != SeatStatus.HELD
                || seat.getHoldExpiresAt() == null
                || !seat.getHoldExpiresAt().isBefore(now)) {
            return false;
        }

        seat.setStatus(SeatStatus.AVAILABLE);
        seat.setHeldByUserId(null);
        seat.setHoldExpiresAt(null);
        seatRepository.save(seat);

        bookingRepository.findBySeatIdAndStatus(seat.getId(), BookingStatus.PENDING)
                .ifPresent(b -> {
                    b.setStatus(BookingStatus.EXPIRED);
                    bookingRepository.save(b);
                });

        try {
            eventServiceClient.releaseCapacity(seat.getEventId());
        } catch (Exception e) {
            log.warn("Failed to release capacity for event {}: {}", seat.getEventId(), e.getMessage());
        }
        return true;
    }

    // =====================================================
    // HOLD SEAT
    // =====================================================

    @Transactional
    public BookingResponse holdSeat(
            Long eventId,
            Long seatId,
            Long userId) {

        EventResponse event = eventServiceClient.getEvent(eventId);
        if (event == null) {
            throw new RuntimeException("Event not found");
        }

        Seat seat = seatRepository.findWithLockById(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found with id: " + seatId));

        if (!seat.getEventId().equals(eventId)) {
            throw new IllegalArgumentException("Seat does not belong to event #" + eventId);
        }

        // Check whether an existing hold on this seat has expired
        if (seat.getStatus() == SeatStatus.HELD
                && seat.getHoldExpiresAt() != null
                && seat.getHoldExpiresAt().isBefore(LocalDateTime.now())) {

            seat.setStatus(SeatStatus.AVAILABLE);
            seat.setHeldByUserId(null);
            seat.setHoldExpiresAt(null);
            seatRepository.save(seat);

            Optional<Booking> pendingBooking = bookingRepository.findBySeatIdAndStatus(seatId, BookingStatus.PENDING);
            if (pendingBooking.isPresent()) {
                Booking b = pendingBooking.get();
                b.setStatus(BookingStatus.EXPIRED);
                bookingRepository.save(b);
            }

            try {
                eventServiceClient.releaseCapacity(eventId);
            } catch (Exception e) {
                log.warn("Failed to release capacity during hold cleanup for event {}: {}", eventId, e.getMessage());
            }
        }

        // Seat must be available
        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            throw new IllegalStateException("Seat " + seat.getSeatNumber() + " is not available");
        }

        // Reserve Event capacity first
        eventServiceClient.reserveCapacity(eventId);

        try {
            // Hold for 5 minutes
            seat.setStatus(SeatStatus.HELD);
            seat.setHeldByUserId(userId);
            seat.setHoldExpiresAt(LocalDateTime.now().plusMinutes(5));
            seatRepository.save(seat);

            // Create booking
            Booking booking = new Booking();
            booking.setEventId(eventId);
            booking.setUserId(userId);
            booking.setSeatId(seatId);
            booking.setStatus(BookingStatus.PENDING);

            Booking savedBooking = bookingRepository.save(booking);

            return BookingResponse.fromEntity(savedBooking, seat.getSeatNumber(), event.getName());

        } catch (Exception ex) {
            // Compensate capacity if local DB operation fails
            try {
                eventServiceClient.releaseCapacity(eventId);
            } catch (Exception e) {
                log.error("Failed to release capacity after hold failure for event {}: {}", eventId, e.getMessage());
            }
            throw ex;
        }
    }

    // =====================================================
    // CONFIRM BOOKING
    // =====================================================

    @Transactional
    public BookingResponse confirmBooking(
            Long bookingId,
            Long userId) {
        return confirm(bookingId, userId, false);
    }

    /** Confirms after a successful (test) payment; called by PaymentService in the same transaction. */
    @Transactional
    public BookingResponse confirmAfterPayment(Long bookingId, Long userId) {
        return confirm(bookingId, userId, true);
    }

    /** Ticket price of the event; 0 when free or unknown. */
    public java.math.BigDecimal ticketPriceOf(Long eventId) {
        EventResponse event = eventServiceClient.getEvent(eventId);
        java.math.BigDecimal price = event == null ? null : event.getTicketPrice();
        return price == null ? java.math.BigDecimal.ZERO : price;
    }

    private BookingResponse confirm(Long bookingId, Long userId, boolean paid) {

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));

        if (!booking.getUserId().equals(userId)) {
            throw new IllegalArgumentException("You cannot confirm this booking");
        }

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Booking cannot be confirmed (current status: " + booking.getStatus() + ")");
        }

        // Paid events are confirmed only through POST /api/bookings/{id}/pay
        if (!paid && ticketPriceOf(booking.getEventId()).signum() > 0) {
            throw new IllegalStateException("Payment required: this is a paid event. Pay to confirm your seat.");
        }

        Seat seat = seatRepository.findWithLockById(booking.getSeatId())
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found with id: " + booking.getSeatId()));

        // Check hold ownership
        if (seat.getStatus() != SeatStatus.HELD
                || !userId.equals(seat.getHeldByUserId())) {
            throw new IllegalStateException("Seat is not held by this user");
        }

        // Check expiration
        if (seat.getHoldExpiresAt() == null
                || seat.getHoldExpiresAt().isBefore(LocalDateTime.now())) {

            seat.setStatus(SeatStatus.AVAILABLE);
            seat.setHeldByUserId(null);
            seat.setHoldExpiresAt(null);

            booking.setStatus(BookingStatus.EXPIRED);

            seatRepository.save(seat);
            bookingRepository.save(booking);

            try {
                eventServiceClient.releaseCapacity(booking.getEventId());
            } catch (Exception e) {
                log.warn("Failed to release capacity for expired hold on event {}: {}", booking.getEventId(), e.getMessage());
            }

            throw new IllegalStateException("Seat hold has expired");
        }

        // Confirm booking and seat
        seat.setStatus(SeatStatus.BOOKED);
        seat.setHeldByUserId(null);
        seat.setHoldExpiresAt(null);

        booking.setStatus(BookingStatus.CONFIRMED);

        seatRepository.save(seat);
        Booking savedBooking = bookingRepository.save(booking);

        String eventName = getEventNameSafely(booking.getEventId());
        return BookingResponse.fromEntity(savedBooking, seat.getSeatNumber(), eventName);
    }

    // =====================================================
    // CANCEL BOOKING
    // =====================================================

    @Transactional
    public BookingResponse cancelBooking(
            Long bookingId,
            Long userId) {

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));

        if (!booking.getUserId().equals(userId)) {
            throw new IllegalArgumentException("You cannot cancel this booking");
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED
                && booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Booking cannot be cancelled (current status: " + booking.getStatus() + ")");
        }

        // FIX: Fetch the seat associated with this booking (was missing, caused NullPointerException)
        Seat seat = seatRepository.findWithLockById(booking.getSeatId())
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found with id: " + booking.getSeatId()));

        boolean shouldReleaseCapacity = false;

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            seat.setStatus(SeatStatus.AVAILABLE);
            seat.setHeldByUserId(null);
            seat.setHoldExpiresAt(null);
            seatRepository.save(seat);
            shouldReleaseCapacity = true;
        } else if (booking.getStatus() == BookingStatus.PENDING) {
            if (seat.getStatus() == SeatStatus.HELD && userId.equals(seat.getHeldByUserId())) {
                seat.setStatus(SeatStatus.AVAILABLE);
                seat.setHeldByUserId(null);
                seat.setHoldExpiresAt(null);
                seatRepository.save(seat);
                shouldReleaseCapacity = true;
            }
        }

        booking.setStatus(BookingStatus.CANCELLED);
        Booking savedBooking = bookingRepository.save(booking);

        if (shouldReleaseCapacity) {
            try {
                eventServiceClient.releaseCapacity(booking.getEventId());
            } catch (Exception e) {
                log.warn("Failed to release capacity on cancellation for event {}: {}", booking.getEventId(), e.getMessage());
            }
        }

        String eventName = getEventNameSafely(booking.getEventId());
        return BookingResponse.fromEntity(savedBooking, seat.getSeatNumber(), eventName);
    }

    // =====================================================
    // EXPIRE OLD HOLDS (SCHEDULER)
    // =====================================================

    @Transactional
    public void expireHolds() {
        LocalDateTime now = LocalDateTime.now();
        for (Seat candidate : seatRepository.findByStatus(SeatStatus.HELD)) {
            if (candidate.getHoldExpiresAt() != null && candidate.getHoldExpiresAt().isBefore(now)) {
                expireIfStillExpired(candidate.getId(), now);
            }
        }
    }

    // =====================================================
    // GET USER BOOKINGS
    // =====================================================

    @Transactional(readOnly = true)
    public List<BookingResponse> getUserBookings(Long userId) {
        List<Booking> bookings = bookingRepository.findByUserId(userId);
        return bookings.stream().map(booking -> {
            String seatNumber = seatRepository.findById(booking.getSeatId())
                    .map(Seat::getSeatNumber)
                    .orElse(String.valueOf(booking.getSeatId()));
            String eventName = getEventNameSafely(booking.getEventId());
            return BookingResponse.fromEntity(booking, seatNumber, eventName);
        }).collect(Collectors.toList());
    }

    // =====================================================
    // GET ALL BOOKINGS (ADMIN)
    // =====================================================

    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookings() {
        // One event-service call per distinct event, not per booking
        java.util.Map<Long, String> eventNames = new java.util.HashMap<>();
        return bookingRepository.findAll().stream().map(booking -> {
            String seatNumber = seatRepository.findById(booking.getSeatId())
                    .map(Seat::getSeatNumber)
                    .orElse(String.valueOf(booking.getSeatId()));
            String eventName = eventNames.computeIfAbsent(booking.getEventId(), this::getEventNameSafely);
            return BookingResponse.fromEntity(booking, seatNumber, eventName);
        }).collect(Collectors.toList());
    }

    // =====================================================
    // GET BOOKING BY ID
    // =====================================================

    @Transactional(readOnly = true)
    public BookingResponse getBooking(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));

        String seatNumber = seatRepository.findById(booking.getSeatId())
                .map(Seat::getSeatNumber)
                .orElse(String.valueOf(booking.getSeatId()));
        String eventName = getEventNameSafely(booking.getEventId());

        return BookingResponse.fromEntity(booking, seatNumber, eventName);
    }

    // =====================================================
    // CHECK-IN (ticket scanned at the entrance)
    // =====================================================

    /** Marks a confirmed booking as used. Returns false if it was already checked in. */
    @Transactional
    public boolean markCheckedIn(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));
        if (booking.getCheckedInAt() != null) {
            return false;
        }
        booking.setCheckedInAt(LocalDateTime.now());
        bookingRepository.save(booking);
        return true;
    }

    private String getEventNameSafely(Long eventId) {
        try {
            EventResponse event = eventServiceClient.getEvent(eventId);
            if (event != null && event.getName() != null) {
                return event.getName();
            }
        } catch (Exception e) {
            log.warn("Could not fetch event name for eventId {}: {}", eventId, e.getMessage());
        }
        return "Event #" + eventId;
    }
}
