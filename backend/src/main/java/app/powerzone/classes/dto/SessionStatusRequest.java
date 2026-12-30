package app.powerzone.classes.dto;

import jakarta.validation.constraints.NotBlank;

public record SessionStatusRequest(
        @NotBlank(message = "El estado es obligatorio")
        String status) {
}
