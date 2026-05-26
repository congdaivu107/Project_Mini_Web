package com.training.backend.domain.dto;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        String traceId,
        Map<String, String> fieldErrors
) {
    public static ErrorResponse of(
            int status,
            String error,
            String message,
            String path,
            String traceId
    ) {
        return new ErrorResponse(Instant.now(), status, error, message, path, traceId, Map.of());
    }

    public static ErrorResponse validation(
            String message,
            String path,
            String traceId,
            Map<String, String> fieldErrors
    ) {
        return new ErrorResponse(Instant.now(), 400, "Bad Request", message, path, traceId, fieldErrors);
    }
}

