package app.powerzone.gyms.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;

public record GymConfigRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 160) String legalName,
        @Size(max = 160) String email,
        @Size(max = 40) String phone,
        @Size(max = 240) String address,
        @Size(max = 120) String city,
        @Size(max = 80) String country,
        @NotBlank @Size(max = 60) String timezone,
        @Size(max = 500) String logoUrl,
        @Pattern(regexp = "^#([A-Fa-f0-9]{6})$", message = "primaryColor debe ser HEX #RRGGBB") String primaryColor,
        @Pattern(regexp = "^#([A-Fa-f0-9]{6})$", message = "accentColor debe ser HEX #RRGGBB") String accentColor,
        LocalTime openingTime,
        LocalTime closingTime,
        @Min(1) @Max(100000) Integer maxCapacity) {
}
