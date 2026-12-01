package com.ledgerly.dashboard.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Monthly business summary. Money values are decimal strings; months are UTC calendar months.")
public record DashboardSummary(
        @Schema(example = "2026-11") String month,
        @Schema(type = "string", description = "Total of invoices marked PAID during the month")
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal revenue,
        @Schema(type = "string", description = "Total of all invoices currently SENT or OVERDUE")
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal outstandingTotal,
        int outstandingCount,
        int overdueCount,
        @Schema(type = "string", description = "Total expenses dated in the month")
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal expensesTotal,
        @Schema(type = "string", description = "revenue - expensesTotal (can be negative)")
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal net,
        List<CategoryAmount> expensesByCategory) {

    public record CategoryAmount(
            String category,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal total) {
    }
}
