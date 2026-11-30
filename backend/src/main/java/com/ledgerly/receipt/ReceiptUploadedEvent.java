package com.ledgerly.receipt;

/** Published inside the upload transaction; extraction starts only after it commits. */
public record ReceiptUploadedEvent(Long receiptId) {
}
