import { screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import type { ExpenseInput } from '../api/expenses';
import { makeExpense, makeReceipt, useExpenseApi } from '../test/expenseFixtures';
import { renderApp } from '../test/render';
import { server } from '../test/server';

function captureCreate() {
  const sent: ExpenseInput[] = [];
  server.use(
    http.post('*/api/v1/expenses', async ({ request }) => {
      sent.push((await request.json()) as ExpenseInput);
      return HttpResponse.json(makeExpense(), { status: 201 });
    }),
  );
  return sent;
}

describe('ExpenseFormPage', () => {
  it('validates the manual form', async () => {
    useExpenseApi();
    const { user } = renderApp({ route: '/expenses/new', loggedIn: true });
    await screen.findByRole('option', { name: 'Meals' });

    await user.type(screen.getByLabelText('Amount'), '0');
    await user.click(screen.getByRole('button', { name: 'Add expense' }));

    expect(await screen.findByText('Vendor is required')).toBeInTheDocument();
    expect(screen.getByText('Amount must be greater than 0')).toBeInTheDocument();
    expect(screen.getByText('Choose a category')).toBeInTheDocument();
  });

  it('creates a manual expense and returns to the list', async () => {
    useExpenseApi();
    const sent = captureCreate();
    const { user } = renderApp({ route: '/expenses/new', loggedIn: true });
    await screen.findByRole('option', { name: 'Meals' });

    await user.type(screen.getByLabelText('Vendor'), ' Cafe Nero ');
    await user.type(screen.getByLabelText('Amount'), '8.5');
    await user.selectOptions(screen.getByLabelText('Category'), 'Meals');
    await user.click(screen.getByRole('button', { name: 'Add expense' }));

    expect(await screen.findByRole('heading', { name: 'Expenses' })).toBeInTheDocument();
    expect(sent[0]).toMatchObject({
      categoryId: 1,
      vendor: 'Cafe Nero',
      amount: '8.5',
      notes: null,
      receiptId: null,
    });
  });

  it('pre-fills from an extracted receipt and lets the user correct it before saving', async () => {
    useExpenseApi();
    server.use(http.get('*/api/v1/receipts/9', () => HttpResponse.json(makeReceipt())));
    const sent = captureCreate();
    const { user } = renderApp({ route: '/expenses/new?receiptId=9', loggedIn: true });

    expect(await screen.findByRole('note')).toHaveTextContent('model confidence 87%');
    expect(screen.getByLabelText('Vendor')).toHaveValue('STARBUCKS');
    expect(screen.getByLabelText('Amount')).toHaveValue('4.95');
    expect(screen.getByLabelText('Date')).toHaveValue('2026-03-14');

    await user.clear(screen.getByLabelText('Amount'));
    await user.type(screen.getByLabelText('Amount'), '5.95');
    await user.selectOptions(await screen.findByLabelText('Category'), 'Meals');
    await user.click(screen.getByRole('button', { name: 'Add expense' }));

    await screen.findByRole('heading', { name: 'Expenses' });
    expect(sent[0]).toMatchObject({ vendor: 'STARBUCKS', amount: '5.95', receiptId: 9 });
  });

  it('explains a failed extraction and still attaches the receipt', async () => {
    useExpenseApi();
    server.use(
      http.get('*/api/v1/receipts/9', () =>
        HttpResponse.json(
          makeReceipt({
            status: 'FAILED',
            extracted: null,
            failureReason: 'No total found on the receipt',
          }),
        ),
      ),
    );
    renderApp({ route: '/expenses/new?receiptId=9', loggedIn: true });

    expect(await screen.findByRole('note')).toHaveTextContent('No total found on the receipt');
    expect(screen.getByLabelText('Vendor')).toHaveValue('');
  });

  it('loads an existing expense for editing', async () => {
    useExpenseApi();
    server.use(http.get('*/api/v1/expenses/5', () => HttpResponse.json(makeExpense())));
    renderApp({ route: '/expenses/5/edit', loggedIn: true });

    expect(await screen.findByRole('heading', { name: 'Edit expense' })).toBeInTheDocument();
    expect(await screen.findByLabelText('Vendor')).toHaveValue('Cafe Nero');
    expect(screen.getByRole('button', { name: 'Save expense' })).toBeInTheDocument();
  });
});
