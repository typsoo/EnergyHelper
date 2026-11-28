package dev.typsoo.energyhelper.common.exceptions;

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
