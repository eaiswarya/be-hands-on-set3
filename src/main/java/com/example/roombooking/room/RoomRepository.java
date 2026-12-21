package com.example.roombooking.room;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {

    /**
     * SELECT ... FOR UPDATE on the room row. Serialises concurrent bookings for the same room
     * in the database, so it also holds across multiple app instances.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);

    List<Room> findByActiveTrueAndCapacityGreaterThanEqualOrderByCapacityAscNameAsc(int capacity);
}
