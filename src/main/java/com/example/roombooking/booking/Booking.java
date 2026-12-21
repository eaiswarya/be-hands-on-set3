package com.example.roombooking.booking;

import com.example.roombooking.room.Room;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "bookings", indexes = @Index(name = "idx_booking_room_start", columnList = "room_id,start_time"))
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Eager: every response includes the room, and open-in-view is off, so a lazy proxy would fail after the transaction.
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "room_id")
    private Room room;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String organiserEmail;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "booking_attendees", joinColumns = @JoinColumn(name = "booking_id"))
    @Column(name = "email", nullable = false)
    private Set<String> attendees = new LinkedHashSet<>();

    @Column(name = "start_time", nullable = false)
    private LocalDateTime start;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime end;

    @Column(nullable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status = BookingStatus.CONFIRMED;

    /** Client-supplied key; the unique constraint is the last line of defence against duplicate retries. */
    @Column(unique = true, length = 100)
    private String idempotencyKey;

    protected Booking() {
    }

    public Booking(Room room, String title, String organiserEmail, Set<String> attendees,
                   LocalDateTime start, LocalDateTime end, Instant createdAt, String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
        this.room = room;
        this.title = title;
        this.organiserEmail = organiserEmail;
        this.attendees = new LinkedHashSet<>(attendees);
        this.start = start;
        this.end = end;
        this.createdAt = createdAt;
    }

    public void cancel() {
        this.status = BookingStatus.CANCELLED;
    }

    public Long getId() { return id; }
    public Room getRoom() { return room; }
    public String getTitle() { return title; }
    public String getOrganiserEmail() { return organiserEmail; }
    public Set<String> getAttendees() { return attendees; }
    public LocalDateTime getStart() { return start; }
    public LocalDateTime getEnd() { return end; }
    public Instant getCreatedAt() { return createdAt; }
    public BookingStatus getStatus() { return status; }
    public String getIdempotencyKey() { return idempotencyKey; }
}
