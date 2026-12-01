package com.ledgerly.agent;

import com.ledgerly.agent.dto.AgentChatRequest;
import com.ledgerly.agent.dto.AgentReply;
import com.ledgerly.agent.dto.AgentStatus;
import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.TooManyRequestsException;
import com.ledgerly.user.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;

/**
 * Runs the agent loop: send the conversation and tool definitions to the model, execute any tool calls it
 * requests (as the signed-in user), feed the results back, and stop when it answers in text or after
 * {@code maxSteps} rounds. Every action taken is returned to the UI so the user sees exactly what happened.
 */
@Service
@EnableConfigurationProperties(AgentProperties.class)
public class AgentService {

    private final LlmClient llm;
    private final AgentTools tools;
    private final AgentProperties props;
    private final UserRepository users;
    private final Clock clock;
    /** Per-user daily message counter (in memory) to protect free-tier quotas. */
    private final Map<String, AtomicInteger> usage = new ConcurrentHashMap<>();

    public AgentService(LlmClient llm, AgentTools tools, AgentProperties props, UserRepository users, Clock clock) {
        this.llm = llm;
        this.tools = tools;
        this.props = props;
        this.users = users;
        this.clock = clock;
    }

    public AgentStatus status() {
        if (!props.enabled()) {
            return new AgentStatus(false, null, List.of());
        }
        List<String> providers = llm instanceof ProviderPool pool
                ? pool.labels() : java.util.stream.Stream.ofNullable(llm.modelName()).toList();
        return new AgentStatus(true, llm.modelName(), providers);
    }

    public AgentReply chat(Long userId, AgentChatRequest request) {
        if (!props.enabled()) {
            throw AgentException.notConfigured();
        }
        var history = request.messages();
        if (!"user".equals(history.getLast().role())) {
            throw new BadRequestException("messages", "The last message must be from the user");
        }
        countMessage(userId);

        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt(userId)));
        history.forEach(m -> messages.add(Map.of("role", m.role(), "content", m.content())));

        List<AgentReply.Action> actions = new ArrayList<>();
        String answeredBy = null;
        for (int step = 0; step < props.maxSteps(); step++) {
            LlmClient.Reply reply = llm.complete(messages, tools.definitions());
            answeredBy = reply.model() != null ? reply.model() : llm.modelName();
            if (!reply.wantsTools()) {
                String text = reply.content() == null || reply.content().isBlank()
                        ? "Done." : reply.content().trim();
                return new AgentReply(text, actions, answeredBy);
            }
            messages.add(assistantToolCallMessage(reply));
            for (LlmClient.ToolCall call : reply.toolCalls()) {
                AgentTools.Outcome outcome = tools.execute(userId, call.name(), call.argumentsJson());
                actions.add(new AgentReply.Action(call.name(), outcome.summary(), outcome.ok()));
                messages.add(Map.of("role", "tool", "tool_call_id", call.id(), "content", outcome.resultJson()));
            }
        }
        return new AgentReply("I stopped after " + props.maxSteps() + " steps. Here is what I did so far; "
                + "try a more specific request.", actions, answeredBy);
    }

    private void countMessage(Long userId) {
        String key = userId + ":" + LocalDate.now(clock);
        int count = usage.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet();
        if (count > props.dailyLimitPerUser()) {
            throw new TooManyRequestsException(
                    "Daily agent limit of " + props.dailyLimitPerUser() + " messages reached");
        }
    }

    private static Map<String, Object> assistantToolCallMessage(LlmClient.Reply reply) {
        List<Map<String, Object>> calls = reply.toolCalls().stream()
                .map(c -> Map.<String, Object>of("id", c.id(), "type", "function",
                        "function", Map.of("name", c.name(), "arguments", c.argumentsJson())))
                .toList();
        Map<String, Object> message = new HashMap<>();
        message.put("role", "assistant");
        message.put("content", reply.content() == null ? "" : reply.content());
        message.put("tool_calls", calls);
        return message;
    }

    private String systemPrompt(Long userId) {
        String business = users.findById(userId).map(u -> u.getBusinessName()).orElse("the user's business");
        return """
                You are Ledgerly's assistant for %s, a small business. Today is %s.
                Use the tools to read or change the user's own clients, invoices, expenses and dashboard.
                Rules:
                - Never invent numbers, names or invoice numbers; get them from tools.
                - Money is USD; show amounts like $1,234.50.
                - You can create clients, create DRAFT invoices and change invoice status. You cannot delete
                  anything or send email. Don't change anything the user didn't ask for.
                - If a tool returns an error, explain it briefly and suggest a fix.
                - After acting, say exactly what you did. Keep answers short.
                """.formatted(business, LocalDate.now(clock));
    }
}
