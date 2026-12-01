import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { SponsoredSlot } from './SponsoredSlot';

describe('SponsoredSlot', () => {
  it('is clearly labelled and links out safely', () => {
    render(<SponsoredSlot />);

    const slot = screen.getByRole('complementary', { name: 'Sponsored' });
    expect(slot).toHaveTextContent('Sponsored');
    const link = screen.getByRole('link');
    expect(link).toHaveAttribute('target', '_blank');
    expect(link).toHaveAttribute('rel', 'noopener noreferrer');
  });
});
