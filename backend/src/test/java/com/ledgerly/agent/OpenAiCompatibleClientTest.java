package com.ledgerly.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Wire format against a mocked OpenAI-compatible server. No real provider is called. */
class OpenAiCompatibleClientTest {

    private static final AgentProperties PROPS =
            new AgentProperties("https://llm.test/v1", "test-model", "secret-key", Duration.ofSeconds(5), 5, 40);

    private MockRestServiceServer server;
    private OpenAiCompatibleClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://llm.test/v1/")
                .defaultHeader("Authorization", "Bearer secret-key");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OpenAiCompatibleClient(PROPS, builder.build());
    }

    @Test
    void sendsModelMessagesAndToolsAndParsesToolCalls() {
        server.expect(once(), requestTo("https://llm.test/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer secret-key"))
                .andExpect(jsonPath("$.model").value("test-model"))
                .andExpect(jsonPath("$.messages[0].content").value("hi"))
                .andExpect(jsonPath("$.tools[0].function.name").value("list_clients"))
                .andRespond(withSuccess("""
                        {"choices":[{"message":{"role":"assistant","content":null,"tool_calls":[
                          {"id":"c1","type":"function","function":{"name":"list_clients","arguments":"{}"}},
                          {"id":"c2","type":"function","function":{"name":"create_client","arguments":{"name":"Acme"}}}
                        ]}}]}""", MediaType.APPLICATION_JSON));

        LlmClient.Reply reply = client.complete(List.of(Map.of("role", "user", "content", "hi")),
                List.of(Map.of("type", "function", "function", Map.of("name", "list_clients"))));

        assertThat(reply.wantsTools()).isTrue();
        assertThat(reply.toolCalls()).extracting(LlmClient.ToolCall::name).containsExactly("list_clients", "create_client");
        assertThat(reply.toolCalls().get(0).argumentsJson()).isEqualTo("{}");
        // Ollama may send arguments as an object rather than a string: still usable JSON.
        assertThat(reply.toolCalls().get(1).argumentsJson()).isEqualTo("{\"name\":\"Acme\"}");
        server.verify();
    }

    @Test
    void parsesPlainTextAnswers() {
        server.expect(once(), requestTo("https://llm.test/v1/chat/completions"))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"You have 3 clients.\"}}]}",
                        MediaType.APPLICATION_JSON));

        LlmClient.Reply reply = client.complete(List.of(), List.of());

        assertThat(reply.wantsTools()).isFalse();
        assertThat(reply.content()).isEqualTo("You have 3 clients.");
    }

    @Test
    void providerErrorsBecomeAFriendlyAgentException() {
        server.expect(once(), requestTo("https://llm.test/v1/chat/completions")).andRespond(withServerError());

        assertThatThrownBy(() -> client.complete(List.of(), List.of()))
                .isInstanceOfSatisfying(AgentException.class, e -> assertThat(e.isUnavailable()).isFalse())
                .hasMessageContaining("didn't respond");
    }

    @Test
    void unconfiguredClientRefusesWithoutCallingAnything() {
        OpenAiCompatibleClient off = new OpenAiCompatibleClient(
                new AgentProperties("", "", "", Duration.ofSeconds(5), 5, 40));

        assertThatThrownBy(() -> off.complete(List.of(), List.of()))
                .isInstanceOfSatisfying(AgentException.class, e -> assertThat(e.isUnavailable()).isTrue());
    }
}
