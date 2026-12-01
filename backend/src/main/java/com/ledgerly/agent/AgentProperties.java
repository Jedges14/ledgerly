package com.ledgerly.agent;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;

/**
 * The AI agent talks to OpenAI-compatible chat APIs. It uses a <em>pool</em> of providers, tried in order: if one
 * fails or hits its free-tier rate limit, the next one answers and the failed one rests for {@code cooldown}.
 * <ul>
 *   <li>{@code baseUrl}/{@code model}/{@code apiKey}: an optional custom provider tried first (e.g. local Ollama,
 *       {@code http://localhost:11434/v1}).</li>
 *   <li>{@code providers}: named free hosted tiers (Groq, Google Gemini, OpenRouter). Each one joins the pool
 *       only when its API key is set.</li>
 * </ul>
 * The agent is off when the pool is empty.
 */
@Validated
@ConfigurationProperties("ledgerly.agent")
public record AgentProperties(
        String baseUrl,
        String model,
        String apiKey,
        @NotNull Duration timeout,
        @Min(1) int maxSteps,
        @Min(1) int dailyLimitPerUser,
        List<Provider> providers,
        Duration cooldown) {

    @ConstructorBinding
    public AgentProperties {
        providers = providers == null ? List.of() : List.copyOf(providers);
        cooldown = cooldown == null ? Duration.ofSeconds(60) : cooldown;
    }

    /** A single custom provider and no hosted pool (tests, local Ollama). */
    public AgentProperties(String baseUrl, String model, String apiKey, Duration timeout, int maxSteps,
            int dailyLimitPerUser) {
        this(baseUrl, model, apiKey, timeout, maxSteps, dailyLimitPerUser, List.of(), null);
    }

    /** One OpenAI-compatible endpoint. A hosted one needs an API key; a local one (Ollama) doesn't. */
    public record Provider(String name, String baseUrl, String model, String apiKey) {

        boolean usable(boolean keyRequired) {
            return notBlank(baseUrl) && notBlank(model) && (!keyRequired || notBlank(apiKey));
        }

        /** e.g. "Groq · openai/gpt-oss-120b" */
        public String label() {
            return name + " · " + model;
        }
    }

    /** The pool in order: the custom provider first (if set), then every hosted provider that has a key. */
    public List<Provider> activeProviders() {
        List<Provider> active = new ArrayList<>();
        Provider custom = new Provider("Custom", baseUrl, model, apiKey);
        if (custom.usable(false)) {
            active.add(custom);
        }
        providers.stream().filter(p -> p.usable(true)).forEach(active::add);
        return active;
    }

    public boolean enabled() {
        return !activeProviders().isEmpty();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
