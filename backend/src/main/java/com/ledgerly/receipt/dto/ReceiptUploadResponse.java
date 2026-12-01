package com.ledgerly.receipt.dto;

import com.ledgerly.receipt.ReceiptStatus;

public record ReceiptUploadResponse(Long id, ReceiptStatus status) {
}
