package com.ledgerly.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Access token and the signed-in user")
public record AuthResponse(
        @Schema(description = "JWT to send as 'Authorization: Bearer <token>'") String accessToken,
        @Schema(example = "Bearer") String tokenType,
        Instant expiresAt,
        UserResponse user) {
}
