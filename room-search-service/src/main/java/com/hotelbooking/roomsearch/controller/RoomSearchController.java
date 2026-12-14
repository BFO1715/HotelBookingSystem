
package com.hotelbooking.roomsearch.controller;

import com.hotelbooking.roomsearch.model.Location;
import com.hotelbooking.roomsearch.model.Room;
import com.hotelbooking.roomsearch.service.RoomSearchService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RoomSearchController {

    private final RoomSearchService roomSearchService;

    public RoomSearchController(RoomSearchService roomSearchService) {
        this.roomSearchService = roomSearchService;
    }

    @GetMapping("/locations")
    public List<Location> getAllLocations() {
        return roomSearchService.getAllLocations();
    }

    @GetMapping("/locations/{id}")
    public ResponseEntity<Location> getLocationById(
            @PathVariable Long id) {

        return roomSearchService.getLocationById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/rooms")
    public List<Room> getAllRooms() {
        return roomSearchService.getAllRooms();
    }

    @GetMapping("/rooms/{id}")
    public ResponseEntity<Room> getRoomById(
            @PathVariable Long id) {

        return roomSearchService.getRoomById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/locations/{id}/room")
    public ResponseEntity<Room> getRoomByLocation(
            @PathVariable Long id) {

        return roomSearchService.getRoomByLocationId(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}