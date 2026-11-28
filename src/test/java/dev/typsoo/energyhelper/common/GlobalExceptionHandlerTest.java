package dev.typsoo.energyhelper.common;

import dev.typsoo.energyhelper.common.exceptions.BadRequestException;
import dev.typsoo.energyhelper.common.exceptions.ConflictException;
import dev.typsoo.energyhelper.common.exceptions.ExternalServiceException;
import dev.typsoo.energyhelper.common.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.DummyController.class)
@Import({
        GlobalExceptionHandler.class,
        GlobalExceptionHandlerTest.DummyController.class,
        GlobalExceptionHandlerTest.FixedClockConfig.class
})
class GlobalExceptionHandlerTest {

    private static final String FIXED_TIMESTAMP = "2026-11-28T12:00:00Z";

    @Autowired
    private MockMvc mockMvc;

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse(FIXED_TIMESTAMP), ZoneOffset.UTC);
        }
    }

    @RestController
    @RequestMapping("/test/errors")
    static class DummyController {

        @GetMapping("/not-found")
        void notFound() {
            throw new ResourceNotFoundException(ResourceType.CHARGER, 42L);
        }

        @GetMapping("/conflict")
        void conflict() {
            throw new ConflictException(
                    ResourceType.RESERVATION,
                    ConflictReason.TIME_SLOT_OVERLAP,
                    "Charger is already reserved in the selected time range"
            );
        }

        @GetMapping("/bad-request")
        void badRequest() {
            throw new BadRequestException("Reservation cannot start in the past");
        }

        @GetMapping("/external-unavailable")
        void externalUnavailable() {
            throw new ExternalServiceException("Carbon Intensity API is temporarily unavailable");
        }

        @GetMapping("/unexpected")
        void unexpected() {
            throw new IllegalStateException("Sensitive SQL detail");
        }
    }

    @Test
    void shouldReturn404ProblemDetailWithResourceMetadata() throws Exception {
        mockMvc.perform(get("/test/errors/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Charger Not Found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Charger with id '42' was not found"))
                .andExpect(jsonPath("$.resource").value("CHARGER"))
                .andExpect(jsonPath("$.identifier").value("42"))
                .andExpect(jsonPath("$.timestamp").value(FIXED_TIMESTAMP));
    }

    @Test
    void shouldReturn409ProblemDetailWithConflictReason() throws Exception {
        mockMvc.perform(get("/test/errors/conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Reservation Time Overlap"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Charger is already reserved in the selected time range"))
                .andExpect(jsonPath("$.resource").value("RESERVATION"))
                .andExpect(jsonPath("$.reason").value("TIME_SLOT_OVERLAP"))
                .andExpect(jsonPath("$.timestamp").value(FIXED_TIMESTAMP));
    }

    @Test
    void shouldReturn400ProblemDetailForBadRequest() throws Exception {
        mockMvc.perform(get("/test/errors/bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Reservation cannot start in the past"))
                .andExpect(jsonPath("$.timestamp").value(FIXED_TIMESTAMP));
    }

    @Test
    void shouldReturn503ProblemDetailForExternalServiceFailure() throws Exception {
        mockMvc.perform(get("/test/errors/external-unavailable"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("External Service Unavailable"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.detail").value("Carbon Intensity API is temporarily unavailable"))
                .andExpect(jsonPath("$.timestamp").value(FIXED_TIMESTAMP));
    }

    @Test
    void shouldHideInternalDetailsOnUnexpectedException() throws Exception {
        mockMvc.perform(get("/test/errors/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Internal Server Error"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.timestamp").value(FIXED_TIMESTAMP));
    }
}
