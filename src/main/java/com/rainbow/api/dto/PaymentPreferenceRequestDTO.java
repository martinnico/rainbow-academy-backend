package com.rainbow.api.dto;

import jakarta.validation.constraints.NotNull;

public record PaymentPreferenceRequestDTO(
        @NotNull String itemType,
        @NotNull Long itemId,
        @NotNull Long studentId
) {
}
