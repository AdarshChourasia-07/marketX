package com.marketx.common.error;

import java.time.Instant;
import java.util.List;

/** Standard error body returned by every service. */
public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        String correlationId,
        List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {}
}
