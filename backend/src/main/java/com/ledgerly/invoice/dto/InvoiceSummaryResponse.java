package com.ledgerly.invoice.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ledgerly.invoice.Invoice;
import com.ledgerly.invoice.InvoiceStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Invoice row for list views")
public record InvoiceSummaryResponse(
        Long id,
        String number,
        Long clientId,
        String clientName,
        LocalDate issueDate,
        LocalDate dueDate,
        InvoiceStatus status,
        @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal total) {

    public static InvoiceSummaryResponse from(Invoice invoice) {
        return new InvoiceSummaryResponse(invoice.getId(), invoice.getNumber(), invoice.getClient().getId(),
                invoice.getClient().getName(), invoice.getIssueDate(), invoice.getDueDate(), invoice.getStatus(),
                invoice.totals().total());
    }
}
