package com.example.roombooking.slots;

import java.time.LocalDateTime;
import java.util.List;

public record FreeSlot(LocalDateTime start, LocalDateTime end, List<RoomOption> availableRooms) {

    public record RoomOption(Long id, String name, int capacity) {
    }
}
