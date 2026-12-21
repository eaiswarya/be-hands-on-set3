package com.example.roombooking.booking;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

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
}
