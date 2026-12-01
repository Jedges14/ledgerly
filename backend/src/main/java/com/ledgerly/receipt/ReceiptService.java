package com.ledgerly.receipt;

import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.common.TooManyRequestsException;
import com.ledgerly.receipt.dto.ReceiptResponse;
import com.ledgerly.receipt.dto.ReceiptUploadResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiptService {

    static final long MAX_BYTES = 10L * 1024 * 1024;

    private final ReceiptRepository receipts;
    private final StorageService storage;
    private final ApplicationEventPublisher events;
    private final ReceiptProperties properties;
    private final Clock clock;

    public ReceiptService(ReceiptRepository receipts, StorageService storage, ApplicationEventPublisher events,
                          ReceiptProperties properties, Clock clock) {
        this.receipts = receipts;
        this.storage = storage;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    /** Validates and stores the file, records a PENDING receipt, and queues extraction after commit. */
    @Transactional
    public ReceiptUploadResponse upload(Long userId, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new BadRequestException("file", "The file is empty");
        }
        if (bytes.length > MAX_BYTES) {
            throw new BadRequestException("file", "The file is larger than 10 MB");
        }
        String contentType = ContentSniffer.detect(bytes).orElseThrow(
                () -> new BadRequestException("file", "Only JPEG, PNG or PDF receipts are supported"));

        Instant now = Instant.now(clock);
        Instant startOfDay = LocalDate.ofInstant(now, ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant();
        if (receipts.countByUserIdAndCreatedAtGreaterThanEqual(userId, startOfDay)
                >= properties.dailyLimitPerUser()) {
            throw new TooManyRequestsException(
                    "Daily receipt upload limit of " + properties.dailyLimitPerUser() + " reached");
        }

        String key = storage.store(userId, bytes, ContentSniffer.extension(contentType));
        Receipt receipt = receipts.save(new Receipt(userId, key, contentType, bytes.length, now));
        events.publishEvent(new ReceiptUploadedEvent(receipt.getId()));
        return new ReceiptUploadResponse(receipt.getId(), receipt.getStatus());
    }

    @Transactional(readOnly = true)
    public ReceiptResponse get(Long userId, Long id) {
        return receipts.findByIdAndUserId(id, userId)
                .map(ReceiptResponse::from)
                .orElseThrow(() -> new NotFoundException("Receipt", id));
    }
}
