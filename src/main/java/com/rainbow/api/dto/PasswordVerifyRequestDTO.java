package com.rainbow.api.dto;

import jakarta.validation.constraints.NotBlank;

public record PasswordVerifyRequestDTO(
        @NotBlank String password
) {
}
