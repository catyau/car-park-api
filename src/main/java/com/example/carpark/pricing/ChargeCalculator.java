package com.example.carpark.pricing;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.stereotype.Component;

@Component
public class ChargeCalculator {

    private static final int SURCHARGE_INTERVAL_MINUTES = 5;
    private static final BigDecimal SURCHARGE = new BigDecimal("1.00");

    /**
     * Charge = full minutes * rate per minute + £1 for every full 5 minutes.
     */
    public BigDecimal calculate(VehicleType type, Duration parkedFor) {
        long minutes = parkedFor.toMinutes();

        BigDecimal timeCharge = type.ratePerMinute().multiply(BigDecimal.valueOf(minutes));
        BigDecimal surcharges = SURCHARGE.multiply(BigDecimal.valueOf(minutes / SURCHARGE_INTERVAL_MINUTES));

        return timeCharge.add(surcharges);
    }
}
