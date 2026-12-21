package com.example.roombooking.booking;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public record CreateBookingRequest(
        @NotNull(message = "is required") Long roomId,
        @NotBlank(message = "is required") @Size(max = 200, message = "must be at most 200 characters") String title,
        @NotBlank(message = "is required") @Email(message = "must be a valid email") String organiserEmail,
        List<@NotBlank(message = "must not be blank") @Email(message = "must be a valid email") String> attendees,
        @NotNull(message = "is required") LocalDateTime start,
        @NotNull(message = "is required") LocalDateTime end) {
}
