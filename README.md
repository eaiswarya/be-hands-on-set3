# be-hands-on-set3 — Meeting Room Booking Service

Spring Boot 3.5 / Java 17+ service for booking meeting rooms, finding common free slots, and booking safely under concurrent load.

| # | Question | PR link |
|---|---|---|
| 1 | Room Booking API | [#3](https://github.com/eaiswarya/be-hands-on-set3/pull/3) |
| 2 | Free Slots & Safe Booking | [#4](https://github.com/eaiswarya/be-hands-on-set3/pull/4) |

Follow-up fix after both merges: [#5](https://github.com/eaiswarya/be-hands-on-set3/pull/5) (500 on booking reads, Java 17 target, README).

## Run the app
```bash
./mvnw spring-boot:run
```
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- H2 is in-memory: data resets on every restart, and the 6 rooms are re-seeded.

Or build a jar and run it:
```bash
./mvnw package
java -jar target/roombooking-0.0.1-SNAPSHOT.jar
```

## Run the tests
```bash
./mvnw test                                   # all 27 tests
./mvnw test -Dtest=ConcurrentBookingTest      # just the concurrency tests
```

Requires **Java 17+** (no Maven install needed — the wrapper downloads it). Uses in-memory H2 — no external database needed.
On Windows use `mvnw.cmd` instead of `./mvnw`.

| Test class | What it covers |
|---|---|
| `BookingApiTest` | Q1 acceptance (409 on 10:30-11:30, 201 on 11:00-12:00, full containment rejected), validation rules, 404s, cancellation, time ordering |
| `FreeSlotGapsTest` | Gap-finding algorithm incl. the A/B acceptance example in shuffled order |
| `FreeSlotApiTest` | Free slots end-to-end, cancelled bookings ignored, room suggestions, idempotent retries |
| `ConcurrentBookingTest` | Real HTTP on a random port: 20 simultaneous requests give 1×201, 19×409, 1 row; 20 simultaneous retries with one key give 1 booking; read endpoints work outside a test transaction |

Tests pin "now" to 2030-01-01 08:00 via a fixed `Clock` (`TestClockConfig`), so they are deterministic.

## Booking rules
- On a single day, within working hours **09:00-18:00**, start before end
- Start and end on **15-minute** boundaries, duration at most **4 hours**, not in the past
- Attendees (organiser always included, emails case-insensitive) must not exceed room capacity; room must be active
- No overlap with a confirmed booking in the same room; back-to-back is fine (10:00-11:00 and 11:00-12:00)
- Cancelled bookings no longer block the room or the attendees

## Seeded rooms
| id | Name | Capacity | Active |
|---|---|---|---|
| 1 | Everest | 4 | yes |
| 2 | Kilimanjaro | 6 | yes |
| 3 | Denali | 8 | yes |
| 4 | Aconcagua | 12 | yes |
| 5 | Elbrus | 20 | yes |
| 6 | Vinson | 10 | no |

## Sample requests
Create a booking (use a future working day):
```bash
curl -i -X POST http://localhost:8080/api/bookings \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 3f6c1a2e-booking-1' \
  -d '{"roomId":1,"title":"Sprint sync","organiserEmail":"a@x.com","attendees":["b@x.com"],"start":"2030-01-07T10:00","end":"2030-01-07T11:00"}'
```
Overlapping request → `409`:
```json
{"timestamp":"...","status":409,"error":"Conflict","message":"Room 'Everest' is already booked 10:00-11:00 by booking 1","path":"/api/bookings","conflictingBookingId":1}
```
Invalid request → `400` with one message per field:
```json
{"timestamp":"...","status":400,"error":"Bad Request","message":"Validation failed","path":"/api/bookings","fieldErrors":{"start":"must be on a 15-minute boundary","end":"must be at or before 18:00"}}
```
Other calls:
```bash
curl http://localhost:8080/api/bookings/1
curl "http://localhost:8080/api/rooms/1/bookings?date=2030-01-07"
curl -X POST http://localhost:8080/api/bookings/1/cancel
curl "http://localhost:8080/api/free-slots?date=2030-01-07&duration=30&attendees=a@x.com,b@x.com"
```
Free slots response:
```json
[{"start":"2030-01-07T09:00:00","end":"2030-01-07T09:30:00","availableRooms":[{"id":1,"name":"Everest","capacity":4}]}]
```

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
- **Cancel is a status change**, not a delete, so history is kept; cancelling twice is a no-op.
- **Injected `Clock`** keeps the "not in the past" rule testable.
- **H2** keeps setup at zero. For production, swap the datasource for Postgres/MySQL; the row lock (`FOR UPDATE`) works unchanged there.

## Project structure
```
src/main/java/com/example/roombooking
├── room/      Room entity, repository (incl. FOR UPDATE lock), seeder, controller
├── booking/   Booking entity, rules, service (validation, overlap, idempotency), controller
├── slots/     Free-slot search service and controller
├── error/     ApiError format, exceptions, global exception handler
└── config/    Clock and OpenAPI (Swagger) configuration
```

## Acceptance criteria → where they are verified
| Criterion (from the brief) | Test |
|---|---|
| 10:00-11:00 then 10:30-11:30 → 409; then 11:00-12:00 → 201 | `BookingApiTest.overlappingBookingIsRejectedButAdjacentOneIsAccepted` |
| 09:00-12:00 over existing 10:00-10:30 is rejected | `BookingApiTest.bookingThatCoversAnExistingOneIsRejected` |
| A/B free slots with D=30 are exactly 09:00-09:30, 11:00-13:00, 14:00-18:00 | `FreeSlotApiTest.commonFreeSlotsMatchAcceptanceExample`, `FreeSlotGapsTest.acceptanceExampleInAnyOrder` |
| 20 simultaneous requests → 1 success, 19×409, one row | `ConcurrentBookingTest.twentySimultaneousBookingsForSameSlotYieldExactlyOne` |
| Retrying the same request creates one booking | `FreeSlotApiTest.retryWithSameIdempotencyKeyCreatesOnlyOneBooking`, `ConcurrentBookingTest.simultaneousRetriesWithSameKeyCreateOneBooking` |

## Known limitations
- Times are local wall-clock times in the server's time zone; no multi-time-zone support.
- The free-slots endpoint looks at a single day; it does not suggest slots on later days.
- Concurrency is verified on H2. The room row lock is standard SQL (`SELECT ... FOR UPDATE`) and behaves the same on Postgres/MySQL, but a two-instance run against a shared database has not been automated here.
- Optional extras from the brief (recurring bookings, next-5-days suggestion, minimum rooms) are not implemented.
