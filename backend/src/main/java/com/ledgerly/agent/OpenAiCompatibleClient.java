package com.ledgerly.agent;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/**
 * Minimal client for one OpenAI-compatible {@code POST /chat/completions} endpoint with tool calling (Ollama,
 * Groq, Gemini, OpenRouter...). No SDK: just JSON over HTTP. {@link ProviderPool} holds one per provider.
 */
public class OpenAiCompatibleClient implements LlmClient {

    private final AgentProperties.Provider provider;
    private final RestClient restClient;

    public OpenAiCompatibleClient(AgentProperties.Provider provider, Duration timeout) {
        this(provider, build(provider, timeout));
    }

    /** For tests: a prepared RestClient (e.g. bound to MockRestServiceServer). */
    OpenAiCompatibleClient(AgentProperties.Provider provider, RestClient restClient) {
        this.provider = provider;
        this.restClient = restClient;
    }

    private static RestClient build(AgentProperties.Provider provider, Duration timeout) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(timeout);
        String base = provider.baseUrl().endsWith("/") ? provider.baseUrl() : provider.baseUrl() + "/";
        RestClient.Builder builder = RestClient.builder().baseUrl(base).requestFactory(factory);
        if (provider.apiKey() != null && !provider.apiKey().isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + provider.apiKey());
        }
        return builder.build();
    }

    @Override
    public Reply complete(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", provider.model());
        body.put("messages", messages);
        body.put("tools", tools);
        body.put("temperature", 0.2);
        JsonNode response;
        try {
            response = restClient.post().uri("chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            throw AgentException.providerFailed(e);
        }
        JsonNode message = response == null ? null : response.path("choices").path(0).path("message");
        if (message == null || message.isMissingNode()) {
            throw AgentException.providerFailed(null);
        }
        List<ToolCall> calls = new ArrayList<>();
        for (JsonNode call : message.path("tool_calls")) {
            JsonNode fn = call.path("function");
            JsonNode args = fn.path("arguments");
            // Most providers send arguments as a JSON string; some (Ollama) may send an object.
            String argsJson = args.isString() ? args.asString() : args.toString();
            String id = call.path("id").isMissingNode() ? "call_" + calls.size() : call.path("id").asString();
            calls.add(new ToolCall(id, fn.path("name").asString(), argsJson));
        }
        JsonNode content = message.path("content");
        return new Reply(content.isNull() || content.isMissingNode() ? null : content.asString(), calls,
                modelName());
    }

    @Override
    public String modelName() {
        return provider.label();
    }
}
