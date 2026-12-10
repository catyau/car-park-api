package com.example.carpark.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ParkRequest(
        @NotBlank @Size(max = 20) String vehicleReg,
        @NotNull Integer vehicleType) {
}
