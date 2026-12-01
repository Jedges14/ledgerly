package com.ledgerly.invoice;

import com.ledgerly.client.Client;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "invoices")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @Column(nullable = false, length = 30, updatable = false)
    private String number;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvoiceStatus status;

    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxRate;

    @Column(length = 2000)
    private String notes;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @BatchSize(size = 50)
    private List<LineItem> lineItems = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected Invoice() {
    }

    public Invoice(Long userId, String number, Instant now) {
        this.userId = userId;
        this.number = number;
        this.status = InvoiceStatus.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Sets the editable fields. Only allowed while the invoice is a draft. */
    public void edit(Client client, LocalDate issueDate, LocalDate dueDate, BigDecimal taxRate, String notes,
                     List<LineItem> items, Instant now) {
        if (status != InvoiceStatus.DRAFT) {
            throw new InvoiceNotEditableException(status);
        }
        this.client = client;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
        this.taxRate = taxRate;
        this.notes = notes;
        this.lineItems.clear();
        for (LineItem item : items) {
            item.attachTo(this);
            this.lineItems.add(item);
        }
        this.updatedAt = now;
    }

    /** The single entry point for status changes; enforces the state machine in {@link InvoiceStatus}. */
    public void changeStatus(InvoiceStatus target, Instant now) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStatusTransitionException(status, target);
        }
        this.status = target;
        this.updatedAt = now;
        if (target == InvoiceStatus.PAID) {
            this.paidAt = now;
        }
    }

    public InvoiceCalculator.Totals totals() {
        return InvoiceCalculator.totals(
                lineItems.stream().map(i -> new InvoiceCalculator.Line(i.getQuantity(), i.getUnitPrice())).toList(),
                taxRate);
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Client getClient() {
        return client;
    }

    public String getNumber() {
        return number;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public String getNotes() {
        return notes;
    }

    public List<LineItem> getLineItems() {
        return Collections.unmodifiableList(lineItems);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }
}
