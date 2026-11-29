package com.stageflow.bookingservice.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class HoldExpirationScheduler {

    private final BookingService bookingService;

    public HoldExpirationScheduler(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    // Check every 30 seconds
    @Scheduled(fixedRate = 30000)
    public void expireHolds() {
        bookingService.expireHolds();
    }
}
