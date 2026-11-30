package com.ledgerly.client.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Client details for create and update")
public record ClientRequest(
        @Schema(example = "Northwind Traders") @NotBlank @Size(max = 120) String name,
        @Schema(example = "billing@northwind.example") @Email @Size(max = 254) String email,
        @Schema(example = "1 Main St, Springfield") @Size(max = 500) String address) {
}
