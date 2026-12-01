package com.ledgerly.dashboard;

import com.ledgerly.dashboard.dto.DashboardSummary;
import com.ledgerly.expense.CategoryTotal;
import com.ledgerly.expense.ExpenseRepository;
import com.ledgerly.invoice.Invoice;
import com.ledgerly.invoice.InvoiceCalculator;
import com.ledgerly.invoice.InvoiceRepository;
import com.ledgerly.invoice.InvoiceStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the monthly summary. Invoice totals are computed by {@link InvoiceCalculator} (they are not stored),
 * so revenue and outstanding amounts always match what the invoice pages show.
 */
@Service
public class DashboardService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(InvoiceCalculator.SCALE);

    private final InvoiceRepository invoices;
    private final ExpenseRepository expenses;
    private final Clock clock;

    public DashboardService(InvoiceRepository invoices, ExpenseRepository expenses, Clock clock) {
        this.invoices = invoices;
        this.expenses = expenses;
        this.clock = clock;
    }

    public YearMonth currentMonth() {
        return YearMonth.now(clock.withZone(ZoneOffset.UTC));
    }

    @Transactional(readOnly = true)
    public DashboardSummary summary(Long userId, YearMonth month) {
        Instant from = month.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant to = month.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        BigDecimal revenue = sumTotals(invoices.findPaidBetween(userId, from, to));

        List<Invoice> open = invoices.findByUserIdAndStatusIn(userId,
                EnumSet.of(InvoiceStatus.SENT, InvoiceStatus.OVERDUE));
        BigDecimal outstanding = sumTotals(open);
        int overdue = (int) open.stream().filter(i -> i.getStatus() == InvoiceStatus.OVERDUE).count();

        List<CategoryTotal> byCategory = expenses.totalsByCategory(userId, month.atDay(1), month.atEndOfMonth());
        BigDecimal expensesTotal = byCategory.stream().map(CategoryTotal::total).reduce(ZERO, BigDecimal::add)
                .setScale(InvoiceCalculator.SCALE, InvoiceCalculator.ROUNDING);

        return new DashboardSummary(
                month.toString(),
                revenue,
                outstanding,
                open.size(),
                overdue,
                expensesTotal,
                revenue.subtract(expensesTotal),
                byCategory.stream()
                        .map(c -> new DashboardSummary.CategoryAmount(c.category(),
                                c.total().setScale(InvoiceCalculator.SCALE, InvoiceCalculator.ROUNDING)))
                        .toList());
    }

    private static BigDecimal sumTotals(List<Invoice> list) {
        return list.stream().map(i -> i.totals().total()).reduce(ZERO, BigDecimal::add);
    }
}
