package dev.typsoo.energyhelper.energy;

import dev.typsoo.energyhelper.common.exceptions.BadRequestException;
import dev.typsoo.energyhelper.common.exceptions.ExternalServiceException;
import dev.typsoo.energyhelper.energy.dto.DailyEnergyMixDto;
import dev.typsoo.energyhelper.energy.dto.OptimalWindowDto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Service
class EnergyMixService {

    private static final int FULL_DAY_INTERVALS = 48;
    private static final int DAYS_COUNT = 3;
    private static final int MIN_CHARGING_HOURS = 1;
    private static final int MAX_CHARGING_HOURS = 6;
    private static final long HALF_HOUR_SECONDS = 30 * 60L;
    private static final Duration HALF_HOUR = Duration.ofMinutes(30);
    private static final Duration FORECAST_WINDOW = Duration.ofHours(48);

    private final CarbonIntensityClient carbonIntensityClient;
    private final Clock clock;

    EnergyMixService(CarbonIntensityClient carbonIntensityClient, Clock clock) {
        this.carbonIntensityClient = carbonIntensityClient;
        this.clock = clock;
    }

    List<DailyEnergyMixDto> getThreeDayEnergyMix() {
        LocalDate today = LocalDate.ofInstant(Instant.now(clock), ZoneOffset.UTC);
        List<GenerationInterval> filledIntervals = fillInteriorGaps(
                carbonIntensityClient.fetchIntervals(today)
        );

        List<DailyEnergyMixDto> result = new ArrayList<>(DAYS_COUNT);
        for (int dayOffset = 0; dayOffset < DAYS_COUNT; dayOffset++) {
            LocalDate date = today.plusDays(dayOffset);
            Instant dayStart = date.atStartOfDay(ZoneOffset.UTC).toInstant();
            Instant nextDayStart = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

            List<GenerationInterval> dayIntervals = filledIntervals.stream()
                    .filter(interval -> !interval.from().isBefore(dayStart) && interval.from().isBefore(nextDayStart))
                    .toList();

            result.add(calculateDailyAverage(date, dayIntervals));
        }

        return result;
    }

    OptimalWindowDto findOptimalChargingWindow(int hours) {
        if (hours < MIN_CHARGING_HOURS || hours > MAX_CHARGING_HOURS) {
            throw new BadRequestException("Charging duration must be between 1 and 6 full hours");
        }

        Instant now = Instant.now(clock);
        Instant searchStart = ceilingToHalfHour(now);
        Instant searchEnd = searchStart.plus(FORECAST_WINDOW);
        LocalDate startDate = LocalDate.ofInstant(now, ZoneOffset.UTC);

        List<GenerationInterval> filledIntervals = fillInteriorGaps(
                carbonIntensityClient.fetchIntervals(startDate)
        );

        List<GenerationInterval> candidateSlots = filledIntervals.stream()
                .filter(slot -> !slot.from().isBefore(searchStart) && !slot.to().isAfter(searchEnd))
                .toList();

        int requiredSlots = hours * 2;
        if (candidateSlots.size() < requiredSlots) {
            throw new ExternalServiceException(
                    "Insufficient forecast intervals available to calculate a " + hours + "-hour charging window"
            );
        }

        Duration requiredDuration = Duration.ofHours(hours);
        double bestWindowSum = -1.0;
        Instant bestStart = null;
        Instant bestEnd = null;

        for (int i = 0; i <= candidateSlots.size() - requiredSlots; i++) {
            GenerationInterval firstSlot = candidateSlots.get(i);
            GenerationInterval lastSlot = candidateSlots.get(i + requiredSlots - 1);

            if (!Duration.between(firstSlot.from(), lastSlot.to()).equals(requiredDuration)) {
                continue;
            }

            double windowSum = 0.0;
            for (int j = i; j < i + requiredSlots; j++) {
                windowSum += candidateSlots.get(j).cleanEnergyPerc();
            }

            if (windowSum > bestWindowSum) {
                bestWindowSum = windowSum;
                bestStart = firstSlot.from();
                bestEnd = lastSlot.to();
            }
        }

        if (bestStart == null) {
            throw new ExternalServiceException(
                    "No continuous " + hours + "-hour charging window available in forecast"
            );
        }

        return new OptimalWindowDto(bestStart, bestEnd, roundTwoDecimals(bestWindowSum / requiredSlots));
    }

    /**
     * Forward-fills interior 30-minute gaps between the first and last available intervals
     * using the most recent non-empty interval (e.g., [1, gap, 3] -> [1, 1, 3]),
     * without extrapolating past the last returned forecast horizon.
     */
    List<GenerationInterval> fillInteriorGaps(List<GenerationInterval> sortedIntervals) {
        if (sortedIntervals.size() <= 1) {
            return sortedIntervals;
        }

        Map<Instant, GenerationInterval> byStart = new HashMap<>();
        for (GenerationInterval interval : sortedIntervals) {
            byStart.put(interval.from(), interval);
        }

        Instant firstStart = sortedIntervals.getFirst().from();
        Instant lastStart = sortedIntervals.getLast().from();

        List<GenerationInterval> filled = new ArrayList<>();
        GenerationInterval lastNonEmpty = sortedIntervals.getFirst();

        for (Instant cursor = firstStart; !cursor.isAfter(lastStart); cursor = cursor.plus(HALF_HOUR)) {
            GenerationInterval current = byStart.get(cursor);
            if (current != null) {
                filled.add(current);
                lastNonEmpty = current;
            } else {
                filled.add(new GenerationInterval(
                        cursor,
                        cursor.plus(HALF_HOUR),
                        lastNonEmpty.fuelPercentages(),
                        lastNonEmpty.cleanEnergyPerc()
                ));
            }
        }

        return filled;
    }

    static Instant ceilingToHalfHour(Instant instant) {
        long epochSecond = instant.getEpochSecond();
        if (epochSecond % HALF_HOUR_SECONDS == 0 && instant.getNano() == 0) {
            return instant;
        }
        long nextSlotSecond = ((epochSecond / HALF_HOUR_SECONDS) + 1) * HALF_HOUR_SECONDS;
        return Instant.ofEpochSecond(nextSlotSecond);
    }

    private DailyEnergyMixDto calculateDailyAverage(LocalDate date, List<GenerationInterval> dayIntervals) {
        if (dayIntervals.isEmpty()) {
            return new DailyEnergyMixDto(date, 0.0, Map.of(), 0, true);
        }

        int count = dayIntervals.size();
        TreeSet<String> allFuels = new TreeSet<>();
        for (GenerationInterval interval : dayIntervals) {
            allFuels.addAll(interval.fuelPercentages().keySet());
        }

        Map<String, Double> averageFuelPerc = new LinkedHashMap<>();
        for (String fuel : allFuels) {
            double fuelSum = 0.0;
            for (GenerationInterval interval : dayIntervals) {
                fuelSum += interval.fuelPercentages().getOrDefault(fuel, 0.0);
            }
            averageFuelPerc.put(fuel, roundTwoDecimals(fuelSum / count));
        }

        double cleanAverage = dayIntervals.stream()
                .mapToDouble(GenerationInterval::cleanEnergyPerc)
                .average()
                .orElse(0.0);

        return new DailyEnergyMixDto(
                date,
                roundTwoDecimals(cleanAverage),
                Collections.unmodifiableMap(averageFuelPerc),
                count,
                count < FULL_DAY_INTERVALS
        );
    }

    private static double roundTwoDecimals(double value) {
        return BigDecimal.valueOf(value)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
