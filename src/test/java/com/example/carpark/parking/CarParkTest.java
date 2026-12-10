package com.example.carpark.parking;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import org.junit.jupiter.api.Test;
import com.example.carpark.pricing.VehicleType;

class CarParkTest {

    @Test
    void reusesTheLowestFreeSpace() {
        var carPark = new CarPark(3);
        park(carPark, "A");
        park(carPark, "B");
        park(carPark, "C");

        carPark.leave("B");
        carPark.leave("A");

        assertThat(park(carPark, "D").spaceNumber()).isEqualTo(1);
        assertThat(park(carPark, "E").spaceNumber()).isEqualTo(2);
    }

    @Test
    void neverGivesTheSameSpaceToTwoVehicles() throws Exception {
        var carPark = new CarPark(100);

        List<Integer> spaces = runConcurrently(500, i -> () -> {
            try {
                return park(carPark, "CAR" + i).spaceNumber();
            } catch (CarParkFullException e) {
                return null;
            }
        });

        assertThat(spaces).filteredOn(Objects::nonNull).hasSize(100).doesNotHaveDuplicates();
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(0, 100));
    }

    @Test
    void parksTheSameVehicleOnlyOnce() throws Exception {
        var carPark = new CarPark(100);

        List<Boolean> results = runConcurrently(50, i -> () -> {
            try {
                park(carPark, "SAME");
                return true;
            } catch (VehicleAlreadyParkedException e) {
                return false;
            }
        });

        assertThat(results).containsOnlyOnce(true);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(99, 1));
    }

    private static ParkedVehicle park(CarPark carPark, String vehicleReg) {
        return carPark.park(vehicleReg, VehicleType.SMALL, Instant.now());
    }

    // Starts all tasks at the same moment and collects their results
    private static <T> List<T> runConcurrently(int count, IntFunction<Callable<T>> taskFactory) throws Exception {
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                Callable<T> task = taskFactory.apply(i);
                futures.add(executor.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();

            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }
}
