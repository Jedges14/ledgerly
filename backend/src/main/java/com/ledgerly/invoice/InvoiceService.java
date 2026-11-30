package com.ledgerly.invoice;

import com.ledgerly.client.Client;
import com.ledgerly.client.ClientRepository;
import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.common.PageResponse;
import com.ledgerly.invoice.dto.InvoiceRequest;
import com.ledgerly.invoice.dto.InvoiceResponse;
import com.ledgerly.invoice.dto.InvoiceSummaryResponse;
import com.ledgerly.invoice.dto.LineItemRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceService {

    static final int MAX_PAGE_SIZE = 100;
    static final String NUMBER_FORMAT = "INV-%05d";

    private final InvoiceRepository invoices;
    private final ClientRepository clients;
    private final Clock clock;

    public InvoiceService(InvoiceRepository invoices, ClientRepository clients, Clock clock) {
        this.invoices = invoices;
        this.clients = clients;
        this.clock = clock;
    }

    @Transactional
    public InvoiceResponse create(Long userId, InvoiceRequest request) {
        Instant now = Instant.now(clock);
        Invoice invoice = new Invoice(userId, nextNumber(userId), now);
        applyRequest(userId, invoice, request, now);
        return InvoiceResponse.from(invoices.save(invoice));
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceSummaryResponse> list(Long userId, InvoiceStatus status, Long clientId,
                                                     int page, int size) {
        Specification<Invoice> spec = (root, query, cb) -> cb.equal(root.get("userId"), userId);
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (clientId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("client").get("id"), clientId));
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("issueDate"), Sort.Order.desc("id")));
        return PageResponse.of(invoices.findAll(spec, pageable), InvoiceSummaryResponse::from);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(Long userId, Long id) {
        return InvoiceResponse.from(findOwned(userId, id));
    }

    @Transactional
    public InvoiceResponse update(Long userId, Long id, InvoiceRequest request) {
        Invoice invoice = findOwned(userId, id);
        applyRequest(userId, invoice, request, Instant.now(clock));
        return InvoiceResponse.from(invoice);
    }

    @Transactional
    public InvoiceResponse changeStatus(Long userId, Long id, InvoiceStatus target) {
        Invoice invoice = findOwned(userId, id);
        invoice.changeStatus(target, Instant.now(clock));
        return InvoiceResponse.from(invoice);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        Invoice invoice = findOwned(userId, id);
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new InvoiceNotEditableException(invoice.getStatus());
        }
        invoices.delete(invoice);
    }

    private Invoice findOwned(Long userId, Long id) {
        return invoices.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Invoice", id));
    }

    private void applyRequest(Long userId, Invoice invoice, InvoiceRequest request, Instant now) {
        if (request.dueDate().isBefore(request.issueDate())) {
            throw new BadRequestException("dueDate", "Due date must be on or after the issue date");
        }
        // A client id the user doesn't own is treated as unknown (no hint that it exists).
        Client client = clients.findByIdAndUserId(request.clientId(), userId)
                .orElseThrow(() -> new BadRequestException("clientId", "Unknown client"));
        List<LineItem> items = new ArrayList<>();
        List<LineItemRequest> lines = request.lineItems();
        for (int i = 0; i < lines.size(); i++) {
            LineItemRequest line = lines.get(i);
            items.add(new LineItem(line.description().trim(), line.quantity(), line.unitPrice(), i));
        }
        String notes = request.notes() == null || request.notes().isBlank() ? null : request.notes().trim();
        invoice.edit(client, request.issueDate(), request.dueDate(), request.taxRate(), notes, items, now);
    }

    /** Next free per-user number (INV-00001, INV-00002, ...). Gaps after deletes are skipped over. */
    String nextNumber(Long userId) {
        long candidate = invoices.countByUserId(userId) + 1;
        String number = NUMBER_FORMAT.formatted(candidate);
        while (invoices.existsByUserIdAndNumber(userId, number)) {
            candidate++;
            number = NUMBER_FORMAT.formatted(candidate);
        }
        return number;
    }
}
