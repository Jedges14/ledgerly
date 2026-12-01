package com.ledgerly.agent;

import java.util.List;
import java.util.Map;

/**
 * One chat-completion round with tools. {@link ProviderPool} is the live implementation (it fails over between
 * {@link OpenAiCompatibleClient}s); tests use scripted fakes.
 */
public interface LlmClient {

    /**
     * @param messages OpenAI-format messages (role/content/tool_calls/tool_call_id)
     * @param tools    OpenAI-format tool definitions
     */
    Reply complete(List<Map<String, Object>> messages, List<Map<String, Object>> tools);

    String modelName();

    /** The assistant's turn: either text, or tool calls to run (and then ask again). {@code model} answered it. */
    record Reply(String content, List<ToolCall> toolCalls, String model) {

        public Reply(String content, List<ToolCall> toolCalls) {
            this(content, toolCalls, null);
        }

        Reply withModel(String answeredBy) {
            return new Reply(content, toolCalls, answeredBy);
        }

        public boolean wantsTools() {
            return toolCalls != null && !toolCalls.isEmpty();
        }
    }

    record ToolCall(String id, String name, String argumentsJson) {
    }
}
