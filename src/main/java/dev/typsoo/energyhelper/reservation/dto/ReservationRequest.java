package dev.typsoo.energyhelper.reservation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record ReservationRequest(
        @NotNull(message = "Charger ID is required")
        Long chargerId,

        @NotNull(message = "Start time is required")
        Instant startTime,

        @NotNull(message = "Duration in hours is required")
        @Min(value = 1, message = "Duration must be between 1 and 6 full hours")
        @Max(value = 6, message = "Duration must be between 1 and 6 full hours")
        Integer durationHours
) {
}
