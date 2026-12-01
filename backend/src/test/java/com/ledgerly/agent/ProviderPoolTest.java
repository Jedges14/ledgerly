package com.ledgerly.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Failover between free providers, with scripted providers (no network). */
class ProviderPoolTest {

    /** A provider that fails while {@code down} is true and counts its calls. */
    static final class FakeProvider implements LlmClient {
        final String name;
        boolean down;
        int calls;

        FakeProvider(String name, boolean down) {
            this.name = name;
            this.down = down;
        }

        @Override
        public Reply complete(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
            calls++;
            if (down) {
                throw AgentException.providerFailed(new RuntimeException("429 Too Many Requests"));
            }
            return new Reply("answer from " + name, List.of());
        }

        @Override
        public String modelName() {
            return name;
        }
    }

    /** A clock the test can move forward. */
    static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-01T12:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final TestClock clock = new TestClock();

    private ProviderPool pool(FakeProvider... providers) {
        List<ProviderPool.Member> members = new ArrayList<>();
        for (FakeProvider p : providers) {
            members.add(new ProviderPool.Member(p.name, p));
        }
        return new ProviderPool(members, Duration.ofSeconds(60), clock);
    }

    private static LlmClient.Reply ask(ProviderPool pool) {
        return pool.complete(List.of(Map.of("role", "user", "content", "hi")), List.of());
    }

    @Test
    void usesTheFirstProviderWhenItIsHealthy() {
        FakeProvider groq = new FakeProvider("Groq", false);
        FakeProvider gemini = new FakeProvider("Gemini", false);
        ProviderPool pool = pool(groq, gemini);

        LlmClient.Reply reply = ask(pool);

        assertThat(reply.content()).isEqualTo("answer from Groq");
        assertThat(reply.model()).isEqualTo("Groq");
        assertThat(gemini.calls).isZero();
        assertThat(pool.labels()).containsExactly("Groq", "Gemini");
    }

    @Test
    void failsOverToTheNextProviderAndRestsTheFailedOne() {
        FakeProvider groq = new FakeProvider("Groq", true);
        FakeProvider gemini = new FakeProvider("Gemini", false);
        ProviderPool pool = pool(groq, gemini);

        assertThat(ask(pool).model()).isEqualTo("Gemini");
        assertThat(pool.modelName()).isEqualTo("Gemini");

        // While Groq rests it isn't called at all.
        ask(pool);
        assertThat(groq.calls).isEqualTo(1);
        assertThat(gemini.calls).isEqualTo(2);
    }

    @Test
    void triesTheRestedProviderAgainAfterTheCooldown() {
        FakeProvider groq = new FakeProvider("Groq", true);
        FakeProvider gemini = new FakeProvider("Gemini", false);
        ProviderPool pool = pool(groq, gemini);
        ask(pool);

        groq.down = false;
        clock.now = clock.now.plusSeconds(61);

        assertThat(ask(pool).model()).isEqualTo("Groq");
    }

    @Test
    void whenEveryProviderFailsTheUserGetsOneFriendlyError() {
        FakeProvider groq = new FakeProvider("Groq", true);
        FakeProvider gemini = new FakeProvider("Gemini", true);
        FakeProvider openRouter = new FakeProvider("OpenRouter", true);
        ProviderPool pool = pool(groq, gemini, openRouter);

        assertThatThrownBy(() -> ask(pool))
                .isInstanceOfSatisfying(AgentException.class, e -> assertThat(e.isUnavailable()).isFalse())
                .hasMessageContaining("All 3 free AI providers are busy");
        assertThat(List.of(groq.calls, gemini.calls, openRouter.calls)).containsExactly(1, 1, 1);
    }

    @Test
    void ifAllAreRestingItStillTriesThemSoonestAvailableFirst() {
        FakeProvider groq = new FakeProvider("Groq", true);
        FakeProvider gemini = new FakeProvider("Gemini", true);
        ProviderPool pool = pool(groq, gemini);
        assertThatThrownBy(() -> ask(pool)).isInstanceOf(AgentException.class);

        gemini.down = false;
        assertThat(ask(pool).model()).isEqualTo("Gemini");
    }

    @Test
    void emptyPoolMeansNotConfigured() {
        ProviderPool pool = pool();

        assertThatThrownBy(() -> ask(pool))
                .isInstanceOfSatisfying(AgentException.class, e -> assertThat(e.isUnavailable()).isTrue());
        assertThat(pool.modelName()).isNull();
    }
}
