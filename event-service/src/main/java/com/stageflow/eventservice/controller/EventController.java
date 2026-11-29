package com.stageflow.eventservice.controller;

import com.stageflow.eventservice.dto.CapacityResponse;
import com.stageflow.eventservice.dto.EventRequest;
import com.stageflow.eventservice.dto.EventResponse;
import com.stageflow.eventservice.entity.Event;
import com.stageflow.eventservice.service.EventService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    // ==========================================
    // CREATE
    // ==========================================

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventResponse> createEvent(
            @Valid @RequestBody EventRequest request) {

        Event event = eventService.createEvent(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new EventResponse(event));
    }

    // ==========================================
    // GET BY ID
    // ==========================================

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getEvent(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                new EventResponse(
                        eventService.getEvent(id)
                )
        );
    }

    // ==========================================
    // GET ALL
    // ==========================================

    @GetMapping
    public ResponseEntity<List<EventResponse>> getAllEvents() {

        List<EventResponse> events =
                eventService.getAllEvents()
                        .stream()
                        .map(EventResponse::new)
                        .toList();

        return ResponseEntity.ok(events);
    }

    // ==========================================
    // UPDATE
    // ==========================================

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventResponse> updateEvent(
            @PathVariable Long id,
            @Valid @RequestBody EventRequest request) {

        Event event =
                eventService.updateEvent(id, request);

        return ResponseEntity.ok(
                new EventResponse(event)
        );
    }

    // ==========================================
    // DELETE
    // ==========================================

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteEvent(
            @PathVariable Long id) {

        eventService.deleteEvent(id);

        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // GET CAPACITY
    // ==========================================

    @GetMapping("/{id}/capacity")
    public ResponseEntity<CapacityResponse> getCapacity(
            @PathVariable Long id) {

        Event event = eventService.getEvent(id);

        return ResponseEntity.ok(
                new CapacityResponse(
                        event.getId(),
                        event.getCapacity(),
                        event.getAvailableSeats()
                )
        );
    }

    // ==========================================
    // RESERVE ONE CAPACITY
    // ==========================================

    @PostMapping("/{id}/reserve-capacity")
    public ResponseEntity<Void> reserveCapacity(
            @PathVariable Long id) {

        eventService.reserveCapacity(id);

        return ResponseEntity.ok().build();
    }

    // ==========================================
    // RELEASE ONE CAPACITY
    // ==========================================

    @PostMapping("/{id}/release-capacity")
    public ResponseEntity<Void> releaseCapacity(
            @PathVariable Long id) {

        eventService.releaseCapacity(id);

        return ResponseEntity.ok().build();
    }
}
