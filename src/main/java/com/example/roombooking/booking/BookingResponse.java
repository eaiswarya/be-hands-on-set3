package com.example.roombooking.booking;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

public record BookingResponse(Long id, Long roomId, String roomName, String title, String organiserEmail,
                              List<String> attendees, LocalDateTime start, LocalDateTime end,
                              Instant createdAt, BookingStatus status) {

    static BookingResponse from(Booking b) {
        return new BookingResponse(b.getId(), b.getRoom().getId(), b.getRoom().getName(), b.getTitle(),
                b.getOrganiserEmail(), List.copyOf(b.getAttendees()), b.getStart(), b.getEnd(),
                b.getCreatedAt(), b.getStatus());
    }
}
