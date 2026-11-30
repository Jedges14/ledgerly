package com.ledgerly.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Login credentials")
public record LoginRequest(
        @Schema(example = "owner@example.com") @NotBlank @Size(max = 254) String email,
        @NotBlank @Size(max = 72) String password) {
}
