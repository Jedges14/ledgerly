import { useState } from 'react';
import { applyTheme, getStoredTheme, nextTheme, type ThemeChoice } from '../lib/theme';

const LABELS: Record<ThemeChoice, string> = { system: 'System', light: 'Light', dark: 'Dark' };
const ICONS: Record<ThemeChoice, string> = { system: '◐', light: '☀', dark: '☾' };

/** Cycles System → Light → Dark. "System" follows the OS setting. */
export function ThemeToggle() {
  const [theme, setTheme] = useState<ThemeChoice>(getStoredTheme);

  const onClick = () => {
    const next = nextTheme(theme);
    applyTheme(next);
    setTheme(next);
  };

  return (
    <button
      type="button"
      className="secondary theme-toggle"
      onClick={onClick}
      aria-label={`Theme: ${LABELS[theme]}. Change theme`}
      title={`Theme: ${LABELS[theme]}`}
    >
      <span aria-hidden="true">{ICONS[theme]}</span>
      <span className="theme-toggle-label">{LABELS[theme]}</span>
    </button>
  );
}
