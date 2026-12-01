package com.ledgerly.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class AgentPropertiesTest {

    private static final AgentProperties.Provider GROQ =
            new AgentProperties.Provider("Groq", "https://api.groq.com/openai/v1", "openai/gpt-oss-120b", "gsk-key");
    private static final AgentProperties.Provider GEMINI_NO_KEY = new AgentProperties.Provider(
            "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-3.5-flash-lite", "");
    private static final AgentProperties.Provider OPENROUTER =
            new AgentProperties.Provider("OpenRouter", "https://openrouter.ai/api/v1", "openrouter/free", "or-key");

    private static AgentProperties props(String baseUrl, String model, List<AgentProperties.Provider> providers) {
        return new AgentProperties(baseUrl, model, "", Duration.ofSeconds(5), 5, 40, providers, null);
    }

    @Test
    void onlyHostedProvidersWithAKeyJoinThePool() {
        AgentProperties props = props("", "", List.of(GROQ, GEMINI_NO_KEY, OPENROUTER));

        assertThat(props.activeProviders()).extracting(AgentProperties.Provider::label)
                .containsExactly("Groq · openai/gpt-oss-120b", "OpenRouter · openrouter/free");
        assertThat(props.enabled()).isTrue();
        assertThat(props.cooldown()).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void aCustomProviderNeedsNoKeyAndGoesFirst() {
        AgentProperties props = props("http://localhost:11434/v1", "qwen3-vl:4b", List.of(GROQ));

        assertThat(props.activeProviders()).extracting(AgentProperties.Provider::name)
                .containsExactly("Custom", "Groq");
    }

    @Test
    void noKeysAndNoCustomProviderMeansAgentOff() {
        assertThat(props("", "", List.of(GEMINI_NO_KEY)).enabled()).isFalse();
        assertThat(props(null, null, null).enabled()).isFalse();
    }
}
