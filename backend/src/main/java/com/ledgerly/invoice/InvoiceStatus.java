package com.ledgerly.invoice;

import java.util.EnumSet;
import java.util.Set;

/**
 * Invoice lifecycle. Allowed transitions:
 * <pre>
 *   DRAFT ──► SENT ──► PAID
 *               │       ▲
 *               ▼       │
 *            OVERDUE ───┘
 * </pre>
 * PAID is terminal. Every other transition (including to the same status) is illegal.
 */
public enum InvoiceStatus {
    DRAFT,
    SENT,
    PAID,
    OVERDUE;

    public Set<InvoiceStatus> allowedNext() {
        return switch (this) {
            case DRAFT -> EnumSet.of(SENT);
            case SENT -> EnumSet.of(PAID, OVERDUE);
            case OVERDUE -> EnumSet.of(PAID);
            case PAID -> EnumSet.noneOf(InvoiceStatus.class);
        };
    }

    public boolean canTransitionTo(InvoiceStatus target) {
        return allowedNext().contains(target);
    }
}
