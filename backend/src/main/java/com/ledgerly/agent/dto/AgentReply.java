package com.ledgerly.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "The agent's answer plus every action it took")
public record AgentReply(String reply, List<Action> actions, String model) {

    @Schema(description = "One tool call: what it did, and whether it succeeded")
    public record Action(String tool, String summary, boolean ok) {
    }
}
