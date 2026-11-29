package com.stageflow.bookingservice.client;

import com.stageflow.bookingservice.dto.EventResponse;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@FeignClient(name = "event-service")
public interface EventServiceClient {

    @GetMapping("/api/events/{eventId}")
    EventResponse getEvent(
            @PathVariable("eventId") Long eventId
    );

    @PostMapping("/api/events/{eventId}/reserve-capacity")
    void reserveCapacity(
            @PathVariable("eventId") Long eventId
    );

    @PostMapping("/api/events/{eventId}/release-capacity")
    void releaseCapacity(
            @PathVariable("eventId") Long eventId
    );
}
