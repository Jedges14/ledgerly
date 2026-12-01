package com.ledgerly.dashboard;

import com.ledgerly.auth.CurrentUser;
import com.ledgerly.common.OpenApiConfig;
import com.ledgerly.dashboard.dto.DashboardSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "Monthly revenue, outstanding invoices and expenses")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Get the monthly summary",
            description = "Revenue (invoices paid in the month), outstanding invoices (SENT or OVERDUE, any month) "
                    + "and expenses by category for the month. Months are UTC calendar months.")
    public DashboardSummary summary(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "yyyy-MM; defaults to the current month", example = "2026-11")
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return dashboardService.summary(CurrentUser.id(jwt), month != null ? month : dashboardService.currentMonth());
    }
}
