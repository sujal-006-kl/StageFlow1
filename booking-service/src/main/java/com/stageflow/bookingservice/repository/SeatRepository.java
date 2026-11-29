package com.stageflow.bookingservice.repository;

import com.stageflow.bookingservice.entity.Seat;
import com.stageflow.bookingservice.entity.SeatStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByEventId(Long eventId);

    List<Seat> findByEventIdAndStatus(
            Long eventId,
            SeatStatus status
    );

    List<Seat> findByStatus(SeatStatus status);

    boolean existsByEventId(Long eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Seat> findWithLockById(Long id);

    List<Seat> findByEventIdOrderByIdAsc(Long eventId);

    /**
     * PostgreSQL transaction-scoped lock keyed by event id. Two requests that try to
     * create seats for the same event at the same moment run one after the other,
     * so seats are never created twice. Released automatically at commit/rollback.
     */
    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(:eventId)) l", nativeQuery = true)
    Integer lockEventSeats(@Param("eventId") Long eventId);

    /**
     * Creates many AVAILABLE seats in ONE statement (labels comma-separated, e.g. "A1,A2,A3").
     * Saving entities one by one costs a database round trip per seat, which is slow
     * against a remote database like Neon.
     */
    @Modifying
    @Query(value = "INSERT INTO seats (event_id, seat_number, status) "
            + "SELECT :eventId, label, 'AVAILABLE' FROM unnest(string_to_array(:labels, ',')) AS label",
            nativeQuery = true)
    int insertAvailableSeats(@Param("eventId") Long eventId, @Param("labels") String labels);
}
