package dev.typsoo.energyhelper.common.exceptions;

import java.util.Objects;

public class ExternalServiceException extends RuntimeException {

    public ExternalServiceException(String message) {
        super(Objects.requireNonNull(message, "message must not be null"));
    }

    public ExternalServiceException(String message, Throwable cause) {
        super(Objects.requireNonNull(message, "message must not be null"), cause);
    }
}
