package com.stageflow.eventservice.dto;

import com.stageflow.eventservice.entity.Event;
import com.stageflow.eventservice.entity.EventStatus;

import java.time.LocalDateTime;

public class EventResponse {

    private Long id;
    private String name;
    private String description;
    private String venue;
    private LocalDateTime eventDate;
    private Integer capacity;
    private Integer availableSeats;
    private java.math.BigDecimal ticketPrice;
    private EventStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public EventResponse(Event event) {
        this.id = event.getId();
        this.name = event.getName();
        this.description = event.getDescription();
        this.venue = event.getVenue();
        this.eventDate = event.getEventDate();
        this.capacity = event.getCapacity();
        this.availableSeats = event.getAvailableSeats();
        this.ticketPrice = event.getTicketPrice() != null ? event.getTicketPrice() : java.math.BigDecimal.ZERO;
        this.status = event.getStatus();
        this.createdAt = event.getCreatedAt();
        this.updatedAt = event.getUpdatedAt();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getVenue() {
        return venue;
    }

    public LocalDateTime getEventDate() {
        return eventDate;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public Integer getAvailableSeats() {
        return availableSeats;
    }

    public EventStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public java.math.BigDecimal getTicketPrice() {
        return ticketPrice;
    }
}
