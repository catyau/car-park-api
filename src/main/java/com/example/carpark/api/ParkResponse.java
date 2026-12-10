package com.example.carpark.api;

import java.time.Instant;

public record ParkResponse(String vehicleReg,
                           int spaceNumber,
                           Instant timeIn) {
}
