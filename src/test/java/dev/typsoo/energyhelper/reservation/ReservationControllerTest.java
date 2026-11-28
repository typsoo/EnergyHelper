package dev.typsoo.energyhelper.reservation;

import dev.typsoo.energyhelper.common.exceptions.ConflictException;
import dev.typsoo.energyhelper.common.exceptions.ConflictReason;
import dev.typsoo.energyhelper.common.exceptions.ResourceNotFoundException;
import dev.typsoo.energyhelper.common.exceptions.ResourceType;
import dev.typsoo.energyhelper.reservation.dto.ReservationRequest;
import dev.typsoo.energyhelper.reservation.dto.ReservationDto;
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
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = ReservationController.class,
        includeFilters = @ComponentScan.Filter(
                type = FilterType.REGEX,
                pattern = "dev\\.typsoo\\.energyhelper\\.common\\..*"
        )
)
@AutoConfigureCache
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReservationService reservationService;

    @Test
    void shouldReturnActiveReservations() throws Exception {
        ReservationDto dto = new ReservationDto(
                10L,
                1L,
                "LDN-SOHO-01",
                "Soho Fast Hub",
                Instant.parse("2026-11-28T20:00:00Z"),
                Instant.parse("2026-11-28T22:00:00Z"),
                ReservationStatus.ACTIVE,
                Instant.parse("2026-11-28T18:00:00Z")
        );
        when(reservationService.findActiveReservations(1L, null, null)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/reservations").param("chargerId", "1"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].chargerCode").value("LDN-SOHO-01"))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));
    }

    @Test
    void shouldCreateReservationAndReturn201() throws Exception {
        ReservationDto created = new ReservationDto(
                10L,
                1L,
                "LDN-SOHO-01",
                "Soho Fast Hub",
                Instant.parse("2026-11-28T20:00:00Z"),
                Instant.parse("2026-11-28T23:00:00Z"),
                ReservationStatus.ACTIVE,
                Instant.parse("2026-11-28T18:00:00Z")
        );
        when(reservationService.createReservation(any(ReservationRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/v1/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chargerId": 1,
                                  "startTime": "2026-11-28T20:00:00Z",
                                  "durationHours": 3
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.endTime").value("2026-11-28T23:00:00Z"));
    }

    @Test
    void shouldReturn400WhenRequestValidationFails() throws Exception {
        mockMvc.perform(post("/api/v1/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chargerId": 1,
                                  "startTime": "2026-11-28T20:00:00Z",
                                  "durationHours": 8
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Validation Error"));
    }

    @Test
    void shouldReturn409WhenReservationOverlaps() throws Exception {
        when(reservationService.createReservation(any(ReservationRequest.class)))
                .thenThrow(new ConflictException(
                        ResourceType.RESERVATION,
                        ConflictReason.TIME_SLOT_OVERLAP,
                        "Charger 'LDN-SOHO-01' is already reserved"
                ));

        mockMvc.perform(post("/api/v1/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chargerId": 1,
                                  "startTime": "2026-11-28T20:00:00Z",
                                  "durationHours": 2
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.reason").value("TIME_SLOT_OVERLAP"));
    }

    @Test
    void shouldCancelReservationAndReturn204() throws Exception {
        mockMvc.perform(delete("/api/v1/reservations/10"))
                .andExpect(status().isNoContent());

        verify(reservationService).cancelReservation(10L);
    }

    @Test
    void shouldReturn404WhenCancellingNonExistentReservation() throws Exception {
        doThrow(new ResourceNotFoundException(ResourceType.RESERVATION, 999L))
                .when(reservationService).cancelReservation(999L);

        mockMvc.perform(delete("/api/v1/reservations/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.resource").value("RESERVATION"));
    }
}
