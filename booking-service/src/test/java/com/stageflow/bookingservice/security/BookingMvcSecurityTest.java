package com.stageflow.bookingservice.security;

import com.stageflow.bookingservice.controller.BookingController;
import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.dto.SeatResponse;
import com.stageflow.bookingservice.entity.BookingStatus;
import com.stageflow.bookingservice.entity.SeatStatus;
import com.stageflow.bookingservice.exception.GlobalExceptionHandler;
import com.stageflow.bookingservice.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class BookingMvcSecurityTest {

    private MockMvc mockMvc;

    @Mock
    private BookingService bookingService;

    @org.mockito.Spy
    private com.stageflow.bookingservice.service.TicketService ticketService =
            new com.stageflow.bookingservice.service.TicketService("test-ticket-secret");

    @org.mockito.Mock
    private com.stageflow.bookingservice.service.PaymentService paymentService;

    @InjectMocks
    private BookingController bookingController;

    private JwtService jwtService;
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private String userToken;
    private String adminToken;

    // Standalone MockMvc has no Spring Security filter chain to clear the context after
    // each request (the real app does), so clear it here to keep tests independent.
    @org.junit.jupiter.api.AfterEach
    void clearContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @BeforeEach
    void setUp() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        jwtService = new JwtService("StageFlowJwtSecretKeyForCollegeProject2026SecureAuthentication123456789");
        jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtService);

        mockMvc = MockMvcBuilders.standaloneSetup(bookingController)
                .addFilters(jwtAuthenticationFilter)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        userToken = "Bearer " + jwtService.generateToken("user@stageflow.com", "USER", 5L, 3600000);
        adminToken = "Bearer " + jwtService.generateToken("admin@stageflow.com", "ADMIN", 1L, 3600000);
    }

    @Test
    void getSeatsByEvent_WithUserToken_Returns200() throws Exception {
        SeatResponse seat = new SeatResponse(1L, 10L, "A1", SeatStatus.AVAILABLE);
        when(bookingService.getSeatsByEvent(10L)).thenReturn(List.of(seat));

        mockMvc.perform(get("/api/bookings/seats/event/10")
                        .header("Authorization", userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].seatNumber").value("A1"));
    }

    @Test
    void getSeatsByEvent_WithAdminToken_Returns200() throws Exception {
        when(bookingService.getSeatsByEvent(10L)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/bookings/seats/event/10")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void generateSeats_WithAdminToken_Returns201Created() throws Exception {
        SeatResponse seat = new SeatResponse(1L, 10L, "A1", SeatStatus.AVAILABLE);
        when(bookingService.generateSeats(10L)).thenReturn(List.of(seat));

        mockMvc.perform(post("/api/bookings/seats/generate/10")
                        .header("Authorization", adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].seatNumber").value("A1"));
    }

    @Test
    void holdSeat_WithUserToken_Returns201Created() throws Exception {
        BookingResponse booking = new BookingResponse(
                1L, 10L, 5L, 1L, "A1", "Test Event",
                BookingStatus.PENDING, LocalDateTime.now(), LocalDateTime.now()
        );
        when(bookingService.holdSeat(10L, 1L, 5L)).thenReturn(booking);

        mockMvc.perform(post("/api/bookings/hold")
                        .param("eventId", "10")
                        .param("seatId", "1")
                        .header("Authorization", userToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void confirmBooking_WithUserToken_Returns200Ok() throws Exception {
        BookingResponse booking = new BookingResponse(
                1L, 10L, 5L, 1L, "A1", "Test Event",
                BookingStatus.CONFIRMED, LocalDateTime.now(), LocalDateTime.now()
        );
        when(bookingService.confirmBooking(1L, 5L)).thenReturn(booking);

        mockMvc.perform(post("/api/bookings/1/confirm")
                        .header("Authorization", userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void cancelBooking_WithUserToken_Returns200Ok() throws Exception {
        BookingResponse booking = new BookingResponse(
                1L, 10L, 5L, 1L, "A1", "Test Event",
                BookingStatus.CANCELLED, LocalDateTime.now(), LocalDateTime.now()
        );
        when(bookingService.cancelBooking(1L, 5L)).thenReturn(booking);

        mockMvc.perform(post("/api/bookings/1/cancel")
                        .header("Authorization", userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void getUserBookings_WithUserToken_Returns200Ok() throws Exception {
        when(bookingService.getUserBookings(5L)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/bookings/user/5")
                        .header("Authorization", userToken))
                .andExpect(status().isOk());
    }

    @Test
    void holdSeat_IgnoresUserIdInUrl_UsesIdFromToken() throws Exception {
        BookingResponse booking = new BookingResponse(
                1L, 10L, 5L, 1L, "A1", "Test Event",
                BookingStatus.PENDING, LocalDateTime.now(), LocalDateTime.now()
        );
        when(bookingService.holdSeat(10L, 1L, 5L)).thenReturn(booking);

        // Trying to act as user 99 has no effect: the token says user 5
        mockMvc.perform(post("/api/bookings/hold")
                        .param("eventId", "10")
                        .param("seatId", "1")
                        .param("userId", "99")
                        .header("Authorization", userToken))
                .andExpect(status().isCreated());

        org.mockito.Mockito.verify(bookingService).holdSeat(10L, 1L, 5L);
    }

    @Test
    void getUserBookings_ForAnotherUser_Returns403() throws Exception {
        mockMvc.perform(get("/api/bookings/user/6")
                        .header("Authorization", userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void getUserBookings_AdminForAnyUser_Returns200() throws Exception {
        when(bookingService.getUserBookings(6L)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/bookings/user/6")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void getMyBookings_WithoutToken_Returns401() throws Exception {
        mockMvc.perform(get("/api/bookings/my"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenWithoutUserIdClaim_Returns401() throws Exception {
        String legacyToken = "Bearer " + jwtService.generateToken("user@stageflow.com", "USER", 3600000);

        mockMvc.perform(get("/api/bookings/my")
                        .header("Authorization", legacyToken))
                .andExpect(status().isUnauthorized());
    }
}
