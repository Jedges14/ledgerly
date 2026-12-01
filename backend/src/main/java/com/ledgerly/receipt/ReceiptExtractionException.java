package com.ledgerly.receipt;

/** Extraction failed; the message is a short, user-safe reason stored on the receipt. */
public class ReceiptExtractionException extends RuntimeException {

    private final String rawOutput;

    public ReceiptExtractionException(String reason) {
        this(reason, null, null);
    }

    public ReceiptExtractionException(String reason, String rawOutput) {
        this(reason, rawOutput, null);
    }

    public ReceiptExtractionException(String reason, String rawOutput, Throwable cause) {
        super(reason, cause);
        this.rawOutput = rawOutput;
    }

    public String getRawOutput() {
        return rawOutput;
    }
}
