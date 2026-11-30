package com.ledgerly.invoice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(description = "One invoice line. Money values are decimal strings with up to 2 decimal places.")
public record LineItemRequest(
        @Schema(example = "Logo design") @NotBlank @Size(max = 500) String description,
        @Schema(type = "string", example = "1.5")
        @NotNull @DecimalMin(value = "0.01", message = "must be greater than 0")
        @Digits(integer = 10, fraction = 2) BigDecimal quantity,
        @Schema(type = "string", example = "120.00")
        @NotNull @DecimalMin(value = "0.00", message = "must not be negative")
        @Digits(integer = 10, fraction = 2) BigDecimal unitPrice) {
}
