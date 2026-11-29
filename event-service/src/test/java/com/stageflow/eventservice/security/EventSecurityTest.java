package com.stageflow.eventservice.security;

import com.stageflow.eventservice.entity.Event;
import com.stageflow.eventservice.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
// Each test runs in a transaction that is rolled back, so no test events are left in the database
@org.springframework.transaction.annotation.Transactional
class EventSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private EventRepository eventRepository;

    private MockMvc mockMvc;
    private String userToken;
    private String adminToken;
    private Long testEventId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        userToken = "Bearer " + jwtService.generateToken("user@stageflow.com", "USER");
        adminToken = "Bearer " + jwtService.generateToken("admin@stageflow.com", "ADMIN");

        if (testEventId == null) {
            Event event = new Event();
            event.setName("Existing Security Test Event");
            event.setDescription("Testing RBAC");
            event.setVenue("Hall A");
            event.setEventDate(java.time.LocalDateTime.now().plusDays(5));
            event.setCapacity(50);
            event.setAvailableSeats(50);
            Event saved = eventRepository.save(event);
            testEventId = saved.getId();
        }
    }

    @org.springframework.beans.factory.annotation.Value("${stageflow.internal.key}")
    private String internalKey;

    // 1. Browsing events is public (no token needed) ...
    @Test
    void unauthenticatedGetEvents_IsPublic() throws Exception {
        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk());
    }

    // 1b. ... but changing them without a token -> 401 Unauthorized
    @Test
    void unauthenticatedCreateEvent_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/events")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // 2. USER can GET /api/events
    @Test
    void userCanGetEvents() throws Exception {
        mockMvc.perform(get("/api/events")
                        .header("Authorization", userToken))
                .andExpect(status().isOk());
    }

    // 3. ADMIN can GET /api/events
    @Test
    void adminCanGetEvents() throws Exception {
        mockMvc.perform(get("/api/events")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk());
    }

    // 4. USER cannot POST /api/events -> 403 Forbidden
    @Test
    void userCannotCreateEvent() throws Exception {
        String requestJson = """
                {
                    "name": "StageFlow Tech Fest",
                    "description": "Annual technical festival",
                    "venue": "Main Auditorium",
                    "eventDate": "2026-11-15T10:00:00",
                    "capacity": 100
                }
                """;

        mockMvc.perform(post("/api/events")
                        .header("Authorization", userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isForbidden());
    }

    // 5. ADMIN can POST /api/events -> 201 Created
    @Test
    void adminCanCreateEvent() throws Exception {
        String requestJson = """
                {
                    "name": "Admin Created Event",
                    "description": "Annual technical festival",
                    "venue": "Main Auditorium",
                    "eventDate": "2026-11-15T10:00:00",
                    "capacity": 100
                }
                """;

        mockMvc.perform(post("/api/events")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated());
    }

    // 6. USER cannot PUT /api/events/{id} -> 403 Forbidden
    @Test
    void userCannotUpdateEvent() throws Exception {
        String requestJson = """
                {
                    "name": "Updated Event",
                    "description": "Updated Description",
                    "venue": "New Auditorium",
                    "eventDate": "2026-11-15T10:00:00",
                    "capacity": 50
                }
                """;

        mockMvc.perform(put("/api/events/" + testEventId)
                        .header("Authorization", userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isForbidden());
    }

    // 7. ADMIN can PUT /api/events/{id} -> 200 OK
    @Test
    void adminCanUpdateEvent() throws Exception {
        String requestJson = """
                {
                    "name": "Updated Event By Admin",
                    "description": "Updated Description",
                    "venue": "New Auditorium",
                    "eventDate": "2026-11-15T10:00:00",
                    "capacity": 60
                }
                """;

        mockMvc.perform(put("/api/events/" + testEventId)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isOk());
    }

    // 8. USER cannot DELETE /api/events/{id} -> 403 Forbidden
    @Test
    void userCannotDeleteEvent() throws Exception {
        mockMvc.perform(delete("/api/events/" + testEventId)
                        .header("Authorization", userToken))
                .andExpect(status().isForbidden());
    }

    // 9. ADMIN can DELETE /api/events/{id} -> 204 No Content
    @Test
    void adminCanDeleteEvent() throws Exception {
        // Create an event to delete
        Event toDelete = new Event();
        toDelete.setName("To Delete");
        toDelete.setVenue("Hall D");
        toDelete.setEventDate(java.time.LocalDateTime.now().plusDays(2));
        toDelete.setCapacity(20);
        toDelete.setAvailableSeats(20);
        Event saved = eventRepository.save(toDelete);

        mockMvc.perform(delete("/api/events/" + saved.getId())
                        .header("Authorization", adminToken))
                .andExpect(status().isNoContent());
    }

    // 10. reserve-capacity from outside (no internal key) -> 403, even with a user JWT
    @Test
    void reserveCapacity_WithoutInternalKey_IsForbidden() throws Exception {
        mockMvc.perform(post("/api/events/" + testEventId + "/reserve-capacity"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/events/" + testEventId + "/reserve-capacity")
                        .header("Authorization", adminToken)
                        .header("X-Internal-Key", "wrong-key"))
                .andExpect(status().isForbidden());
    }

    // 10b. booking-service (sends the internal key, no user token) -> 200 OK
    @Test
    void reserveCapacity_WithInternalKey_AllowedForBookingService() throws Exception {
        mockMvc.perform(post("/api/events/" + testEventId + "/reserve-capacity")
                        .header("X-Internal-Key", internalKey))
                .andExpect(status().isOk());
    }

    // 11. booking-service release-capacity with internal key -> 200 OK
    @Test
    void releaseCapacity_WithInternalKey_AllowedForBookingService() throws Exception {
        Event eventWithOccupiedSeat = new Event();
        eventWithOccupiedSeat.setName("Event With Occupied Seat");
        eventWithOccupiedSeat.setVenue("Hall R");
        eventWithOccupiedSeat.setEventDate(java.time.LocalDateTime.now().plusDays(3));
        eventWithOccupiedSeat.setCapacity(20);
        eventWithOccupiedSeat.setAvailableSeats(19);
        Event saved = eventRepository.save(eventWithOccupiedSeat);

        mockMvc.perform(post("/api/events/" + saved.getId() + "/release-capacity"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/events/" + saved.getId() + "/release-capacity")
                        .header("X-Internal-Key", internalKey))
                .andExpect(status().isOk());
    }
}
