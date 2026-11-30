package com.ledgerly.invoice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Pure money arithmetic for invoices. All amounts are BigDecimal with scale 2, rounded HALF_UP.
 *
 * <ul>
 *   <li>line total = quantity × unit price, rounded to cents</li>
 *   <li>subtotal = sum of rounded line totals</li>
 *   <li>tax = subtotal × taxRate / 100, rounded to cents (taxRate is a percentage, e.g. 8.25)</li>
 *   <li>total = subtotal + tax</li>
 * </ul>
 */
public final class InvoiceCalculator {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private InvoiceCalculator() {
    }

    public record Line(BigDecimal quantity, BigDecimal unitPrice) {
        public Line {
            Objects.requireNonNull(quantity, "quantity");
            Objects.requireNonNull(unitPrice, "unitPrice");
        }
    }

    public record Totals(BigDecimal subtotal, BigDecimal tax, BigDecimal total) {
    }

    public static BigDecimal lineTotal(BigDecimal quantity, BigDecimal unitPrice) {
        return quantity.multiply(unitPrice).setScale(SCALE, ROUNDING);
    }

    public static Totals totals(List<Line> lines, BigDecimal taxRatePercent) {
        Objects.requireNonNull(taxRatePercent, "taxRatePercent");
        if (taxRatePercent.signum() < 0 || taxRatePercent.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("Tax rate must be between 0 and 100");
        }
        BigDecimal subtotal = lines.stream()
                .map(line -> lineTotal(line.quantity(), line.unitPrice()))
                .reduce(BigDecimal.ZERO.setScale(SCALE), BigDecimal::add);
        BigDecimal tax = subtotal.multiply(taxRatePercent).divide(HUNDRED, SCALE, ROUNDING);
        return new Totals(subtotal, tax, subtotal.add(tax));
    }
}
