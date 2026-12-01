package com.ledgerly.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/** Firebase ID token rules, checked with tokens signed by a local test key (no calls to Google). */
class FirebaseTokenVerifierTest {

    private static final String PROJECT = "ledgerly-test";
    private static RSAKey key;
    private static RSAKey otherKey;

    @BeforeAll
    static void keys() throws Exception {
        key = new RSAKeyGenerator(2048).keyID("k1").generate();
        otherKey = new RSAKeyGenerator(2048).keyID("k2").generate();
    }

    private static FirebaseTokenVerifier verifier() throws Exception {
        return new FirebaseTokenVerifier(PROJECT, NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).build());
    }

    private static String token(RSAKey signer, Consumer<JWTClaimsSet.Builder> customize) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer("https://securetoken.google.com/" + PROJECT)
                .audience(PROJECT)
                .subject("uid-123")
                .issueTime(Date.from(now.minusSeconds(10)))
                .expirationTime(Date.from(now.plusSeconds(3600)))
                .claim("auth_time", now.minusSeconds(20).getEpochSecond())
                .claim("email", "person@gmail.com")
                .claim("email_verified", true)
                .claim("name", "Person")
                .claim("firebase", Map.of("sign_in_provider", "google.com"));
        customize.accept(claims);
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signer.getKeyID()).build(),
                claims.build());
        jwt.sign(new RSASSASigner(signer));
        return jwt.serialize();
    }

    @Test
    void acceptsAValidGoogleSignIn() throws Exception {
        GoogleIdentity id = verifier().verify(token(key, c -> { }));

        assertThat(id).isEqualTo(new GoogleIdentity("uid-123", "person@gmail.com", true, "Person"));
    }

    @Test
    void rejectsTokensForAnotherProjectOrIssuer() throws Exception {
        FirebaseTokenVerifier v = verifier();
        String wrongAudience = token(key, c -> c.audience("someone-else"));
        String wrongIssuer = token(key, c -> c.issuer("https://securetoken.google.com/someone-else"));

        assertThatThrownBy(() -> v.verify(wrongAudience)).isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> v.verify(wrongIssuer)).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void rejectsExpiredTokensBadSignaturesAndFutureAuthTime() throws Exception {
        FirebaseTokenVerifier v = verifier();
        String expired = token(key, c -> c.expirationTime(Date.from(Instant.now().minusSeconds(3600))));
        String otherSigner = token(otherKey, c -> { });
        String futureAuth = token(key, c -> c.claim("auth_time", Instant.now().plusSeconds(3600).getEpochSecond()));

        assertThatThrownBy(() -> v.verify(expired)).isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> v.verify(otherSigner)).isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> v.verify(futureAuth)).isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> v.verify("not-a-jwt")).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void acceptsOnlyGoogleAsTheSignInProvider() throws Exception {
        String passwordSignIn = token(key, c -> c.claim("firebase", Map.of("sign_in_provider", "password")));

        assertThatThrownBy(() -> verifier().verify(passwordSignIn)).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void isDisabledWithoutAProjectId() {
        FirebaseTokenVerifier off = new FirebaseTokenVerifier("");

        assertThat(off.enabled()).isFalse();
        assertThatThrownBy(() -> off.verify("anything")).isInstanceOf(InvalidCredentialsException.class);
    }
}
