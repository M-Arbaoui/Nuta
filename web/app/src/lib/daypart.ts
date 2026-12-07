import { useEffect } from 'react';

/** The day's three accent moods: sky-blue mornings, violet days, deep-blue nights. */
export type Daypart = 'morning' | 'evening' | 'night';

export function daypartFor(date: Date = new Date()): Daypart {
  const h = date.getHours();
  if (h >= 5 && h < 12) return 'morning';
  if (h >= 20 || h < 5) return 'night';
  return 'evening';
}

/**
 * Sets data-daypart on <html> and keeps it current, so the key-colour tokens
 * (tokens.css) re-tint the whole app with the time of day.
 */
export function useDaypartAccent(): void {
  useEffect(() => {
    const apply = () => {
      const part = daypartFor();
      document.documentElement.dataset.daypart = part;
      const icon = document.querySelector<HTMLLinkElement>('link[rel="icon"][type="image/svg+xml"]');
      if (icon) icon.href = `/favicon-${part}.svg`;
    };
    apply();
    const id = setInterval(apply, 60_000);
    return () => clearInterval(id);
  }, []);
}
