package com.ledgerly.invoice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Invoice details for create and update (update is only allowed while DRAFT)")
public record InvoiceRequest(
        @NotNull Long clientId,
        @Schema(example = "2026-11-29") @NotNull LocalDate issueDate,
        @Schema(example = "2026-12-29", description = "Must be on or after issueDate") @NotNull LocalDate dueDate,
        @Schema(type = "string", example = "8.25", description = "Tax rate as a percentage, 0 to 100")
        @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal taxRate,
        @Size(max = 2000) String notes,
        @NotEmpty(message = "must contain at least one line item") @Size(max = 100)
        List<@Valid @NotNull LineItemRequest> lineItems) {
}
