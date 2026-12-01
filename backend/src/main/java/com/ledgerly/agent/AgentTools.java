package com.ledgerly.agent;

import com.ledgerly.client.Client;
import com.ledgerly.client.ClientRepository;
import com.ledgerly.client.ClientService;
import com.ledgerly.client.dto.ClientRequest;
import com.ledgerly.client.dto.ClientResponse;
import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.ConflictException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.dashboard.DashboardService;
import com.ledgerly.expense.CategoryRepository;
import com.ledgerly.expense.ExpenseService;
import com.ledgerly.invoice.Invoice;
import com.ledgerly.invoice.InvoiceRepository;
import com.ledgerly.invoice.InvoiceService;
import com.ledgerly.invoice.InvoiceStatus;
import com.ledgerly.invoice.dto.InvoiceRequest;
import com.ledgerly.invoice.dto.InvoiceResponse;
import com.ledgerly.invoice.dto.LineItemRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The tools the agent can call. Every tool runs as the signed-in user through the same services as the UI,
 * so per-user isolation, validation and the invoice state machine all apply. Model-supplied arguments are
 * untrusted input: they are parsed defensively and validated like any API request.
 */
@Component
public class AgentTools {

    static final int MAX_RESULT_CHARS = 6000;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final DashboardService dashboard;
    private final InvoiceService invoices;
    private final InvoiceRepository invoiceRepository;
    private final ExpenseService expenses;
    private final CategoryRepository categories;
    private final ClientService clients;
    private final ClientRepository clientRepository;
    private final Validator validator;
    private final Clock clock;

    public AgentTools(DashboardService dashboard, InvoiceService invoices, InvoiceRepository invoiceRepository,
                      ExpenseService expenses, CategoryRepository categories, ClientService clients,
                      ClientRepository clientRepository, Validator validator, Clock clock) {
        this.dashboard = dashboard;
        this.invoices = invoices;
        this.invoiceRepository = invoiceRepository;
        this.expenses = expenses;
        this.categories = categories;
        this.clients = clients;
        this.clientRepository = clientRepository;
        this.validator = validator;
        this.clock = clock;
    }

    /** Result of one tool call: JSON for the model, a one-line summary for the user. */
    public record Outcome(String resultJson, String summary, boolean ok) {
    }

    // ---- Tool definitions (OpenAI "tools" format) -------------------------------------------------

    public List<Map<String, Object>> definitions() {
        return List.of(
                tool("get_dashboard_summary",
                        "Revenue (invoices paid in the month), outstanding/overdue invoices, expenses by category"
                                + " and net for a month.",
                        Map.of("month", prop("string", "yyyy-MM; omit for the current month")), List.of()),
                tool("list_invoices", "List invoices, newest first. Optional filters.",
                        Map.of("status", Map.of("type", "string", "enum", List.of("DRAFT", "SENT", "PAID", "OVERDUE")),
                                "client_name", prop("string", "exact client name")), List.of()),
                tool("list_expenses", "List expenses, newest first. Optional filters.",
                        Map.of("category", prop("string", "category name, e.g. Software"),
                                "from", prop("string", "yyyy-MM-dd inclusive"),
                                "to", prop("string", "yyyy-MM-dd inclusive")), List.of()),
                tool("list_clients", "List the user's clients.", Map.of(), List.of()),
                tool("create_client", "Create a client.",
                        Map.of("name", prop("string", "client name"),
                                "email", prop("string", "billing email (optional)")), List.of("name")),
                tool("create_draft_invoice",
                        "Create a DRAFT invoice for an existing client. Money values are decimal strings.",
                        Map.of("client_name", prop("string", "exact client name"),
                                "due_in_days", prop("integer", "days until due; default 30"),
                                "tax_rate", prop("string", "percent, e.g. 8.25; default 0"),
                                "items", Map.of("type", "array", "items", Map.of(
                                        "type", "object",
                                        "properties", Map.of(
                                                "description", prop("string", "what was done"),
                                                "quantity", prop("string", "e.g. 1 or 1.5"),
                                                "unit_price", prop("string", "e.g. 120.00")),
                                        "required", List.of("description", "quantity", "unit_price")))),
                        List.of("client_name", "items")),
                tool("update_invoice_status",
                        "Change an invoice's status. Allowed: DRAFT->SENT, SENT->PAID, SENT->OVERDUE, OVERDUE->PAID.",
                        Map.of("invoice_number", prop("string", "e.g. INV-00001"),
                                "status", Map.of("type", "string", "enum", List.of("SENT", "PAID", "OVERDUE"))),
                        List.of("invoice_number", "status")));
    }

    private static Map<String, Object> prop(String type, String description) {
        return Map.of("type", type, "description", description);
    }

