package com.rainbow.api.dto;

import java.time.LocalDateTime;
import java.util.Set;

public record UserProfileResponseDTO(
        Long id,
        String username,
        String email,
        String fullName,
        String dni,
        boolean graduated,
        boolean emailVerified,
        LocalDateTime lastLoginAt,
        Set<String> roles
) {
}
