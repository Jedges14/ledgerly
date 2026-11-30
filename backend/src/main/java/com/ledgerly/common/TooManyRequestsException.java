package com.ledgerly.common;

/** A per-user limit was reached (maps to 429). */
public class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}
