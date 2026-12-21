package com.example.roombooking.booking;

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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClockConfig.class)
@Transactional
class BookingApiTest {

    private static final String DAY = "2030-01-07";

    @Autowired
    MockMvc mvc;

    @Test
    void overlappingBookingIsRejectedButAdjacentOneIsAccepted() throws Exception {
        long first = id(book(1, "10:00", "11:00").andExpect(status().isCreated()));

        book(1, "10:30", "11:30")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.conflictingBookingId").value(first))
                .andExpect(jsonPath("$.message").value(containsString("booking " + first)));

        book(1, "11:00", "12:00").andExpect(status().isCreated());
    }

    @Test
    void bookingThatCoversAnExistingOneIsRejected() throws Exception {
        book(1, "10:00", "10:30").andExpect(status().isCreated());
        book(1, "09:00", "12:00").andExpect(status().isConflict());
    }

    @Test
    void sameTimeInDifferentRoomIsAllowed() throws Exception {
        book(1, "10:00", "11:00").andExpect(status().isCreated());
        book(2, "10:00", "11:00").andExpect(status().isCreated());
    }

    @Test
    void cancelledBookingNoLongerBlocksTheRoom() throws Exception {
        long id = id(book(1, "10:00", "11:00"));
        mvc.perform(post("/api/bookings/" + id + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        book(1, "10:00", "11:00").andExpect(status().isCreated());
    }

    @Test
    void organiserIsAlwaysAnAttendee() throws Exception {
        book(1, "10:00", "11:00")
                .andExpect(jsonPath("$.attendees", hasSize(2)))
                .andExpect(jsonPath("$.attendees[0]").value("org@x.com"));
    }

    @Test
    void listsRoomBookingsForDateInTimeOrder() throws Exception {
        book(1, "14:00", "15:00");
        book(1, "09:00", "10:00");
        mvc.perform(get("/api/rooms/1/bookings").param("date", DAY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].start").value(DAY + "T09:00:00"));
    }

    @Test
    void getReturnsBookingAndUnknownIdsReturn404() throws Exception {
        long id = id(book(1, "10:00", "11:00"));
        mvc.perform(get("/api/bookings/" + id)).andExpect(status().isOk());
        mvc.perform(get("/api/bookings/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        book(99999, "10:00", "11:00").andExpect(status().isNotFound());
        mvc.perform(get("/api/rooms/99999/bookings").param("date", DAY)).andExpect(status().isNotFound());
    }

    @Test
    void businessRulesReturn400WithFieldMessages() throws Exception {
        book(1, "08:30", "09:30").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.start").exists());
        book(1, "17:00", "18:15").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.end").exists());
        book(1, "11:00", "10:00").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.end").exists());
        book(1, "10:10", "11:00").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.start").exists());
        book(1, "09:00", "13:15").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.end").exists());
        book(1, "09:00", "13:00").andExpect(status().isCreated());
    }

    @Test
    void pastAndMultiDayBookingsAreRejected() throws Exception {
        submit(body(1, "2029-12-31T10:00", "2029-12-31T11:00", "[]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.start").value("must not be in the past"));
        submit(body(1, DAY + "T17:00", "2030-01-08T10:00", "[]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.end").exists());
    }

    @Test
    void attendeesBeyondCapacityAreRejected() throws Exception {
        // Room 1 (Everest) seats 4: organiser + 4 attendees = 5
        submit(body(1, DAY + "T10:00", DAY + "T11:00", "[\"a@x.com\",\"b@x.com\",\"c@x.com\",\"d@x.com\"]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.attendees").exists());
    }

    @Test
    void inactiveRoomIsRejected() throws Exception {
        book(6, "10:00", "11:00").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.roomId").exists());
    }

    @Test
    void missingFieldsReturnOneMessagePerField() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organiserEmail\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.roomId").value("is required"))
                .andExpect(jsonPath("$.fieldErrors.title").value("is required"))
                .andExpect(jsonPath("$.fieldErrors.organiserEmail").value("must be a valid email"))
                .andExpect(jsonPath("$.fieldErrors.start").value("is required"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed JSON request body"));
    }

    private ResultActions book(long roomId, String start, String end) throws Exception {
        return submit(body(roomId, DAY + "T" + start, DAY + "T" + end, "[\"guest@x.com\"]"));
    }

    private ResultActions submit(String json) throws Exception {
        return mvc.perform(post("/api/bookings")
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String body(long roomId, String start, String end, String attendees) {
        return """
                {"roomId":%d,"title":"Sync","organiserEmail":"Org@X.com","attendees":%s,"start":"%s","end":"%s"}"""
                .formatted(roomId, attendees, start, end);
    }

    private static long id(ResultActions result) throws Exception {
        String json = result.andReturn().getResponse().getContentAsString();
        return Long.parseLong(json.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));
    }
}
