import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useFieldArray, useForm, useWatch, type Control } from 'react-hook-form';
import { Link, useNavigate, useParams } from 'react-router';
import { z } from 'zod';
import { clientsApi } from '../api/clients';
import { invoicesApi, type Invoice, type InvoiceInput } from '../api/invoices';
import { FormField } from '../components/FormField';
import { applyServerErrors } from '../components/applyServerErrors';
import { formatHundredths, isDecimal, toHundredths, totals } from '../lib/money';

const amount = (label: string) =>
  z.string().trim().refine(isDecimal, `${label} must be a number with up to 2 decimals`);

const schema = z
  .object({
    clientId: z.string().min(1, 'Choose a client'),
    issueDate: z.string().min(1, 'Issue date is required'),
    dueDate: z.string().min(1, 'Due date is required'),
    taxRate: amount('Tax rate').refine(
      (v) => !isDecimal(v) || toHundredths(v) <= 10_000n,
      'Tax rate must be at most 100',
    ),
    notes: z.string().max(2000, 'At most 2000 characters'),
    lineItems: z
      .array(
        z.object({
          description: z.string().trim().min(1, 'Description is required').max(500),
          quantity: amount('Quantity').refine(
            (v) => !isDecimal(v) || toHundredths(v) > 0n,
            'Quantity must be greater than 0',
          ),
          unitPrice: amount('Unit price'),
        }),
      )
      .min(1, 'Add at least one line item')
      .max(100, 'At most 100 line items'),
  })
  .refine((v) => !v.issueDate || !v.dueDate || v.dueDate >= v.issueDate, {
    path: ['dueDate'],
    message: 'Due date must be on or after the issue date',
  });

type Values = z.infer<typeof schema>;

const LINE_FIELDS = ['description', 'quantity', 'unitPrice'] as const;

function isoDate(date: Date): string {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 10);
}

function defaults(invoice?: Invoice): Values {
  if (invoice) {
    return {
      clientId: String(invoice.clientId),
      issueDate: invoice.issueDate,
      dueDate: invoice.dueDate,
      taxRate: invoice.taxRate,
      notes: invoice.notes ?? '',
      lineItems: invoice.lineItems.map(({ description, quantity, unitPrice }) => ({
        description,
        quantity,
        unitPrice,
      })),
    };
  }
  const today = new Date();
  return {
    clientId: '',
    issueDate: isoDate(today),
    dueDate: isoDate(new Date(today.getTime() + 30 * 86_400_000)),
    taxRate: '0',
    notes: '',
    lineItems: [{ description: '', quantity: '1', unitPrice: '' }],
  };
}

/** Live preview of the totals using exact decimal math; the server recomputes on save. */
function TotalsPreview({ control }: { control: Control<Values> }) {
  const lines = useWatch({ control, name: 'lineItems' });
  const taxRate = useWatch({ control, name: 'taxRate' });
  const valid =
    isDecimal(taxRate ?? '') &&
    (lines ?? []).every((l) => isDecimal(l.quantity ?? '') && isDecimal(l.unitPrice ?? ''));
  if (!valid) {
    return <p className="muted">Totals appear once quantities and prices are valid.</p>;
  }
  const t = totals(
    lines.map((l) => ({
      quantity: toHundredths(l.quantity),
      unitPrice: toHundredths(l.unitPrice),
    })),
    toHundredths(taxRate),
  );
  return (
    <dl className="totals" aria-label="Totals">
      <dt>Subtotal</dt>
      <dd>${formatHundredths(t.subtotal)}</dd>
      <dt>Tax</dt>
      <dd>${formatHundredths(t.tax)}</dd>
      <dt>Total</dt>
      <dd data-testid="preview-total">${formatHundredths(t.total)}</dd>
    </dl>
  );
}

