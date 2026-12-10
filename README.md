# Car Park API

A small REST API for managing a car park. Java 21+, Spring Boot 4, state kept in memory.

## Prerequisites

- **JDK 21 or newer.** Check with `java -version`. If you have several JDKs installed, make sure `JAVA_HOME` points to a suitable one.
- **Internet access for the first build**, to download Maven and the dependencies. The application itself makes no network calls.
- **Port 8080 free.** To use another port, change `server.port` in `src/main/resources/application.properties`.

You do not need to install Maven (the wrapper is included), a database or any API keys.

## How to run

```bash
./mvnw spring-boot:run          # Linux / macOS
.\mvnw.cmd spring-boot:run      # Windows
```

The API starts on `http://localhost:8080`.

Run the tests:

```bash
./mvnw test                     # Linux / macOS
.\mvnw.cmd test                 # Windows
```

The tests cover three levels:

- `CarParkScenarioTest`: end-to-end scenarios against a running server, including filling up the car park, reusing freed spaces, billing and simultaneous requests
- `ParkingApiTest`: each endpoint and its error cases
- `CarParkTest` and `ChargeCalculatorTest`: concurrency and pricing boundaries

The car park has 100 spaces. To change that, edit `carpark.capacity` in `src/main/resources/application.properties`.

## API

| Method | Path            | Description                          |
|--------|-----------------|--------------------------------------|
| GET    | `/parking`      | Number of available and occupied spaces |
| POST   | `/parking`      | Park a vehicle in the first free space |
| POST   | `/parking/bill` | Free the space and return the charge |

`vehicleType` is `1` (small), `2` (medium) or `3` (large).

### Examples

These use bash syntax. On Windows, run them in Git Bash.

```bash
curl http://localhost:8080/parking
# {"availableSpaces":100,"occupiedSpaces":0}

curl -X POST http://localhost:8080/parking \
  -H "Content-Type: application/json" \
  -d '{"vehicleReg": "AB12CDE", "vehicleType": 2}'
# {"vehicleReg":"AB12CDE","spaceNumber":1,"timeIn":"2026-01-01T12:00:00Z"}

curl -X POST http://localhost:8080/parking/bill \
  -H "Content-Type: application/json" \
  -d '{"vehicleReg": "AB12CDE"}'
# {"vehicleReg":"AB12CDE","vehicleCharge":4.20,"timeIn":"2026-01-01T12:00:00Z","timeOut":"2026-01-01T12:11:00Z"}
```

### Errors

Errors are returned as JSON, with a readable message in the `detail` field.

| Status | When |
|--------|------|
| 400    | Malformed JSON, missing or blank field, registration longer than 20 characters, `vehicleType` not 1, 2 or 3 |
| 404    | Billing a vehicle that is not parked |
| 409    | Car park is full, or the vehicle is already parked |

## Project structure

```
api/       HTTP layer: controller, request/response records, error handling
parking/   Car park state: who is parked where
pricing/   Vehicle types and charge calculation
```

## Assumptions

- **Only full minutes are charged.** Staying 59 seconds is free.
- **The £1 charge applies to every full 5 minutes**, on top of the per-minute rate. For example, a medium car parked for 11 minutes pays 11 × £0.20 + 2 × £1 = £4.20.
- **The `POST /parking` response includes `spaceNumber`.** The description says the endpoint returns the space number, but the example response does not show it, so I return it together with the documented fields.
- **"First available space" means the lowest free number**, starting from 1.
- Every vehicle takes exactly one space, whatever its size.
- Registrations ignore case and spaces: `ab12 cde` and `AB12CDE` are the same vehicle. The format is not validated further, so foreign and personalised plates work.
- Times are in UTC (ISO-8601).

## Design decisions and trade-offs

- **Concurrency:** all state lives in one class, `CarPark`, whose methods are `synchronized`. Two requests can never get the same space, and a vehicle cannot be parked or billed twice. A single lock is easy to reason about, and each operation is so short that contention is not a concern at this scale. Finer-grained locking would add complexity for no real gain.
- **Money** is calculated with `BigDecimal` to avoid rounding errors. It is still a plain number in JSON, as the spec requires.
- **No service layer or repository interface.** With three endpoints and one in-memory store they would only pass calls through.
- **`Clock` is injected**, so tests control time instead of sleeping.

## Questions I would have asked

1. What is the capacity of the car park?
2. Should a started minute (or a started 5-minute block) be charged, or only completed ones?
3. Should `spaceNumber` be part of the `POST /parking` response?
4. Do larger vehicles need larger or multiple spaces?
5. Is there a maximum daily charge? Currently a large car pays £864 for 24 hours.

## What I would do next

- Persist the state, so a restart does not lose parked vehicles. This was excluded by the requirements.
- Move prices to configuration, so they can change without a code change.
- Add authentication.
- Publish an OpenAPI description of the endpoints.
- Add health checks and metrics with Spring Boot Actuator.
