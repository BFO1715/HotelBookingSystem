
package com.hotelbooking.roomsearch.service;

import com.hotelbooking.roomsearch.model.Location;
import com.hotelbooking.roomsearch.model.Room;
import com.hotelbooking.roomsearch.repository.LocationRepository;
import com.hotelbooking.roomsearch.repository.RoomRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class RoomSearchService {

    private final LocationRepository locationRepository;
    private final RoomRepository roomRepository;

    public RoomSearchService(
            LocationRepository locationRepository,
            RoomRepository roomRepository) {
        this.locationRepository = locationRepository;
        this.roomRepository = roomRepository;
    }

    public List<Location> getAllLocations() {
        return locationRepository.findAll();
    }

    public Optional<Location> getLocationById(Long id) {
        return locationRepository.findById(id);
    }

    public Optional<Location> getLocationByName(String name) {
        return locationRepository.findByNameIgnoreCase(name);
    }

    public List<Room> getAllRooms() {
        return roomRepository.findAll();
    }

    public Optional<Room> getRoomById(Long id) {
        return roomRepository.findById(id);
    }

    public Optional<Room> getRoomByLocationId(Long locationId) {
        return roomRepository.findByLocationLocationId(locationId);
    }
}
