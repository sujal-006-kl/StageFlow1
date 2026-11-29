package com.stageflow.eventservice.repository;

import com.stageflow.eventservice.entity.Event;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long> {

    @Modifying
    @Query("""
            UPDATE Event e
            SET e.availableSeats = e.availableSeats - 1
            WHERE e.id = :eventId
            AND e.availableSeats > 0
            """)
    int reserveSeat(@Param("eventId") Long eventId);

    @Modifying
    @Query("""
            UPDATE Event e
            SET e.availableSeats = e.availableSeats + 1
            WHERE e.id = :eventId
            AND e.availableSeats < e.capacity
            """)
    int releaseSeat(@Param("eventId") Long eventId);
}
