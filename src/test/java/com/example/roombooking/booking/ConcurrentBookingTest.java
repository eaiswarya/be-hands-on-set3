package com.example.roombooking.booking;

import com.example.roombooking.TestClockConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real HTTP requests on real threads, each in its own transaction, against its own in-memory database.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000")
@Import(TestClockConfig.class)
class ConcurrentBookingTest {

    private static final int REQUESTS = 20;
    private static final String BODY = """
            {"roomId":1,"title":"Race","organiserEmail":"%s","start":"2030-01-07T10:00","end":"2030-01-07T11:00"}""";

    @Autowired
    TestRestTemplate http;

    @Autowired
    BookingRepository bookings;

    @AfterEach
    void cleanUp() {
        bookings.deleteAll();
    }

    @Test
    void twentySimultaneousBookingsForSameSlotYieldExactlyOne() throws Exception {
        List<Integer> statuses = fireConcurrently(i -> headers(null), i -> BODY.formatted("user" + i + "@x.com"));

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(REQUESTS - 1);
        assertThat(bookings.count()).isEqualTo(1);
    }

    @Test
    void simultaneousRetriesWithSameKeyCreateOneBooking() throws Exception {
        List<Integer> statuses = fireConcurrently(i -> headers("same-key"), i -> BODY.formatted("org@x.com"));

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 200).hasSize(REQUESTS - 1);
        assertThat(bookings.count()).isEqualTo(1);
    }

    private List<Integer> fireConcurrently(java.util.function.IntFunction<HttpHeaders> headers,
                                           java.util.function.IntFunction<String> body) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < REQUESTS; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    go.await();
                    return http.postForEntity("/api/bookings", new HttpEntity<>(body.apply(n), headers.apply(n)),
                            String.class).getStatusCode().value();
                }));
            }
            go.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : futures) {
                statuses.add(f.get());
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }

    private static HttpHeaders headers(String idempotencyKey) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (idempotencyKey != null) {
            h.set("Idempotency-Key", idempotencyKey);
        }
        return h;
    }
}
