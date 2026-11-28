package dev.typsoo.energyhelper.reservation;

import dev.typsoo.energyhelper.charger.Charger;
import dev.typsoo.energyhelper.charger.ChargerService;
import dev.typsoo.energyhelper.common.exceptions.BadRequestException;
import dev.typsoo.energyhelper.common.exceptions.ConflictException;
import dev.typsoo.energyhelper.common.exceptions.ConflictReason;
import dev.typsoo.energyhelper.common.exceptions.ResourceNotFoundException;
import dev.typsoo.energyhelper.common.exceptions.ResourceType;
import dev.typsoo.energyhelper.reservation.dto.ReservationRequest;
import dev.typsoo.energyhelper.reservation.dto.ReservationDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-11-28T18:00:00Z");

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ChargerService chargerService;

    private ReservationService reservationService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        reservationService = new ReservationService(reservationRepository, chargerService, clock);
    }

    @Test
    void shouldCreateReservationCalculatingEndTimeAndCreatedAtFromClock() {
        Charger charger = sampleCharger();
        Instant start = Instant.parse("2026-11-28T20:00:00Z");
        Instant expectedEnd = Instant.parse("2026-11-28T23:00:00Z");

        when(chargerService.getById(1L)).thenReturn(charger);
        when(reservationRepository.existsActiveOverlap(charger.getId(), start, expectedEnd)).thenReturn(false);
        when(reservationRepository.saveAndFlush(any(Reservation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReservationDto created = reservationService.createReservation(
                new ReservationRequest(1L, start, 3)
        );

        assertThat(created.chargerCode()).isEqualTo("LDN-SOHO-01");
        assertThat(created.startTime()).isEqualTo(start);
        assertThat(created.endTime()).isEqualTo(expectedEnd);
        assertThat(created.status()).isEqualTo(ReservationStatus.ACTIVE);
        assertThat(created.createdAt()).isEqualTo(FIXED_NOW);
    }

    @Test
    void shouldRejectReservationStartingInThePast() {
        Instant pastStart = Instant.parse("2026-11-28T17:59:59Z");

        assertThatThrownBy(() -> reservationService.createReservation(
                new ReservationRequest(1L, pastStart, 2)
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Reservation cannot start in the past");
    }

    @Test
    void shouldRejectReservationWithDurationOutsideOneToSixHours() {
        Instant futureStart = Instant.parse("2026-11-28T20:00:00Z");

        assertThatThrownBy(() -> reservationService.createReservation(
                new ReservationRequest(1L, futureStart, 0)
        )).isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> reservationService.createReservation(
                new ReservationRequest(1L, futureStart, 7)
        )).isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldThrowConflictExceptionWhenChargerAlreadyHasOverlappingReservation() {
        Charger charger = sampleCharger();
        Instant start = Instant.parse("2026-11-28T20:00:00Z");
        Instant end = Instant.parse("2026-11-28T22:00:00Z");

        when(chargerService.getById(1L)).thenReturn(charger);
        when(reservationRepository.existsActiveOverlap(charger.getId(), start, end)).thenReturn(true);

        assertThatThrownBy(() -> reservationService.createReservation(
                new ReservationRequest(1L, start, 2)
        ))
                .isInstanceOf(ConflictException.class)
                .satisfies(ex -> {
                    ConflictException conflict = (ConflictException) ex;
                    assertThat(conflict.getResourceType()).isEqualTo(ResourceType.RESERVATION);
                    assertThat(conflict.getReason()).isEqualTo(ConflictReason.TIME_SLOT_OVERLAP);
                });
    }

    @Test
    void shouldTranslateDatabaseExclusionConstraintViolationToConflictException() {
        Charger charger = sampleCharger();
        Instant start = Instant.parse("2026-11-28T20:00:00Z");
        Instant end = Instant.parse("2026-11-28T22:00:00Z");

        when(chargerService.getById(1L)).thenReturn(charger);
        when(reservationRepository.existsActiveOverlap(charger.getId(), start, end)).thenReturn(false);
        when(reservationRepository.saveAndFlush(any(Reservation.class)))
                .thenThrow(new DataIntegrityViolationException("excl_reservations_no_overlap"));

        assertThatThrownBy(() -> reservationService.createReservation(
                new ReservationRequest(1L, start, 2)
        ))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldCancelExistingReservation() {
        Charger charger = sampleCharger();
        Reservation reservation = new Reservation(
                charger,
                Instant.parse("2026-11-28T20:00:00Z"),
                Instant.parse("2026-11-28T22:00:00Z"),
                FIXED_NOW
        );
        when(reservationRepository.findById(5L)).thenReturn(Optional.of(reservation));

        reservationService.cancelReservation(5L);

        assertThat(reservation.isCancelled()).isTrue();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void shouldThrowResourceNotFoundWhenCancellingMissingReservation() {
        when(reservationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reservationService.cancelReservation(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Reservation with id '99' was not found");
    }

    @Test
    void shouldFilterActiveReservationsAndRejectInvalidRange() {
        Charger charger = sampleCharger();
        Instant from = Instant.parse("2026-11-28T18:00:00Z");
        Instant to = Instant.parse("2026-11-29T18:00:00Z");
        Reservation reservation = new Reservation(
                charger,
                Instant.parse("2026-11-28T20:00:00Z"),
                Instant.parse("2026-11-28T22:00:00Z"),
                FIXED_NOW
        );

        when(reservationRepository.findActiveByChargerInRange(1L, from, to))
                .thenReturn(List.of(reservation));

        List<ReservationDto> results = reservationService.findActiveReservations(1L, from, to);

        assertThat(results).hasSize(1);
        verify(reservationRepository).findActiveByChargerInRange(1L, from, to);

        assertThatThrownBy(() -> reservationService.findActiveReservations(1L, to, from))
                .isInstanceOf(BadRequestException.class);
    }

    private static Charger sampleCharger() {
        return new Charger(
                "LDN-SOHO-01",
                "Soho Fast Hub",
                "14 Brewer St, Soho, W1F 0SH",
                "London",
                50,
                51.5123,
                -0.1342,
                FIXED_NOW
        );
    }
}
