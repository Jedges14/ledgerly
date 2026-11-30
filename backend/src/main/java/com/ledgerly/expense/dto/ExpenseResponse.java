package com.ledgerly.expense.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ledgerly.expense.Expense;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Schema(description = "An expense. Money values are decimal strings.")
public record ExpenseResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String vendor,
        @Schema(type = "string", example = "42.99") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        LocalDate expenseDate,
        String notes,
        Long receiptId,
        Instant createdAt) {

    public static ExpenseResponse from(Expense expense) {
        return new ExpenseResponse(expense.getId(), expense.getCategory().getId(), expense.getCategory().getName(),
                expense.getVendor(), expense.getAmount(), expense.getExpenseDate(), expense.getNotes(),
                expense.getReceiptId(), expense.getCreatedAt());
    }
}
