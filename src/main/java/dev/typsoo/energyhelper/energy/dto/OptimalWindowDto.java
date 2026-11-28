package dev.typsoo.energyhelper.energy.dto;

import java.time.Instant;

public record OptimalWindowDto(
        Instant startTime,
        Instant endTime,
        double averageCleanEnergyPerc
) {
}
