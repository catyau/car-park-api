package com.example.carpark.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChargeCalculatorTest {

    private final ChargeCalculator calculator = new ChargeCalculator();

    @ParameterizedTest(name = "{0} car parked for {1}s costs £{2}")
    @CsvSource({
            "SMALL,     0,  0.00",
            "SMALL,    59,  0.00",
            "SMALL,    60,  0.10",
            "SMALL,   299,  0.40",
            "SMALL,   300,  1.50",
            "SMALL,   600,  3.00",
            "MEDIUM,  240,  0.80",
            "MEDIUM,  300,  2.00",
            "LARGE,   300,  3.00",
            "LARGE,   660,  6.40",
            "LARGE, 86400,  864.00",
    })
    void calculatesCharge(VehicleType type, long seconds, String expected) {
        assertThat(calculator.calculate(type, Duration.ofSeconds(seconds))).isEqualByComparingTo(expected);
    }
}
