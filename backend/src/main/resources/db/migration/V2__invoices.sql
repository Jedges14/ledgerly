-- Sprint 2: invoices and line items.
-- Totals (line totals, subtotal, tax, total) are computed by InvoiceCalculator, not stored.

CREATE TABLE invoices (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    client_id  BIGINT        NOT NULL REFERENCES clients (id),
    number     VARCHAR(30)   NOT NULL,
    issue_date DATE          NOT NULL,
    due_date   DATE          NOT NULL,
    status     VARCHAR(20)   NOT NULL,
    tax_rate   NUMERIC(5, 2) NOT NULL DEFAULT 0,
    notes      VARCHAR(2000),
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_invoices_user_number UNIQUE (user_id, number),
    CONSTRAINT ck_invoices_status CHECK (status IN ('DRAFT', 'SENT', 'PAID', 'OVERDUE')),
    CONSTRAINT ck_invoices_dates CHECK (due_date >= issue_date),
    CONSTRAINT ck_invoices_tax_rate CHECK (tax_rate >= 0 AND tax_rate <= 100)
);

CREATE INDEX ix_invoices_user_status ON invoices (user_id, status);
CREATE INDEX ix_invoices_client_id ON invoices (client_id);

CREATE TABLE invoice_line_items (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invoice_id  BIGINT         NOT NULL REFERENCES invoices (id) ON DELETE CASCADE,
    description VARCHAR(500)   NOT NULL,
    quantity    NUMERIC(12, 2) NOT NULL,
    unit_price  NUMERIC(12, 2) NOT NULL,
    position    INTEGER        NOT NULL,
    CONSTRAINT ck_line_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_line_items_unit_price CHECK (unit_price >= 0)
);

CREATE INDEX ix_invoice_line_items_invoice_id ON invoice_line_items (invoice_id);
