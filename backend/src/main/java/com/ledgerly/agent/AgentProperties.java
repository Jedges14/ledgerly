package com.ledgerly.agent;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The AI agent talks to any OpenAI-compatible chat API: a local Ollama model ({@code http://localhost:11434/v1})
 * or a free hosted tier such as Groq ({@code https://api.groq.com/openai/v1}). The agent is off when
 * {@code baseUrl} is blank.
 */
@Validated
@ConfigurationProperties("ledgerly.agent")
public record AgentProperties(
        String baseUrl,
        String model,
        String apiKey,
        @NotNull Duration timeout,
        @Min(1) int maxSteps,
        @Min(1) int dailyLimitPerUser) {

    public boolean enabled() {
        return baseUrl != null && !baseUrl.isBlank() && model != null && !model.isBlank();
    }
}
