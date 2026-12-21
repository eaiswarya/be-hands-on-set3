package com.example.roombooking.slots;

import com.example.roombooking.booking.Booking;
import com.example.roombooking.booking.BookingRepository;
import com.example.roombooking.room.Room;
import com.example.roombooking.room.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static com.example.roombooking.booking.BookingRules.DAY_END;
import static com.example.roombooking.booking.BookingRules.DAY_START;

@Service
public class FreeSlotService {

    private final BookingRepository bookings;
    private final RoomRepository rooms;

    public FreeSlotService(BookingRepository bookings, RoomRepository rooms) {
        this.bookings = bookings;
        this.rooms = rooms;
    }

    @Transactional(readOnly = true)
    public List<FreeSlot> findCommonFreeSlots(LocalDate date, int minMinutes, List<String> attendeeEmails) {
        Set<String> people = new LinkedHashSet<>();
        attendeeEmails.forEach(e -> people.add(e.trim().toLowerCase(Locale.ROOT)));
        LocalDateTime dayStart = date.atTime(DAY_START);
        LocalDateTime dayEnd = date.atTime(DAY_END);

        List<Interval> busy = bookings.findConfirmedAttendedBy(people, dayStart, dayEnd).stream()
                .map(b -> new Interval(b.getStart(), b.getEnd()))
                .toList();
        List<Interval> free = gaps(busy, dayStart, dayEnd, Duration.ofMinutes(minMinutes));

        List<Room> bigEnough = rooms.findByActiveTrueAndCapacityGreaterThanEqualOrderByCapacityAscNameAsc(people.size());
        List<Booking> roomBookings = bookings.findConfirmedBetween(dayStart, dayEnd);
        return free.stream()
                .map(slot -> new FreeSlot(slot.start(), slot.end(), bigEnough.stream()
                        .filter(room -> roomBookings.stream().noneMatch(b ->
                                b.getRoom().getId().equals(room.getId()) && slot.overlaps(b.getStart(), b.getEnd())))
                        .map(room -> new FreeSlot.RoomOption(room.getId(), room.getName(), room.getCapacity()))
                        .toList()))
                .toList();
    }

    /**
     * Sorts busy intervals by start and sweeps once, tracking the furthest end seen so far.
     * Handles overlapping and nested intervals in any input order. O(n log n).
     */
    static List<Interval> gaps(List<Interval> busy, LocalDateTime from, LocalDateTime to, Duration min) {
        List<Interval> sorted = new ArrayList<>(busy);
        sorted.sort(Comparator.comparing(Interval::start));
        List<Interval> result = new ArrayList<>();
        LocalDateTime cursor = from;
        for (Interval b : sorted) {
            if (b.start().isAfter(cursor)) {
                addIfLongEnough(result, cursor, b.start().isBefore(to) ? b.start() : to, min);
            }
            if (b.end().isAfter(cursor)) {
                cursor = b.end();
            }
        }
        addIfLongEnough(result, cursor, to, min);
        return result;
    }

    private static void addIfLongEnough(List<Interval> out, LocalDateTime start, LocalDateTime end, Duration min) {
        if (start.isBefore(end) && Duration.between(start, end).compareTo(min) >= 0) {
            out.add(new Interval(start, end));
        }
    }

    record Interval(LocalDateTime start, LocalDateTime end) {
        boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
            return start.isBefore(otherEnd) && end.isAfter(otherStart);
        }
    }
}
