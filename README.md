# be-hands-on-set3 — Meeting Room Booking Service

Spring Boot 3.5 / Java 21 service for booking meeting rooms, finding common free slots, and booking safely under concurrent load.

| # | Question | PR link |
|---|---|---|
| 1 | Room Booking API | [#3](https://github.com/eaiswarya/be-hands-on-set3/pull/3) |
| 2 | Free Slots & Safe Booking | [#4](https://github.com/eaiswarya/be-hands-on-set3/pull/4) |

## Run the app
```bash
./mvnw spring-boot:run
```
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

## Run the tests
```bash
./mvnw test
```

Requires Java 17+ (built with Java 21). Uses in-memory H2 — no external database needed.

## API overview
| Method | Path | Purpose |
|---|---|---|
| GET | `/api/rooms` | List rooms (5 active + 1 inactive seeded) |
| POST | `/api/bookings` | Create a booking (optional `Idempotency-Key` header) |
| GET | `/api/bookings/{id}` | Get one booking |
| GET | `/api/rooms/{roomId}/bookings?date=YYYY-MM-DD` | A room's bookings for a date, in time order |
| POST | `/api/bookings/{id}/cancel` | Cancel a booking |
| GET | `/api/free-slots?date=&duration=&attendees=a@x.com,b@x.com` | Common free slots + rooms free for each |

Errors always use one JSON shape: `status`, `error`, `message`, `path`, `fieldErrors` (400), `conflictingBookingId` (409).

## Key design decisions
- **Overlap** uses half-open intervals (`start < otherEnd && end > otherStart`), so back-to-back bookings are allowed.
- **No double booking under load:** booking takes a `SELECT ... FOR UPDATE` lock on the room row before checking overlaps, so concurrent requests for a room are serialised by the database. This holds across multiple app instances sharing a database.
- **Safe retries:** clients send an `Idempotency-Key` header (e.g. a UUID per booking attempt). A repeat returns the original booking with `200` and `Idempotent-Replayed: true`; reusing a key for a different request returns `400`. A unique constraint on the key is the final safeguard.
- **Free slots:** gather all attendees' confirmed bookings, sort by start, sweep once tracking the furthest end, and emit gaps of at least D minutes within 09:00-18:00. Works for any creation order, overlapping bookings, and ignores cancelled ones.
