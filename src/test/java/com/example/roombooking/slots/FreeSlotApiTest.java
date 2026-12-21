package com.example.roombooking.slots;

import com.example.roombooking.TestClockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClockConfig.class)
@Transactional
class FreeSlotApiTest {

    private static final String DAY = "2030-01-07";

    @Autowired
    MockMvc mvc;

    @Test
    void commonFreeSlotsMatchAcceptanceExample() throws Exception {
        book(2, "13:15", "13:45", "b@x.com");
        book(1, "10:00", "11:00", "a@x.com");
        book(1, "13:00", "14:00", "b@x.com");
        book(2, "09:30", "10:30", "a@x.com");

        slots(30, "a@x.com,b@x.com")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].start").value(DAY + "T09:00:00"))
                .andExpect(jsonPath("$[0].end").value(DAY + "T09:30:00"))
                .andExpect(jsonPath("$[1].start").value(DAY + "T11:00:00"))
                .andExpect(jsonPath("$[1].end").value(DAY + "T13:00:00"))
                .andExpect(jsonPath("$[2].start").value(DAY + "T14:00:00"))
                .andExpect(jsonPath("$[2].end").value(DAY + "T18:00:00"));
    }

    @Test
    void cancelledBookingsDoNotMakeAttendeesBusy() throws Exception {
        long id = book(1, "10:00", "11:00", "a@x.com");
        mvc.perform(post("/api/bookings/" + id + "/cancel")).andExpect(status().isOk());

        slots(30, "a@x.com").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].start").value(DAY + "T09:00:00"))
                .andExpect(jsonPath("$[0].end").value(DAY + "T18:00:00"));
    }

    @Test
    void roomsListedAreActiveBigEnoughAndFreeForWholeSlot() throws Exception {
        // a@x.com is busy 09:00-10:00 in Everest(1). Someone else holds Kilimanjaro(2) 15:00-16:00.
        book(1, "09:00", "10:00", "a@x.com");
        book(2, "15:00", "16:00", "z@x.com");

        slots(60, "a@x.com,b@x.com")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].start").value(DAY + "T10:00:00"))
                .andExpect(jsonPath("$[0].availableRooms[*].name", hasItem("Everest")))
                .andExpect(jsonPath("$[0].availableRooms[*].name", not(hasItem("Kilimanjaro"))))
                .andExpect(jsonPath("$[0].availableRooms[*].name", not(hasItem("Vinson"))));
    }

    @Test
    void invalidParametersReturn400PerField() throws Exception {
        mvc.perform(get("/api/free-slots").param("date", DAY).param("duration", "0").param("attendees", "nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.duration").exists())
                .andExpect(jsonPath("$.fieldErrors.attendees").exists());
        mvc.perform(get("/api/free-slots").param("date", "bad").param("duration", "30").param("attendees", "a@x.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.date").exists());
    }

    @Test
    void retryWithSameIdempotencyKeyCreatesOnlyOneBooking() throws Exception {
        String json = bookingJson(1, "10:00", "11:00", "a@x.com");
        long first = id(mvc.perform(post("/api/bookings").header("Idempotency-Key", "retry-1")
                .contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isCreated()));

        mvc.perform(post("/api/bookings").header("Idempotency-Key", "retry-1")
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(first))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("Idempotent-Replayed", "true"));

        mvc.perform(get("/api/rooms/1/bookings").param("date", DAY)).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void reusingIdempotencyKeyForDifferentRequestIsRejected() throws Exception {
        mvc.perform(post("/api/bookings").header("Idempotency-Key", "k-2").contentType(MediaType.APPLICATION_JSON)
                .content(bookingJson(1, "10:00", "11:00", "a@x.com"))).andExpect(status().isCreated());
        mvc.perform(post("/api/bookings").header("Idempotency-Key", "k-2").contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(1, "12:00", "13:00", "a@x.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['Idempotency-Key']").exists());
    }

    private ResultActions slots(int duration, String attendees) throws Exception {
        return mvc.perform(get("/api/free-slots").param("date", DAY)
                .param("duration", String.valueOf(duration)).param("attendees", attendees));
    }

    private long book(long roomId, String start, String end, String organiser) throws Exception {
        return id(mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                .content(bookingJson(roomId, start, end, organiser))).andExpect(status().isCreated()));
    }

    private static String bookingJson(long roomId, String start, String end, String organiser) {
        return """
                {"roomId":%d,"title":"Sync","organiserEmail":"%s","start":"%sT%s","end":"%sT%s"}"""
                .formatted(roomId, organiser, DAY, start, DAY, end);
    }

    private static long id(ResultActions result) throws Exception {
        String json = result.andReturn().getResponse().getContentAsString();
        return Long.parseLong(json.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));
    }
}
