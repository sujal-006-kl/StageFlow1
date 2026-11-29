package com.stageflow.eventservice.dto;

public class CapacityResponse {

    private Long eventId;
    private Integer capacity;
    private Integer availableSeats;

    public CapacityResponse(
            Long eventId,
            Integer capacity,
            Integer availableSeats) {

        this.eventId = eventId;
        this.capacity = capacity;
        this.availableSeats = availableSeats;
    }

    public Long getEventId() {
        return eventId;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public Integer getAvailableSeats() {
        return availableSeats;
    }
}
