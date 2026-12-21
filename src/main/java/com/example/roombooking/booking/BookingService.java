package com.example.roombooking.booking;

import com.example.roombooking.error.BookingConflictException;
import com.example.roombooking.error.InvalidRequestException;
import com.example.roombooking.error.NotFoundException;
import com.example.roombooking.room.Room;
import com.example.roombooking.room.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.example.roombooking.booking.BookingRules.DAY_END;
import static com.example.roombooking.booking.BookingRules.DAY_START;
import static com.example.roombooking.booking.BookingRules.MAX_DURATION;
import static com.example.roombooking.booking.BookingRules.SLOT_STEP_MINUTES;

@Service
public class BookingService {

    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final Clock clock;

    public BookingService(BookingRepository bookings, RoomRepository rooms, Clock clock) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.clock = clock;
    }

    public record CreateResult(Booking booking, boolean replayed) {
    }

    @Transactional
    public Booking create(CreateBookingRequest req) {
        return create(req, null).booking();
    }

    /**
     * Locks the room row first, so the idempotency lookup, the overlap check and the insert are
     * serialised per room across all app instances. Same key + same request returns the original
     * booking; same key with a different request is rejected.
     */
    @Transactional
    public CreateResult create(CreateBookingRequest req, String idempotencyKey) {
        Room room = rooms.findByIdForUpdate(req.roomId())
                .orElseThrow(() -> new NotFoundException("Room " + req.roomId() + " not found"));
        if (idempotencyKey != null) {
            Optional<Booking> previous = bookings.findByIdempotencyKey(idempotencyKey);
            if (previous.isPresent()) {
                return new CreateResult(replay(previous.get(), req, idempotencyKey), true);
            }
        }
        Set<String> attendees = attendeesWithOrganiser(req);
        validate(req, room, attendees);

        List<Booking> clashes = bookings.findOverlapping(room.getId(), req.start(), req.end());
        if (!clashes.isEmpty()) {
            Booking clash = clashes.get(0);
            throw new BookingConflictException(clash.getId(), "Room '%s' is already booked %s-%s by booking %d"
                    .formatted(room.getName(), clash.getStart().toLocalTime(), clash.getEnd().toLocalTime(),
                            clash.getId()));
        }
        Booking saved = bookings.saveAndFlush(new Booking(room, req.title().trim(), normalise(req.organiserEmail()),
                attendees, req.start(), req.end(), Instant.now(clock), idempotencyKey));
        return new CreateResult(saved, false);
    }

    private static Booking replay(Booking previous, CreateBookingRequest req, String key) {
        boolean sameRequest = previous.getRoom().getId().equals(req.roomId())
                && previous.getStart().equals(req.start())
                && previous.getEnd().equals(req.end());
        if (!sameRequest) {
            throw new InvalidRequestException(Map.of("Idempotency-Key",
                    "'" + key + "' was already used for a different booking request"));
        }
        return previous;
    }

    @Transactional(readOnly = true)
    public Booking get(Long id) {
        return bookings.findById(id).orElseThrow(() -> new NotFoundException("Booking " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public List<Booking> listForRoom(Long roomId, LocalDate date) {
        if (!rooms.existsById(roomId)) {
            throw new NotFoundException("Room " + roomId + " not found");
        }
        return bookings.findByRoomIdAndStartGreaterThanEqualAndStartLessThanOrderByStartAsc(
                roomId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    /** Idempotent: cancelling an already-cancelled booking is a no-op. */
    @Transactional
    public Booking cancel(Long id) {
        Booking booking = get(id);
        booking.cancel();
        return booking;
    }

    private Set<String> attendeesWithOrganiser(CreateBookingRequest req) {
        Set<String> all = new LinkedHashSet<>();
        all.add(normalise(req.organiserEmail()));
        if (req.attendees() != null) {
            req.attendees().forEach(a -> all.add(normalise(a)));
        }
        return all;
    }

    private void validate(CreateBookingRequest req, Room room, Set<String> attendees) {
        Map<String, String> errors = new LinkedHashMap<>();
        LocalDateTime start = req.start();
        LocalDateTime end = req.end();

        if (!room.isActive()) {
            errors.put("roomId", "room is not active");
        }
        if (start.toLocalTime().isBefore(DAY_START) || !start.toLocalTime().isBefore(DAY_END)) {
            errors.put("start", "must be within working hours " + DAY_START + "-" + DAY_END);
        } else if (!onStep(start)) {
            errors.put("start", "must be on a " + SLOT_STEP_MINUTES + "-minute boundary");
        } else if (start.isBefore(LocalDateTime.now(clock))) {
            errors.put("start", "must not be in the past");
        }
        if (!start.isBefore(end)) {
            errors.put("end", "must be after start");
        } else if (!start.toLocalDate().equals(end.toLocalDate())) {
            errors.put("end", "must be on the same day as start");
        } else if (end.toLocalTime().isAfter(DAY_END)) {
            errors.put("end", "must be at or before " + DAY_END);
        } else if (!onStep(end)) {
            errors.put("end", "must be on a " + SLOT_STEP_MINUTES + "-minute boundary");
        } else if (Duration.between(start, end).compareTo(MAX_DURATION) > 0) {
            errors.put("end", "booking must last at most " + MAX_DURATION.toHours() + " hours");
        }
        if (attendees.size() > room.getCapacity()) {
            errors.put("attendees", "%d attendees exceed room capacity of %d"
                    .formatted(attendees.size(), room.getCapacity()));
        }
        if (!errors.isEmpty()) {
            throw new InvalidRequestException(errors);
        }
    }

    private static boolean onStep(LocalDateTime t) {
        return t.getMinute() % SLOT_STEP_MINUTES == 0 && t.getSecond() == 0 && t.getNano() == 0;
    }

    static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
