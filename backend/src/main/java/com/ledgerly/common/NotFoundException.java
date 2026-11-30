package com.ledgerly.common;

/** Thrown when a resource does not exist or is not owned by the current user (both map to 404). */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String resource, Long id) {
        super(resource + " " + id + " not found");
    }
}
