package com.ledgerly.expense;

import java.math.BigDecimal;

/** Projection: total expense amount for one category. */
public record CategoryTotal(String category, BigDecimal total) {
}
