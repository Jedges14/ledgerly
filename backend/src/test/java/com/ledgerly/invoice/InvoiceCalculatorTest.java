package com.ledgerly.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ledgerly.invoice.InvoiceCalculator.Line;
import com.ledgerly.invoice.InvoiceCalculator.Totals;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InvoiceCalculatorTest {

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    private static Line line(String quantity, String unitPrice) {
        return new Line(d(quantity), d(unitPrice));
    }

    @ParameterizedTest(name = "{0} × {1} = {2}")
    @CsvSource({
            "1, 100.00, 100.00",
            "2, 19.99, 39.98",
            "1.5, 33.33, 50.00",     // 49.995 rounds half up
            "0.5, 0.01, 0.01",       // 0.005 rounds half up
            "0.25, 0.01, 0.00",      // 0.0025 rounds down
            "3, 0.00, 0.00",
            "0.01, 0.01, 0.00",
            "1000000, 9999999.99, 9999999990000.00"
    })
    void lineTotalIsRoundedHalfUpToCents(String quantity, String unitPrice, String expected) {
        BigDecimal total = InvoiceCalculator.lineTotal(d(quantity), d(unitPrice));

        assertThat(total).isEqualByComparingTo(expected);
        assertThat(total.scale()).isEqualTo(2);
    }

    @Test
    void subtotalSumsRoundedLineTotals() {
        // Each line rounds 0.005 → 0.01 before summing, so the subtotal is 0.02 (not 0.01).
        Totals totals = InvoiceCalculator.totals(List.of(line("0.5", "0.01"), line("0.5", "0.01")), d("0"));

        assertThat(totals.subtotal()).isEqualByComparingTo("0.02");
    }

    @Test
    void zeroTaxRateMeansTotalEqualsSubtotal() {
        Totals totals = InvoiceCalculator.totals(List.of(line("2", "50.00"), line("1", "25.50")), d("0"));

        assertThat(totals.subtotal()).isEqualByComparingTo("125.50");
        assertThat(totals.tax()).isEqualByComparingTo("0.00");
        assertThat(totals.total()).isEqualByComparingTo("125.50");
    }

    @ParameterizedTest(name = "subtotal {0} at {1}% → tax {2}, total {3}")
    @CsvSource({
            "100.00, 8.25, 8.25, 108.25",
            "10.00, 7.5, 0.75, 10.75",
            "0.10, 5, 0.01, 0.11",       // 0.005 rounds half up
            "0.10, 4, 0.00, 0.10",       // 0.004 rounds down
            "199.99, 13, 26.00, 225.99", // 25.9987 → 26.00
            "50.00, 100, 50.00, 100.00"
    })
    void taxIsRoundedHalfUpOnTheSubtotal(String subtotal, String rate, String tax, String total) {
        Totals totals = InvoiceCalculator.totals(List.of(line("1", subtotal)), d(rate));

        assertThat(totals.tax()).isEqualByComparingTo(tax);
        assertThat(totals.total()).isEqualByComparingTo(total);
        assertThat(totals.total()).isEqualByComparingTo(totals.subtotal().add(totals.tax()));
    }

    @Test
    void allResultsHaveScaleTwo() {
        Totals totals = InvoiceCalculator.totals(List.of(line("3", "1.1")), d("8.875"));

        assertThat(totals.subtotal().scale()).isEqualTo(2);
        assertThat(totals.tax().scale()).isEqualTo(2);
        assertThat(totals.total().scale()).isEqualTo(2);
    }

    @Test
    void emptyInvoiceTotalsAreZero() {
        Totals totals = InvoiceCalculator.totals(List.of(), d("10"));

        assertThat(totals.total()).isEqualByComparingTo("0.00");
        assertThat(totals.total().scale()).isEqualTo(2);
    }

    @Test
    void manyLinesDoNotAccumulateFloatingPointError() {
        // 0.10 added 100 times is exactly 10.00 with BigDecimal (it would not be with double).
        List<Line> lines = java.util.Collections.nCopies(100, line("1", "0.10"));

        assertThat(InvoiceCalculator.totals(lines, d("0")).subtotal()).isEqualByComparingTo("10.00");
    }

    @Test
    void rejectsTaxRateOutsideZeroToHundred() {
        assertThatThrownBy(() -> InvoiceCalculator.totals(List.of(line("1", "1")), d("-0.01")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> InvoiceCalculator.totals(List.of(line("1", "1")), d("100.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullInputs() {
        assertThatThrownBy(() -> new Line(null, d("1"))).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Line(d("1"), null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> InvoiceCalculator.totals(List.of(), null)).isInstanceOf(NullPointerException.class);
    }
}
