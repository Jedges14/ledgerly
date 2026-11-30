package com.ledgerly.expense.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Expense details for create and update")
public record ExpenseRequest(
        @NotNull Long categoryId,
        @Schema(example = "Staples") @NotBlank @Size(max = 200) String vendor,
        @Schema(type = "string", example = "42.99")
        @NotNull @DecimalMin(value = "0.01", message = "must be greater than 0")
        @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @Schema(example = "2026-11-29") @NotNull LocalDate expenseDate,
        @Size(max = 2000) String notes,
        @Schema(description = "Receipt this expense was created from (optional)") Long receiptId) {
}
