package com.example.carpark.api;

import java.math.BigDecimal;
import java.time.Instant;

public record BillResponse(String vehicleReg,
                           BigDecimal vehicleCharge,
                           Instant timeIn,
                           Instant timeOut) {
}
