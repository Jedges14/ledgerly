package com.ledgerly.receipt;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "receipts")
public class Receipt {

    static final int MAX_REASON_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "storage_key", nullable = false, length = 200, updatable = false)
    private String storageKey;

    @Column(name = "content_type", nullable = false, length = 50, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReceiptStatus status;

    @Column(name = "extracted_vendor", length = 200)
    private String extractedVendor;

    @Column(name = "extracted_date")
    private LocalDate extractedDate;

    @Column(name = "extracted_total", precision = 12, scale = 2)
    private BigDecimal extractedTotal;

    @Column(name = "extracted_currency", length = 3)
    private String extractedCurrency;

    @Column(name = "extracted_confidence", precision = 3, scale = 2)
    private BigDecimal extractedConfidence;

    @Column(name = "raw_output", columnDefinition = "text")
    private String rawOutput;

    @Column(name = "failure_reason", length = MAX_REASON_LENGTH)
    private String failureReason;

    @Column(length = 100)
    private String model;

    @Column(name = "latency_ms")
    private Integer latencyMs;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Receipt() {
    }

    public Receipt(Long userId, String storageKey, String contentType, long sizeBytes, Instant createdAt) {
        this.userId = userId;
        this.storageKey = storageKey;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.status = ReceiptStatus.PENDING;
        this.createdAt = createdAt;
    }

    public void markExtracted(ExtractedReceipt extracted, String rawOutput, String model, int latencyMs) {
        this.status = ReceiptStatus.EXTRACTED;
        this.extractedVendor = extracted.vendor();
        this.extractedDate = extracted.date();
        this.extractedTotal = extracted.total();
        this.extractedCurrency = extracted.currency();
        this.extractedConfidence = extracted.confidence();
        this.rawOutput = rawOutput;
        this.model = model;
        this.latencyMs = latencyMs;
        this.failureReason = null;
    }

    public void markFailed(String reason, String rawOutput, String model, int latencyMs) {
        this.status = ReceiptStatus.FAILED;
        String safe = reason == null || reason.isBlank() ? "Extraction failed" : reason;
        this.failureReason = safe.length() > MAX_REASON_LENGTH ? safe.substring(0, MAX_REASON_LENGTH) : safe;
        this.rawOutput = rawOutput;
        this.model = model;
        this.latencyMs = latencyMs;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public ReceiptStatus getStatus() {
        return status;
    }

    public String getExtractedVendor() {
        return extractedVendor;
    }

    public LocalDate getExtractedDate() {
        return extractedDate;
    }

    public BigDecimal getExtractedTotal() {
        return extractedTotal;
    }

    public String getExtractedCurrency() {
        return extractedCurrency;
    }

    public BigDecimal getExtractedConfidence() {
        return extractedConfidence;
    }

    public String getRawOutput() {
        return rawOutput;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public String getModel() {
        return model;
    }

    public Integer getLatencyMs() {
        return latencyMs;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
