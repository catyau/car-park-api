package com.example.carpark.parking;

public class VehicleNotFoundException extends RuntimeException {

    public VehicleNotFoundException(String vehicleReg) {
        super("Vehicle %s is not parked here".formatted(vehicleReg));
    }
}
