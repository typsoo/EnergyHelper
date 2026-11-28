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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
class ReservationService {

    private static final int MIN_DURATION_HOURS = 1;
    private static final int MAX_DURATION_HOURS = 6;
    private static final Instant MIN_QUERY_INSTANT = Instant.EPOCH;
    private static final Instant MAX_QUERY_INSTANT = Instant.parse("9999-12-31T23:59:59Z");

    private final ReservationRepository reservationRepository;
    private final ChargerService chargerService;
    private final Clock clock;

    ReservationService(ReservationRepository reservationRepository, ChargerService chargerService, Clock clock) {
        this.reservationRepository = reservationRepository;
        this.chargerService = chargerService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<ReservationDto> findActiveReservations(Long chargerId, Instant from, Instant to) {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new BadRequestException("Parameter 'from' must be earlier than 'to'");
        }

        Instant effectiveFrom = (from != null) ? from : MIN_QUERY_INSTANT;
        Instant effectiveTo = (to != null) ? to : MAX_QUERY_INSTANT;

        List<Reservation> reservations = (chargerId != null)
                ? reservationRepository.findActiveByChargerInRange(chargerId, effectiveFrom, effectiveTo)
                : reservationRepository.findActiveInRange(effectiveFrom, effectiveTo);

        return reservations.stream()
                .map(ReservationDto::from)
                .toList();
    }

    @Transactional
    ReservationDto createReservation(ReservationRequest request) {
        int durationHours = request.durationHours();
        if (durationHours < MIN_DURATION_HOURS || durationHours > MAX_DURATION_HOURS) {
            throw new BadRequestException("Reservation duration must be between 1 and 6 full hours");
        }

        Instant now = Instant.now(clock);
        Instant startTime = request.startTime();
        if (startTime.isBefore(now)) {
            throw new BadRequestException("Reservation cannot start in the past");
        }

        Charger charger = chargerService.getById(request.chargerId());
        Instant endTime = startTime.plus(Duration.ofHours(durationHours));

        if (reservationRepository.existsActiveOverlap(charger.getId(), startTime, endTime)) {
            throw overlapConflict(charger, startTime, endTime);
        }

        Reservation reservation = new Reservation(charger, startTime, endTime, now);
        try {
            Reservation saved = reservationRepository.saveAndFlush(reservation);
            return ReservationDto.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw overlapConflict(charger, startTime, endTime);
        }
    }

    @Transactional
    void cancelReservation(Long id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.RESERVATION, id));
        reservation.cancel();
    }

    private static ConflictException overlapConflict(Charger charger, Instant startTime, Instant endTime) {
        return new ConflictException(
                ResourceType.RESERVATION,
                ConflictReason.TIME_SLOT_OVERLAP,
                "Charger '%s' is already reserved between %s and %s".formatted(charger.getCode(), startTime, endTime)
        );
    }
}
