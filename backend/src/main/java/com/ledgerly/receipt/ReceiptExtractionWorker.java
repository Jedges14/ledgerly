package com.ledgerly.receipt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs extraction off the request thread once the upload has committed, then records EXTRACTED or FAILED.
 * Any failure (model down, invalid output, unreadable file) ends as FAILED with a short reason, never as a
 * stuck PENDING receipt.
 */
@Component
public class ReceiptExtractionWorker {

    private static final Logger log = LoggerFactory.getLogger(ReceiptExtractionWorker.class);

    private final ReceiptRepository receipts;
    private final StorageService storage;
    private final ReceiptExtractor extractor;
    private final TransactionTemplate tx;

    public ReceiptExtractionWorker(ReceiptRepository receipts, StorageService storage, ReceiptExtractor extractor,
                                   TransactionTemplate tx) {
        this.receipts = receipts;
        this.storage = storage;
        this.extractor = extractor;
        this.tx = tx;
    }

    @Async(AsyncConfig.RECEIPT_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUploaded(ReceiptUploadedEvent event) {
        process(event.receiptId());
    }

    void process(Long receiptId) {
        Receipt receipt = tx.execute(status -> receipts.findById(receiptId).orElse(null));
        if (receipt == null || receipt.getStatus() != ReceiptStatus.PENDING) {
            return;
        }
        long start = System.nanoTime();
        ReceiptExtractor.Result result = null;
        String reason = null;
        String raw = null;
        try {
            result = extractor.extract(storage.load(receipt.getStorageKey()), receipt.getContentType());
        } catch (ReceiptExtractionException e) {
            reason = e.getMessage();
            raw = e.getRawOutput();
        } catch (RuntimeException e) {
            log.error("Receipt {} extraction crashed", receiptId, e);
            reason = "Extraction failed unexpectedly";
        }
        int latencyMs = (int) ((System.nanoTime() - start) / 1_000_000);
        ReceiptExtractor.Result ok = result;
        String failure = reason;
        String failureRaw = raw;
        tx.executeWithoutResult(status -> receipts.findById(receiptId).ifPresent(r -> {
            if (ok != null) {
                r.markExtracted(ok.receipt(), ok.rawOutput(), extractor.modelName(), latencyMs);
            } else {
                r.markFailed(failure, failureRaw, extractor.modelName(), latencyMs);
            }
        }));
        log.info("Receipt {} processed in {} ms: {}", receiptId, latencyMs, ok != null ? "EXTRACTED" : failure);
    }
}
