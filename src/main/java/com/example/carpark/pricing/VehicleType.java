package com.example.carpark.pricing;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

public enum VehicleType {

    SMALL(1, "0.10"),
    MEDIUM(2, "0.20"),
    LARGE(3, "0.40");

    private final int code;
    private final BigDecimal ratePerMinute;

    VehicleType(int code, String ratePerMinute) {
        this.code = code;
        this.ratePerMinute = new BigDecimal(ratePerMinute);
    }

    public BigDecimal ratePerMinute() {
        return ratePerMinute;
    }

    public static Optional<VehicleType> fromCode(int code) {
        return Arrays.stream(values())
                .filter(type -> type.code == code)
                .findFirst();
    }
}
