import { describe, expect, it } from 'vitest';
import { formatHundredths, formatMoney, isDecimal, lineTotal, toHundredths, totals } from './money';

const h = toHundredths;

describe('money', () => {
  it('parses decimal strings exactly', () => {
    expect(h('0')).toBe(0n);
    expect(h('12.5')).toBe(1250n);
    expect(h('0.01')).toBe(1n);
    expect(h(' 9999999999.99 ')).toBe(999999999999n);
  });

  it('rejects invalid amounts', () => {
    for (const bad of ['', '-1', '1.234', 'abc', '1,000', '.5']) {
      expect(isDecimal(bad)).toBe(false);
    }
    expect(() => h('1.234')).toThrow();
  });

  // Same cases as the backend InvoiceCalculatorTest, so preview and server agree.
  it.each([
    ['1', '100.00', '100.00'],
    ['2', '19.99', '39.98'],
    ['1.5', '33.33', '50.00'],
    ['0.5', '0.01', '0.01'],
    ['0.25', '0.01', '0.00'],
  ])('%s × %s = %s', (quantity, price, expected) => {
    expect(formatHundredths(lineTotal(h(quantity), h(price)))).toBe(expected);
  });

  it.each([
    ['100.00', '8.25', '8.25', '108.25'],
    ['0.10', '5', '0.01', '0.11'],
    ['0.10', '4', '0.00', '0.10'],
    ['199.99', '13', '26.00', '225.99'],
  ])('subtotal %s at %s%% → tax %s, total %s', (subtotal, rate, tax, total) => {
    const result = totals([{ quantity: h('1'), unitPrice: h(subtotal) }], h(rate));
    expect(formatHundredths(result.tax)).toBe(tax);
    expect(formatHundredths(result.total)).toBe(total);
  });

  it('adds 0.10 a hundred times to exactly 10.00', () => {
    const lines = Array.from({ length: 100 }, () => ({ quantity: h('1'), unitPrice: h('0.10') }));
    expect(formatHundredths(totals(lines, 0n).subtotal)).toBe('10.00');
  });

  it('formats with thousands separators', () => {
    expect(formatMoney('1234567.5')).toBe('$1,234,567.50');
    expect(formatMoney('0')).toBe('$0.00');
  });
});
