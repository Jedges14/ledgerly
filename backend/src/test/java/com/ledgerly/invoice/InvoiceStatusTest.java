package com.ledgerly.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ledgerly.common.ConflictException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

class InvoiceStatusTest {

    private static final Set<List<InvoiceStatus>> LEGAL = Set.of(
            List.of(InvoiceStatus.DRAFT, InvoiceStatus.SENT),
            List.of(InvoiceStatus.SENT, InvoiceStatus.PAID),
            List.of(InvoiceStatus.SENT, InvoiceStatus.OVERDUE),
            List.of(InvoiceStatus.OVERDUE, InvoiceStatus.PAID));

    /** Every (from, to) pair that is not in LEGAL: 16 pairs - 4 legal = 12 illegal, including self-loops. */
    static Stream<Arguments> illegalTransitions() {
        List<Arguments> pairs = new ArrayList<>();
        for (InvoiceStatus from : InvoiceStatus.values()) {
            for (InvoiceStatus to : InvoiceStatus.values()) {
                if (!LEGAL.contains(List.of(from, to))) {
                    pairs.add(Arguments.of(from, to));
                }
            }
        }
        return pairs.stream();
    }

    static Stream<Arguments> legalTransitions() {
        return LEGAL.stream().map(pair -> Arguments.of(pair.get(0), pair.get(1)));
    }

    private static Invoice invoiceIn(InvoiceStatus status) {
        Invoice invoice = new Invoice(1L, "INV-00001", Instant.EPOCH);
        ReflectionTestUtils.setField(invoice, "status", status);
        return invoice;
    }

    @Test
    void thereAreExactlyTwelveIllegalTransitions() {
        assertThat(illegalTransitions()).hasSize(12);
    }

    @ParameterizedTest(name = "{0} → {1} is rejected")
    @MethodSource("illegalTransitions")
    void illegalTransitionIsRejectedAndStatusIsUnchanged(InvoiceStatus from, InvoiceStatus to) {
        Invoice invoice = invoiceIn(from);

        assertThat(from.canTransitionTo(to)).isFalse();
        assertThatThrownBy(() -> invoice.changeStatus(to, Instant.now()))
                .isInstanceOf(IllegalStatusTransitionException.class)
                .isInstanceOf(ConflictException.class)
                .hasMessage("Cannot change invoice status from " + from + " to " + to);
        assertThat(invoice.getStatus()).isEqualTo(from);
    }

    @ParameterizedTest(name = "{0} → {1} is allowed")
    @MethodSource("legalTransitions")
    void legalTransitionChangesStatusAndTimestamp(InvoiceStatus from, InvoiceStatus to) {
        Invoice invoice = invoiceIn(from);
        Instant later = Instant.parse("2026-12-01T00:00:00Z");

        invoice.changeStatus(to, later);

        assertThat(invoice.getStatus()).isEqualTo(to);
        assertThat(invoice.getUpdatedAt()).isEqualTo(later);
    }

    @Test
    void paidIsTerminal() {
        assertThat(InvoiceStatus.PAID.allowedNext()).isEmpty();
    }

    @Test
    void newInvoicesStartAsDraft() {
        assertThat(new Invoice(1L, "INV-00001", Instant.EPOCH).getStatus()).isEqualTo(InvoiceStatus.DRAFT);
    }

    @Test
    void onlyDraftInvoicesCanBeEdited() {
        for (InvoiceStatus status : List.of(InvoiceStatus.SENT, InvoiceStatus.PAID, InvoiceStatus.OVERDUE)) {
            Invoice invoice = invoiceIn(status);
            assertThatThrownBy(() -> invoice.edit(null, null, null, null, null, List.of(), Instant.now()))
                    .isInstanceOf(InvoiceNotEditableException.class);
        }
    }
}
