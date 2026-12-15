package app.powerzone.users.dto;

import jakarta.validation.constraints.NotBlank;

public record RoleChangeRequest(@NotBlank String role) {
}
