-- Sprint 4: record when an invoice was paid so the dashboard can report revenue per month.
ALTER TABLE invoices ADD COLUMN paid_at TIMESTAMPTZ;

-- Backfill existing paid invoices with their last update time (best available signal).
UPDATE invoices SET paid_at = updated_at WHERE status = 'PAID';

CREATE INDEX ix_invoices_user_paid_at ON invoices (user_id, paid_at) WHERE status = 'PAID';
