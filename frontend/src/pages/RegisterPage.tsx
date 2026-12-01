import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, Navigate, useNavigate } from 'react-router';
import { z } from 'zod';
import { useAuth } from '../auth/useAuth';
import { FormField } from '../components/FormField';
import { GoogleSignInButton } from '../components/GoogleSignInButton';
import { PasswordField } from '../components/PasswordField';
import { applyServerErrors } from '../components/applyServerErrors';

const schema = z.object({
  businessName: z
    .string()
    .trim()
    .min(1, 'Enter your business name')
    .max(120, 'At most 120 characters'),
  email: z.email('Enter a valid email').max(254, 'At most 254 characters'),
  password: z.string().min(8, 'At least 8 characters').max(72, 'At most 72 characters'),
});
type Values = z.infer<typeof schema>;

export function RegisterPage() {
  const { user, register: registerAccount } = useAuth();
  const navigate = useNavigate();
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<Values>({ resolver: zodResolver(schema) });

  if (user) return <Navigate to="/clients" replace />;

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await registerAccount(values);
      navigate('/clients', { replace: true });
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ['businessName', 'email', 'password']));
    }
  });

  return (
    <section className="auth-card">
      <h1>Create your account</h1>
      <GoogleSignInButton />
      <form onSubmit={onSubmit} noValidate>
        {formError && (
          <p role="alert" className="form-error">
            {formError}
          </p>
        )}
        <FormField
          label="Business name"
          autoComplete="organization"
          error={errors.businessName?.message}
          {...register('businessName')}
        />
        <FormField
          label="Email"
          type="email"
          autoComplete="email"
          error={errors.email?.message}
          {...register('email')}
        />
        <PasswordField
          label="Password"
          autoComplete="new-password"
          error={errors.password?.message}
          {...register('password')}
        />
        <button type="submit" disabled={isSubmitting}>
          {isSubmitting ? 'Creating account…' : 'Create account'}
        </button>
      </form>
      <p>
        Already have an account? <Link to="/login">Log in</Link>
      </p>
    </section>
  );
}
