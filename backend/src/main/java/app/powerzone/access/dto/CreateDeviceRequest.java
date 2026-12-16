package app.powerzone.access.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Alta de una tablet o celular de recepcion. */
public record CreateDeviceRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 80, message = "El nombre no puede superar 80 caracteres")
        String name,

        @NotBlank(message = "El codigo es obligatorio")
        @Size(max = 60, message = "El codigo no puede superar 60 caracteres")
        @Pattern(regexp = "[A-Za-z0-9._-]+",
                message = "El codigo solo admite letras, numeros, punto, guion y guion bajo")
        String code) {
}
