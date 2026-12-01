import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { ThemeToggle } from './ThemeToggle';

afterEach(() => {
  document.documentElement.removeAttribute('data-theme');
  localStorage.clear();
});

describe('ThemeToggle', () => {
  it('cycles System → Light → Dark → System and remembers the choice', async () => {
    const user = userEvent.setup();
    render(<ThemeToggle />);
    const button = screen.getByRole('button', { name: /Theme: System/ });

    await user.click(button);
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');
    expect(localStorage.getItem('ledgerly.theme')).toBe('light');
    expect(button).toHaveAccessibleName(/Theme: Light/);

    await user.click(button);
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    expect(localStorage.getItem('ledgerly.theme')).toBe('dark');

    await user.click(button);
    expect(document.documentElement).not.toHaveAttribute('data-theme');
    expect(localStorage.getItem('ledgerly.theme')).toBeNull();
  });

  it('starts from the saved choice', () => {
    localStorage.setItem('ledgerly.theme', 'dark');
    render(<ThemeToggle />);

    expect(screen.getByRole('button', { name: /Theme: Dark/ })).toBeInTheDocument();
  });
});
