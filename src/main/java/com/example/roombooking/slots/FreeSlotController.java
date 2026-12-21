package com.example.roombooking.slots;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/free-slots")
@Tag(name = "Free slots")
public class FreeSlotController {

    private final FreeSlotService service;

    public FreeSlotController(FreeSlotService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Common free slots for a group",
            description = "Slots within 09:00-18:00, at least `duration` minutes long, when all attendees are free, "
                    + "each with the active rooms that are free for the whole slot and big enough for the group.")
    public List<FreeSlot> find(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @Min(value = 1, message = "must be at least 1 minute")
            @Max(value = 540, message = "must be at most 540 minutes") int duration,
            @RequestParam @NotEmpty(message = "must list at least one email")
            List<@Email(message = "must be a valid email") String> attendees) {
        return service.findCommonFreeSlots(date, duration, attendees);
    }
}
