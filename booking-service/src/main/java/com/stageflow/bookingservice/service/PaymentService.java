package com.stageflow.bookingservice.service;

import com.stageflow.bookingservice.dto.BookingResponse;
import com.stageflow.bookingservice.dto.PaymentRequest;
import com.stageflow.bookingservice.dto.PaymentResult;
import com.stageflow.bookingservice.entity.Booking;
import com.stageflow.bookingservice.entity.BookingStatus;
import com.stageflow.bookingservice.entity.Payment;
import com.stageflow.bookingservice.exception.ResourceNotFoundException;
import com.stageflow.bookingservice.repository.BookingRepository;
import com.stageflow.bookingservice.repository.PaymentRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * TEST-MODE payment gateway. Nothing is charged; outcomes are decided by test values:
 *
 *   Card 4242 4242 4242 4242 (any future expiry, any 3-digit CVC) -> success
 *   Card 4000 0000 0000 0002                                      -> declined
 *   Card 4000 0000 0000 9995                                      -> insufficient funds
 *   Any other valid card number (passes the Luhn check)           -> success
 *   UPI  success@upi (or any valid UPI id)                        -> success
 *   UPI  failure@upi                                              -> failed
 *
 * Only the card brand and last 4 digits are kept. The full number and CVC are never stored or logged.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final Pattern UPI = Pattern.compile("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z]{2,32}$");
    private static final List<Payment.Status> PAID = List.of(Payment.Status.SUCCESS, Payment.Status.REFUNDED);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    public PaymentService(PaymentRepository paymentRepository, BookingRepository bookingRepository, BookingService bookingService) {
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.bookingService = bookingService;
    }

    /**
     * Pays for a held (PENDING) booking and confirms it. A declined payment is recorded as FAILED
     * and the seat stays held, so the user can try again before the hold expires.
     */
    @Transactional
    public PaymentResult pay(Long bookingId, Long userId, PaymentRequest req) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));
        if (!booking.getUserId().equals(userId)) {
            throw new IllegalArgumentException("You can only pay for your own booking");
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("This booking can't be paid (status: " + booking.getStatus() + ")");
        }

        BigDecimal amount = bookingService.ticketPriceOf(booking.getEventId());
        if (amount.signum() <= 0) {
            throw new IllegalStateException("This event is free. Confirm the booking instead of paying.");
        }
        if (req == null || req.getMethod() == null) {
            throw new IllegalArgumentException("Choose CARD or UPI");
        }

        Payment payment = new Payment();
        payment.setBookingId(bookingId);
        payment.setUserId(userId);
        payment.setEventId(booking.getEventId());
        payment.setAmount(amount);
        payment.setReference(newReference());

        String declineReason = switch (req.getMethod().trim().toUpperCase(Locale.ROOT)) {
            case "CARD" -> chargeCard(req, payment);
            case "UPI" -> chargeUpi(req, payment);
            default -> throw new IllegalArgumentException("Payment method must be CARD or UPI");
        };

        if (declineReason != null) {
            payment.setStatus(Payment.Status.FAILED);
            payment.setFailureReason(declineReason);
            paymentRepository.save(payment);
            log.info("Test payment {} for booking {} declined: {}", payment.getReference(), bookingId, declineReason);
            return new PaymentResult(false, declineReason, payment.getReference(), amount, "INR", payment.describeMethod(), null);
        }

        payment.setStatus(Payment.Status.SUCCESS);
        paymentRepository.save(payment);
        // If the hold has expired this throws and the whole transaction (payment included) rolls back
        BookingResponse confirmed = bookingService.confirmAfterPayment(bookingId, userId);
        attach(confirmed);
        log.info("Test payment {} for booking {} succeeded ({} INR)", payment.getReference(), bookingId, amount);
        return new PaymentResult(true, "Payment successful", payment.getReference(), amount, "INR", payment.describeMethod(), confirmed);
    }

    /** After a cancellation: mark the booking's payment as refunded (test mode, nothing moves). */
    @Transactional
    public void refundIfPaid(Long bookingId) {
        paymentRepository.findFirstByBookingIdAndStatusInOrderByIdDesc(bookingId, List.of(Payment.Status.SUCCESS))
                .ifPresent(p -> {
                    p.setStatus(Payment.Status.REFUNDED);
                    p.setRefundedAt(LocalDateTime.now());
                    paymentRepository.save(p);
                });
    }

    /** Adds the payment summary to a booking response (no-op for unpaid / free bookings). */
    public void attach(BookingResponse booking) {
        if (booking == null) {
            return;
        }
        paymentRepository.findFirstByBookingIdAndStatusInOrderByIdDesc(booking.getId(), PAID)
                .ifPresent(p -> copy(p, booking));
    }

    /** Same as attach, with one query for a whole list. */
    public void attachAll(List<BookingResponse> bookings) {
        if (bookings == null || bookings.isEmpty()) {
            return;
        }
        Map<Long, Payment> byBooking = paymentRepository
                .findByBookingIdInAndStatusIn(bookings.stream().map(BookingResponse::getId).toList(), PAID)
                .stream()
                .collect(Collectors.toMap(Payment::getBookingId, Function.identity(), (a, b) -> a.getId() > b.getId() ? a : b));
        bookings.forEach(b -> {
            Payment p = byBooking.get(b.getId());
            if (p != null) {
                copy(p, b);
            }
        });
    }

    private static void copy(Payment p, BookingResponse b) {
        b.setAmountPaid(p.getAmount());
        b.setCurrency(p.getCurrency());
        b.setPaymentStatus(p.getStatus().name());
        b.setPaymentReference(p.getReference());
        b.setPaymentMethod(p.describeMethod());
        b.setPaidAt(p.getCreatedAt());
        b.setRefundedAt(p.getRefundedAt());
    }

    // ---------- simulated processors ----------

    /** Returns null on success, or the decline reason. Throws for invalid input (400). */
    static String chargeCard(PaymentRequest req, Payment payment) {
        String number = req.getCardNumber() == null ? "" : req.getCardNumber().replaceAll("[\\s-]", "");
        if (!number.matches("\\d{13,19}") || !luhn(number)) {
            throw new IllegalArgumentException("That card number isn't valid");
        }
        if (!isFutureExpiry(req.getExpiry())) {
            throw new IllegalArgumentException("Enter a valid expiry date (MM/YY) that hasn't passed");
        }
        if (req.getCvc() == null || !req.getCvc().trim().matches("\\d{3,4}")) {
            throw new IllegalArgumentException("Enter the 3 or 4 digit security code");
        }
        payment.setMethod(Payment.Method.CARD);
        payment.setCardBrand(brandOf(number));
        payment.setCardLast4(number.substring(number.length() - 4));

        return switch (number) {
            case "4000000000000002" -> "Your card was declined by the bank (test card).";
            case "4000000000009995" -> "Insufficient funds on this card (test card).";
            default -> null;
        };
    }

    static String chargeUpi(PaymentRequest req, Payment payment) {
        String upi = req.getUpiId() == null ? "" : req.getUpiId().trim().toLowerCase(Locale.ROOT);
        if (!UPI.matcher(upi).matches()) {
            throw new IllegalArgumentException("Enter a valid UPI ID, like name@bank");
        }
        payment.setMethod(Payment.Method.UPI);
        payment.setUpiId(upi);
        return upi.equals("failure@upi") ? "The UPI payment was declined (test UPI ID)." : null;
    }

    static boolean luhn(String digits) {
        int sum = 0;
        boolean dbl = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }

    static boolean isFutureExpiry(String expiry) {
        if (expiry == null || !expiry.trim().matches("(0[1-9]|1[0-2])\\s*/\\s*\\d{2}")) {
            return false;
        }
        String[] parts = expiry.replace(" ", "").split("/");
        YearMonth ym = YearMonth.of(2000 + Integer.parseInt(parts[1]), Integer.parseInt(parts[0]));
        return !ym.isBefore(YearMonth.now());
    }

    static String brandOf(String number) {
        if (number.startsWith("4")) return "Visa";
        if (number.matches("^(5[1-5]|2[2-7]).*")) return "Mastercard";
        if (number.matches("^3[47].*")) return "Amex";
        if (number.matches("^(60|65|81|82|508).*")) return "RuPay";
        return "Card";
    }

    private static String newReference() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder("PAY-")
                .append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd")))
                .append('-');
        for (int i = 0; i < 6; i++) {
            sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
        }
        return sb.toString();
    }
}
