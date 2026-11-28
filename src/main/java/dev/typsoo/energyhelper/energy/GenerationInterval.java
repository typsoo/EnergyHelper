package dev.typsoo.energyhelper.energy;

import java.time.Instant;
import java.util.Map;

record GenerationInterval(
        Instant from,
        Instant to,
        Map<String, Double> fuelPercentages,
        double cleanEnergyPerc
) {
}
