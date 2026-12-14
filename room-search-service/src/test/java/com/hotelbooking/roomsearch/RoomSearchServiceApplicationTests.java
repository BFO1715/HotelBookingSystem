
package com.hotelbooking.roomsearch;

import com.hotelbooking.roomsearch.repository.LocationRepository;
import com.hotelbooking.roomsearch.repository.RoomRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
    "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration"
})
class RoomSearchServiceApplicationTests {

    @MockitoBean
    private LocationRepository locationRepository;

    @MockitoBean
    private RoomRepository roomRepository;

    @Test
    void contextLoads() {
    }
}


