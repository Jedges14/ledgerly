package com.ledgerly.invoice;

import com.ledgerly.common.ConflictException;

public class IllegalStatusTransitionException extends ConflictException {

    public IllegalStatusTransitionException(InvoiceStatus from, InvoiceStatus to) {
        super("Cannot change invoice status from " + from + " to " + to);
    }
}
