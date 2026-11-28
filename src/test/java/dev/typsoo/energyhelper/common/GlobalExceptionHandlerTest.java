package dev.typsoo.energyhelper.common;

import dev.typsoo.energyhelper.common.exceptions.BadRequestException;
import dev.typsoo.energyhelper.common.exceptions.ConflictException;
import dev.typsoo.energyhelper.common.exceptions.ConflictReason;
import dev.typsoo.energyhelper.common.exceptions.ExternalServiceException;
import dev.typsoo.energyhelper.common.exceptions.ResourceNotFoundException;
import dev.typsoo.energyhelper.common.exceptions.ResourceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-11-28T12:00:00Z");

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
    }

    @Test
    void shouldBuild404ProblemDetailWithResourceMetadata() {
        ProblemDetail problem = handler.handleResourceNotFound(
                new ResourceNotFoundException(ResourceType.CHARGER, 42L)
        );

        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getTitle()).isEqualTo("Charger Not Found");
        assertThat(problem.getDetail()).isEqualTo("Charger with id '42' was not found");
        assertThat(problem.getProperties())
                .containsEntry("resource", "CHARGER")
                .containsEntry("identifier", "42")
                .containsEntry("timestamp", FIXED_INSTANT);
    }

    @Test
    void shouldBuild409ProblemDetailWithConflictReason() {
        ProblemDetail problem = handler.handleConflict(new ConflictException(
                ResourceType.RESERVATION,
                ConflictReason.TIME_SLOT_OVERLAP,
                "Charger is already reserved in the selected time range"
        ));

        assertThat(problem.getStatus()).isEqualTo(409);
        assertThat(problem.getTitle()).isEqualTo("Reservation Time Overlap");
        assertThat(problem.getDetail()).isEqualTo("Charger is already reserved in the selected time range");
        assertThat(problem.getProperties())
                .containsEntry("resource", "RESERVATION")
                .containsEntry("reason", "TIME_SLOT_OVERLAP")
                .containsEntry("timestamp", FIXED_INSTANT);
    }

    @Test
    void shouldBuild400ProblemDetailForBadRequest() {
        ProblemDetail problem = handler.handleBadRequest(
                new BadRequestException("Reservation cannot start in the past")
        );

        assertThat(problem.getStatus()).isEqualTo(400);
        assertThat(problem.getTitle()).isEqualTo("Bad Request");
        assertThat(problem.getDetail()).isEqualTo("Reservation cannot start in the past");
        assertThat(problem.getProperties()).containsEntry("timestamp", FIXED_INSTANT);
    }

    @Test
    void shouldBuild503ProblemDetailForExternalServiceFailure() {
        ProblemDetail problem = handler.handleExternalService(
                new ExternalServiceException("Carbon Intensity API is temporarily unavailable")
        );

        assertThat(problem.getStatus()).isEqualTo(503);
        assertThat(problem.getTitle()).isEqualTo("External Service Unavailable");
        assertThat(problem.getDetail()).isEqualTo("Carbon Intensity API is temporarily unavailable");
        assertThat(problem.getProperties()).containsEntry("timestamp", FIXED_INSTANT);
    }

    @Test
    void shouldHideInternalDetailsOnUnexpectedException() {
        ProblemDetail problem = handler.handleUnexpected(
                new IllegalStateException("Sensitive SQL detail")
        );

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getTitle()).isEqualTo("Internal Server Error");
        assertThat(problem.getDetail()).isEqualTo("An unexpected error occurred");
        assertThat(problem.getProperties()).containsEntry("timestamp", FIXED_INSTANT);
    }
}
