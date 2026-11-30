import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';
import { ApiError } from '../api/http';

/**
 * Copies per-field errors from a 400 problem response onto the form and returns a message for the
 * form-level error banner (or null if every error was attached to a field).
 */
export function applyServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fields: readonly Path<T>[],
): string | null {
  if (!(error instanceof ApiError)) return 'Something went wrong. Please try again.';
  const fieldErrors = error.problem.errors ?? {};
  let attached = false;
  for (const [field, message] of Object.entries(fieldErrors)) {
    if ((fields as readonly string[]).includes(field)) {
      setError(field as Path<T>, { type: 'server', message });
      attached = true;
    }
  }
  if (attached && error.status === 400) return null;
  return error.message;
}
