package com.stageflow.bookingservice.service;

import com.stageflow.bookingservice.client.EventServiceClient;
import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.dto.EventResponse;
import com.stageflow.bookingservice.dto.SeatResponse;
import com.stageflow.bookingservice.entity.Booking;
import com.stageflow.bookingservice.entity.BookingStatus;
import com.stageflow.bookingservice.entity.Seat;
import com.stageflow.bookingservice.entity.SeatStatus;
import com.stageflow.bookingservice.repository.BookingRepository;
import com.stageflow.bookingservice.repository.SeatRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private SeatRepository seatRepository;

    @Mock
    private EventServiceClient eventServiceClient;

    @InjectMocks
    private BookingService bookingService;

    private static EventResponse eventWithCapacity(int capacity) {
        EventResponse event = new EventResponse();
        event.setCapacity(capacity);
        event.setName("Auto Seat Event");
        return event;
    }

    private static Seat seat(long id, Long eventId, String label, SeatStatus status) {
        Seat s = new Seat();
        org.springframework.test.util.ReflectionTestUtils.setField(s, "id", id);
        s.setEventId(eventId);
        s.setSeatNumber(label);
        s.setStatus(status);
        return s;
    }

    @Test
    void seatLabel_TenPerRow_ThenDoubleLetterRows() {
        assertEquals("A1", BookingService.seatLabel(0));
        assertEquals("A10", BookingService.seatLabel(9));
        assertEquals("B1", BookingService.seatLabel(10));
        assertEquals("Z10", BookingService.seatLabel(259));
        assertEquals("AA1", BookingService.seatLabel(260));
    }

    @Test
    void getSeatsByEvent_NewEvent_CreatesSeatsAutomaticallyFromCapacity() {
        Long eventId = 99L;
        when(eventServiceClient.getEvent(eventId)).thenReturn(eventWithCapacity(12));
        when(seatRepository.findByEventIdOrderByIdAsc(eventId))
                .thenReturn(Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        bookingService.getSeatsByEvent(eventId);

        verify(seatRepository).lockEventSeats(eventId);
        // All seats created in one INSERT statement
        verify(seatRepository).insertAvailableSeats(eventId, "A1,A2,A3,A4,A5,A6,A7,A8,A9,A10,B1,B2");
    }

    @Test
    void getSeatsByEvent_SeatsAlreadyMatchCapacity_CreatesNothing() {
        Long eventId = 5L;
        List<Seat> existing = List.of(seat(1, eventId, "A1", SeatStatus.AVAILABLE), seat(2, eventId, "A2", SeatStatus.BOOKED));
        when(eventServiceClient.getEvent(eventId)).thenReturn(eventWithCapacity(2));
        when(seatRepository.findByEventIdOrderByIdAsc(eventId)).thenReturn(existing);

        assertEquals(2, bookingService.getSeatsByEvent(eventId).size());
        verify(seatRepository, never()).lockEventSeats(anyLong());
        verify(seatRepository, never()).insertAvailableSeats(anyLong(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getSeatsByEvent_CapacityLowered_RemovesOnlyFreeSeatsFromTheBack() {
        Long eventId = 6L;
        Seat a1 = seat(1, eventId, "A1", SeatStatus.AVAILABLE);
        Seat a2 = seat(2, eventId, "A2", SeatStatus.AVAILABLE);
        Seat a3 = seat(3, eventId, "A3", SeatStatus.BOOKED);  // last seat is booked: must stay
        List<Seat> existing = List.of(a1, a2, a3);
        when(eventServiceClient.getEvent(eventId)).thenReturn(eventWithCapacity(2));
        when(seatRepository.findByEventIdOrderByIdAsc(eventId)).thenReturn(existing, existing, List.of(a1, a3));

        bookingService.getSeatsByEvent(eventId);

        org.mockito.ArgumentCaptor<List<Seat>> captor = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(seatRepository).deleteAllInBatch(captor.capture());
        assertEquals(List.of(a2), captor.getValue());
    }

    @Test
    void getSeatsByEvent_EventDeleted_ReturnsEmptyList() {
        when(eventServiceClient.getEvent(7L)).thenThrow(org.mockito.Mockito.mock(feign.FeignException.NotFound.class));

        assertTrue(bookingService.getSeatsByEvent(7L).isEmpty());
    }

    /**
     * Critical regression test: cancelBooking must fetch the seat from the repository
     * before using it. Previously, 'seat' was used without being loaded → NullPointerException.
     */
    @Test
    void cancelBooking_ConfirmedStatus_FetchesSeatAndReleasesCapacity() {
        Long bookingId = 1L;
        Long userId = 10L;
        Long seatId = 5L;
        Long eventId = 2L;

        // Build a CONFIRMED booking
        Booking booking = new Booking();
        booking.setEventId(eventId);
        booking.setUserId(userId);
        booking.setSeatId(seatId);
        booking.setStatus(BookingStatus.CONFIRMED);

        // Build a BOOKED seat (seat was BOOKED for confirmed booking)
        Seat seat = new Seat();
        seat.setEventId(eventId);
        seat.setSeatNumber("A1");
        seat.setStatus(SeatStatus.BOOKED);

        EventResponse eventResponse = new EventResponse();
        eventResponse.setName("Test Event");

        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(seatRepository.findWithLockById(seatId)).thenReturn(Optional.of(seat));
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(eventServiceClient.getEvent(eventId)).thenReturn(eventResponse);

        BookingResponse result = bookingService.cancelBooking(bookingId, userId);

        assertNotNull(result);
        // Seat must have been fetched
        verify(seatRepository).findWithLockById(seatId);
        // Seat status must be AVAILABLE after cancel
        assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
        // Capacity must be released
        verify(eventServiceClient).releaseCapacity(eventId);
        // Booking saved as CANCELLED
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
    }

    /**
     * Cancel a PENDING booking (hold phase): seat must be freed if held by the same user.
     */
    @Test
    void cancelBooking_PendingStatusHeldBySameUser_FreesSeatAndReleasesCapacity() {
        Long bookingId = 2L;
        Long userId = 20L;
        Long seatId = 7L;
        Long eventId = 3L;

        Booking booking = new Booking();
        booking.setEventId(eventId);
        booking.setUserId(userId);
        booking.setSeatId(seatId);
        booking.setStatus(BookingStatus.PENDING);

        Seat seat = new Seat();
        seat.setEventId(eventId);
        seat.setSeatNumber("B2");
        seat.setStatus(SeatStatus.HELD);
        seat.setHeldByUserId(userId);
        seat.setHoldExpiresAt(LocalDateTime.now().plusMinutes(3));

        EventResponse eventResponse = new EventResponse();
        eventResponse.setName("Test Event");

        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(seatRepository.findWithLockById(seatId)).thenReturn(Optional.of(seat));
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(eventServiceClient.getEvent(eventId)).thenReturn(eventResponse);

        BookingResponse result = bookingService.cancelBooking(bookingId, userId);

        assertNotNull(result);
        verify(seatRepository).findWithLockById(seatId);
        assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
        assertNull(seat.getHeldByUserId());
        verify(eventServiceClient).releaseCapacity(eventId);
    }

    /**
     * Attempt to cancel a booking owned by a different user → IllegalArgumentException.
     */
    @Test
    void cancelBooking_DifferentUser_ThrowsIllegalArgumentException() {
        Long bookingId = 3L;
        Long ownerId = 100L;
        Long otherUserId = 200L;

        Booking booking = new Booking();
        booking.setUserId(ownerId);
        booking.setStatus(BookingStatus.CONFIRMED);

        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        assertThrows(IllegalArgumentException.class,
                () -> bookingService.cancelBooking(bookingId, otherUserId));

        verify(seatRepository, never()).findWithLockById(anyLong());
        verify(eventServiceClient, never()).releaseCapacity(anyLong());
    }

    private static Seat expiredHeldSeat(Long id, Long eventId) {
        Seat seat = new Seat();
        org.springframework.test.util.ReflectionTestUtils.setField(seat, "id", id);
        seat.setEventId(eventId);
        seat.setSeatNumber("A1");
        seat.setStatus(SeatStatus.HELD);
        seat.setHeldByUserId(100L);
        seat.setHoldExpiresAt(java.time.LocalDateTime.now().minusMinutes(1));
        return seat;
    }

    @Test
    void expireHolds_ExpiredSeat_ReleasesCapacityOnce() {
        Seat listed = expiredHeldSeat(1L, 10L);
        Seat locked = expiredHeldSeat(1L, 10L);
        when(seatRepository.findByStatus(SeatStatus.HELD)).thenReturn(java.util.List.of(listed));
        when(seatRepository.findWithLockById(1L)).thenReturn(Optional.of(locked));
        when(bookingRepository.findBySeatIdAndStatus(1L, BookingStatus.PENDING)).thenReturn(Optional.empty());

        bookingService.expireHolds();

        assertEquals(SeatStatus.AVAILABLE, locked.getStatus());
        verify(eventServiceClient, times(1)).releaseCapacity(10L);
    }

    @Test
    void expireHolds_SeatAlreadyExpiredByAnotherInstance_DoesNotReleaseAgain() {
        // The unlocked list still says HELD, but by the time we hold the row lock
        // another booking-service instance has already freed the seat.
        Seat listed = expiredHeldSeat(1L, 10L);
        Seat locked = expiredHeldSeat(1L, 10L);
        locked.setStatus(SeatStatus.AVAILABLE);
        locked.setHoldExpiresAt(null);
        when(seatRepository.findByStatus(SeatStatus.HELD)).thenReturn(java.util.List.of(listed));
        when(seatRepository.findWithLockById(1L)).thenReturn(Optional.of(locked));

        bookingService.expireHolds();

        verify(eventServiceClient, never()).releaseCapacity(anyLong());
        verify(seatRepository, never()).save(any(Seat.class));
    }

    @Test
    void confirmBooking_PaidEvent_RequiresPayment() {
        Booking booking = new Booking();
        booking.setUserId(5L);
        booking.setEventId(10L);
        booking.setSeatId(1L);
        booking.setStatus(BookingStatus.PENDING);
        EventResponse paid = new EventResponse();
        paid.setTicketPrice(new java.math.BigDecimal("199"));
        when(bookingRepository.findById(3L)).thenReturn(Optional.of(booking));
        when(eventServiceClient.getEvent(10L)).thenReturn(paid);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> bookingService.confirmBooking(3L, 5L));
        assertTrue(ex.getMessage().startsWith("Payment required"));
        verify(seatRepository, never()).findWithLockById(anyLong());
    }
}
