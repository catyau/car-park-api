package com.example.carpark.parking;

import java.time.Instant;

import com.example.carpark.pricing.VehicleType;

public record ParkedVehicle(String vehicleReg,
                            VehicleType type,
                            int spaceNumber,
                            Instant timeIn) {
}
