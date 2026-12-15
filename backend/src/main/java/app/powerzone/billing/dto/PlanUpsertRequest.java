package app.powerzone.billing.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PlanUpsertRequest(
        @NotBlank @Size(max = 30) String code,
        @NotBlank @Size(max = 80) String name,
        @Size(max = 240) String description,
        @Min(1) int priceCents,
        @NotBlank @Size(min = 3, max = 3) String currency,
        @Min(1) int durationDays,
        Boolean active) {
}
