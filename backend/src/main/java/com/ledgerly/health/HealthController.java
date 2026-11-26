package com.ledgerly.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "Service liveness and dependency status")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping
    @Operation(summary = "Get service health",
            description = "Reports whether the API is running and whether it can reach PostgreSQL.")
    @ApiResponse(responseCode = "200", description = "Health summary (status is DEGRADED if the database is down)")
    public HealthResponse health() {
        return healthService.check();
    }
}
