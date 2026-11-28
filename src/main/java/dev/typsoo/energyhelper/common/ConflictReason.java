package dev.typsoo.energyhelper.common;

public enum ConflictReason {
    TIME_SLOT_OVERLAP("Reservation Time Overlap");

    private final String title;

    ConflictReason(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
