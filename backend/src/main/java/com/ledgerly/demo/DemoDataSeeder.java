package com.ledgerly.demo;

import com.ledgerly.auth.AuthService;
import com.ledgerly.auth.dto.RegisterRequest;
import com.ledgerly.client.ClientService;
import com.ledgerly.client.dto.ClientRequest;
import com.ledgerly.expense.CategoryRepository;
import com.ledgerly.expense.ExpenseService;
import com.ledgerly.expense.dto.ExpenseRequest;
import com.ledgerly.invoice.InvoiceService;
import com.ledgerly.invoice.InvoiceStatus;
import com.ledgerly.invoice.dto.InvoiceRequest;
import com.ledgerly.invoice.dto.LineItemRequest;
import com.ledgerly.user.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Creates a demo account with realistic data when {@code DEMO_ENABLED=true}, so a deployed instance has
 * something to show. Idempotent: does nothing if the demo user already exists. Goes through the normal
 * services, so all validation and business rules apply. Dates are relative to today.
 */
@Component
@ConditionalOnProperty(name = "ledgerly.demo.enabled", havingValue = "true")
@EnableConfigurationProperties(DemoProperties.class)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final DemoProperties props;
    private final UserRepository users;
    private final AuthService auth;
    private final ClientService clients;
    private final InvoiceService invoices;
    private final ExpenseService expenses;
    private final CategoryRepository categories;
    private final Clock clock;

    public DemoDataSeeder(DemoProperties props, UserRepository users, AuthService auth, ClientService clients,
                          InvoiceService invoices, ExpenseService expenses, CategoryRepository categories,
                          Clock clock) {
        this.props = props;
        this.users = users;
        this.auth = auth;
        this.clients = clients;
        this.invoices = invoices;
        this.expenses = expenses;
        this.categories = categories;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (props.password() == null || props.password().length() < 8) {
            throw new IllegalStateException("DEMO_PASSWORD (8+ characters) is required when DEMO_ENABLED=true");
        }
        String email = props.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            log.info("Demo account {} already exists; skipping seed", email);
            return;
        }
        Long userId = auth.register(new RegisterRequest(email, props.password(), "Northside Design Studio"))
                .user().id();

        Long acme = clients.create(userId, new ClientRequest("Acme Retail", "ap@acme.example",
                "120 Market St, Springfield")).id();
        Long harbor = clients.create(userId, new ClientRequest("Harbor Coffee Co.", "owner@harbor.example",
                "8 Pier Rd, Bayview")).id();
        Long lumen = clients.create(userId, new ClientRequest("Lumen Health", "billing@lumen.example", null)).id();

        LocalDate today = LocalDate.now(clock);
        invoice(userId, acme, today.minusDays(40), "Brand refresh", "1", "2400.00", InvoiceStatus.PAID);
        invoice(userId, harbor, today.minusDays(20), "Menu redesign", "12", "85.00", InvoiceStatus.PAID);
        invoice(userId, lumen, today.minusDays(35), "Landing page", "1", "1800.00", InvoiceStatus.OVERDUE);
        invoice(userId, acme, today.minusDays(6), "Holiday campaign assets", "18", "95.00", InvoiceStatus.SENT);
        invoice(userId, harbor, today.minusDays(1), "Loyalty card design", "1", "450.00", InvoiceStatus.DRAFT);

        Map<String, Long> cat = categories.findAll().stream()
                .collect(Collectors.toMap(c -> c.getName(), c -> c.getId(), (a, b) -> a));
        Function<String, Long> c = cat::get;
        // Clamp "recent" expenses into the current month so the dashboard is never empty, even on the 1st.
        expense(userId, c.apply("Software"), "Figma", "45.00", thisMonth(today, 3));
        expense(userId, c.apply("Software"), "Adobe Creative Cloud", "59.99", thisMonth(today, 2));
        expense(userId, c.apply("Meals"), "Harbor Coffee Co.", "18.40", thisMonth(today, 1));
        expense(userId, c.apply("Office supplies"), "Staples", "72.15", thisMonth(today, 5));
        expense(userId, c.apply("Travel"), "Amtrak", "128.00", thisMonth(today, 9));
        expense(userId, c.apply("Advertising"), "Instagram Ads", "150.00", thisMonth(today, 12));
        expense(userId, c.apply("Equipment"), "Wacom tablet", "349.95", today.withDayOfMonth(1).minusDays(3));

        log.info("Seeded demo account {}", email);
    }

    private void invoice(Long userId, Long clientId, LocalDate issued, String item, String qty, String price,
                         InvoiceStatus target) {
        Long id = invoices.create(userId, new InvoiceRequest(clientId, issued, issued.plusDays(30),
                new BigDecimal("8.25"), "Thank you for your business!",
                List.of(new LineItemRequest(item, new BigDecimal(qty), new BigDecimal(price))))).id();
        List<InvoiceStatus> path = switch (target) {
            case DRAFT -> List.of();
            case SENT -> List.of(InvoiceStatus.SENT);
            case PAID -> List.of(InvoiceStatus.SENT, InvoiceStatus.PAID);
            case OVERDUE -> List.of(InvoiceStatus.SENT, InvoiceStatus.OVERDUE);
        };
        path.forEach(status -> invoices.changeStatus(userId, id, status));
    }

    /** {@code daysAgo} before today, but never earlier than the first day of the current month. */
    static LocalDate thisMonth(LocalDate today, int daysAgo) {
        LocalDate date = today.minusDays(daysAgo);
        LocalDate first = today.withDayOfMonth(1);
        return date.isBefore(first) ? first : date;
    }

    private void expense(Long userId, Long categoryId, String vendor, String amount, LocalDate date) {
        expenses.create(userId, new ExpenseRequest(categoryId, vendor, new BigDecimal(amount), date, null, null));
    }
}
