package com.ledgerly.receipt;

/**
 * Reads vendor, date and total from a receipt image. Implementations: {@link FakeReceiptExtractor}
 * (default; used in tests and CI, no model calls) and {@link OllamaReceiptExtractor} (a free local
 * open-weight vision model served by Ollama).
 */
public interface ReceiptExtractor {

    /**
     * @param image       receipt bytes (JPEG, PNG or PDF)
     * @param contentType one of {@link ContentSniffer}'s detected types
     * @throws ReceiptExtractionException with a short reason if nothing valid could be extracted
     */
    Result extract(byte[] image, String contentType);

    /** Identifies the model for the receipts table and the evaluation report. */
    String modelName();

    record Result(ExtractedReceipt receipt, String rawOutput) {
    }
}
