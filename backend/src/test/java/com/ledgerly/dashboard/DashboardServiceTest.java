package com.ledgerly.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ledgerly.dashboard.dto.DashboardSummary;
import com.ledgerly.expense.CategoryTotal;
import com.ledgerly.expense.ExpenseRepository;
import com.ledgerly.invoice.Invoice;
import com.ledgerly.invoice.InvoiceRepository;
import com.ledgerly.invoice.InvoiceStatus;
import com.ledgerly.invoice.LineItem;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class DashboardServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T23:30:00Z");
    private static final Long USER = 5L;

    private InvoiceRepository invoices;
    private ExpenseRepository expenses;
    private DashboardService service;

    @BeforeEach
    void setUp() {
        invoices = mock(InvoiceRepository.class);
        expenses = mock(ExpenseRepository.class);
        service = new DashboardService(invoices, expenses, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /** An invoice with one line of the given amount, 10% tax, in the given status. */
    private static Invoice invoice(String amount, InvoiceStatus status) {
        Invoice invoice = new Invoice(USER, "INV", NOW);
        invoice.edit(null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), new BigDecimal("10"), null,
                List.of(new LineItem("Work", BigDecimal.ONE, new BigDecimal(amount), 0)), NOW);
        ReflectionTestUtils.setField(invoice, "status", status);
        return invoice;
    }

    @Test
    void summarizesRevenueOutstandingAndExpenses() {
        when(invoices.findPaidBetween(USER, Instant.parse("2026-11-01T00:00:00Z"), Instant.parse("2026-12-01T00:00:00Z")))
                .thenReturn(List.of(invoice("100.00", InvoiceStatus.PAID), invoice("50.00", InvoiceStatus.PAID)));
        when(invoices.findByUserIdAndStatusIn(eq(USER), any()))
                .thenReturn(List.of(invoice("200.00", InvoiceStatus.SENT), invoice("10.00", InvoiceStatus.OVERDUE)));
        when(expenses.totalsByCategory(USER, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(new CategoryTotal("Software", new BigDecimal("120.5")),
                        new CategoryTotal("Meals", new BigDecimal("40.00"))));

        DashboardSummary s = service.summary(USER, YearMonth.of(2026, 11));

        assertThat(s.month()).isEqualTo("2026-11");
        assertThat(s.revenue()).isEqualByComparingTo("165.00");          // (100 + 50) * 1.10
        assertThat(s.outstandingTotal()).isEqualByComparingTo("231.00"); // (200 + 10) * 1.10
        assertThat(s.outstandingCount()).isEqualTo(2);
        assertThat(s.overdueCount()).isEqualTo(1);
        assertThat(s.expensesTotal()).isEqualByComparingTo("160.50");
        assertThat(s.net()).isEqualByComparingTo("4.50");
        assertThat(s.expensesByCategory()).extracting(DashboardSummary.CategoryAmount::category)
                .containsExactly("Software", "Meals");
        assertThat(s.expensesByCategory().getFirst().total()).isEqualByComparingTo("120.50");
        assertThat(s.expensesByCategory().getFirst().total().scale()).isEqualTo(2);
    }

    @Test
    void emptyMonthIsAllZeroAndNetCanBeNegative() {
        when(invoices.findPaidBetween(any(), any(), any())).thenReturn(List.of());
        when(invoices.findByUserIdAndStatusIn(any(), any())).thenReturn(List.of());
        when(expenses.totalsByCategory(any(), any(), any()))
                .thenReturn(List.of(new CategoryTotal("Travel", new BigDecimal("30.00"))));

        DashboardSummary s = service.summary(USER, YearMonth.of(2026, 2));

        assertThat(s.revenue()).isEqualByComparingTo("0.00");
        assertThat(s.outstandingCount()).isZero();
        assertThat(s.net()).isEqualByComparingTo("-30.00");
        verify(expenses).totalsByCategory(USER, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28));
    }

    @Test
    void currentMonthUsesUtc() {
        assertThat(service.currentMonth()).isEqualTo(YearMonth.of(2026, 11));
    }

    @Test
    void markingPaidRecordsWhen() {
        Invoice invoice = invoice("1.00", InvoiceStatus.SENT);
        Instant paidAt = Instant.parse("2026-11-15T10:00:00Z");

        invoice.changeStatus(InvoiceStatus.PAID, paidAt);

        assertThat(invoice.getPaidAt()).isEqualTo(paidAt);
    }
}