    private static Map<String, Object> tool(String name, String description, Map<String, Object> properties,
                                            List<String> required) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", properties);
        parameters.put("required", required);
        return Map.of("type", "function",
                "function", Map.of("name", name, "description", description, "parameters", parameters));
    }

    // ---- Execution ---------------------------------------------------------------------------------

    public Outcome execute(Long userId, String name, String argumentsJson) {
        JsonNode args;
        try {
            args = argumentsJson == null || argumentsJson.isBlank() ? JSON.createObjectNode()
                    : JSON.readTree(argumentsJson);
        } catch (JacksonException e) {
            return error(name, "arguments were not valid JSON");
        }
        try {
            return switch (name) {
                case "get_dashboard_summary" -> dashboardSummary(userId, args);
                case "list_invoices" -> listInvoices(userId, args);
                case "list_expenses" -> listExpenses(userId, args);
                case "list_clients" -> listClients(userId);
                case "create_client" -> createClient(userId, args);
                case "create_draft_invoice" -> createDraftInvoice(userId, args);
                case "update_invoice_status" -> updateStatus(userId, args);
                default -> error(name, "unknown tool");
            };
        } catch (NotFoundException | ConflictException | BadRequestException | IllegalArgumentException e) {
            return error(name, e.getMessage());
        }
    }

    private Outcome dashboardSummary(Long userId, JsonNode args) {
        String m = text(args, "month");
        YearMonth month;
        try {
            month = m == null ? dashboard.currentMonth() : YearMonth.parse(m);
        } catch (DateTimeParseException e) {
            return error("get_dashboard_summary", "month must be yyyy-MM");
        }
        return ok(dashboard.summary(userId, month), "Read the " + month + " dashboard summary");
    }

    private Outcome listInvoices(Long userId, JsonNode args) {
        InvoiceStatus status = parseStatus(text(args, "status"));
        Long clientId = null;
        String clientName = text(args, "client_name");
        if (clientName != null) {
            clientId = findClient(userId, clientName).getId();
        }
        var page = invoices.list(userId, status, clientId, 0, 50);
        return ok(page.content(), "Looked up " + page.totalElements() + " invoice(s)");
    }

    private Outcome listExpenses(Long userId, JsonNode args) {
        Long categoryId = null;
        String category = text(args, "category");
        if (category != null) {
            categoryId = categories.findByNameIgnoreCase(category)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown category: " + category)).getId();
        }
        LocalDate from = date(args, "from");
        LocalDate to = date(args, "to");
        var page = expenses.list(userId, categoryId, from, to, 0, 50);
        return ok(page.content(), "Looked up " + page.totalElements() + " expense(s)");
    }

    private Outcome listClients(Long userId) {
        var page = clients.list(userId, 0, 100);
        return ok(page.content(), "Looked up " + page.totalElements() + " client(s)");
    }

    private Outcome createClient(Long userId, JsonNode args) {
        ClientRequest request = new ClientRequest(text(args, "name"), text(args, "email"), null);
        validate(request);
        ClientResponse created = clients.create(userId, request);
        return ok(created, "Created client " + created.name());
    }

    private Outcome createDraftInvoice(Long userId, JsonNode args) {
        Client client = findClient(userId, required(args, "client_name"));
        int dueInDays = args.path("due_in_days").isNumber() ? args.path("due_in_days").asInt() : 30;
        if (dueInDays < 0 || dueInDays > 365) {
            throw new IllegalArgumentException("due_in_days must be between 0 and 365");
        }
        List<LineItemRequest> items = new ArrayList<>();
        for (JsonNode item : args.path("items")) {
            items.add(new LineItemRequest(text(item, "description"), decimal(item, "quantity"),
                    decimal(item, "unit_price")));
        }
        String tax = text(args, "tax_rate");
        LocalDate today = LocalDate.now(clock);
        InvoiceRequest request = new InvoiceRequest(client.getId(), today, today.plusDays(dueInDays),
                tax == null ? BigDecimal.ZERO : parseDecimal(tax, "tax_rate"), null, items);
        validate(request);
        InvoiceResponse created = invoices.create(userId, request);
        return ok(created, "Drafted " + created.number() + " for " + created.clientName() + " ($" + created.total() + ")");
    }

    private Outcome updateStatus(Long userId, JsonNode args) {
        String number = required(args, "invoice_number");
        InvoiceStatus target = parseStatus(required(args, "status"));
        Invoice invoice = invoiceRepository.findByUserIdAndNumberIgnoreCase(userId, number.trim())
                .orElseThrow(() -> new IllegalArgumentException("No invoice " + number));
        InvoiceResponse updated = invoices.changeStatus(userId, invoice.getId(), target);
        return ok(updated, "Marked " + updated.number() + " as " + updated.status());
    }

    // ---- Helpers -----------------------------------------------------------------------------------

    private Client findClient(Long userId, String name) {
        return clientRepository.findFirstByUserIdAndNameIgnoreCase(userId, name.trim())
                .orElseThrow(() -> new IllegalArgumentException("No client named " + name));
    }

    private <T> void validate(T request) {
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "));
            throw new IllegalArgumentException(message);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String s = value.isValueNode() ? value.asString().trim() : null;
        return s == null || s.isEmpty() ? null : s;
    }

    private static String required(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        String value = text(node, field);
        return value == null ? null : parseDecimal(value, field);
    }

    private static BigDecimal parseDecimal(String value, String field) {
        try {
            return new BigDecimal(value.replace(",", "").replace("$", "").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " must be a number");
        }
    }

    private static LocalDate date(JsonNode node, String field) {
        String value = text(node, field);
        try {
            return value == null ? null : LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " must be yyyy-MM-dd");
        }
    }

    private static InvoiceStatus parseStatus(String value) {
        if (value == null) {
            return null;
        }
        try {
            return InvoiceStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown status " + value);
        }
    }

    private static Outcome ok(Object result, String summary) {
        String json = JSON.writeValueAsString(result);
        if (json.length() > MAX_RESULT_CHARS) {
            json = json.substring(0, MAX_RESULT_CHARS) + "...(truncated)";
        }
        return new Outcome(json, summary, true);
    }

    private static Outcome error(String tool, String message) {
        String json = JSON.writeValueAsString(Map.of("error", message == null ? "failed" : message));
        return new Outcome(json, "Couldn't " + tool.replace('_', ' ') + ": " + message, false);
    }
}
