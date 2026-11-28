package dev.typsoo.energyhelper.energy;

import dev.typsoo.energyhelper.common.exceptions.ExternalServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.cache.CacheType;
import org.springframework.boot.cache.test.autoconfigure.AutoConfigureCache;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@RestClientTest(CarbonIntensityClient.class)
@AutoConfigureCache(cacheProvider = CacheType.CAFFEINE)
class CarbonIntensityClientTest {

    @Autowired
    private CarbonIntensityClient client;

    @Autowired
    private MockRestServiceServer mockServer;

    @Test
    void shouldFetchParseCleanEnergySumFilterBoundarySlotsAndCacheResult() {
        LocalDate date = LocalDate.of(2026, 11, 28);
        String apiPayload = """
                {
                  "data": [
                    {
                      "from": "2026-11-27T23:30Z",
                      "to": "2026-11-28T00:00Z",
                      "generationmix": [
                        { "fuel": "wind", "perc": 99.0 },
                        { "fuel": "gas", "perc": 1.0 }
                      ]
                    },
                    {
                      "from": "2026-11-28T00:00Z",
                      "to": "2026-11-28T00:30Z",
                      "generationmix": [
                        { "fuel": "biomass", "perc": 5.0 },
                        { "fuel": "nuclear", "perc": 15.0 },
                        { "fuel": "hydro", "perc": 2.0 },
                        { "fuel": "wind", "perc": 30.0 },
                        { "fuel": "solar", "perc": 3.0 },
                        { "fuel": "gas", "perc": 40.0 },
                        { "fuel": "imports", "perc": 5.0 }
                      ]
                    }
                  ]
                }
                """;

        mockServer.expect(once(), requestTo(
                        "https://api.carbonintensity.org.uk/generation/2026-11-28T00%3A00Z/2026-12-01T00%3A00Z"
                ))
                .andRespond(withSuccess(apiPayload, MediaType.APPLICATION_JSON));

        List<GenerationInterval> firstCall = client.fetchIntervals(date);
        List<GenerationInterval> secondCall = client.fetchIntervals(date);

        mockServer.verify();
        assertThat(firstCall).hasSize(1);
        assertThat(secondCall).isEqualTo(firstCall);
        assertThat(firstCall.getFirst().from()).isEqualTo(Instant.parse("2026-11-28T00:00:00Z"));
        assertThat(firstCall.getFirst().cleanEnergyPerc()).isEqualTo(55.0);
    }

    @Test
    void shouldThrowExternalServiceExceptionOnUpstreamFailureAndNotCacheErrors() {
        LocalDate errorDate = LocalDate.of(2026, 12, 5);
        mockServer.expect(once(), requestTo(
                        "https://api.carbonintensity.org.uk/generation/2026-12-05T00%3A00Z/2026-12-08T00%3A00Z"
                ))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.fetchIntervals(errorDate))
                .isInstanceOf(ExternalServiceException.class);

        mockServer.verify();
    }
}
