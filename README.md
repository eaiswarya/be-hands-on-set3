# be-hands-on-set3 — Meeting Room Booking Service

Spring Boot 3.5 / Java 21 service for booking meeting rooms, finding common free slots, and booking safely under concurrent load.

| # | Question | PR link |
|---|---|---|
| 1 | Room Booking API | _pending_ |
| 2 | Free Slots & Safe Booking | _pending_ |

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
