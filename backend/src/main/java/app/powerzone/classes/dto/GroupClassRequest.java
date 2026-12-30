package app.powerzone.classes.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GroupClassRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String name,

        @Size(max = 500, message = "La descripcion no puede superar 500 caracteres")
        String description,

        Long trainerId,

        @Size(max = 120, message = "La ubicacion no puede superar 120 caracteres")
        String location,

        @Min(value = 1, message = "La capacidad debe ser mayor a cero")
        int capacity,

        String status) {
}
