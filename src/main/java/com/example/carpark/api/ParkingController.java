package com.example.carpark.api;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.example.carpark.parking.CarPark;
import com.example.carpark.parking.Occupancy;
import com.example.carpark.parking.ParkedVehicle;
import com.example.carpark.pricing.ChargeCalculator;
import com.example.carpark.pricing.VehicleType;

@RestController
@RequestMapping("/parking")
public class ParkingController {

    private static final Logger log = LoggerFactory.getLogger(ParkingController.class);

    private final CarPark carPark;
    private final ChargeCalculator chargeCalculator;
    private final Clock clock;

    public ParkingController(CarPark carPark, ChargeCalculator chargeCalculator, Clock clock) {
        this.carPark = carPark;
        this.chargeCalculator = chargeCalculator;
        this.clock = clock;
    }

    @GetMapping
    public Occupancy occupancy() {
        return carPark.occupancy();
    }

    @PostMapping
    public ParkResponse park(@Valid @RequestBody ParkRequest request) {
        VehicleType type = VehicleType.fromCode(request.vehicleType())
                .orElseThrow(() -> new InvalidVehicleTypeException(request.vehicleType()));

        ParkedVehicle vehicle = carPark.park(normalise(request.vehicleReg()), type, clock.instant());
        log.info("Vehicle {} parked in space {}", vehicle.vehicleReg(), vehicle.spaceNumber());

        return new ParkResponse(vehicle.vehicleReg(), vehicle.spaceNumber(), vehicle.timeIn());
    }

    @PostMapping("/bill")
    public BillResponse bill(@Valid @RequestBody BillRequest request) {
        ParkedVehicle vehicle = carPark.leave(normalise(request.vehicleReg()));
        Instant timeOut = clock.instant();
        var charge = chargeCalculator.calculate(vehicle.type(), Duration.between(vehicle.timeIn(), timeOut));
        log.info("Vehicle {} left space {}, charged {} GBP", vehicle.vehicleReg(), vehicle.spaceNumber(), charge);

        return new BillResponse(vehicle.vehicleReg(), charge, vehicle.timeIn(), timeOut);
    }

    // "ab12 cde" and "AB12CDE" are the same number plate
    private static String normalise(String vehicleReg) {
        return vehicleReg.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
    }
}
