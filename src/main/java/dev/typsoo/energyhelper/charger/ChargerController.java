package dev.typsoo.energyhelper.charger;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/chargers")
class ChargerController {

    private final ChargerService chargerService;

    ChargerController(ChargerService chargerService) {
        this.chargerService = chargerService;
    }

    @GetMapping
    List<ChargerDto> getChargers() {
        return chargerService.findAll();
    }
}
