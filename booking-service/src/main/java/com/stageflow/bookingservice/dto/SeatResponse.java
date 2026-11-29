package com.stageflow.bookingservice.dto;

import com.stageflow.bookingservice.entity.Seat;
import com.stageflow.bookingservice.entity.SeatStatus;

public class SeatResponse {

    private Long id;
    private Long eventId;
    private String seatNumber;
    private SeatStatus status;

    public SeatResponse() {
    }

    public SeatResponse(Long id, Long eventId, String seatNumber, SeatStatus status) {
        this.id = id;
        this.eventId = eventId;
        this.seatNumber = seatNumber;
        this.status = status;
    }

    public static SeatResponse fromEntity(Seat seat) {
        if (seat == null) return null;
        return new SeatResponse(
                seat.getId(),
                seat.getEventId(),
                seat.getSeatNumber(),
                seat.getStatus()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(String seatNumber) {
        this.seatNumber = seatNumber;
    }

    public SeatStatus getStatus() {
        return status;
    }

    public void setStatus(SeatStatus status) {
        this.status = status;
    }
}
