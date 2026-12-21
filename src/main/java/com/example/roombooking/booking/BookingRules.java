package com.example.roombooking.booking;

import java.time.Duration;
import java.time.LocalTime;

/** Business constants shared by booking validation and free-slot search. */
public final class BookingRules {

    public static final LocalTime DAY_START = LocalTime.of(9, 0);
    public static final LocalTime DAY_END = LocalTime.of(18, 0);
    public static final int SLOT_STEP_MINUTES = 15;
    public static final Duration MAX_DURATION = Duration.ofHours(4);

    private BookingRules() {
    }
}
