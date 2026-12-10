package com.example.carpark.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "carpark.capacity=2")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ParkingApiTest {

    private static final Instant NOON = Instant.parse("2026-01-01T12:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private Clock clock;

    @BeforeEach
    void setTime() {
        when(clock.instant()).thenReturn(NOON);
    }

    @Test
    void parksAndBillsAVehicle() throws Exception {
        park("AB12CDE", 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleReg").value("AB12CDE"))
                .andExpect(jsonPath("$.spaceNumber").value(1))
                .andExpect(jsonPath("$.timeIn").value("2026-01-01T12:00:00Z"));
        expectOccupancy(1, 1);

        when(clock.instant()).thenReturn(NOON.plusSeconds(11 * 60));

        bill("AB12CDE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleReg").value("AB12CDE"))
                .andExpect(jsonPath("$.vehicleCharge").value(4.20))
                .andExpect(jsonPath("$.timeIn").value("2026-01-01T12:00:00Z"))
                .andExpect(jsonPath("$.timeOut").value("2026-01-01T12:11:00Z"));
        expectOccupancy(2, 0);
    }

    @Test
    void ignoresCaseAndSpacesInRegistration() throws Exception {
        park("ab12 cde", 1).andExpect(jsonPath("$.vehicleReg").value("AB12CDE"));

        park("AB12CDE", 1).andExpect(status().isConflict());
        bill(" Ab12 Cde ").andExpect(status().isOk());
    }

    @Test
    void rejectsVehicleWhenFull() throws Exception {
        park("ONE", 1);
        park("TWO", 1);

        park("THREE", 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The car park is full"));
    }

    @Test
    void cannotBillTheSameVehicleTwice() throws Exception {
        park("ONE", 1);
        bill("ONE").andExpect(status().isOk());

        bill("ONE").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "{}",
            "not json",
            "{\"vehicleReg\": \"AB12CDE\"}",
            "{\"vehicleType\": 1}",
            "{\"vehicleReg\": \"   \", \"vehicleType\": 1}",
            "{\"vehicleReg\": \"ABCDEFGHIJKLMNOPQRSTU\", \"vehicleType\": 1}",
            "{\"vehicleReg\": \"AB12CDE\", \"vehicleType\": 0}",
            "{\"vehicleReg\": \"AB12CDE\", \"vehicleType\": 4}",
            "{\"vehicleReg\": \"AB12CDE\", \"vehicleType\": 1.5}",
            "{\"vehicleReg\": \"AB12CDE\", \"vehicleType\": \"small\"}",
    })
    void rejectsBadParkRequest(String body) throws Exception {
        postJson("/parking", body).andExpect(status().isBadRequest());

        expectOccupancy(2, 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"vehicleReg\": \"\"}"})
    void rejectsBadBillRequest(String body) throws Exception {
        postJson("/parking/bill", body).andExpect(status().isBadRequest());
    }

    private ResultActions park(String vehicleReg, int vehicleType) throws Exception {
        return postJson("/parking", """
                {"vehicleReg": "%s", "vehicleType": %d}""".formatted(vehicleReg, vehicleType));
    }

    private ResultActions bill(String vehicleReg) throws Exception {
        return postJson("/parking/bill", """
                {"vehicleReg": "%s"}""".formatted(vehicleReg));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectOccupancy(int available, int occupied) throws Exception {
        mockMvc.perform(get("/parking"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSpaces").value(available))
                .andExpect(jsonPath("$.occupiedSpaces").value(occupied));
    }
}
