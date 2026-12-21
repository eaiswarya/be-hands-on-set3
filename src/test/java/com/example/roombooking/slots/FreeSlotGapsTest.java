package com.example.roombooking.slots;

import com.example.roombooking.slots.FreeSlotService.Interval;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FreeSlotGapsTest {

    private static final LocalDate DAY = LocalDate.of(2030, 1, 7);

    @Test
    void acceptanceExampleInAnyOrder() {
        List<Interval> busy = List.of(
                iv("13:15", "13:45"), iv("10:00", "11:00"), iv("13:00", "14:00"), iv("09:30", "10:30"));

        assertThat(gaps(busy, 30)).containsExactly(iv("09:00", "09:30"), iv("11:00", "13:00"), iv("14:00", "18:00"));
    }

    @Test
    void noBookingsMeansWholeDayIsFree() {
        assertThat(gaps(List.of(), 60)).containsExactly(iv("09:00", "18:00"));
    }

    @Test
    void gapsShorterThanMinimumAreDropped() {
        assertThat(gaps(List.of(iv("09:15", "17:45")), 30)).isEmpty();
        assertThat(gaps(List.of(iv("09:15", "17:45")), 15)).containsExactly(iv("09:00", "09:15"), iv("17:45", "18:00"));
    }

    @Test
    void backToBackBookingsLeaveNoGap() {
        assertThat(gaps(List.of(iv("09:00", "12:00"), iv("12:00", "18:00")), 1)).isEmpty();
    }

    private static List<Interval> gaps(List<Interval> busy, int minutes) {
        return FreeSlotService.gaps(busy, DAY.atTime(9, 0), DAY.atTime(18, 0), Duration.ofMinutes(minutes));
    }

    private static Interval iv(String start, String end) {
        return new Interval(at(start), at(end));
    }

    private static LocalDateTime at(String time) {
        return DAY.atTime(LocalTime.parse(time));
    }
}
