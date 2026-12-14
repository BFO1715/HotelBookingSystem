
package com.hotelbooking.roomsearch.controller;

import com.hotelbooking.roomsearch.model.Location;
import com.hotelbooking.roomsearch.model.Room;
import com.hotelbooking.roomsearch.service.RoomSearchService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoomSearchControllerTest {

    private final RoomSearchService service =
            mock(RoomSearchService.class);

    private final RoomSearchController controller =
            new RoomSearchController(service);

    @Test
    void getAllLocationsReturnsLocations() {
        Location location = new Location("Edinburgh");

        when(service.getAllLocations())
                .thenReturn(List.of(location));

        List<Location> result = controller.getAllLocations();

        assertEquals(1, result.size());
        assertEquals("Edinburgh", result.get(0).getName());
    }

    @Test
    void getRoomByIdReturnsRoom() {
        Location location = new Location("Edinburgh");
        Room room = new Room(
                location, 20, new BigDecimal("150.00"));

        when(service.getRoomById(1L))
                .thenReturn(Optional.of(room));

        ResponseEntity<Room> response =
                controller.getRoomById(1L);

        assertEquals(HttpStatus.OK,
                response.getStatusCode());
        assertSame(room, response.getBody());
    }

    @Test
    void getRoomByIdReturns404WhenMissing() {
        when(service.getRoomById(999L))
                .thenReturn(Optional.empty());

        ResponseEntity<Room> response =
                controller.getRoomById(999L);

        assertEquals(HttpStatus.NOT_FOUND,
                response.getStatusCode());
    }
}
