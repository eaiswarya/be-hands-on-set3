package com.example.roombooking.booking;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /** Half-open intervals [start, end): back-to-back bookings do not overlap. */
    @Query("""
            select b from Booking b
            where b.room.id = :roomId and b.status = 'CONFIRMED'
              and b.start < :end and b.end > :start
            order by b.start""")
    List<Booking> findOverlapping(@Param("roomId") Long roomId,
                                  @Param("start") LocalDateTime start,
                                  @Param("end") LocalDateTime end);

    List<Booking> findByRoomIdAndStartGreaterThanEqualAndStartLessThanOrderByStartAsc(
            Long roomId, LocalDateTime from, LocalDateTime to);

    Optional<Booking> findByIdempotencyKey(String idempotencyKey);

    /** Confirmed bookings in [from, to) that any of the given people attend, in any room. */
    @Query("""
            select distinct b from Booking b join b.attendees a
            where b.status = 'CONFIRMED' and a in :emails
              and b.start < :to and b.end > :from""")
    List<Booking> findConfirmedAttendedBy(@Param("emails") Collection<String> emails,
                                          @Param("from") LocalDateTime from,
                                          @Param("to") LocalDateTime to);

    @Query("""
            select b from Booking b
            where b.status = 'CONFIRMED' and b.start < :to and b.end > :from""")
    List<Booking> findConfirmedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
