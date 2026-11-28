package dev.typsoo.energyhelper.energy;

import dev.typsoo.energyhelper.common.exceptions.ExternalServiceException;
import dev.typsoo.energyhelper.energy.dto.DailyEnergyMixDto;
import dev.typsoo.energyhelper.energy.dto.OptimalWindowDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.cache.test.autoconfigure.AutoConfigureCache;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = EnergyMixController.class,
        includeFilters = @ComponentScan.Filter(
                type = FilterType.REGEX,
                pattern = "dev\\.typsoo\\.energyhelper\\.common\\..*"
        )
)
@AutoConfigureCache
class EnergyMixControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EnergyMixService energyMixService;

    @Test
    void shouldReturnThreeDayEnergyMix() throws Exception {
        when(energyMixService.getThreeDayEnergyMix()).thenReturn(List.of(
                new DailyEnergyMixDto(LocalDate.of(2026, 11, 28), 57.25, Map.of("wind", 40.0, "nuclear", 17.25), 48, false)
        ));

        mockMvc.perform(get("/api/v1/energy-mix"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].date").value("2026-11-28"))
                .andExpect(jsonPath("$[0].cleanEnergyPerc").value(57.25))
                .andExpect(jsonPath("$[0].partial").value(false));
    }

    @Test
    void shouldReturnOptimalChargingWindowForValidHours() throws Exception {
        when(energyMixService.findOptimalChargingWindow(3)).thenReturn(new OptimalWindowDto(
                Instant.parse("2026-11-28T23:00:00Z"),
                Instant.parse("2026-11-29T02:00:00Z"),
                78.5
        ));

        mockMvc.perform(get("/api/v1/energy-mix/optimal-window").param("hours", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime").value("2026-11-28T23:00:00Z"))
                .andExpect(jsonPath("$.endTime").value("2026-11-29T02:00:00Z"))
                .andExpect(jsonPath("$.averageCleanEnergyPerc").value(78.5));
    }

    @Test
    void shouldReturn400WhenHoursParameterOutOfRange() throws Exception {
        mockMvc.perform(get("/api/v1/energy-mix/optimal-window").param("hours", "7"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Validation Error"));
    }

    @Test
    void shouldReturn503WhenCarbonIntensityApiIsUnavailable() throws Exception {
        when(energyMixService.getThreeDayEnergyMix())
                .thenThrow(new ExternalServiceException("Carbon Intensity API unavailable"));

        mockMvc.perform(get("/api/v1/energy-mix"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(503));
    }
}
