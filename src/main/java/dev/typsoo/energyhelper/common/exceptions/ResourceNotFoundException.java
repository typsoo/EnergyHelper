package dev.typsoo.energyhelper.common.exceptions;

import dev.typsoo.energyhelper.common.ResourceType;

import java.util.Objects;

public class ResourceNotFoundException extends RuntimeException {

    private final ResourceType resourceType;
    private final String identifier;

    public ResourceNotFoundException(ResourceType resourceType, Object identifier) {
        super(formatMessage(resourceType, identifier));
        this.resourceType = Objects.requireNonNull(resourceType, "resourceType must not be null");
        this.identifier = String.valueOf(identifier);
    }

    private static String formatMessage(ResourceType resourceType, Object identifier) {
        Objects.requireNonNull(resourceType, "resourceType must not be null");
        return "%s with id '%s' was not found".formatted(resourceType.getDisplayName(), identifier);
    }

    public ResourceType getResourceType() {
        return resourceType;
    }

    public String getIdentifier() {
        return identifier;
    }
}
