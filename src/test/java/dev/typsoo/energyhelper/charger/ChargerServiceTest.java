package dev.typsoo.energyhelper.charger;

import dev.typsoo.energyhelper.common.exceptions.ResourceType;
import dev.typsoo.energyhelper.common.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChargerServiceTest {

    @Mock
    private ChargerRepository chargerRepository;

    @InjectMocks
    private ChargerService chargerService;

    @Test
    void shouldMapAllChargersOrderedByCode() {
        Charger soho = new Charger(
                "LDN-SOHO-01",
                "Soho Fast Hub",
                "14 Brewer St, Soho, W1F 0SH",
                "London",
                50,
                51.5123,
                -0.1342,
                Instant.parse("2026-11-28T10:00:00Z")
        );
        when(chargerRepository.findAllByOrderByCodeAsc()).thenReturn(List.of(soho));

        List<ChargerDto> result = chargerService.findAll();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().code()).isEqualTo("LDN-SOHO-01");
        assertThat(result.getFirst().name()).isEqualTo("Soho Fast Hub");
        assertThat(result.getFirst().powerKw()).isEqualTo(50);
    }

    @Test
    void shouldReturnChargerWhenFoundById() {
        Charger charger = new Charger(
                "LDN-SOHO-01",
                "Soho Fast Hub",
                "14 Brewer St",
                "London",
                50,
                51.5123,
                -0.1342,
                Instant.parse("2026-11-28T10:00:00Z")
        );
        when(chargerRepository.findById(1L)).thenReturn(Optional.of(charger));

        Charger result = chargerService.getById(1L);

        assertThat(result).isSameAs(charger);
    }

    @Test
    void shouldThrowResourceNotFoundExceptionWhenChargerDoesNotExist() {
        when(chargerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> chargerService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Charger with id '99' was not found")
                .extracting(ex -> ((ResourceNotFoundException) ex).getResourceType())
                .isEqualTo(ResourceType.CHARGER);
    }
}
