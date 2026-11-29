package com.stageflow.bookingservice.service;

import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.dto.PaymentRequest;
import com.stageflow.bookingservice.dto.PaymentResult;
import com.stageflow.bookingservice.entity.Booking;
import com.stageflow.bookingservice.entity.BookingStatus;
import com.stageflow.bookingservice.entity.Payment;
import com.stageflow.bookingservice.repository.BookingRepository;
import com.stageflow.bookingservice.repository.PaymentRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BookingService bookingService;

    @InjectMocks
    private PaymentService paymentService;

    private Booking booking;
    private final String futureExpiry = String.format("%02d/%02d", 12, (YearMonth.now().getYear() + 3) % 100);

    @BeforeEach
    void setUp() {
        booking = new Booking();
        org.springframework.test.util.ReflectionTestUtils.setField(booking, "id", 7L);
        booking.setUserId(5L);
        booking.setEventId(10L);
        booking.setSeatId(1L);
        booking.setStatus(BookingStatus.PENDING);
    }

    private PaymentRequest card(String number) {
        PaymentRequest r = new PaymentRequest();
        r.setMethod("CARD");
        r.setCardNumber(number);
        r.setExpiry(futureExpiry);
        r.setCvc("123");
        r.setCardholder("Test User");
        return r;
    }

    private void paidEvent() {
        when(bookingRepository.findById(7L)).thenReturn(Optional.of(booking));
        when(bookingService.ticketPriceOf(10L)).thenReturn(new BigDecimal("199.00"));
    }

    @Test
    void successfulCard_SavesPaymentAndConfirmsBooking() {
        paidEvent();
        BookingResponse confirmed = new BookingResponse(7L, 10L, 5L, 1L, "A1", "Fest", BookingStatus.CONFIRMED, LocalDateTime.now(), LocalDateTime.now());
        when(bookingService.confirmAfterPayment(7L, 5L)).thenReturn(confirmed);

        PaymentResult r = paymentService.pay(7L, 5L, card("4242 4242 4242 4242"));

        assertTrue(r.success());
        assertEquals(new BigDecimal("199.00"), r.amount());
        assertEquals("Visa •••• 4242", r.method());
        assertTrue(r.reference().matches("PAY-\\d{6}-[A-Z2-9]{6}"));
        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(saved.capture());
        assertEquals(Payment.Status.SUCCESS, saved.getValue().getStatus());
        assertEquals("4242", saved.getValue().getCardLast4());
        verify(bookingService).confirmAfterPayment(7L, 5L);
    }

    @Test
    void declinedTestCard_RecordsFailure_DoesNotConfirm() {
        paidEvent();

        PaymentResult r = paymentService.pay(7L, 5L, card("4000 0000 0000 0002"));

        assertFalse(r.success());
        assertTrue(r.message().contains("declined"));
        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(saved.capture());
        assertEquals(Payment.Status.FAILED, saved.getValue().getStatus());
        verify(bookingService, never()).confirmAfterPayment(anyLong(), anyLong());
    }

    @Test
    void insufficientFundsTestCard_IsDeclined() {
        paidEvent();
        assertTrue(paymentService.pay(7L, 5L, card("4000000000009995")).message().contains("Insufficient"));
    }

    @Test
    void invalidCardNumber_IsRejectedBeforeCharging() {
        paidEvent();
        assertThrows(IllegalArgumentException.class, () -> paymentService.pay(7L, 5L, card("4242 4242 4242 4241")));
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void expiredCard_IsRejected() {
        paidEvent();
        PaymentRequest r = card("4242424242424242");
        r.setExpiry("01/20");
        assertThrows(IllegalArgumentException.class, () -> paymentService.pay(7L, 5L, r));
    }

    @Test
    void upiFailureId_IsDeclined_SuccessId_Works() {
        paidEvent();
        PaymentRequest fail = new PaymentRequest();
        fail.setMethod("UPI");
        fail.setUpiId("failure@upi");
        assertFalse(paymentService.pay(7L, 5L, fail).success());

        when(bookingService.confirmAfterPayment(7L, 5L)).thenReturn(
                new BookingResponse(7L, 10L, 5L, 1L, "A1", "Fest", BookingStatus.CONFIRMED, LocalDateTime.now(), LocalDateTime.now()));
        PaymentRequest ok = new PaymentRequest();
        ok.setMethod("UPI");
        ok.setUpiId("success@upi");
        PaymentResult r = paymentService.pay(7L, 5L, ok);
        assertTrue(r.success());
        assertEquals("UPI success@upi", r.method());
    }

    @Test
    void freeEvent_CannotBePaid() {
        when(bookingRepository.findById(7L)).thenReturn(Optional.of(booking));
        when(bookingService.ticketPriceOf(10L)).thenReturn(BigDecimal.ZERO);
        assertThrows(IllegalStateException.class, () -> paymentService.pay(7L, 5L, card("4242424242424242")));
    }

    @Test
    void someoneElsesBooking_CannotBePaid() {
        when(bookingRepository.findById(7L)).thenReturn(Optional.of(booking));
        assertThrows(IllegalArgumentException.class, () -> paymentService.pay(7L, 99L, card("4242424242424242")));
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void refundIfPaid_MarksSuccessfulPaymentRefunded() {
        Payment p = new Payment();
        p.setStatus(Payment.Status.SUCCESS);
        when(paymentRepository.findFirstByBookingIdAndStatusInOrderByIdDesc(eq(7L), anyCollection())).thenReturn(Optional.of(p));

        paymentService.refundIfPaid(7L);

        assertEquals(Payment.Status.REFUNDED, p.getStatus());
        assertNotNull(p.getRefundedAt());
    }

    @Test
    void helpers_LuhnBrandAndExpiry() {
        assertTrue(PaymentService.luhn("4242424242424242"));
        assertFalse(PaymentService.luhn("4242424242424241"));
        assertEquals("Visa", PaymentService.brandOf("4242424242424242"));
        assertEquals("Mastercard", PaymentService.brandOf("5555555555554444"));
        assertFalse(PaymentService.isFutureExpiry("13/30"));
        assertFalse(PaymentService.isFutureExpiry("01/20"));
        assertTrue(PaymentService.isFutureExpiry(futureExpiry));
    }

    @Test
    void attachAll_AddsPaymentSummaryToMatchingBookings() {
        Payment p = new Payment();
        p.setBookingId(7L);
        p.setAmount(new BigDecimal("199.00"));
        p.setStatus(Payment.Status.SUCCESS);
        p.setMethod(Payment.Method.UPI);
        p.setUpiId("success@upi");
        p.setReference("PAY-TEST");
        org.springframework.test.util.ReflectionTestUtils.setField(p, "id", 1L);
        when(paymentRepository.findByBookingIdInAndStatusIn(anyCollection(), anyCollection())).thenReturn(List.of(p));
        BookingResponse paid = new BookingResponse(7L, 10L, 5L, 1L, "A1", "Fest", BookingStatus.CONFIRMED, null, null);
        BookingResponse free = new BookingResponse(8L, 11L, 5L, 2L, "A2", "Free", BookingStatus.CONFIRMED, null, null);

        paymentService.attachAll(List.of(paid, free));

        assertEquals(new BigDecimal("199.00"), paid.getAmountPaid());
        assertEquals("PAY-TEST", paid.getPaymentReference());
        assertNull(free.getAmountPaid());
    }
}
