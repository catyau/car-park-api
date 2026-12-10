package com.example.carpark.parking;

public class CarParkFullException extends RuntimeException {

    public CarParkFullException() {
        super("The car park is full");
    }
}
