import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import type { ClientInput } from '../api/types';
import { FormField } from './FormField';
import { applyServerErrors } from './applyServerErrors';

const schema = z.object({
  name: z.string().trim().min(1, 'Name is required').max(120, 'At most 120 characters'),
  email: z.union([z.literal(''), z.email('Enter a valid email').max(254)]),
  address: z.string().max(500, 'At most 500 characters'),
});
type Values = z.infer<typeof schema>;

interface Props {
  initial?: ClientInput;
  submitLabel: string;
  onSubmit: (input: ClientInput) => Promise<unknown>;
  onCancel?: () => void;
}

export function ClientForm({ initial, submitLabel, onSubmit, onCancel }: Props) {
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: {
      name: initial?.name ?? '',
      email: initial?.email ?? '',
      address: initial?.address ?? '',
    },
  });

  const submit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await onSubmit({
        name: values.name.trim(),
        email: values.email || null,
        address: values.address.trim() || null,
      });
      if (!initial) reset();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ['name', 'email', 'address']));
    }
  });

  return (
    <form onSubmit={submit} noValidate className="client-form" aria-label={submitLabel}>
      {formError && (
        <p role="alert" className="form-error">
          {formError}
        </p>
      )}
      <FormField label="Client name" error={errors.name?.message} {...register('name')} />
      <FormField
        label="Client email"
        type="email"
        error={errors.email?.message}
        {...register('email')}
      />
      <FormField label="Address" error={errors.address?.message} {...register('address')} />
      <div className="form-actions">
        <button type="submit" disabled={isSubmitting}>
          {submitLabel}
        </button>
        {onCancel && (
          <button type="button" className="secondary" onClick={onCancel}>
            Cancel
          </button>
        )}
      </div>
    </form>
  );
}
