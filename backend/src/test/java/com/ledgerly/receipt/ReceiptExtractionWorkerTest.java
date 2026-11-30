package com.ledgerly.receipt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

class ReceiptExtractionWorkerTest {

    private ReceiptRepository receipts;
    private StorageService storage;
    private ReceiptExtractor extractor;
    private ReceiptExtractionWorker worker;
    private Receipt receipt;

    @BeforeEach
    void setUp() {
        receipts = mock(ReceiptRepository.class);
        storage = mock(StorageService.class);
        extractor = mock(ReceiptExtractor.class);
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        worker = new ReceiptExtractionWorker(receipts, storage, extractor, new TransactionTemplate(txManager));

        receipt = new Receipt(5L, "5/a.png", ContentSniffer.PNG, 10, Instant.EPOCH);
        when(receipts.findById(1L)).thenReturn(Optional.of(receipt));
        when(storage.load("5/a.png")).thenReturn(new byte[] {1});
        when(extractor.modelName()).thenReturn("test-model");
    }

    @Test
    void successMarksReceiptExtractedWithFieldsModelAndLatency() {
        ExtractedReceipt fields =
                new ExtractedReceipt("Shop", LocalDate.of(2026, 1, 2), new BigDecimal("9.99"), "USD", null);
        when(extractor.extract(any(), any())).thenReturn(new ReceiptExtractor.Result(fields, "{raw}"));

        worker.process(1L);

        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.EXTRACTED);
        assertThat(receipt.getExtractedVendor()).isEqualTo("Shop");
        assertThat(receipt.getExtractedTotal()).isEqualByComparingTo("9.99");
        assertThat(receipt.getRawOutput()).isEqualTo("{raw}");
        assertThat(receipt.getModel()).isEqualTo("test-model");
        assertThat(receipt.getLatencyMs()).isNotNull().isGreaterThanOrEqualTo(0);
    }

    @Test
    void extractionErrorMarksReceiptFailedWithReason() {
        when(extractor.extract(any(), any()))
                .thenThrow(new ReceiptExtractionException("No total found on the receipt", "{\"vendor\":\"x\"}"));

        worker.process(1L);

        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.FAILED);
        assertThat(receipt.getFailureReason()).isEqualTo("No total found on the receipt");
        assertThat(receipt.getRawOutput()).isEqualTo("{\"vendor\":\"x\"}");
        assertThat(receipt.getExtractedVendor()).isNull();
    }

    @Test
    void unexpectedCrashStillEndsAsFailedNotStuckPending() {
        when(extractor.extract(any(), any())).thenThrow(new IllegalStateException("boom with internal details"));

        worker.process(1L);

        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.FAILED);
        assertThat(receipt.getFailureReason()).isEqualTo("Extraction failed unexpectedly");
    }

    @Test
    void alreadyProcessedReceiptIsSkipped() {
        receipt.markFailed("earlier", null, "m", 1);

        worker.process(1L);

        verify(extractor, never()).extract(any(), any());
    }

    @Test
    void longReasonsAreTruncated() {
        when(extractor.extract(any(), any())).thenThrow(new ReceiptExtractionException("x".repeat(900)));

        worker.process(1L);

        assertThat(receipt.getFailureReason()).hasSize(Receipt.MAX_REASON_LENGTH);
    }
}
