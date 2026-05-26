package com.training.backend.domain.dto;

import java.util.List;

public record ProfileResponse(
        Long id,
        String username,
        String email,
        String firstName,
        String lastName,
        boolean enabled,
        boolean emailVerified,
        List<String> roles
) {
}

