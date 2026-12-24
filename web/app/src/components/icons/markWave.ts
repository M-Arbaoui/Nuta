import { useEffect, useRef, type RefObject } from 'react';

/**
 * The Nuta mark's wave.
 *
 * The mark itself never moves: no drift, no rotation, no scale. What moves are
 * the three strokes the N is drawn from - each ribbon drifts up and down on its
 * own phase, forty degrees apart, so the three read as one slow wave rather than
 * one stroke lagging behind another.
 *
 * The motion is a pure sine on a four-beat cycle with a sixteen-beat breath on
 * the amplitude. Speed is highest mid-travel and zero at every turning point, so
 * nothing ever snaps at the crest, and because the wave period divides the breath
 * the whole pattern repeats exactly: the loop has no seam. Only `transform` is
 * ever written, on the three stroke groups, once per frame.
 *
 * Phase is accumulated in beats, not recomputed from the clock, so a tempo that
 * changes mid-track slides the wave to the new speed instead of jumping: the
 * change is eased over a quarter second and the ribbons keep the phase they had.
 *
 * While a track plays it runs off the display clock. When playback stops the wave
 * keeps flowing and fades out over eight tenths of a second, then the inline
 * transforms are removed and the mark is exactly the shipped SVG again. Reduce
 * Motion never starts it, and a window that is hidden or unfocused holds the wave
 * where it is, the way the old orbit did.
 */

/** Each ribbon trails the one in front of it by this much of a cycle. */
const PHASE_DEG = 40;
/** Peak travel of a ribbon, in the mark's own units (its box is 240 wide, 195 tall). */
export const WAVE_AMPLITUDE = 9.5;
const CYCLE_BEATS = 4;
const BREATH_BEATS = 16;
/** The breath moves the amplitude between this fraction of the peak and the peak. */
const BREATH_LOW = 0.86;
const FADE_SEC = 0.8;
/** The tempo the wave runs at when nothing has measured the track. */
const DEFAULT_BPM = 120;
/** A frame longer than this is a stalled tab, not motion: never let it jump the wave. */
const MAX_STEP_SEC = 0.05;
/** How fast the wave slides to a new tempo, in units of the remaining difference per second. */
const TEMPO_GLIDE = 4;

const smoothstep = (u: number) => u * u * (3 - 2 * u);

/** The breath, between BREATH_LOW and 1. Sixteen beats of it make one seamless loop. */
function breathAtBeats(beats: number): number {
  const u = (2 * Math.PI * beats) / BREATH_BEATS;
  return BREATH_LOW + (1 - BREATH_LOW) * (0.5 + 0.5 * Math.sin(u)) * (0.92 + 0.08 * Math.sin(2 * u + 0.7));
}

/** Vertical offset of each ribbon at [beats] into the track, in mark units, back ribbon first. */
export function offsetsAtBeats(beats: number): number[] {
  const breath = breathAtBeats(beats);
  const phase = (PHASE_DEG * Math.PI) / 180;
  return [0, 1, 2].map(
    (i) => WAVE_AMPLITUDE * breath * Math.sin((2 * Math.PI * beats) / CYCLE_BEATS - i * phase),
  );
}

/** The breath at [tSec] of a track at [bpm]. */
export function waveBreath(tSec: number, bpm = DEFAULT_BPM): number {
  return breathAtBeats((tSec * bpm) / 60);
}

/** Vertical offset of each ribbon at [tSec], in mark units, back ribbon first. */
export function waveOffsets(tSec: number, bpm = DEFAULT_BPM): number[] {
  return offsetsAtBeats((tSec * bpm) / 60);
}

export interface MarkWave {
  setPlaying(playing: boolean): void;
  /** The track's tempo, when something knows it; null falls back to a calm 120. */
  setTempo(bpm: number | null): void;
  dispose(): void;
}

function prefersReducedMotion(): boolean {
  return typeof window !== 'undefined' && !!window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
}

/**
 * Wires the wave onto one rendered mark. The mark's SVG carries the three stroke
 * groups with their own translate offsets; their CSS transform has to carry that
 * offset too, because a CSS transform replaces the attribute rather than adding to it.
 */
