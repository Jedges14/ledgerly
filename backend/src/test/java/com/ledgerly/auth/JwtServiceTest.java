package com.ledgerly.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ledgerly.user.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private static final JwtProperties PROPS =
            new JwtProperties("unit-test-secret-that-is-at-least-32-characters", Duration.ofMinutes(60));

    private final SecurityConfig config = new SecurityConfig();
    private final JwtDecoder decoder = config.jwtDecoder(PROPS);

    private static User user() {
        User user = new User("a@example.com", "hash", "A Co", Instant.EPOCH);
        ReflectionTestUtils.setField(user, "id", 42L);
        return user;
    }

    private JwtService serviceAt(Instant now, JwtProperties props) {
        return new JwtService(config.jwtEncoder(props), props, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void issuedTokenDecodesWithUserIdAsSubject() {
        Instant now = Instant.now();
        JwtService.IssuedToken token = serviceAt(now, PROPS).issue(user());

        Jwt jwt = decoder.decode(token.value());

        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("a@example.com");
        assertThat(token.expiresAt()).isEqualTo(now.plus(Duration.ofMinutes(60)));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService.IssuedToken token = serviceAt(Instant.now().minus(Duration.ofHours(3)), PROPS).issue(user());

        assertThatThrownBy(() -> decoder.decode(token.value())).isInstanceOf(JwtException.class);
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = serviceAt(Instant.now(), PROPS).issue(user()).value();
        String[] parts = token.split("\\.");
        // Swap the payload for one claiming a different user, keeping the original signature.
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"1\",\"iss\":\"ledgerly\",\"exp\":9999999999}".getBytes());
        String forged = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtProperties other = new JwtProperties("a-completely-different-secret-of-32-plus-chars", Duration.ofMinutes(60));
        String token = serviceAt(Instant.now(), other).issue(user()).value();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }
}
