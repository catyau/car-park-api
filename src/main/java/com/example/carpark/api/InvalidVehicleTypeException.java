package com.example.carpark.api;

public class InvalidVehicleTypeException extends RuntimeException {

    public InvalidVehicleTypeException(int code) {
        super("vehicleType must be 1, 2 or 3, but was %d".formatted(code));
    }
}
