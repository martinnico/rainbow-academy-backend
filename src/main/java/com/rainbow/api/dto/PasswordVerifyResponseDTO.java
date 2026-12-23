package com.rainbow.api.dto;

public record PasswordVerifyResponseDTO(
        boolean valid,
        String message
) {
}
