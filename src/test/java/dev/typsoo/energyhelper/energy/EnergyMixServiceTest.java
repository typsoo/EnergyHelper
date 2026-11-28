package dev.typsoo.energyhelper.energy;

import dev.typsoo.energyhelper.common.exceptions.BadRequestException;
import dev.typsoo.energyhelper.common.exceptions.ExternalServiceException;
import dev.typsoo.energyhelper.energy.dto.DailyEnergyMixDto;
import dev.typsoo.energyhelper.energy.dto.OptimalWindowDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnergyMixServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-11-28T18:16:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);

    @Mock
    private CarbonIntensityClient carbonIntensityClient;

    private EnergyMixService energyMixService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        energyMixService = new EnergyMixService(carbonIntensityClient, fixedClock);
    }

    @Test
    void shouldForwardFillInteriorGapsAsLastNonEmptySlotInDailyMix() {
        // 00:00 -> clean 1%, 00:30 -> MISSING, 01:00 -> clean 3%
        // Expected filled sequence: [1, 1, 3], average = (1 + 1 + 3) / 3 = 1.67
        List<GenerationInterval> intervals = List.of(
                interval("2026-11-28T00:00:00Z", 1.0, 99.0),
                interval("2026-11-28T01:00:00Z", 3.0, 97.0)
        );
        when(carbonIntensityClient.fetchIntervals(TODAY)).thenReturn(intervals);

        List<DailyEnergyMixDto> result = energyMixService.getThreeDayEnergyMix();

        assertThat(result).hasSize(3);
        DailyEnergyMixDto dayOne = result.get(0);
        assertThat(dayOne.date()).isEqualTo(TODAY);
        assertThat(dayOne.intervalsCount()).isEqualTo(3);
        assertThat(dayOne.partial()).isTrue();
        assertThat(dayOne.cleanEnergyPerc()).isEqualTo(1.67);
        assertThat(dayOne.averageFuelPerc().get("wind")).isEqualTo(1.67);

        // Day 2 & Day 3 have 0 intervals in this stub -> partial=true, cleanEnergyPerc=0.0
        assertThat(result.get(1).intervalsCount()).isZero();
        assertThat(result.get(1).partial()).isTrue();
        assertThat(result.get(2).intervalsCount()).isZero();
        assertThat(result.get(2).partial()).isTrue();
    }

    @Test
    void shouldMarkFullDayWith48SlotsAsNotPartialAndIncompleteDayAsPartial() {
        List<GenerationInterval> intervals = new ArrayList<>();
        Instant start = Instant.parse("2026-11-28T00:00:00Z");
        // 48 slots on Day 1 (clean 40%), 48 slots on Day 2 (clean 60%), 20 slots on Day 3 (clean 80%)
        for (int i = 0; i < 48; i++) {
            intervals.add(interval(start.plus(Duration.ofMinutes(30L * i)).toString(), 40.0, 60.0));
        }
        for (int i = 48; i < 96; i++) {
            intervals.add(interval(start.plus(Duration.ofMinutes(30L * i)).toString(), 60.0, 40.0));
        }
        for (int i = 96; i < 116; i++) {
            intervals.add(interval(start.plus(Duration.ofMinutes(30L * i)).toString(), 80.0, 20.0));
        }
        when(carbonIntensityClient.fetchIntervals(TODAY)).thenReturn(intervals);

        List<DailyEnergyMixDto> result = energyMixService.getThreeDayEnergyMix();

        assertThat(result.get(0).partial()).isFalse();
        assertThat(result.get(0).intervalsCount()).isEqualTo(48);
        assertThat(result.get(0).cleanEnergyPerc()).isEqualTo(40.0);

        assertThat(result.get(1).partial()).isFalse();
        assertThat(result.get(1).intervalsCount()).isEqualTo(48);
        assertThat(result.get(1).cleanEnergyPerc()).isEqualTo(60.0);

        assertThat(result.get(2).partial()).isTrue();
        assertThat(result.get(2).intervalsCount()).isEqualTo(20);
        assertThat(result.get(2).cleanEnergyPerc()).isEqualTo(80.0);
    }

    @Test
    void shouldFindOptimalWindowAcrossMidnightStartingFromNearestFutureSlot() {
        // Now is 18:16Z -> nearest future 30-min slot is 18:30Z.
        // Put 100% clean energy in the PAST (17:00-18:30) to verify it is ignored,
        // 30% clean energy most of the time, and 90% clean energy crossing midnight (23:00Z Day 1 -> 01:00Z Day 2).
        List<GenerationInterval> intervals = new ArrayList<>();
        Instant cursor = Instant.parse("2026-11-28T17:00:00Z");
        Instant end = Instant.parse("2026-11-30T19:00:00Z");

        while (cursor.isBefore(end)) {
            double clean;
            if (cursor.isBefore(Instant.parse("2026-11-28T18:30:00Z"))) {
                clean = 100.0; // past or already-started slot -> must be ignored!
            } else if (!cursor.isBefore(Instant.parse("2026-11-28T23:00:00Z"))
                    && cursor.isBefore(Instant.parse("2026-11-29T01:00:00Z"))) {
                clean = 90.0; // 4 slots (2 hours) crossing midnight
            } else {
                clean = 30.0;
            }
            intervals.add(interval(cursor.toString(), clean, 100.0 - clean));
            cursor = cursor.plus(Duration.ofMinutes(30));
        }

        when(carbonIntensityClient.fetchIntervals(TODAY)).thenReturn(intervals);

        OptimalWindowDto optimal = energyMixService.findOptimalChargingWindow(2);

        assertThat(optimal.startTime()).isEqualTo(Instant.parse("2026-11-28T23:00:00Z"));
        assertThat(optimal.endTime()).isEqualTo(Instant.parse("2026-11-29T01:00:00Z"));
        assertThat(optimal.averageCleanEnergyPerc()).isEqualTo(90.0);
    }

    @Test
    void shouldForwardFillGapInsideOptimalWindowCalculation() {
        // Now is 18:16Z -> search starts at 18:30Z.
        // 18:30 -> 10%, 19:00 -> MISSING (forward-filled as 10%), 19:30 -> 80%, 20:00 -> MISSING (filled as 80%), 20:30 -> 80%
        // For 1h (2 slots): window 19:30..20:30 has [80, 80] -> avg 80.0!
        List<GenerationInterval> intervals = List.of(
                interval("2026-11-28T18:30:00Z", 10.0, 90.0),
                interval("2026-11-28T19:30:00Z", 80.0, 20.0),
                interval("2026-11-28T20:30:00Z", 80.0, 20.0)
        );
        when(carbonIntensityClient.fetchIntervals(TODAY)).thenReturn(intervals);

        OptimalWindowDto optimal = energyMixService.findOptimalChargingWindow(1);

        assertThat(optimal.startTime()).isEqualTo(Instant.parse("2026-11-28T19:30:00Z"));
        assertThat(optimal.endTime()).isEqualTo(Instant.parse("2026-11-28T20:30:00Z"));
        assertThat(optimal.averageCleanEnergyPerc()).isEqualTo(80.0);
    }

    @Test
    void shouldRejectInvalidChargingDurationOutsideOneToSixHours() {
        assertThatThrownBy(() -> energyMixService.findOptimalChargingWindow(0))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> energyMixService.findOptimalChargingWindow(7))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldThrowExternalServiceExceptionWhenForecastHasTooFewFutureSlots() {
        List<GenerationInterval> intervals = List.of(
                interval("2026-11-28T18:30:00Z", 50.0, 50.0)
        );
        when(carbonIntensityClient.fetchIntervals(TODAY)).thenReturn(intervals);

        assertThatThrownBy(() -> energyMixService.findOptimalChargingWindow(1))
                .isInstanceOf(ExternalServiceException.class);
    }

    private static GenerationInterval interval(String fromIso, double windPerc, double gasPerc) {
        Instant from = Instant.parse(fromIso);
        return new GenerationInterval(
                from,
                from.plus(Duration.ofMinutes(30)),
                Map.of("wind", windPerc, "gas", gasPerc),
                windPerc
        );
    }
}
