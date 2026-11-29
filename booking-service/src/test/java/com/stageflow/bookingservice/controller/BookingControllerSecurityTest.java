package com.stageflow.bookingservice.controller;

import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.dto.SeatResponse;
import com.stageflow.bookingservice.entity.BookingStatus;
import com.stageflow.bookingservice.entity.SeatStatus;
import com.stageflow.bookingservice.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.anyLong;

@ExtendWith(MockitoExtension.class)
class BookingControllerSecurityTest {

    @Mock
    private BookingService bookingService;

    @org.mockito.Spy
    private com.stageflow.bookingservice.service.TicketService ticketService =
            new com.stageflow.bookingservice.service.TicketService("test-ticket-secret");

    @org.mockito.Mock
    private com.stageflow.bookingservice.service.PaymentService paymentService;

    @InjectMocks
    private BookingController bookingController;

    private SeatResponse sampleSeat;
    private BookingResponse sampleBooking;

    private static void loginAs(Long id, String role) {
        var user = new com.stageflow.bookingservice.security.AuthenticatedUser(id, "u" + id + "@stageflow.com", role);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    @org.junit.jupiter.api.AfterEach
    void clearContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @BeforeEach
    void setUp() {
        loginAs(5L, "USER");
        sampleSeat = new SeatResponse(1L, 10L, "A1", SeatStatus.AVAILABLE);
        sampleBooking = new BookingResponse(
                1L, 10L, 5L, 1L, "A1", "Test Event",
                BookingStatus.PENDING, LocalDateTime.now(), LocalDateTime.now()
        );
    }

    @Test
    void generateSeats_HasPreAuthorizeAdminAnnotation() throws NoSuchMethodException {
        Method method = BookingController.class.getMethod("generateSeats", Long.class);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);

        assertNotNull(preAuthorize, "generateSeats must have @PreAuthorize annotation");
        assertEquals("hasRole('ADMIN')", preAuthorize.value(), "@PreAuthorize value must be hasRole('ADMIN')");
    }

    @Test
    void getSeatsByEvent_DoesNotHavePreAuthorizeAdmin_AllowsUserAccess() throws NoSuchMethodException {
        Method method = BookingController.class.getMethod("getSeatsByEvent", Long.class);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);

