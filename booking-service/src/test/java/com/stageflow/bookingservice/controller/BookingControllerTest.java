package com.stageflow.bookingservice.controller;

import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.entity.BookingStatus;
import com.stageflow.bookingservice.exception.GlobalExceptionHandler;
import com.stageflow.bookingservice.exception.ResourceNotFoundException;
import com.stageflow.bookingservice.service.BookingService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookingControllerTest {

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

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        var owner = new com.stageflow.bookingservice.security.AuthenticatedUser(100L, "owner@stageflow.com", "USER");
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(owner, null, java.util.List.of()));
        mockMvc = MockMvcBuilders.standaloneSetup(bookingController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @org.junit.jupiter.api.AfterEach
    void clearContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void getBooking_WhenFound_Returns200OK() throws Exception {
        BookingResponse mockResponse = new BookingResponse(
                1L, 10L, 100L, 5L, "A1", "Concert Night",
                BookingStatus.CONFIRMED, LocalDateTime.now(), LocalDateTime.now()
        );

        when(bookingService.getBooking(1L)).thenReturn(mockResponse);

        mockMvc.perform(get("/api/bookings/1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.seatNumber").value("A1"))
                .andExpect(jsonPath("$.eventName").value("Concert Night"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void getBooking_WhenNotFound_Returns404NotFound() throws Exception {
        when(bookingService.getBooking(anyLong()))
                .thenThrow(new ResourceNotFoundException("Booking not found with id: 9999"));

        mockMvc.perform(get("/api/bookings/9999")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Booking not found with id: 9999"));
    }
}
