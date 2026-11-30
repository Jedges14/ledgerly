package com.ledgerly.invoice.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ledgerly.invoice.Invoice;
import com.ledgerly.invoice.InvoiceCalculator;
import com.ledgerly.invoice.InvoiceStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Schema(description = "A full invoice with line items and computed totals. Money values are decimal strings.")
public record InvoiceResponse(
        Long id,
        String number,
        Long clientId,
        String clientName,
        LocalDate issueDate,
        LocalDate dueDate,
        InvoiceStatus status,
        @Schema(description = "Statuses this invoice can move to next") Set<InvoiceStatus> allowedTransitions,
        @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal taxRate,
        String notes,
        List<LineItemResponse> lineItems,
        @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal subtotal,
        @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal tax,
        @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal total,
        Instant createdAt,
        Instant updatedAt) {

    public static InvoiceResponse from(Invoice invoice) {
        InvoiceCalculator.Totals totals = invoice.totals();
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getNumber(),
                invoice.getClient().getId(),
                invoice.getClient().getName(),
                invoice.getIssueDate(),
                invoice.getDueDate(),
                invoice.getStatus(),
                invoice.getStatus().allowedNext(),
                invoice.getTaxRate(),
                invoice.getNotes(),
                invoice.getLineItems().stream().map(LineItemResponse::from).toList(),
                totals.subtotal(),
                totals.tax(),
                totals.total(),
                invoice.getCreatedAt(),
                invoice.getUpdatedAt());
    }
}
