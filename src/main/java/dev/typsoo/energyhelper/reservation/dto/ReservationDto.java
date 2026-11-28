package dev.typsoo.energyhelper.reservation.dto;

import dev.typsoo.energyhelper.charger.Charger;
import dev.typsoo.energyhelper.reservation.Reservation;
import dev.typsoo.energyhelper.reservation.ReservationStatus;

import java.time.Instant;

public record ReservationDto(
        Long id,
        Long chargerId,
        String chargerCode,
        String chargerName,
        Instant startTime,
        Instant endTime,
        ReservationStatus status,
        Instant createdAt
) {

    public static ReservationDto from(Reservation reservation) {
        Charger charger = reservation.getCharger();
        return new ReservationDto(
                reservation.getId(),
                charger.getId(),
                charger.getCode(),
                charger.getName(),
                reservation.getStartTime(),
                reservation.getEndTime(),
                reservation.getStatus(),
                reservation.getCreatedAt()
        );
    }
}
