package com.ledgerly.receipt.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ledgerly.receipt.Receipt;
import com.ledgerly.receipt.ReceiptStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Schema(description = "A receipt and, once processed, the fields extracted from it")
public record ReceiptResponse(
        Long id,
        ReceiptStatus status,
        @Schema(description = "Present when status is EXTRACTED") Extracted extracted,
        @Schema(description = "Present when status is FAILED") String failureReason,
        String model,
        Integer latencyMs,
        Instant createdAt) {

    @Schema(description = "Extracted fields; review them before saving an expense")
    public record Extracted(
            String vendor,
            LocalDate date,
            @Schema(type = "string", example = "42.50") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal total,
            String currency,
            @Schema(description = "Model's self-reported confidence, 0 to 1") BigDecimal confidence) {
    }

    public static ReceiptResponse from(Receipt receipt) {
        Extracted extracted = receipt.getStatus() == ReceiptStatus.EXTRACTED
                ? new Extracted(receipt.getExtractedVendor(), receipt.getExtractedDate(), receipt.getExtractedTotal(),
                        receipt.getExtractedCurrency(), receipt.getExtractedConfidence())
                : null;
        return new ReceiptResponse(receipt.getId(), receipt.getStatus(), extracted, receipt.getFailureReason(),
                receipt.getModel(), receipt.getLatencyMs(), receipt.getCreatedAt());
    }
}
