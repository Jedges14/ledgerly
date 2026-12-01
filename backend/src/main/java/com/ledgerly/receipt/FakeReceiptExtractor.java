package com.ledgerly.receipt;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Deterministic extractor with no model calls. The default, and the only one used in tests and CI.
 * Its output is obviously fake so nobody mistakes it for a real reading.
 */
@Component
@ConditionalOnProperty(name = "ledgerly.receipts.extractor", havingValue = "fake", matchIfMissing = true)
public class FakeReceiptExtractor implements ReceiptExtractor {

    static final String VENDOR = "Sample Vendor (fake extractor)";
    static final BigDecimal TOTAL = new BigDecimal("12.34");

    private final Clock clock;

    public FakeReceiptExtractor(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Result extract(byte[] image, String contentType) {
        String raw = """
                {"vendor":"%s","date":"%s","total":"12.34","currency":"USD","confidence":0.5}"""
                .formatted(VENDOR, LocalDate.now(clock));
        return new Result(ReceiptJsonParser.parse(raw, LocalDate.now(clock)), raw);
    }

    @Override
    public String modelName() {
        return "fake";
    }
}
