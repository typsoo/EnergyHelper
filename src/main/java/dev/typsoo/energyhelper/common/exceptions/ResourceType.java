package dev.typsoo.energyhelper.common.exceptions;

public enum ResourceType {
    CHARGER("Charger"),
    RESERVATION("Reservation"),
    ENERGY_MIX("Energy Mix");

    private final String displayName;

    ResourceType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
