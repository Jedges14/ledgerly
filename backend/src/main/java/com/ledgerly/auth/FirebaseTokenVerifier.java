package com.ledgerly.auth;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Verifies Firebase Auth ID tokens per Firebase's "third-party JWT library" rules: RS256 signed by
 * securetoken@system.gserviceaccount.com, {@code aud} = project id, {@code iss} =
 * https://securetoken.google.com/&lt;projectId&gt;, non-empty {@code sub}, valid exp/iat, auth_time in the past.
 * Only Google sign-ins are accepted. Disabled when FIREBASE_PROJECT_ID is blank.
 */
@Component
public class FirebaseTokenVerifier implements GoogleTokenVerifier {

    static final String JWK_SET_URI =
            "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

    private final String projectId;
    private volatile NimbusJwtDecoder decoder;

    @org.springframework.beans.factory.annotation.Autowired
    public FirebaseTokenVerifier(@Value("${ledgerly.firebase.project-id:}") String projectId) {
        this.projectId = projectId == null ? "" : projectId.trim();
    }

    /** For tests: verify with a given decoder (e.g. a local test key) instead of Google's published keys. */
    FirebaseTokenVerifier(String projectId, NimbusJwtDecoder decoder) {
        this(projectId);
        decoder.setJwtValidator(validator(this.projectId));
        this.decoder = decoder;
    }

    @Override
    public boolean enabled() {
        return !projectId.isEmpty();
    }

    @Override
    public GoogleIdentity verify(String idToken) {
        if (!enabled()) {
            throw new InvalidCredentialsException();
        }
        Jwt jwt;
        try {
            jwt = decoder().decode(idToken);
        } catch (JwtException e) {
            throw new InvalidCredentialsException();
        }
        Object firebase = jwt.getClaims().get("firebase");
        Object provider = firebase instanceof Map<?, ?> map ? map.get("sign_in_provider") : null;
        if (!"google.com".equals(provider)) {
            throw new InvalidCredentialsException();
        }
        return new GoogleIdentity(jwt.getSubject(), jwt.getClaimAsString("email"),
                Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")), jwt.getClaimAsString("name"));
    }

    private NimbusJwtDecoder decoder() {
        if (decoder == null) {
            NimbusJwtDecoder d = NimbusJwtDecoder.withJwkSetUri(JWK_SET_URI)
                    .jwsAlgorithm(SignatureAlgorithm.RS256)
                    .build();
            d.setJwtValidator(validator(projectId));
            decoder = d;
        }
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> validator(String projectId) {
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<List<String>>("aud",
                aud -> aud != null && aud.contains(projectId));
        OAuth2TokenValidator<Jwt> subject = new JwtClaimValidator<String>("sub", sub -> sub != null && !sub.isBlank());
        OAuth2TokenValidator<Jwt> authTime = jwt -> {
            Object value = jwt.getClaims().get("auth_time");
            long authTimeSeconds = value instanceof Number n ? n.longValue()
                    : value instanceof java.time.Instant i ? i.getEpochSecond() : Long.MAX_VALUE;
            boolean inPast = authTimeSeconds <= java.time.Instant.now().plusSeconds(60).getEpochSecond();
            return inPast ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "auth_time in future", null));
        };
        return new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(),
                new JwtIssuerValidator("https://securetoken.google.com/" + projectId), audience, subject, authTime);
    }
}
