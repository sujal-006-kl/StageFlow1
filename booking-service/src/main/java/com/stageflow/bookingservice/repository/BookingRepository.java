package com.stageflow.bookingservice.repository;

import com.stageflow.bookingservice.entity.Booking;
import com.stageflow.bookingservice.entity.BookingStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingRepository
        extends JpaRepository<Booking, Long> {

    List<Booking> findByUserId(Long userId);

    List<Booking> findByEventId(Long eventId);

    List<Booking> findByUserIdAndStatus(
            Long userId,
            BookingStatus status
    );

    Optional<Booking> findBySeatIdAndStatus(
            Long seatId,
            BookingStatus status
    );
}
