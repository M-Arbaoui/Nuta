import { useRef } from 'react';
import { usePlayer } from '@/state/player';
import { useMarkWave } from './markWave';

/**
 * The Nuta "N": three wavy ribbons. Colours come from --nuta-n-1..3 (tokens.css),
 * so the mark follows the time of day. Only this mark animates with playback
 * (markWave.ts: the three ribbons ripple while a track plays and settle to the
 * still mark when it stops); the "uta" of the wordmark never moves.
 * `size` is the height in px.
 */
export function NutaN({ size = 20, className, playing = false }: { size?: number; className?: string; playing?: boolean }) {
  const d = 'M71 200 L66 110 C65 80 90 62 118 72 C150 85 175 130 200 142 C225 152 245 130 240 100 L229 25';
  const mark = useRef<SVGSVGElement>(null);
  useMarkWave(mark, playing);
  return (
    <svg
      ref={mark}
      aria-hidden="true"
      viewBox="8 12 248 198"
      height={size}
      width={(size * 248) / 198}
      className={className}
      style={{ display: 'block', overflow: 'visible' }}
      fill="none"
      strokeWidth={20}
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <g transform="translate(-40 0)">
        <path d={d} stroke="var(--nuta-n-1)" />
      </g>
      <g transform="translate(-20 0)">
        <path d={d} stroke="var(--nuta-n-2)" />
      </g>
      <g>
        <path d={d} stroke="var(--nuta-n-3)" />
      </g>
    </svg>
  );
}

/** Small spaces (favicon-sized chrome, empty states): the N alone, dancing while music plays. */
export function LogoMark({ size = 20, className }: { size?: number; className?: string }) {
  const playing = usePlayer((s) => s.status === 'playing');
  return <NutaN size={size} className={className} playing={playing} />;
}

/** Large spaces (header, drawer, splash): the N followed by a still, white "uta", read as one word. */
export function Wordmark({ height = 26, className }: { height?: number; className?: string }) {
  const playing = usePlayer((s) => s.status === 'playing');
  return (
    <span
      className={`inline-flex items-end ${className ?? ''}`}
      role="img"
      aria-label="Nuta"
      style={{ height, gap: height * 0.04 }}
    >
      <NutaN size={height} playing={playing} />
      <span
        aria-hidden="true"
        className="nuta-wordmark-text"
        style={{ fontSize: height * 0.86, lineHeight: 0.8, paddingBottom: height * 0.06 }}
      >
        uta
      </span>
    </span>
  );
}
