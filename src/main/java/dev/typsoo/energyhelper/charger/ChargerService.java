package dev.typsoo.energyhelper.charger;

import dev.typsoo.energyhelper.common.exceptions.ResourceType;
import dev.typsoo.energyhelper.common.exceptions.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ChargerService {

    private final ChargerRepository chargerRepository;

    ChargerService(ChargerRepository chargerRepository) {
        this.chargerRepository = chargerRepository;
    }

    List<ChargerDto> findAll() {
        return chargerRepository.findAllByOrderByCodeAsc().stream()
                .map(ChargerDto::from)
                .toList();
    }

    public Charger getById(Long id) {
        return chargerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.CHARGER, id));
    }
}
