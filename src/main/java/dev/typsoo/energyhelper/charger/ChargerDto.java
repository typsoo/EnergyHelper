package dev.typsoo.energyhelper.charger;

public record ChargerDto(
        Long id,
        String code,
        String name,
        String streetAddress,
        String city,
        Integer powerKw,
        Double latitude,
        Double longitude
) {

    static ChargerDto from(Charger charger) {
        return new ChargerDto(
                charger.getId(),
                charger.getCode(),
                charger.getName(),
                charger.getStreetAddress(),
                charger.getCity(),
                charger.getPowerKw(),
                charger.getLatitude(),
                charger.getLongitude()
        );
    }
}
