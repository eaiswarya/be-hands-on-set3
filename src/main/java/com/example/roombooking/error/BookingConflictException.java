package com.example.roombooking.error;

public class BookingConflictException extends RuntimeException {

    private final Long conflictingBookingId;

    public BookingConflictException(Long conflictingBookingId, String message) {
        super(message);
        this.conflictingBookingId = conflictingBookingId;
    }

    public Long getConflictingBookingId() {
        return conflictingBookingId;
    }
}
