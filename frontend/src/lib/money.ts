/**
 * Exact decimal money math for the invoice form's live preview, mirroring the backend's
 * InvoiceCalculator (scale 2, HALF_UP). Values are kept as BigInt hundredths, never JS floats.
 * The server's totals are always the source of truth.
 */

const DECIMAL = /^\d{1,10}(\.\d{1,2})?$/;

export function isDecimal(value: string): boolean {
  return DECIMAL.test(value.trim());
}

/** "12.5" → 1250n (hundredths). Throws on invalid input. */
export function toHundredths(value: string): bigint {
  const trimmed = value.trim();
  if (!isDecimal(trimmed)) throw new Error(`Not a decimal amount: ${value}`);
  const [whole, fraction = ''] = trimmed.split('.');
  return BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0'));
}

/** Divides and rounds half up (for non-negative values). */
function divideHalfUp(numerator: bigint, divisor: bigint): bigint {
  return (numerator * 2n + divisor) / (divisor * 2n);
}

/** quantity × unitPrice, rounded to cents. Inputs and result are hundredths. */
export function lineTotal(quantity: bigint, unitPrice: bigint): bigint {
  return divideHalfUp(quantity * unitPrice, 100n);
}

export interface Totals {
  subtotal: bigint;
  tax: bigint;
  total: bigint;
}

/** taxRate is a percentage in hundredths (8.25% → 825n). */
export function totals(lines: { quantity: bigint; unitPrice: bigint }[], taxRate: bigint): Totals {
  const subtotal = lines.reduce((sum, l) => sum + lineTotal(l.quantity, l.unitPrice), 0n);
  const tax = divideHalfUp(subtotal * taxRate, 10_000n);
  return { subtotal, tax, total: subtotal + tax };
}

/** 123456n → "1,234.56" */
export function formatHundredths(value: bigint): string {
  const negative = value < 0n;
  const abs = negative ? -value : value;
  const whole = (abs / 100n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  const cents = (abs % 100n).toString().padStart(2, '0');
  return `${negative ? '-' : ''}${whole}.${cents}`;
}

/** Formats an API decimal string ("1234.5") for display ("$1,234.50"). */
export function formatMoney(value: string): string {
  return `$${formatHundredths(toHundredths(value))}`;
}
