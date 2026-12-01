/**
 * Reserved ad space. Shows your own message (no ad network, no tracking). Configure at build time:
 *   VITE_PROMO_TITLE, VITE_PROMO_TEXT, VITE_PROMO_URL, VITE_PROMO_CTA
 * Defaults to a house message about the project.
 */
const title = import.meta.env.VITE_PROMO_TITLE ?? 'Built in the open';
const text =
  import.meta.env.VITE_PROMO_TEXT ??
  'Ledgerly is an open-source portfolio project: Spring Boot, React and a free local AI model.';
const url = import.meta.env.VITE_PROMO_URL ?? 'https://github.com/Jedges14/ledgerly';
const cta = import.meta.env.VITE_PROMO_CTA ?? 'View the code';

export function SponsoredSlot() {
  return (
    <aside className="sponsored" aria-label="Sponsored">
      <span className="sponsored-tag">Sponsored</span>
      <div className="sponsored-body">
        <strong>{title}</strong>
        <span className="muted">{text}</span>
      </div>
      <a className="button secondary" href={url} target="_blank" rel="noopener noreferrer">
        {cta}
      </a>
    </aside>
  );
}
