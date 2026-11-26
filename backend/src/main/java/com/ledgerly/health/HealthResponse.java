package com.ledgerly.health;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Service health summary")
public record HealthResponse(
        @Schema(description = "Overall status: UP when the API and database are reachable, otherwise DEGRADED",
                example = "UP")
        String status,
        @Schema(description = "Service name", example = "ledgerly")
        String service,
        @Schema(description = "Application version", example = "0.0.1-SNAPSHOT")
        String version,
        @Schema(description = "Database connectivity: UP or DOWN", example = "UP")
        String database,
        @Schema(description = "Server time when the check ran (UTC)")
        Instant timestamp) {
}
