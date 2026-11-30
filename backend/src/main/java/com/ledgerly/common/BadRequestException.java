package com.ledgerly.common;

/** Thrown for semantically invalid input that bean validation cannot express (maps to 400). */
public class BadRequestException extends RuntimeException {

    private final String field;

    public BadRequestException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
