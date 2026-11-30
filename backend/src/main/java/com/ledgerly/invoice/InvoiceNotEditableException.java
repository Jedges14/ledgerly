package com.ledgerly.invoice;

import com.ledgerly.common.ConflictException;

public class InvoiceNotEditableException extends ConflictException {

    public InvoiceNotEditableException(InvoiceStatus status) {
        super("Only draft invoices can be changed; this invoice is " + status);
    }
}
