package dev.typsoo.energyhelper.common.exceptions;

import dev.typsoo.energyhelper.common.ConflictReason;
import dev.typsoo.energyhelper.common.ResourceType;

import java.util.Objects;

public class ConflictException extends RuntimeException {

    private final ResourceType resourceType;
    private final ConflictReason reason;

    public ConflictException(ResourceType resourceType, ConflictReason reason, String message) {
        super(Objects.requireNonNull(message, "message must not be null"));
        this.resourceType = Objects.requireNonNull(resourceType, "resourceType must not be null");
        this.reason = Objects.requireNonNull(reason, "reason must not be null");
    }

    public ResourceType getResourceType() {
        return resourceType;
    }

    public ConflictReason getReason() {
        return reason;
    }
}