        assertNull(preAuthorize, "getSeatsByEvent must not be restricted to ADMIN only");
    }

    @Test
    void getSeatsByEvent_ReturnsSeatList() {
        when(bookingService.getSeatsByEvent(10L)).thenReturn(List.of(sampleSeat));

        ResponseEntity<List<SeatResponse>> response = bookingController.getSeatsByEvent(10L);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("A1", response.getBody().get(0).getSeatNumber());
    }

    @Test
    void generateSeats_WhenAdminCalls_ReturnsCreatedSeats() {
        when(bookingService.generateSeats(10L)).thenReturn(List.of(sampleSeat));

        ResponseEntity<List<SeatResponse>> response = bookingController.generateSeats(10L);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        verify(bookingService).generateSeats(10L);
    }

    @Test
    void holdSeat_WhenCalled_ReturnsCreatedBooking() {
        when(bookingService.holdSeat(10L, 1L, 5L)).thenReturn(sampleBooking);

        ResponseEntity<BookingResponse> response = bookingController.holdSeat(10L, 1L);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(BookingStatus.PENDING, response.getBody().getStatus());
        verify(bookingService).holdSeat(10L, 1L, 5L);
    }

    @Test
    void confirmBooking_WhenCalled_ReturnsConfirmedBooking() {
        sampleBooking.setStatus(BookingStatus.CONFIRMED);
        when(bookingService.confirmBooking(1L, 5L)).thenReturn(sampleBooking);

        ResponseEntity<BookingResponse> response = bookingController.confirmBooking(1L);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(BookingStatus.CONFIRMED, response.getBody().getStatus());
        verify(bookingService).confirmBooking(1L, 5L);
    }

    @Test
    void cancelBooking_WhenCalled_ReturnsCancelledBooking() {
        sampleBooking.setStatus(BookingStatus.CANCELLED);
        when(bookingService.cancelBooking(1L, 5L)).thenReturn(sampleBooking);

        ResponseEntity<BookingResponse> response = bookingController.cancelBooking(1L);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(BookingStatus.CANCELLED, response.getBody().getStatus());
        verify(bookingService).cancelBooking(1L, 5L);
    }

    @Test
    void getUserBookings_WhenCalled_ReturnsUserBookings() {
        when(bookingService.getUserBookings(5L)).thenReturn(List.of(sampleBooking));

        ResponseEntity<List<BookingResponse>> response = bookingController.getUserBookings(5L);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().size());
        verify(bookingService).getUserBookings(5L);
    }

    @Test
    void getUserBookings_ForAnotherUser_IsDenied() {
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> bookingController.getUserBookings(6L));
        verify(bookingService, never()).getUserBookings(6L);
    }

    @Test
    void getUserBookings_AdminCanViewAnyUser() {
        loginAs(1L, "ADMIN");
        when(bookingService.getUserBookings(6L)).thenReturn(List.of());

        assertEquals(HttpStatus.OK, bookingController.getUserBookings(6L).getStatusCode());
    }

    @Test
    void getBooking_OwnedByAnotherUser_IsDenied() {
        sampleBooking.setUserId(6L);
        when(bookingService.getBooking(1L)).thenReturn(sampleBooking);

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> bookingController.getBooking(1L));
    }

    @Test
    void getMyBookings_UsesIdFromToken() {
        when(bookingService.getUserBookings(5L)).thenReturn(List.of(sampleBooking));

        assertEquals(1, bookingController.getMyBookings().getBody().size());
        verify(bookingService).getUserBookings(5L);
    }

    @Test
    void getAllBookings_HasPreAuthorizeAdminAnnotation() throws NoSuchMethodException {
        PreAuthorize preAuthorize = BookingController.class.getMethod("getAllBookings").getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("hasRole('ADMIN')", preAuthorize.value());
    }

    // ---------- QR ticket ----------

    private BookingResponse confirmed(Long id, Long userId) {
        return new BookingResponse(id, 10L, userId, 1L, "A1", "Test Event",
                BookingStatus.CONFIRMED, LocalDateTime.now(), LocalDateTime.now());
    }

    @Test
    void confirmBooking_ResponseCarriesSignedTicket() {
        when(bookingService.confirmBooking(1L, 5L)).thenReturn(confirmed(1L, 5L));

        String ticket = bookingController.confirmBooking(1L).getBody().getTicketCode();

        assertNotNull(ticket);
        assertTrue(ticket.startsWith("STAGEFLOW-TICKET:1:"));
    }

    @Test
    void pendingBooking_HasNoTicket() {
        when(bookingService.getBooking(1L)).thenReturn(sampleBooking); // PENDING, user 5
        assertNull(bookingController.getBooking(1L).getBody().getTicketCode());
    }

    @Test
    void checkIn_HasPreAuthorizeAdminAnnotation() throws NoSuchMethodException {
        PreAuthorize preAuthorize = BookingController.class.getMethod("checkIn", java.util.Map.class).getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("hasRole('ADMIN')", preAuthorize.value());
    }

    @Test
    void checkIn_ValidTicket_FirstScanAdmits_SecondScanRejected() {
        BookingResponse booking = confirmed(1L, 5L);
        String ticket = ticketService.ticketFor(booking);
        when(bookingService.getBooking(1L)).thenReturn(booking);
        when(bookingService.markCheckedIn(1L)).thenReturn(true, false);

        var first = bookingController.checkIn(java.util.Map.of("ticket", ticket)).getBody();
        assertEquals("ADMITTED", first.getResult());
        assertTrue(first.isAdmit());

        var second = bookingController.checkIn(java.util.Map.of("ticket", ticket)).getBody();
        assertEquals("ALREADY_CHECKED_IN", second.getResult());
        assertFalse(second.isAdmit());
    }

    @Test
    void checkIn_TamperedTicket_IsInvalid() {
        BookingResponse booking = confirmed(1L, 5L);
        String ticket = ticketService.ticketFor(booking);
        // Same signature, but pretend it is booking 2
        String forged = ticket.replace("STAGEFLOW-TICKET:1:", "STAGEFLOW-TICKET:2:");
        when(bookingService.getBooking(2L)).thenReturn(confirmed(2L, 6L));

        var result = bookingController.checkIn(java.util.Map.of("ticket", forged)).getBody();
        assertEquals("INVALID", result.getResult());
        verify(bookingService, never()).markCheckedIn(anyLong());
    }

    @Test
    void checkIn_CancelledBooking_IsNotAdmitted() {
        BookingResponse booking = confirmed(1L, 5L);
        String ticket = ticketService.ticketFor(booking);
        booking.setStatus(BookingStatus.CANCELLED);
        when(bookingService.getBooking(1L)).thenReturn(booking);

        var result = bookingController.checkIn(java.util.Map.of("ticket", ticket)).getBody();
        assertEquals("NOT_CONFIRMED", result.getResult());
        assertFalse(result.isAdmit());
    }

    @Test
    void checkIn_NotAStageFlowTicket_IsInvalid() {
        assertEquals("INVALID", bookingController.checkIn(java.util.Map.of("ticket", "hello")).getBody().getResult());
    }
}
