
package com.hotelbooking.roomsearch.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "rooms")
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long roomId;

    @OneToOne(optional = false)
    @JoinColumn(name = "location_id", nullable = false,
                unique = true)
    private Location location;

    @Column(nullable = false)
    private Integer capacity;

    @Column(name = "base_price",
            nullable = false,
            precision = 10,
            scale = 2)
    private BigDecimal basePrice;

    public Room() {}

    public Room(Location location, Integer capacity,
                BigDecimal basePrice) {
        this.location = location;
        this.capacity = capacity;
        this.basePrice = basePrice;
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public Location getLocation() {
        return location;
    }

    public void setLocation(Location location) {
        this.location = location;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(BigDecimal basePrice) {
        this.basePrice = basePrice;
    }
}
