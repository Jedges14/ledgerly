package com.ledgerly.agent;

/** The AI provider failed or is unavailable; the message is safe to show to users. */
public class AgentException extends RuntimeException {

    private final boolean unavailable;

    public AgentException(String message, boolean unavailable, Throwable cause) {
        super(message, cause);
        this.unavailable = unavailable;
    }

    public static AgentException notConfigured() {
        return new AgentException("The AI agent isn't configured on this server", true, null);
    }

    public static AgentException providerFailed(Throwable cause) {
        return new AgentException("The AI provider didn't respond. Try again in a moment.", false, cause);
    }

    /** true → 503 (not configured); false → 502 (provider error). */
    public boolean isUnavailable() {
        return unavailable;
    }
}
