package com.ledgerly.receipt;

/** Stores receipt files. Local filesystem in dev; an S3-compatible implementation can replace it later. */
public interface StorageService {

    /** Stores the bytes and returns an opaque key. */
    String store(Long userId, byte[] bytes, String extension);

    byte[] load(String key);
}
