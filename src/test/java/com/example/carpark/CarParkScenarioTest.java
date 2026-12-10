package com.example.carpark;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * End-to-end scenarios: a real server, real HTTP requests, several features working together.
 * Only the clock is faked, so we don't have to wait for minutes to pass.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "carpark.capacity=3")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CarParkScenarioTest {

    private static final Instant START = Instant.parse("2026-01-01T12:00:00Z");

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper json;

    @MockitoBean
    private Clock clock;

    @BeforeEach
    void setTime() {
        atMinute(0);
    }

    @Test
    void fillsUpFreesSpacesAndBillsEveryVehicleCorrectly() {
        assertOccupancy(3, 0);

        // Fill the parking lot with one vehicle of each type
        assertParked(park("SMALL1", 1), 1);
        assertParked(park("MEDIUM1", 2), 2);
        assertParked(park("LARGE1", 3), 3);
        assertOccupancy(0, 3);

        // Nobody else fits
        assertThat(park("LATE1", 1).statusCode()).isEqualTo(409);

        // The medium car leaves after 11 minutes: 11 * 0.20 + 2 * 1.00
        atMinute(11);
        assertCharged(bill("MEDIUM1"), "4.20", 0, 11);
        assertOccupancy(1, 2);

        // The car that was turned away gets exactly the space that was freed
        assertParked(park("LATE1", 1), 2);
        assertOccupancy(0, 3);

        // Everyone else leaves at minute 16, each charged for their own type and time
        atMinute(16);
        assertCharged(bill("SMALL1"), "4.60", 0, 16);   // 16 * 0.10 + 3 * 1.00
        assertCharged(bill("LARGE1"), "9.40", 0, 16);   // 16 * 0.40 + 3 * 1.00
        assertCharged(bill("LATE1"), "1.50", 11, 16);   //  5 * 0.10 + 1 * 1.00
        assertOccupancy(3, 0);

        // A returning vehicle starts from scratch, as a different type if need be
        assertParked(park("MEDIUM1", 3), 1);
        atMinute(18);
        assertCharged(bill("MEDIUM1"), "0.80", 16, 18); //  2 * 0.40
    }

    @Test
    void rejectedRequestsDoNotChangeAnything() {
        assertParked(park("AB12CDE", 2), 1);

        atMinute(3);
        assertThat(park("ab12 cde", 3).statusCode()).isEqualTo(409); // duplicate
        assertThat(park("OTHER", 4).statusCode()).isEqualTo(400);    // unknown type
        assertThat(park("", 1).statusCode()).isEqualTo(400);         // blank registration
        assertThat(bill("UNKNOWN").statusCode()).isEqualTo(404);
        assertOccupancy(2, 1);

        // The original type and arrival time are still in place
        atMinute(10);
        assertCharged(bill("AB12CDE"), "4.00", 0, 10);

        // And no space was lost along the way
        assertParked(park("A", 1), 1);
        assertParked(park("B", 1), 2);
        assertParked(park("C", 1), 3);
    }

    @Test
    void staysConsistentWhenRequestsArriveAtTheSameTime() {
        // 30 cars compete for 3 spaces
        List<HttpResponse<String>> parked = sendAtOnce(IntStream.range(0, 30)
                .mapToObj(i -> parkRequest("CAR" + i, 1))
                .toList());

        List<HttpResponse<String>> winners = parked.stream().filter(r -> r.statusCode() == 200).toList();
        assertThat(winners).extracting(r -> body(r).get("spaceNumber").asInt()).containsExactlyInAnyOrder(1, 2, 3);
        assertThat(parked).filteredOn(r -> r.statusCode() == 409).hasSize(27);
        assertOccupancy(0, 3);

        // One of them tries to pay 20 times at once, but is billed only once
        String vehicleReg = body(winners.getFirst()).get("vehicleReg").asString();
        List<HttpResponse<String>> bills = sendAtOnce(IntStream.range(0, 20)
                .mapToObj(i -> billRequest(vehicleReg))
                .toList());

        assertThat(bills).filteredOn(r -> r.statusCode() == 200).hasSize(1);
        assertThat(bills).filteredOn(r -> r.statusCode() == 404).hasSize(19);
        assertOccupancy(1, 2);
    }

    private void atMinute(int minute) {
        when(clock.instant()).thenReturn(START.plus(Duration.ofMinutes(minute)));
    }

    private HttpResponse<String> park(String vehicleReg, int vehicleType) {
        return send(parkRequest(vehicleReg, vehicleType));
    }

    private HttpResponse<String> bill(String vehicleReg) {
        return send(billRequest(vehicleReg));
    }

    private HttpRequest parkRequest(String vehicleReg, int vehicleType) {
        return post("/parking", """
                {"vehicleReg": "%s", "vehicleType": %d}""".formatted(vehicleReg, vehicleType));
    }

    private HttpRequest billRequest(String vehicleReg) {
        return post("/parking/bill", """
                {"vehicleReg": "%s"}""".formatted(vehicleReg));
    }

    private HttpRequest post(String path, String body) {
        return request(path)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new AssertionError("Request failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Request interrupted", e);
        }
    }

    private List<HttpResponse<String>> sendAtOnce(List<HttpRequest> requests) {
        List<CompletableFuture<HttpResponse<String>>> futures = requests.stream()
                .map(request -> http.sendAsync(request, HttpResponse.BodyHandlers.ofString()))
                .toList();
        return futures.stream().map(CompletableFuture::join).toList();
    }

    private JsonNode body(HttpResponse<String> response) {
        return json.readTree(response.body());
    }

    private void assertParked(HttpResponse<String> response, int expectedSpace) {
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body(response).get("spaceNumber").asInt()).isEqualTo(expectedSpace);
    }

    private void assertCharged(HttpResponse<String> response, String charge, int minuteIn, int minuteOut) {
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode bill = body(response);
        assertThat(bill.get("vehicleCharge").decimalValue()).isEqualByComparingTo(charge);
        assertThat(bill.get("timeIn").asString()).isEqualTo(START.plus(Duration.ofMinutes(minuteIn)).toString());
        assertThat(bill.get("timeOut").asString()).isEqualTo(START.plus(Duration.ofMinutes(minuteOut)).toString());
    }

    private void assertOccupancy(int available, int occupied) {
        HttpResponse<String> response = send(request("/parking").GET().build());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body(response).get("availableSpaces").asInt()).isEqualTo(available);
        assertThat(body(response).get("occupiedSpaces").asInt()).isEqualTo(occupied);
    }
}
