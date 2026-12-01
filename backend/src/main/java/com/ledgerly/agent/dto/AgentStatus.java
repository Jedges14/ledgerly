package com.ledgerly.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Whether the agent is on, the provider tried first, and every free provider in the pool")
public record AgentStatus(boolean enabled, String model, List<String> providers) {
}
