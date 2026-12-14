
package com.hotelbooking.roomsearch.repository;

import com.hotelbooking.roomsearch.model.Location;
import com.hotelbooking.roomsearch.model.Room;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(
    replace = AutoConfigureTestDatabase.Replace.NONE
)
@Testcontainers
class RoomRepositoryIntegrationTest {

    @Container
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Test
    void saveAndRetrieveRoomByLocation() {

        Location location = locationRepository.save(
                new Location("Edinburgh")
        );

        Room room = roomRepository.save(
                new Room(
                        location,
                        20,
                        new BigDecimal("150.00")
                )
        );

        Optional<Room> result =
                roomRepository.findByLocationLocationId(
                        location.getLocationId()
                );

        assertTrue(result.isPresent());
        assertEquals(room.getRoomId(), result.get().getRoomId());
        assertEquals(20, result.get().getCapacity());
        assertEquals(
                0,
                new BigDecimal("150.00")
                        .compareTo(result.get().getBasePrice())
        );
    }

    @Test
    void findLocationByNameIgnoreCase() {

        locationRepository.save(
                new Location("Glasgow")
        );

        Optional<Location> result =
                locationRepository.findByNameIgnoreCase("glasgow");

        assertTrue(result.isPresent());
        assertEquals("Glasgow", result.get().getName());
    }

    @Test
    void returnEmptyForNonExistentRoom() {

        Optional<Room> result =
                roomRepository.findById(999L);

        assertTrue(result.isEmpty());
    }
}
