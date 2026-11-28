package dev.typsoo.energyhelper.common.exceptions;

import java.util.Objects;

public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(Objects.requireNonNull(message, "message must not be null"));
    }
}
