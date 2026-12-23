package com.rainbow.api.dto;

import jakarta.validation.constraints.NotNull;

public record PaymentPreferenceRequestDTO(
        @NotNull String itemType,
        Long itemId,
        @NotNull Long studentId
) {
}
