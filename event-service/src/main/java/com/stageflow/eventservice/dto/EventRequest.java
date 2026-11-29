package com.stageflow.eventservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public class EventRequest {

    @NotBlank(message = "Event name is required")
    private String name;

    private String description;

    @NotBlank(message = "Venue is required")
    private String venue;

    @NotNull(message = "Event date is required")
    private LocalDateTime eventDate;

    @NotNull(message = "Capacity is required")
    @Min(value = 1, message = "Capacity must be at least 1")
    private Integer capacity;

    // Optional ticket price in INR (0 or empty = free). On update, null keeps the current price.
    @jakarta.validation.constraints.DecimalMin(value = "0.0", message = "Price can't be negative")
    @jakarta.validation.constraints.DecimalMax(value = "100000.0", message = "Price must be 100000 or less")
    @jakarta.validation.constraints.Digits(integer = 6, fraction = 2, message = "Use at most 2 decimals")
    private java.math.BigDecimal ticketPrice;

    // Optional on update: UPCOMING, ONGOING, COMPLETED or CANCELLED. Ignored when null.
    private com.stageflow.eventservice.entity.EventStatus status;

    public EventRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public LocalDateTime getEventDate() {
        return eventDate;
    }

    public void setEventDate(LocalDateTime eventDate) {
        this.eventDate = eventDate;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public com.stageflow.eventservice.entity.EventStatus getStatus() {
        return status;
    }

    public void setStatus(com.stageflow.eventservice.entity.EventStatus status) {
        this.status = status;
    }

    public java.math.BigDecimal getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(java.math.BigDecimal ticketPrice) {
        this.ticketPrice = ticketPrice;
    }
}
