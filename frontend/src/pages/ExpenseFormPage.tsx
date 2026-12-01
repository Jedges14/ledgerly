import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router';
import { z } from 'zod';
import { expensesApi, type Expense, type ExpenseInput } from '../api/expenses';
import { receiptsApi, type Receipt } from '../api/receipts';
import { FormField } from '../components/FormField';
import { applyServerErrors } from '../components/applyServerErrors';
import { isDecimal, toHundredths } from '../lib/money';

const schema = z.object({
  categoryId: z.string().min(1, 'Choose a category'),
  vendor: z.string().trim().min(1, 'Vendor is required').max(200, 'At most 200 characters'),
  amount: z
    .string()
    .trim()
    .refine(isDecimal, 'Amount must be a number with up to 2 decimals')
    .refine((v) => !isDecimal(v) || toHundredths(v) > 0n, 'Amount must be greater than 0'),
  expenseDate: z.string().min(1, 'Date is required'),
  notes: z.string().max(2000, 'At most 2000 characters'),
});
type Values = z.infer<typeof schema>;

function today(): string {
  const now = new Date();
  return new Date(now.getTime() - now.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
}

function defaults(expense?: Expense, receipt?: Receipt): Values {
  if (expense) {
    return {
      categoryId: String(expense.categoryId),
      vendor: expense.vendor,
      amount: expense.amount,
      expenseDate: expense.expenseDate,
      notes: expense.notes ?? '',
    };
  }
  const extracted = receipt?.extracted;
  return {
    categoryId: '',
    vendor: extracted?.vendor ?? '',
    amount: extracted?.total ?? '',
    expenseDate: extracted?.date ?? today(),
    notes: '',
  };
}

function ReceiptBanner({ receipt }: { receipt: Receipt }) {
  if (receipt.status === 'EXTRACTED' && receipt.extracted) {
    const confidence = receipt.extracted.confidence;
    return (
      <p className="banner" role="note">
        Pre-filled from your receipt
        {confidence !== null && ` (model confidence ${Math.round(confidence * 100)}%)`}. Check every
        field before saving.
      </p>
    );
  }
  return (
    <p className="banner" role="note">
      We couldn’t read this receipt ({receipt.failureReason ?? 'unknown reason'}). Enter the details
      manually; the receipt will still be attached.
    </p>
  );
}

function ExpenseForm({ expense, receipt }: { expense?: Expense; receipt?: Receipt }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [formError, setFormError] = useState<string | null>(null);
  const categories = useQuery({ queryKey: ['categories'], queryFn: expensesApi.categories });
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: defaults(expense, receipt) });

  const save = useMutation({
    mutationFn: (input: ExpenseInput) =>
      expense ? expensesApi.update(expense.id, input) : expensesApi.create(input),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['expenses'] });
      navigate('/expenses');
    },
  });

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await save.mutateAsync({
        categoryId: Number(values.categoryId),
        vendor: values.vendor.trim(),
        amount: values.amount.trim(),
        expenseDate: values.expenseDate,
        notes: values.notes.trim() || null,
        receiptId: expense?.receiptId ?? receipt?.id ?? null,
      });
    } catch (error) {
      setFormError(
        applyServerErrors(error, setError, [
          'categoryId',
          'vendor',
          'amount',
          'expenseDate',
          'notes',
        ]),
      );
    }
  });

  return (
    <form onSubmit={onSubmit} noValidate aria-label="Expense">
      {receipt && <ReceiptBanner receipt={receipt} />}
      {formError && (
        <p role="alert" className="form-error">
          {formError}
        </p>
      )}
      <FormField label="Vendor" error={errors.vendor?.message} {...register('vendor')} />
      <div className="row">
        <FormField
          label="Amount"
          inputMode="decimal"
          error={errors.amount?.message}
          {...register('amount')}
        />
        <FormField
          label="Date"
          type="date"
          error={errors.expenseDate?.message}
          {...register('expenseDate')}
        />
        <div className="field">
          <label htmlFor="expense-category">Category</label>
          <select
            id="expense-category"
            aria-invalid={errors.categoryId ? true : undefined}
            {...register('categoryId')}
          >
            <option value="">Choose a category…</option>
            {categories.data?.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
          {errors.categoryId && <span className="field-error">{errors.categoryId.message}</span>}
        </div>
      </div>
      <div className="field">
        <label htmlFor="expense-notes">Notes</label>
        <textarea id="expense-notes" rows={3} {...register('notes')} />
        {errors.notes && <span className="field-error">{errors.notes.message}</span>}
      </div>
      <div className="form-actions">
        <button type="submit" disabled={isSubmitting}>
          {expense ? 'Save expense' : 'Add expense'}
        </button>
        <Link to="/expenses" className="button secondary">
          Cancel
        </Link>
      </div>
    </form>
  );
}

export function ExpenseFormPage() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const expenseId = id ? Number(id) : undefined;
  const receiptId = params.get('receiptId') ? Number(params.get('receiptId')) : undefined;

  const expense = useQuery({
    queryKey: ['expense', expenseId],
    queryFn: () => expensesApi.get(expenseId!),
    enabled: expenseId !== undefined,
  });
  const receipt = useQuery({
    queryKey: ['receipt', receiptId],
    queryFn: () => receiptsApi.get(receiptId!),
    enabled: receiptId !== undefined,
  });

  const loading =
    (expenseId !== undefined && expense.isPending) ||
    (receiptId !== undefined && receipt.isPending);
  const error = expense.error ?? receipt.error;

  return (
    <section>
      <h1>{expenseId ? 'Edit expense' : 'New expense'}</h1>
      {loading && <p role="status">Loading…</p>}
      {error && (
        <p role="alert" className="form-error">
          {error.message}
        </p>
      )}
      {!loading && !error && <ExpenseForm expense={expense.data} receipt={receipt.data} />}
    </section>
  );
}
