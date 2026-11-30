package com.ledgerly.receipt;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ledgerly.receipts")
public record ReceiptProperties(
        /** "fake" (default, no model calls) or "ollama". */
        @NotBlank String extractor,
        /** Directory for uploaded receipt files (local filesystem storage). */
        @NotBlank String storageDir,
        /** Max uploads per user per UTC day (cost/abuse control). */
        @Min(1) int dailyLimitPerUser,
        @NotNull Ollama ollama) {

    public record Ollama(
            @NotBlank String baseUrl,
            @NotBlank String model,
            @NotNull Duration timeout,
            @Min(0) int maxRetries,
            @NotNull Duration retryBackoff,
            /** Ollama "think" flag for reasoning models; false = answer directly. */
            boolean think,
            /** Images are scaled so their longest side is at most this many pixels. */
            @Min(256) int maxImageDimension,
            /** Ollama num_ctx: must fit the image tokens plus prompt and answer. */
            @Min(2048) int contextLength) {
    }
}
