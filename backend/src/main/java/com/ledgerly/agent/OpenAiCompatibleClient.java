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
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/**
 * Minimal client for the OpenAI-compatible {@code POST /chat/completions} API with tool calling. Works with
 * Ollama locally and free hosted tiers (e.g. Groq). No SDK: just JSON over HTTP.
 */
@Component
public class OpenAiCompatibleClient implements LlmClient {

    private final AgentProperties props;
    private final RestClient restClient;

    @org.springframework.beans.factory.annotation.Autowired
    public OpenAiCompatibleClient(AgentProperties props) {
        this(props, props.enabled() ? build(props) : null);
    }

    /** For tests: a prepared RestClient (e.g. bound to MockRestServiceServer). */
    OpenAiCompatibleClient(AgentProperties props, RestClient restClient) {
        this.props = props;
        this.restClient = restClient;
    }

    private static RestClient build(AgentProperties props) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(props.timeout());
        String base = props.baseUrl().endsWith("/") ? props.baseUrl() : props.baseUrl() + "/";
        RestClient.Builder builder = RestClient.builder().baseUrl(base).requestFactory(factory);
        if (props.apiKey() != null && !props.apiKey().isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey());
        }
        return builder.build();
    }

    @Override
    public Reply complete(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        if (restClient == null) {
            throw AgentException.notConfigured();
        }
        Map<String, Object> body = new HashMap<>();
        body.put("model", props.model());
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
        return new Reply(content.isNull() || content.isMissingNode() ? null : content.asString(), calls);
    }

    @Override
    public String modelName() {
        return props.model();
    }
}
