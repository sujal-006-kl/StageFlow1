package com.stageflow.bookingservice.repository;

import com.stageflow.bookingservice.entity.Payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /** The successful (or later refunded) payment for a booking, if any. */
    Optional<Payment> findFirstByBookingIdAndStatusInOrderByIdDesc(Long bookingId, Collection<Payment.Status> statuses);

    List<Payment> findByBookingIdInAndStatusIn(Collection<Long> bookingIds, Collection<Payment.Status> statuses);
}
