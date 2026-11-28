package dev.typsoo.energyhelper.energy;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.typsoo.energyhelper.common.exceptions.ExternalServiceException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
class CarbonIntensityClient {

    private static final Duration HALF_HOUR = Duration.ofMinutes(30);
    private static final DateTimeFormatter API_TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm'Z'").withZone(ZoneOffset.UTC);
    private static final String CARBON_GENERATION = "carbonGeneration";
    private static final int DAYS_FETCHED = 3;

    private static final Set<String> CLEAN_FUELS = Set.of(
            "biomass",
            "nuclear",
            "hydro",
            "wind",
            "solar"
    );

    private final RestClient restClient;

    CarbonIntensityClient(
            RestClient.Builder restClientBuilder,
            @Value("${app.carbon-intensity.base-url:https://api.carbonintensity.org.uk}") String baseUrl
    ) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    @Cacheable(cacheNames = CARBON_GENERATION, key = "#startDate")
    public List<GenerationInterval> fetchIntervals(LocalDate startDate) {
        Instant rangeStart = startDate.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant rangeEnd = startDate.plusDays(DAYS_FETCHED).atStartOfDay(ZoneOffset.UTC).toInstant();

        String fromParam = API_TIMESTAMP_FORMAT.format(rangeStart);
        String toParam = API_TIMESTAMP_FORMAT.format(rangeEnd);


        CarbonGenerationResponse response;
        try {
            response = restClient.get()
                    .uri("/generation/{from}/{to}", fromParam, toParam)
                    .retrieve()
                    .body(CarbonGenerationResponse.class);
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Failed to fetch energy generation data from Carbon Intensity API", ex);
        }

        if (response == null || response.data() == null || response.data().isEmpty()) {
            throw new ExternalServiceException("Carbon Intensity API returned an empty generation dataset");
        }

        Map<Instant, GenerationInterval> deduplicatedByStart = response.data().stream()
                .map(slot -> toInterval(slot, rangeStart, rangeEnd))
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(
                        GenerationInterval::from,
                        Function.identity(),
                        (existing, replacement) -> replacement,
                        TreeMap::new
                ));

        if (deduplicatedByStart.isEmpty()) {
            throw new ExternalServiceException("Carbon Intensity API returned no valid 30-minute intervals in requested range");
        }

        return List.copyOf(deduplicatedByStart.values());
    }

    private Optional<GenerationInterval> toInterval(GenerationSlotPayload slot, Instant rangeStart, Instant rangeEnd) {
        if (slot == null || !slot.isValid()) {
            return Optional.empty();
        }

        Instant from = parseInstant(slot.from());
        Instant to = parseInstant(slot.to());

        if (!isExpectedHalfHourSlot(from, to, rangeStart, rangeEnd)) {
            return Optional.empty();
        }

        Map<String, Double> fuelMap = extractFuelMap(slot.generationMix());
        if (fuelMap.isEmpty()) {
            return Optional.empty();
        }

        double cleanSum = fuelMap.entrySet().stream()
                .filter(entry -> CLEAN_FUELS.contains(entry.getKey()))
                .mapToDouble(Map.Entry::getValue)
                .sum();

        return Optional.of(new GenerationInterval(from, to, Collections.unmodifiableMap(fuelMap), cleanSum));
    }

    private Instant parseInstant(String timestamp) {
        try {
            return OffsetDateTime.parse(timestamp).toInstant();
        } catch (DateTimeParseException ex) {
            throw new ExternalServiceException("Invalid timestamp format in Carbon Intensity API response", ex);
        }
    }

    private boolean isExpectedHalfHourSlot(Instant from, Instant to, Instant rangeStart, Instant rangeEnd) {
        boolean inRange = !from.isBefore(rangeStart) && from.isBefore(rangeEnd);
        return inRange && Duration.between(from, to).equals(HALF_HOUR);
    }

    private Map<String, Double> extractFuelMap(List<FuelMixEntry> entries) {
        Map<String, Double> fuelMap = new LinkedHashMap<>();
        for (FuelMixEntry entry : entries) {
            if (entry != null && entry.isValid()) {
                fuelMap.put(entry.fuel().toLowerCase(Locale.ROOT), entry.perc());
            }
        }
        return fuelMap;
    }




    record CarbonGenerationResponse(List<GenerationSlotPayload> data) {
    }

    record GenerationSlotPayload(
            String from,
            String to,
            @JsonProperty("generationmix") List<FuelMixEntry> generationMix
    ) {
        boolean isValid() {
            return from != null && to != null && generationMix != null && !generationMix.isEmpty();
        }
    }

    record FuelMixEntry(String fuel, Double perc) {
        boolean isValid() {
            return fuel != null && perc != null;
        }
    }
}
