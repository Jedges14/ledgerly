package com.ledgerly.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "The conversation so far (the server keeps no chat history); the last message is the user's")
public record AgentChatRequest(
        @NotEmpty @Size(max = 20) List<@Valid @NotNull Message> messages) {

    public record Message(
            @Schema(allowableValues = {"user", "assistant"}) @NotNull @Pattern(regexp = "user|assistant") String role,
            @NotBlank @Size(max = 2000) String content) {
    }
}
