# EnergyHelper — Backend

REST API backend part of an app built for the Codibly
IT Academy recruitment task.

- **Live API:** https://energyhelper.onrender.com/
- **Live Application:** https://energyhelperfront.vercel.app/
- **Frontend Repository:** https://github.com/typsoo/EnergyHelperFront

## Tech Stack

- Java 25, Spring Boot 4.2, Gradle
- Spring Web MVC, Spring RestClient, Jakarta Validation
- Spring Data JPA with Hibernate, PostgreSQL on Neon, Flyway
- Spring Cache with Caffeine and Spring Boot Actuator
- JUnit 5, Mockito, AssertJ, Spring Boot Test

## Running Locally

Requires JDK 25 and a PostgreSQL database. Flyway automatically creates the schema and seeds 5 London charging stations on startup.

```bash
cp .env.example .env
./gradlew bootRun
```

To run the test suite:

```bash
./gradlew test
```

## API Overview

All endpoints are exposed under `/api/v1`:

- `GET /api/v1/energy-mix` — 3-day UK generation mix averages, clean energy share, and partial-day flag
- `GET /api/v1/energy-mix/optimal-window?hours=1..6` — cleanest continuous charging window within the next 48 hours
- `GET /api/v1/chargers` — available charging stations with coordinates and power ratings
- `GET /api/v1/reservations` — active reservations with optional `chargerId`, `from`, and `to` query filters
- `POST /api/v1/reservations` — create a 1 to 6 hour reservation for a selected charger
- `DELETE /api/v1/reservations/{id}` — cancel a reservation and release its time slot

## Key Architectural Decisions

1. **Package-by-Feature Structure**
   I organized the code around domain modules — `charger`, `energy`, `reservation`, and `common` — rather than global technical layers, keeping internal classes package-private so modules only communicate through explicit service methods.

2. **Caching External Forecast Data**
   I added Caffeine caching on the Carbon Intensity API client so the backend does not query the external API too often and all requests across the application respond much faster.

3. **Database-Level Overlap Check**
   Alongside service validation, PostgreSQL itself checks whether active reservations on the same charger overlap.

## Testing Strategy

I focused tests on core business logic and external integration points: isolated unit tests with a fixed UTC `Clock` cover the 3-day averages, gap forward-filling, the 48-hour sliding window algorithm, and reservation rules, while slice tests verify the Carbon Intensity client cache and REST controller contracts.

