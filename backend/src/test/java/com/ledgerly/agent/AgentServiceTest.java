package com.ledgerly.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ledgerly.agent.dto.AgentChatRequest;
import com.ledgerly.agent.dto.AgentReply;
import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.TooManyRequestsException;
import com.ledgerly.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AgentServiceTest {

    private AgentTools tools;
    private UserRepository users;
    private final List<List<Map<String, Object>>> sent = new ArrayList<>();

    @BeforeEach
    void setUp() {
        tools = mock(AgentTools.class);
        users = mock(UserRepository.class);
        when(users.findById(anyLong())).thenReturn(Optional.empty());
        when(tools.definitions()).thenReturn(List.of());
    }

    private AgentService service(List<LlmClient.Reply> script, int maxSteps, int dailyLimit) {
        var queue = new ArrayList<>(script);
        LlmClient llm = new LlmClient() {
            @Override
            public Reply complete(List<Map<String, Object>> messages, List<Map<String, Object>> defs) {
                sent.add(new ArrayList<>(messages));
                return queue.removeFirst();
            }

            @Override
            public String modelName() {
                return "fake";
            }
        };
        AgentProperties props = new AgentProperties("http://llm", "fake", "", Duration.ofSeconds(1), maxSteps,
                dailyLimit);
        return new AgentService(llm, tools, props, users, Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"),
                ZoneOffset.UTC));
    }

    private static AgentChatRequest ask(String text) {
        return new AgentChatRequest(List.of(new AgentChatRequest.Message("user", text)));
    }

    private static LlmClient.Reply call(String id, String tool, String args) {
        return new LlmClient.Reply(null, List.of(new LlmClient.ToolCall(id, tool, args)));
    }

    @Test
    void runsToolsFeedsResultsBackAndReportsActions() {
        when(tools.execute(eq(7L), eq("list_clients"), any()))
                .thenReturn(new AgentTools.Outcome("[{\"name\":\"Acme\"}]", "Looked up 1 client(s)", true));
        AgentService service = service(List.of(call("c1", "list_clients", "{}"),
                new LlmClient.Reply("You have 1 client: Acme.", List.of())), 5, 40);

        AgentReply reply = service.chat(7L, ask("Who are my clients?"));

        assertThat(reply.reply()).isEqualTo("You have 1 client: Acme.");
        assertThat(reply.actions()).containsExactly(new AgentReply.Action("list_clients", "Looked up 1 client(s)", true));
        // Second round includes the assistant's tool call and the tool result.
        List<Map<String, Object>> second = sent.get(1);
        assertThat(second.get(0).get("role")).isEqualTo("system");
        assertThat(second).anySatisfy(m -> {
            assertThat(m.get("role")).isEqualTo("tool");
            assertThat(m.get("tool_call_id")).isEqualTo("c1");
            assertThat(m.get("content")).isEqualTo("[{\"name\":\"Acme\"}]");
        });
    }

    @Test
    void stopsAfterMaxSteps() {
        when(tools.execute(anyLong(), any(), any())).thenReturn(new AgentTools.Outcome("{}", "x", true));
        AgentService service = service(List.of(call("a", "list_clients", "{}"), call("b", "list_clients", "{}")),
                2, 40);

        AgentReply reply = service.chat(7L, ask("loop forever"));

        assertThat(reply.reply()).contains("stopped after 2 steps");
        assertThat(reply.actions()).hasSize(2);
    }

    @Test
    void lastMessageMustBeFromTheUser() {
        AgentService service = service(List.of(), 5, 40);
        AgentChatRequest request = new AgentChatRequest(List.of(
                new AgentChatRequest.Message("user", "hi"), new AgentChatRequest.Message("assistant", "hello")));

        assertThatThrownBy(() -> service.chat(7L, request)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void enforcesTheDailyLimitPerUser() {
        AgentService service = service(List.of(new LlmClient.Reply("one", List.of())), 5, 1);
        service.chat(7L, ask("first"));

        assertThatThrownBy(() -> service.chat(7L, ask("second"))).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void disabledAgentReportsNotConfigured() {
        AgentProperties off = new AgentProperties("", "", "", Duration.ofSeconds(1), 5, 40);
        AgentService service = new AgentService(mock(LlmClient.class), tools, off, users, Clock.systemUTC());

        assertThat(service.status().enabled()).isFalse();
        assertThatThrownBy(() -> service.chat(7L, ask("hi")))
                .isInstanceOfSatisfying(AgentException.class, e -> assertThat(e.isUnavailable()).isTrue());
    }
}
