package com.example.roombooking.booking;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping("/bookings")
    @Operation(summary = "Create a booking", description = "400 on invalid input, 404 on unknown room, 409 on overlap.")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody CreateBookingRequest request) {
        Booking booking = service.create(request);
        return ResponseEntity.created(URI.create("/api/bookings/" + booking.getId()))
                .body(BookingResponse.from(booking));
    }

    @GetMapping("/bookings/{id}")
    @Operation(summary = "Get one booking")
    public BookingResponse get(@PathVariable Long id) {
        return BookingResponse.from(service.get(id));
    }

    @GetMapping("/rooms/{roomId}/bookings")
    @Operation(summary = "List a room's bookings for a date, in time order")
    public List<BookingResponse> listForRoom(@PathVariable Long roomId,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.listForRoom(roomId, date).stream().map(BookingResponse::from).toList();
    }

    @PostMapping("/bookings/{id}/cancel")
    @Operation(summary = "Cancel a booking", description = "A cancelled booking no longer blocks the room.")
    public BookingResponse cancel(@PathVariable Long id) {
        return BookingResponse.from(service.cancel(id));
    }
}
