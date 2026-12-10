package com.example.carpark.parking;

public class VehicleAlreadyParkedException extends RuntimeException {

    public VehicleAlreadyParkedException(String vehicleReg) {
        super("Vehicle %s is already parked".formatted(vehicleReg));
    }
}
