package com.ledgerly.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "New account details")
public record RegisterRequest(
        @Schema(example = "owner@example.com")
        @NotBlank @Email @Size(max = 254)
        String email,
        @Schema(description = "8 to 72 characters (BCrypt input limit)", example = "correct-horse-battery")
        @NotBlank @Size(min = 8, max = 72)
        String password,
        @Schema(example = "Acme Design Studio")
        @NotBlank @Size(max = 120)
        String businessName) {
}
