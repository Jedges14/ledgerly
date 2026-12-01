package com.ledgerly.receipt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ReceiptJsonParserTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

    private static ExtractedReceipt parse(String json) {
        return ReceiptJsonParser.parse(json, TODAY);
    }

    @Test
    void parsesAWellFormedAnswer() {
        ExtractedReceipt r = parse("""
                {"vendor":"  STARBUCKS   STORE #10208 ","date":"2026-03-14","total":"4.95",
                 "currency":"usd","confidence":0.873}""");

        assertThat(r.vendor()).isEqualTo("STARBUCKS STORE #10208");
        assertThat(r.date()).isEqualTo(LocalDate.of(2026, 3, 14));
        assertThat(r.total()).isEqualByComparingTo("4.95");
        assertThat(r.total().scale()).isEqualTo(2);
        assertThat(r.currency()).isEqualTo("USD");
        assertThat(r.confidence()).isEqualByComparingTo("0.87");
    }

    @Test
    void acceptsJsonWrappedInACodeFence() {
        ExtractedReceipt r = parse("```json\n{\"vendor\":\"A\",\"date\":\"2026-01-01\",\"total\":\"1\"}\n```");

        assertThat(r.vendor()).isEqualTo("A");
        assertThat(r.total()).isEqualByComparingTo("1.00");
    }

    @ParameterizedTest(name = "total {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "4.95|4.95",
            "RM 1,234.50|1234.50",
            "$ 12|12.00",
            "9.999|10.00",
            "0.004|ERR",      // rounds to 0.00, which is not a positive total
            "-5.00|ERR",      // negative totals are rejected, not silently flipped
            "abc|ERR",
            "1.2.3|ERR"
    })
    void normalizesTotals(String total, String expected) {
        String json = "{\"vendor\":\"A\",\"date\":\"2026-01-01\",\"total\":\"" + total + "\"}";
        if ("ERR".equals(expected)) {
            assertThatThrownBy(() -> parse(json)).isInstanceOf(ReceiptExtractionException.class);
        } else {
            assertThat(parse(json).total()).isEqualByComparingTo(expected);
        }
    }

    @Test
    void acceptsNumericTotal() {
        assertThat(parse("{\"vendor\":\"A\",\"date\":\"2026-01-01\",\"total\":42.5}").total())
                .isEqualByComparingTo("42.50");
    }

    @ParameterizedTest(name = "date {0} -> {1}")
    @CsvSource({
            "2026-03-14, 2026-03-14",
            "14/03/2026, 2026-03-14",
            "14-03-2026, 2026-03-14",
            "14.03.2026, 2026-03-14",
            "2026/03/14, 2026-03-14",
            "2026-11-30, 2026-11-30"   // tomorrow is allowed (time zones)
    })
    void readsCommonDateFormats(String date, LocalDate expected) {
        assertThat(parse("{\"vendor\":\"A\",\"date\":\"" + date + "\",\"total\":\"1\"}").date()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-25", "1989-12-31", "March 3", "2026-02-30", "03/14/2026"})
    void rejectsImpossibleOrOutOfRangeDates(String date) {
        assertThatThrownBy(() -> parse("{\"vendor\":\"A\",\"date\":\"" + date + "\",\"total\":\"1\"}"))
                .isInstanceOf(ReceiptExtractionException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"date\":\"2026-01-01\",\"total\":\"1\"}",
            "{\"vendor\":\"  \",\"date\":\"2026-01-01\",\"total\":\"1\"}",
            "{\"vendor\":\"A\",\"total\":\"1\"}",
            "{\"vendor\":\"A\",\"date\":\"2026-01-01\"}",
            "{\"vendor\":\"A\",\"date\":\"2026-01-01\",\"total\":null}",
            "[1,2,3]",
            "not json at all",
            ""
    })
    void missingFieldsOrBadJsonFailWithAReason(String json) {
        assertThatThrownBy(() -> parse(json))
                .isInstanceOf(ReceiptExtractionException.class)
                .hasMessageNotContaining("Exception")
                .satisfies(e -> assertThat(e.getMessage()).isNotBlank());
    }

    @Test
    void keepsRawOutputOnFailureForDebugging() {
        assertThatThrownBy(() -> parse("{\"vendor\":\"A\"}"))
                .isInstanceOfSatisfying(ReceiptExtractionException.class,
                        e -> assertThat(e.getRawOutput()).isEqualTo("{\"vendor\":\"A\"}"));
    }

    @Test
    void optionalFieldsAreDroppedWhenInvalid() {
        ExtractedReceipt r = parse("""
                {"vendor":"A","date":"2026-01-01","total":"1","currency":"dollars","confidence":1.7}""");

        assertThat(r.currency()).isNull();
        assertThat(r.confidence()).isNull();
    }

    @Test
    void truncatesVeryLongVendorNames() {
        String vendor = "V".repeat(500);
        ExtractedReceipt r = parse("{\"vendor\":\"" + vendor + "\",\"date\":\"2026-01-01\",\"total\":\"1\"}");

        assertThat(r.vendor()).hasSize(ReceiptJsonParser.MAX_VENDOR_LENGTH);
    }
}
