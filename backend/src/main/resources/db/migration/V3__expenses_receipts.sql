-- Sprint 3: expense categories (seeded), receipts and expenses.
-- Receipts store extracted fields in typed columns (instead of a JSONB blob) plus the raw model output.

CREATE TABLE expense_categories (
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(60) NOT NULL,
    CONSTRAINT uq_expense_categories_name UNIQUE (name)
);

INSERT INTO expense_categories (name) VALUES
    ('Advertising'),
    ('Equipment'),
    ('Meals'),
    ('Office supplies'),
    ('Professional services'),
    ('Software'),
    ('Travel'),
    ('Utilities'),
    ('Other');

CREATE TABLE receipts (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id              BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    storage_key          VARCHAR(200)  NOT NULL,
    content_type         VARCHAR(50)   NOT NULL,
    size_bytes           BIGINT        NOT NULL,
    status               VARCHAR(20)   NOT NULL,
    extracted_vendor     VARCHAR(200),
    extracted_date       DATE,
    extracted_total      NUMERIC(12, 2),
    extracted_currency   VARCHAR(3),
    extracted_confidence NUMERIC(3, 2),
    raw_output           TEXT,
    failure_reason       VARCHAR(500),
    model                VARCHAR(100),
    latency_ms           INTEGER,
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_receipts_status CHECK (status IN ('PENDING', 'EXTRACTED', 'FAILED'))
);

CREATE INDEX ix_receipts_user_created ON receipts (user_id, created_at);

CREATE TABLE expenses (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    category_id  BIGINT         NOT NULL REFERENCES expense_categories (id),
    vendor       VARCHAR(200)   NOT NULL,
    amount       NUMERIC(12, 2) NOT NULL,
    expense_date DATE           NOT NULL,
    notes        VARCHAR(2000),
    receipt_id   BIGINT         REFERENCES receipts (id) ON DELETE SET NULL,
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_expenses_amount CHECK (amount > 0)
);

CREATE INDEX ix_expenses_user_date ON expenses (user_id, expense_date);
CREATE INDEX ix_expenses_category ON expenses (category_id);
