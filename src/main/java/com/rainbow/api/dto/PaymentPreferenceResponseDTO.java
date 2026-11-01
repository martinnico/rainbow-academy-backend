package com.rainbow.api.dto;

public record PaymentPreferenceResponseDTO(
        String preferenceId,
        String initPoint,
        boolean sandboxSimulated,
        String message
) {
}
