package dev.typsoo.energyhelper.energy;

import dev.typsoo.energyhelper.energy.dto.DailyEnergyMixDto;
import dev.typsoo.energyhelper.energy.dto.OptimalWindowDto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/energy-mix")
class EnergyMixController {

    private final EnergyMixService energyMixService;

    EnergyMixController(EnergyMixService energyMixService) {
        this.energyMixService = energyMixService;
    }

    @GetMapping
    List<DailyEnergyMixDto> getThreeDayEnergyMix() {
        return energyMixService.getThreeDayEnergyMix();
    }

    @GetMapping("/optimal-window")
    OptimalWindowDto getOptimalChargingWindow(
            @RequestParam
            @Min(value = 1, message = "Hours must be between 1 and 6")
            @Max(value = 6, message = "Hours must be between 1 and 6")
            int hours
    ) {
        return energyMixService.findOptimalChargingWindow(hours);
    }
}
