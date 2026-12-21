package com.example.roombooking.booking;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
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
    @Operation(summary = "Create a booking",
            description = "400 on invalid input, 404 on unknown room, 409 on overlap. Send an Idempotency-Key "
                    + "header to retry safely: a repeat returns the original booking with 200 and "
                    + "Idempotent-Replayed: true instead of creating a second one.")
    public ResponseEntity<BookingResponse> create(
            @Parameter(description = "Unique client-generated key (e.g. a UUID) identifying this booking attempt")
            @RequestHeader(value = "Idempotency-Key", required = false) @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody CreateBookingRequest request) {
        BookingService.CreateResult result = service.create(request,
                idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim());
        BookingResponse body = BookingResponse.from(result.booking());
        if (result.replayed()) {
            return ResponseEntity.ok().header("Idempotent-Replayed", "true").body(body);
        }
        return ResponseEntity.created(URI.create("/api/bookings/" + body.id())).body(body);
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
