package com.example.carpark.parking;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.IntStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.example.carpark.pricing.VehicleType;

/**
 * In-memory state of the parking lot.
 * All methods are synchronized, so concurrent requests can never get the same space
 * or bill the same vehicle twice.
 */
@Component
public class CarPark {

    private final int capacity;
    private final TreeSet<Integer> freeSpaces = new TreeSet<>();
    private final Map<String, ParkedVehicle> parkedVehicles = new HashMap<>();

    public CarPark(@Value("${carpark.capacity}") int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("carpark.capacity must be at least 1");
        }
        this.capacity = capacity;
        IntStream.rangeClosed(1, capacity).forEach(freeSpaces::add);
    }

    public synchronized ParkedVehicle park(String vehicleReg, VehicleType type, Instant timeIn) {
        if (parkedVehicles.containsKey(vehicleReg)) {
            throw new VehicleAlreadyParkedException(vehicleReg);
        }
        Integer spaceNumber = freeSpaces.pollFirst();
        if (spaceNumber == null) {
            throw new CarParkFullException();
        }
        var vehicle = new ParkedVehicle(vehicleReg, type, spaceNumber, timeIn);
        parkedVehicles.put(vehicleReg, vehicle);
        return vehicle;
    }

    public synchronized ParkedVehicle leave(String vehicleReg) {
        ParkedVehicle vehicle = parkedVehicles.remove(vehicleReg);
        if (vehicle == null) {
            throw new VehicleNotFoundException(vehicleReg);
        }
        freeSpaces.add(vehicle.spaceNumber());
        return vehicle;
    }

    public synchronized Occupancy occupancy() {
        return new Occupancy(freeSpaces.size(), capacity - freeSpaces.size());
    }
}
