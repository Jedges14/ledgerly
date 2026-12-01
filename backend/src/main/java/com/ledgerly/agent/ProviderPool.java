package com.ledgerly.agent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * A pool of free LLM providers behind one {@link LlmClient}. Each request goes to the first provider that isn't
 * resting; if it fails (rate limit, outage, timeout, bad key), that provider rests for the cooldown and the next
 * one gets the same request. Only when every provider fails does the user see an error. This keeps the agent
 * usable on free tiers, whose per-minute and per-day limits are small.
 */
@Component
public class ProviderPool implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(ProviderPool.class);

    /** One provider in the pool, with the time it may be used again after a failure. */
    static final class Member {
        final String label;
        final LlmClient client;
        volatile Instant restingUntil = Instant.MIN;

        Member(String label, LlmClient client) {
            this.label = label;
            this.client = client;
        }
    }

    private final List<Member> members;
    private final Duration cooldown;
    private final Clock clock;

    @Autowired
    public ProviderPool(AgentProperties props, Clock clock) {
        this(props.activeProviders().stream()
                .map(p -> new Member(p.label(), new OpenAiCompatibleClient(p, props.timeout())))
                .toList(), props.cooldown(), clock);
    }

    /** For tests: scripted members. */
    ProviderPool(List<Member> members, Duration cooldown, Clock clock) {
        this.members = List.copyOf(members);
        this.cooldown = cooldown;
        this.clock = clock;
    }

    @Override
    public Reply complete(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        if (members.isEmpty()) {
            throw AgentException.notConfigured();
        }
        RuntimeException lastError = null;
        for (Member member : order(clock.instant())) {
            try {
                Reply reply = member.client.complete(messages, tools);
                member.restingUntil = Instant.MIN;
                return reply.withModel(member.label);
            } catch (RuntimeException e) {
                member.restingUntil = clock.instant().plus(cooldown);
                log.warn("Agent provider {} failed, trying the next one: {}", member.label, rootMessage(e));
                lastError = e;
            }
        }
        throw new AgentException(members.size() == 1
                ? "The AI provider didn't respond. Try again in a moment."
                : "All " + members.size() + " free AI providers are busy right now. Try again in a minute.",
                false, lastError);
    }

    /** Providers that aren't resting, in configured order; then resting ones, soonest available first. */
    private List<Member> order(Instant now) {
        var ready = members.stream().filter(m -> !m.restingUntil.isAfter(now));
        var resting = members.stream().filter(m -> m.restingUntil.isAfter(now))
                .sorted(Comparator.comparing(m -> m.restingUntil));
        return java.util.stream.Stream.concat(ready, resting).toList();
    }

    /** The provider the next request goes to first. */
    @Override
    public String modelName() {
        return members.isEmpty() ? null : order(clock.instant()).getFirst().label;
    }

    /** Every provider in the pool, in order. */
    public List<String> labels() {
        return members.stream().map(m -> m.label).toList();
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
