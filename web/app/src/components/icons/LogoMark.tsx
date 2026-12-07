import { daypartFor, type Daypart } from '@/lib/daypart';

// The waveform as transparent PNGs, one per accent mood (tokens.css follows
// the same daypart, so the mark always matches the app's key colour).
const SRC: Record<Daypart, string> = {
  morning: '/logo-mark-morning.png',
  evening: '/logo-mark.png',
  night: '/logo-mark-night.png',
};

/** The Nuta mark. A flat PNG, so callers tint it by daypart, not currentColor. */
export function LogoMark({ size = 20, className }: { size?: number; className?: string }) {
  return (
    <img
      aria-hidden="true"
      alt=""
      src={SRC[daypartFor()]}
      width={Math.round(size)}
      height={Math.round((size * 484) / 730)}
      draggable={false}
      className={className}
      style={{ width: size, height: (size * 484) / 730 }}
    />
  );
}
