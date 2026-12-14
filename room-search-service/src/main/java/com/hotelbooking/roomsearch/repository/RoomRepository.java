
package com.hotelbooking.roomsearch.repository;

import com.hotelbooking.roomsearch.model.Room;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoomRepository
        extends JpaRepository<Room, Long> {

    Optional<Room> findByLocationLocationId(Long locationId);
}
