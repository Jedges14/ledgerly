package com.ledgerly.auth;

/** Turns a Google sign-in ID token into a verified identity. Mocked in tests (no calls to Google). */
public interface GoogleTokenVerifier {

    boolean enabled();

    /** @throws InvalidCredentialsException if the token is invalid, expired or not a Google sign-in */
    GoogleIdentity verify(String idToken);
}
