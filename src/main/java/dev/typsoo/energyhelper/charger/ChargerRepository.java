package dev.typsoo.energyhelper.charger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface ChargerRepository extends JpaRepository<Charger, Long> {

    List<Charger> findAllByOrderByCodeAsc();
}