function InvoiceForm({ invoice }: { invoice?: Invoice }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [formError, setFormError] = useState<string | null>(null);
  const clients = useQuery({ queryKey: ['clients'], queryFn: () => clientsApi.list() });
  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: defaults(invoice) });
  const { fields, append, remove } = useFieldArray({ control, name: 'lineItems' });

  const save = useMutation({
    mutationFn: (input: InvoiceInput) =>
      invoice ? invoicesApi.update(invoice.id, input) : invoicesApi.create(input),
    onSuccess: async (saved) => {
      queryClient.setQueryData(['invoice', saved.id], saved);
      await queryClient.invalidateQueries({ queryKey: ['invoices'] });
      navigate(`/invoices/${saved.id}`);
    },
  });

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await save.mutateAsync({
        clientId: Number(values.clientId),
        issueDate: values.issueDate,
        dueDate: values.dueDate,
        taxRate: values.taxRate,
        notes: values.notes.trim() || null,
        lineItems: values.lineItems.map((l) => ({
          description: l.description.trim(),
          quantity: l.quantity,
          unitPrice: l.unitPrice,
        })),
      });
    } catch (error) {
      setFormError(
        applyServerErrors(error, setError, [
          'clientId',
          'issueDate',
          'dueDate',
          'taxRate',
          'notes',
          'lineItems',
        ]),
      );
    }
  });

  if (clients.data && clients.data.totalElements === 0) {
    return (
      <p className="empty">
        Add a client first: <Link to="/clients">go to Clients</Link>.
      </p>
    );
  }

  return (
    <form onSubmit={onSubmit} noValidate aria-label="Invoice">
      {formError && (
        <p role="alert" className="form-error">
          {formError}
        </p>
      )}
      <div className="field">
        <label htmlFor="invoice-client">Client</label>
        <select
          id="invoice-client"
          aria-invalid={errors.clientId ? true : undefined}
          {...register('clientId')}
        >
          <option value="">Choose a client…</option>
          {clients.data?.content.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
        {errors.clientId && <span className="field-error">{errors.clientId.message}</span>}
      </div>

      <div className="row">
        <FormField
          label="Issue date"
          type="date"
          error={errors.issueDate?.message}
          {...register('issueDate')}
        />
        <FormField
          label="Due date"
          type="date"
          error={errors.dueDate?.message}
          {...register('dueDate')}
        />
        <FormField
          label="Tax rate (%)"
          inputMode="decimal"
          error={errors.taxRate?.message}
          {...register('taxRate')}
        />
      </div>

      <fieldset className="lines">
        <legend>Line items</legend>
        {errors.lineItems?.root?.message && (
          <span className="field-error">{errors.lineItems.root.message}</span>
        )}
        {errors.lineItems?.message && (
          <span className="field-error">{errors.lineItems.message}</span>
        )}
        {fields.map((field, index) => (
          <div key={field.id} className="line" role="group" aria-label={`Line ${index + 1}`}>
            {LINE_FIELDS.map((name) => (
              <FormField
                key={name}
                label={
                  name === 'description'
                    ? 'Description'
                    : name === 'quantity'
                      ? 'Quantity'
                      : 'Unit price'
                }
                inputMode={name === 'description' ? undefined : 'decimal'}
                error={errors.lineItems?.[index]?.[name]?.message}
                {...register(`lineItems.${index}.${name}`)}
              />
            ))}
            <button
              type="button"
              className="secondary"
              aria-label={`Remove line ${index + 1}`}
              disabled={fields.length === 1}
              onClick={() => remove(index)}
            >
              Remove
            </button>
          </div>
        ))}
        <button
          type="button"
          className="secondary"
          onClick={() => append({ description: '', quantity: '1', unitPrice: '' })}
        >
          Add line
        </button>
      </fieldset>

      <div className="field">
        <label htmlFor="invoice-notes">Notes</label>
        <textarea id="invoice-notes" rows={3} {...register('notes')} />
        {errors.notes && <span className="field-error">{errors.notes.message}</span>}
      </div>

      <TotalsPreview control={control} />

      <div className="form-actions">
        <button type="submit" disabled={isSubmitting}>
          {invoice ? 'Save invoice' : 'Create invoice'}
        </button>
        <Link to={invoice ? `/invoices/${invoice.id}` : '/invoices'} className="button secondary">
          Cancel
        </Link>
      </div>
    </form>
  );
}

export function InvoiceFormPage() {
  const { id } = useParams();
  const invoiceId = id ? Number(id) : undefined;
  const invoice = useQuery({
    queryKey: ['invoice', invoiceId],
    queryFn: () => invoicesApi.get(invoiceId!),
    enabled: invoiceId !== undefined,
  });

  if (invoiceId === undefined) {
    return (
      <section>
        <h1>New invoice</h1>
        <InvoiceForm />
      </section>
    );
  }
  if (invoice.isPending) return <p role="status">Loading invoice…</p>;
  if (invoice.isError) {
    return (
      <p role="alert" className="form-error">
        {invoice.error.message}
      </p>
    );
  }
  if (invoice.data.status !== 'DRAFT') {
    return <p className="empty">Only draft invoices can be edited.</p>;
  }
  return (
    <section>
      <h1>Edit {invoice.data.number}</h1>
      <InvoiceForm invoice={invoice.data} />
    </section>
  );
}
