package com.ledgerly.invoice.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ledgerly.invoice.LineItem;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public record LineItemResponse(
        Long id,
        String description,
        @Schema(type = "string", example = "1.50") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal quantity,
        @Schema(type = "string", example = "120.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal unitPrice,
        @Schema(type = "string", example = "180.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal lineTotal) {

    public static LineItemResponse from(LineItem item) {
        return new LineItemResponse(item.getId(), item.getDescription(), item.getQuantity(), item.getUnitPrice(),
                item.lineTotal());
    }
}
