package com.ledgerly.invoice.dto;

import com.ledgerly.invoice.InvoiceStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Target status. Allowed: DRAFT→SENT, SENT→PAID, SENT→OVERDUE, OVERDUE→PAID")
public record StatusChangeRequest(@Schema(example = "SENT") @NotNull InvoiceStatus status) {
}
