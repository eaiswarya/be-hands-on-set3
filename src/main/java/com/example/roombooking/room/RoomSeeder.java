package com.example.roombooking.room;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/** Seeds the five default rooms on startup if the table is empty. */
@Component
public class RoomSeeder implements ApplicationRunner {

    private final RoomRepository rooms;

    public RoomSeeder(RoomRepository rooms) {
        this.rooms = rooms;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (rooms.count() > 0) {
            return;
        }
        rooms.saveAll(List.of(
                new Room("Everest", 4, true),
                new Room("Kilimanjaro", 6, true),
                new Room("Denali", 8, true),
                new Room("Aconcagua", 12, true),
                new Room("Elbrus", 20, true),
                new Room("Vinson", 10, false)));
    }
}
