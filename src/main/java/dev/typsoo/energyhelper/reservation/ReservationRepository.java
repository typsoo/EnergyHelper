package dev.typsoo.energyhelper.reservation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("""
            FROM Reservation r
            JOIN FETCH r.charger
            WHERE r.status = dev.typsoo.energyhelper.reservation.ReservationStatus.ACTIVE
              AND r.endTime > :from
              AND r.startTime < :to
            ORDER BY r.startTime ASC, r.id ASC
            """)
    List<Reservation> findActiveInRange(
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
            FROM Reservation r
            JOIN FETCH r.charger
            WHERE r.status = dev.typsoo.energyhelper.reservation.ReservationStatus.ACTIVE
              AND r.charger.id = :chargerId
              AND r.endTime > :from
              AND r.startTime < :to
            ORDER BY r.startTime ASC, r.id ASC
            """)
    List<Reservation> findActiveByChargerInRange(
            @Param("chargerId") Long chargerId,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
            SELECT COUNT(r) > 0 FROM Reservation r
            WHERE r.charger.id = :chargerId
              AND r.status = dev.typsoo.energyhelper.reservation.ReservationStatus.ACTIVE
              AND r.endTime > :startTime
              AND r.startTime < :endTime
            """)
    boolean existsActiveOverlap(
            @Param("chargerId") Long chargerId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );
}