export function attachMarkWave(svg: SVGSVGElement): MarkWave {
  // The three stroke groups: the ones that draw a path themselves. Matches both the
  // shipped asset (groups nested one level down) and the inline mark (groups direct).
  const groups = Array.from(svg.querySelectorAll('g')).filter((g) =>
    g.querySelector(':scope > path'),
  ) as SVGGElement[];
  const baseX = groups.map((g) => {
    const m = /translate\(\s*(-?[\d.]+)/.exec(g.getAttribute('transform') ?? '');
    return m ? Number(m[1]) : 0;
  });

  let bpm = DEFAULT_BPM;
  let targetBpm = DEFAULT_BPM;
  let playing = false;
  let fading = false;
  /** Phase in beats, accumulated so a tempo change never jumps the wave. */
  let beats = 0;
  let faded = 0;
  let last = 0;
  let raf = 0;
  let reduced = prefersReducedMotion();
  // A window that is hidden or not focused holds the wave where it is.
  let held = document.hidden || !document.hasFocus();
  const syncHeld = () => {
    held = document.hidden || !document.hasFocus();
  };

  const write = (offsets: number[], scale: number) => {
    for (let i = 0; i < groups.length; i += 1) {
      groups[i]!.style.transform = `translate(${baseX[i]}px, ${(offsets[i]! * scale).toFixed(3)}px)`;
    }
  };
  const clear = () => {
    for (const g of groups) g.style.transform = '';
  };

  const tick = (now: number) => {
    raf = 0;
    const dt = last === 0 ? 0 : Math.min(MAX_STEP_SEC, (now - last) / 1000);
    last = now;
    if (bpm !== targetBpm) {
      const glide = Math.min(1, dt * TEMPO_GLIDE);
      bpm += (targetBpm - bpm) * glide;
      if (Math.abs(targetBpm - bpm) < 0.05) bpm = targetBpm;
    }
    if (!held) beats += (dt * bpm) / 60;
    if (fading) {
      faded += dt;
      if (faded >= FADE_SEC) {
        clear();
        fading = false;
        last = 0;
        if (!playing) return;
      }
    }
    write(offsetsAtBeats(beats), fading ? 1 - smoothstep(faded / FADE_SEC) : 1);
    raf = requestAnimationFrame(tick);
  };

  const run = () => {
    if (raf !== 0 || reduced) return;
    last = 0;
    raf = requestAnimationFrame(tick);
  };
  const halt = () => {
    if (raf !== 0) cancelAnimationFrame(raf);
    raf = 0;
    last = 0;
  };

  const onMotionChange = () => {
    reduced = prefersReducedMotion();
    if (reduced) {
      halt();
      fading = false;
      clear();
    } else if (playing) {
      run();
    }
  };
  const query = window.matchMedia?.('(prefers-reduced-motion: reduce)');
  query?.addEventListener?.('change', onMotionChange);
  document.addEventListener('visibilitychange', syncHeld);
  window.addEventListener('blur', syncHeld);
  window.addEventListener('focus', syncHeld);

  if (reduced) clear();

  return {
    setPlaying(next: boolean) {
      if (next === playing) return;
      playing = next;
      if (reduced) return;
      if (next) {
        fading = false;
        faded = 0;
        run();
      } else {
        fading = true;
        faded = 0;
        run();
      }
    },
    setTempo(next: number | null) {
      const wanted = next && Number.isFinite(next) && next > 0 ? Math.min(200, Math.max(50, next)) : DEFAULT_BPM;
      if (wanted === targetBpm) return;
      targetBpm = wanted;
      if (playing && !reduced) run();
    },
    dispose() {
      halt();
      query?.removeEventListener?.('change', onMotionChange);
      document.removeEventListener('visibilitychange', syncHeld);
      window.removeEventListener('blur', syncHeld);
      window.removeEventListener('focus', syncHeld);
      clear();
    },
  };
}

/**
 * Attaches the wave to the mark's own <svg> element and keeps it in step with
 * playback and, when something has measured the track, with its tempo.
 */
export function useMarkWave(
  ref: RefObject<SVGSVGElement | null>,
  playing: boolean,
  bpm: number | null = null,
): void {
  const wave = useRef<MarkWave | null>(null);
  useEffect(() => {
    const svg = ref.current;
    if (!svg) return;
    const attached = attachMarkWave(svg);
    wave.current = attached;
    return () => {
      attached.dispose();
      wave.current = null;
    };
  }, [ref]);
  useEffect(() => {
    wave.current?.setPlaying(playing);
  }, [playing]);
  useEffect(() => {
    wave.current?.setTempo(bpm);
  }, [bpm]);
}
