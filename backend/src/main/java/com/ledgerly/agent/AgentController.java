package com.ledgerly.agent;

import com.ledgerly.agent.dto.AgentChatRequest;
import com.ledgerly.agent.dto.AgentReply;
import com.ledgerly.agent.dto.AgentStatus;
import com.ledgerly.auth.CurrentUser;
import com.ledgerly.common.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agent")
@Tag(name = "Agent", description = "AI agent that can read and update your Ledgerly data through tools")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @GetMapping("/status")
    @Operation(summary = "Is the agent configured on this server, and with which model?")
    public AgentStatus status() {
        return agentService.status();
    }

    @PostMapping("/chat")
    @Operation(summary = "Send the conversation; the agent may call tools, then answers",
            description = "Tools run as the signed-in user: read dashboard/invoices/expenses/clients, create "
                    + "clients, create draft invoices, change invoice status. Every action is returned.")
    @ApiResponse(responseCode = "200", description = "Answer and actions taken")
    @ApiResponse(responseCode = "429", description = "Daily message limit reached")
    @ApiResponse(responseCode = "502", description = "The AI provider failed")
    @ApiResponse(responseCode = "503", description = "Agent not configured on this server")
    public AgentReply chat(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AgentChatRequest request) {
        return agentService.chat(CurrentUser.id(jwt), request);
    }
}
