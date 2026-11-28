package dev.typsoo.energyhelper.energy.dto;

import java.time.LocalDate;
import java.util.Map;

public record DailyEnergyMixDto(
        LocalDate date,
        double cleanEnergyPerc,
        Map<String, Double> averageFuelPerc,
        int intervalsCount,
        boolean partial
) {
}
