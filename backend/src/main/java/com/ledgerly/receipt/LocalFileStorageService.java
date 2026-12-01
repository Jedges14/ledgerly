package com.ledgerly.receipt;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Stores files under {@code ledgerly.receipts.storage-dir}. Keys are generated server-side
 * ({@code <userId>/<uuid>.<ext>}) so user input never becomes part of a path. Files are never served back
 * from the API origin.
 */
@Service
public class LocalFileStorageService implements StorageService {

    private final Path root;

    public LocalFileStorageService(ReceiptProperties properties) {
        this.root = Path.of(properties.storageDir()).toAbsolutePath().normalize();
    }

    @Override
    public String store(Long userId, byte[] bytes, String extension) {
        String key = userId + "/" + UUID.randomUUID() + "." + extension;
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store receipt", e);
        }
        return key;
    }

    @Override
    public byte[] load(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read receipt", e);
        }
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return path;
    }
}
