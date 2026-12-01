package com.ledgerly.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Firebase Auth ID token from a Google sign-in")
public record GoogleSignInRequest(@NotBlank @Size(max = 4096) String idToken) {
}
