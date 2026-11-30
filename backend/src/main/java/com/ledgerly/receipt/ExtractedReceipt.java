package com.ledgerly.receipt;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Validated fields read from a receipt. vendor, date and total are always present;
 * currency and confidence (0 to 1) may be null.
 */
public record ExtractedReceipt(String vendor, LocalDate date, BigDecimal total, String currency,
                               BigDecimal confidence) {
}
