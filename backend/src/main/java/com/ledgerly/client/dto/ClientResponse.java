package com.ledgerly.client.dto;

import com.ledgerly.client.Client;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "A client")
public record ClientResponse(Long id, String name, String email, String address, Instant createdAt) {

    public static ClientResponse from(Client client) {
        return new ClientResponse(client.getId(), client.getName(), client.getEmail(), client.getAddress(),
                client.getCreatedAt());
    }
}
