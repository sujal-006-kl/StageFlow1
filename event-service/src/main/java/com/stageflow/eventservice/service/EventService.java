package com.stageflow.eventservice.service;

import com.stageflow.eventservice.dto.EventRequest;
import com.stageflow.eventservice.entity.Event;
import com.stageflow.eventservice.exception.ResourceNotFoundException;
import com.stageflow.eventservice.repository.EventRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EventService {

    private final EventRepository eventRepository;

    public EventService(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    // ==========================================
    // CREATE EVENT
    // ==========================================

    @Transactional
    public Event createEvent(EventRequest request) {

        Event event = new Event();

        event.setName(request.getName());
        event.setDescription(request.getDescription());
        event.setVenue(request.getVenue());
        event.setEventDate(request.getEventDate());
        event.setCapacity(request.getCapacity());
        event.setAvailableSeats(request.getCapacity());
        event.setTicketPrice(request.getTicketPrice() != null ? request.getTicketPrice() : java.math.BigDecimal.ZERO);

        return eventRepository.save(event);
    }

    // ==========================================
    // GET EVENT
    // ==========================================

    public Event getEvent(Long id) {

        return eventRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found with id: " + id));
    }

    // ==========================================
    // GET ALL EVENTS
    // ==========================================

    public List<Event> getAllEvents() {
        return eventRepository.findAll();
    }

    // ==========================================
    // UPDATE EVENT
    // ==========================================

    @Transactional
    public Event updateEvent(
            Long id,
            EventRequest request) {

        Event event = getEvent(id);

        int oldCapacity = event.getCapacity();
        int newCapacity = request.getCapacity();

        int bookedOrHeldSeats =
                oldCapacity - event.getAvailableSeats();

        if (newCapacity < bookedOrHeldSeats) {
            throw new RuntimeException(
                    "Capacity cannot be less than occupied seats"
            );
        }

        event.setName(request.getName());
        event.setDescription(request.getDescription());
        event.setVenue(request.getVenue());
        event.setEventDate(request.getEventDate());
        event.setCapacity(newCapacity);

        if (request.getTicketPrice() != null) {
            event.setTicketPrice(request.getTicketPrice());
        }

        if (request.getStatus() != null) {
            event.setStatus(request.getStatus());
        }

        event.setAvailableSeats(
                newCapacity - bookedOrHeldSeats
        );

        return eventRepository.save(event);
    }

    // ==========================================
    // DELETE EVENT
    // ==========================================

    @Transactional
    public void deleteEvent(Long id) {

        Event event = getEvent(id);

        eventRepository.delete(event);
    }

    // ==========================================
    // RESERVE CAPACITY
    // ==========================================

    @Transactional
    public void reserveCapacity(Long eventId) {

        int updatedRows =
                eventRepository.reserveSeat(eventId);

        if (updatedRows == 0) {

            if (!eventRepository.existsById(eventId)) {
                throw new ResourceNotFoundException(
                        "Event not found with id: " + eventId
                );
            }

            throw new RuntimeException(
                    "No available capacity"
            );
        }
    }

    // ==========================================
    // RELEASE CAPACITY
    // ==========================================

    @Transactional
    public void releaseCapacity(Long eventId) {

        int updatedRows =
                eventRepository.releaseSeat(eventId);

        if (updatedRows == 0) {

            if (!eventRepository.existsById(eventId)) {
                throw new ResourceNotFoundException(
                        "Event not found with id: " + eventId
                );
            }

            throw new RuntimeException(
                    "Available capacity cannot exceed total capacity"
            );
        }
    }
}
