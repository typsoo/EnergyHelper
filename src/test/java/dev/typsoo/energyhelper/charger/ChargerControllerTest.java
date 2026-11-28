package dev.typsoo.energyhelper.charger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.cache.test.autoconfigure.AutoConfigureCache;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = ChargerController.class,
        includeFilters = @ComponentScan.Filter(
                type = FilterType.REGEX,
                pattern = "dev\\.typsoo\\.energyhelper\\.common\\..*"
        )
)
@AutoConfigureCache
class ChargerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ChargerService chargerService;

    @Test
    void shouldReturnListOfChargers() throws Exception {
        List<ChargerDto> chargers = List.of(
                new ChargerDto(
                        1L,
                        "LDN-CWHF-02",
                        "Canary Wharf Supercharge",
                        "10 Cabot Square, Canary Wharf, E14 4EY",
                        "London",
                        150,
                        51.5054,
                        -0.0235
                ),
                new ChargerDto(
                        2L,
                        "LDN-SOHO-01",
                        "Soho Fast Hub",
                        "14 Brewer St, Soho, W1F 0SH",
                        "London",
                        50,
                        51.5123,
                        -0.1342
                )
        );
        when(chargerService.findAll()).thenReturn(chargers);

        mockMvc.perform(get("/api/v1/chargers"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].code").value("LDN-CWHF-02"))
                .andExpect(jsonPath("$[0].powerKw").value(150))
                .andExpect(jsonPath("$[1].code").value("LDN-SOHO-01"));
    }

    @Test
    void shouldAllowCorsPreflightFromConfiguredFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/chargers")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
    }
}
