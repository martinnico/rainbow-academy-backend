package com.rainbow.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthRegisterRequestDTO(
        @NotBlank(message = "El nombre completo es obligatorio") String fullName,
        @NotBlank(message = "El email es obligatorio") @Email(message = "El email no es válido") String username,
        @NotBlank(message = "El DNI es obligatorio")
        @Size(min = 7, max = 15, message = "El DNI debe tener entre 7 y 15 caracteres")
        String dni,
        @NotBlank(message = "La contraseña es obligatoria") @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres") String password
) {
}
