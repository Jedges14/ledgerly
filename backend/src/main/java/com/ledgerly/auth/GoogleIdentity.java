package com.ledgerly.auth;

/** A verified Google identity from a Firebase ID token. */
public record GoogleIdentity(String uid, String email, boolean emailVerified, String name) {
}
