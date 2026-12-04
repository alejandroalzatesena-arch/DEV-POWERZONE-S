package app.powerzone.access.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Escaneo de la tablet: token leido del QR y dispositivo que lo envia. */
public record ValidateAccessRequest(
        @NotBlank(message = "El token es obligatorio")
        String token,

        @Size(max = 60, message = "El codigo del dispositivo es demasiado largo")
        String deviceCode) {
}
