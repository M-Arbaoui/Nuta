import { ChevronLeft, ChevronRight } from 'lucide-react';
import { useCallback, useEffect, useMemo, useRef, useState, type CSSProperties } from 'react';
import { PrefetchLink } from '@/components/PrefetchLink';
import { NutaN } from '@/components/icons/LogoMark';
import { PlayIcon } from '@/components/icons/Transport';
import { Artwork } from '@/components/music/Artwork';
import { playTrack } from '@/components/music/play';
import { pickTrending, trendingPool, type TrendingSet } from '@/components/music/trending';
import type { Shelf } from '@/data/music/types';
import { useReducedMotion } from '@/data/spotify/canvas';
import { usePlayer } from '@/state/player';
import '../../styles/hero-c1.css';

/** Long enough to read a title and an artist without feeling stuck. */
const SLIDE_MS = 8_000;

/** Deterministic scatter for the dust: same field on every open, no random per render. */
type DotStyle = CSSProperties & Record<`--${string}`, string | number>;

function dust(count: number, seed: number, size: [number, number], dur: [number, number], op: [number, number, number]): DotStyle[] {
  const rnd = (n: number) => {
    const v = Math.sin(seed * 97.13 + n * 311.7) * 43758.5453;
    return v - Math.floor(v);
  };
  return Array.from({ length: count }, (_, i) => {
    const px = size[0] + rnd(i + 1) * (size[1] - size[0]);
    return {
      left: `${(2 + rnd(i + 2) * 90).toFixed(2)}%`,
      top: `${(6 + rnd(i + 3) * 84).toFixed(2)}%`,
      width: `${px.toFixed(1)}px`,
      height: `${px.toFixed(1)}px`,
      '--d': `${(dur[0] + rnd(i + 4) * (dur[1] - dur[0])).toFixed(1)}s`,
      '--delay': `${(rnd(i + 5) * 8).toFixed(1)}s`,
      '--dx': `${((rnd(i + 6) - 0.5) * 90).toFixed(0)}px`,
      '--dy': `${(-20 - rnd(i + 7) * 110).toFixed(0)}px`,
      '--o0': op[0] + rnd(i + 8) * (op[1] - op[0]),
      '--o1': op[1] + rnd(i + 9) * (op[2] - op[1]),
    } as DotStyle;
  });
}

/** At rest: few, small, faint. */
const DUST_CALM = dust(16, 3, [2, 4], [22, 34], [0.1, 0.2, 0.3]);
/** While something plays: more of them, bigger, brighter, quicker. */
const DUST_LIVE = dust(22, 11, [2.5, 5.5], [5, 9], [0.25, 0.5, 0.85]);

/**
 * The top of Home: a small catalogue that turns itself over.
 *
 * It is not "what you were playing" — the player bar already says that — but a
 * set of trending tracks drawn from a wider pool, shuffled per open, skipping
 * anything this user has seen recently, and starting on a different slide each
 * time. It fades to the next every eight seconds, stops while the pointer is
 * over it, and under Reduce Motion it never advances on its own: the arrows are
 * the only way through.
 *
 * The panel is a card inside the page gutters, not a full-bleed band: the
 * greeting row owns the top of the page and the hero starts under it. Inside,
 * the field behind the covers keeps moving (hero-c1.css) and the covers stand
 * on one baseline, the active one in front.
 */
export function TrendingHero({ shelves }: { shelves: Shelf[] }) {
  const reduceMotion = useReducedMotion();
  const nowPlayingId = usePlayer((state) => state.nowPlaying?.videoId ?? null);
  const pool = useMemo(() => trendingPool(shelves, nowPlayingId), [shelves]);
  /*
   * One set for the life of the page: drawn once the feed has tracks, then left
   * alone. Pressing Play changes now-playing, and the feed itself changes on
   * that first play too (the Recently played shelf drops out once history
   * exists); either one used to re-run the shuffle and swap the hero's covers
   * and title under the user's finger. A new open still gets a new set, because
   * the component remounts.
   */
  const setRef = useRef<TrendingSet | null>(null);
  const set = useMemo(() => {
    if (setRef.current) return setRef.current;
    const next = pickTrending(pool);
    if (next.items.length > 0) setRef.current = next;
    return next;
  }, [pool]);
  // The first render can land before the feed does (empty pool, start 0), so the
  // set's own starting slide is applied when a real set arrives - and only then:
  // keyed on the set's contents, so a re-render never re-seats the slide.
  const setKey = set.items.map((track) => track.videoId).join(',');
  const [index, setIndex] = useState(0);
  useEffect(() => {
    setIndex(set.start);
  }, [setKey]);
  const [hovering, setHovering] = useState(false);
  // The field holds still while the page is in a background tab.
  const [hidden, setHidden] = useState(false);
  useEffect(() => {
    const sync = () => setHidden(document.visibilityState === 'hidden');
    document.addEventListener('visibilitychange', sync);
    sync();
    return () => document.removeEventListener('visibilitychange', sync);
  }, []);

  // The field reacts to playback: the dust comes alive while a track plays.
  const playing = usePlayer((state) => state.status === 'playing');

  const count = set.items.length;
  const step = useCallback(
    (delta: number) => setIndex((current) => (count === 0 ? 0 : (current + delta + count) % count)),
    [count],
  );

  useEffect(() => {
    if (reduceMotion || hovering || count < 2) return;
    const timer = setInterval(() => setIndex((current) => (current + 1) % count), SLIDE_MS);
    return () => clearInterval(timer);
  }, [reduceMotion, hovering, count]);

  const active = Math.min(index, count - 1);

  // The four covers on the baseline: the active slide in front (c1-d3) and the
  // next ones behind it, drawn back to front so the front one paints last.
  const deck = useMemo(() => {
    const depth = [0, 1, 2, 3].filter((k) => k < count);
    return depth
      .map((k) => ({ track: set.items[(active + k) % count]!, cls: `c1-d${3 - k}` }))
      .reverse();
  }, [set, active, count]);

  // A slide change cross-fades: the outgoing covers stay for the length of the
  // fade underneath the incoming ones, so the artwork never hard-cuts.
  const deckRef = useRef(deck);
  const [outgoing, setOutgoing] = useState<typeof deck | null>(null);
  // The finger-down state is driven from the pointer, not :active, so the card
  // comes forward the moment a finger lands and on touch hardware where the
  // browser is slow to grant :active.
  const [pressed, setPressed] = useState<string | null>(null);
  useEffect(() => {
    if (deckRef.current === deck) return;
    setOutgoing(deckRef.current);
    deckRef.current = deck;
    const timer = setTimeout(() => setOutgoing(null), 480);
    return () => clearTimeout(timer);
  }, [deck]);

  if (count === 0) return null;
  const slide = set.items[active]!;

  return (
    <section
      className="c1-panel mx-(--body-gutter) mt-7"
      aria-label="Trending now"
      data-paused={hidden ? '1' : undefined}
      data-playing={playing ? '1' : undefined}
      onMouseEnter={() => setHovering(true)}
      onMouseLeave={() => setHovering(false)}
    >
      <div className="c1-field" aria-hidden="true">
        <span className="c1-bloom c1-bloom-v" />
        <span className="c1-bloom c1-bloom-c" />
        <span className="c1-bloom c1-bloom-m" />
        <span className="c1-grain" />
        <span className="c1-sweep" />
        <span className="c1-dust c1-dust-calm">
          {DUST_CALM.map((style, i) => (
            <i key={i} style={style} />
          ))}
        </span>
        <span className="c1-dust c1-dust-live">
          {DUST_LIVE.map((style, i) => (
            <i key={i} style={style} />
          ))}
        </span>
        <NutaN size={430} className="c1-wm" />
      </div>

      <div className="c1-copy">
        <p className="c1-chip">
          <i aria-hidden="true" />
          Trending now
        </p>
        <div className="relative mt-4">
          {set.items.map((track, i) => (
            <div
              key={track.videoId}
              aria-hidden={i !== active}
              className={`transition-opacity duration-700 ${i === active ? 'opacity-100' : 'pointer-events-none absolute inset-0 opacity-0'}`}
            >
              <h2 className="line-clamp-2 type-[700_56px/62px] text-white max-sm:type-[700_32px/36px]">{track.title}</h2>
              <p className="mt-3 truncate type-title-3 text-white/70">
                {[track.artists.map((artist) => artist.name).filter(Boolean).join(', '), track.album?.name]
                  .filter(Boolean)
                  .join(' \u00b7 ')}
              </p>
            </div>
          ))}
        </div>
        <div className="mt-8 flex flex-wrap items-center gap-x-4 gap-y-3">
          <button
            type="button"
            onClick={() => playTrack(slide)}
            className="flex items-center gap-2 rounded-pill bg-white px-7 py-3 type-body-emphasized text-[#180f2c] hover:brightness-95"
          >
            <PlayIcon size={15} />
            Play
          </button>
          <div className="flex items-center gap-1.5" role="tablist" aria-label="Trending slides">
            {set.items.map((track, i) => (
              <button
                key={track.videoId}
                type="button"
                role="tab"
                aria-selected={i === active}
                aria-label={track.title}
                onClick={() => setIndex(i)}
                className={`h-[7px] rounded-full transition-all ${i === active ? 'w-[24px] bg-white' : 'w-[7px] bg-white/40 hover:bg-white/70'}`}
              />
            ))}
          </div>
          {/* One unit: the two arrows never break across lines, so the pair
              stays together and the link takes the line under it. */}
          <div className="flex items-center gap-4">
            <button
              type="button"
              onClick={() => step(-1)}
              aria-label="Previous"
              className="grid size-9 place-items-center rounded-full border border-white/30 text-white/80 hover:text-white"
            >
              <ChevronLeft size={16} />
            </button>
            <button
              type="button"
              onClick={() => step(1)}
              aria-label="Next"
              className="grid size-9 place-items-center rounded-full border border-white/30 text-white/80 hover:text-white"
            >
              <ChevronRight size={16} />
            </button>
          </div>
          {/* Its own line: in the copy column the link sat right against the
              arrows, and it reads better under them at every width. */}
          <div className="w-full pt-4">
            <PrefetchLink to="/library" className="type-callout text-white/70 hover:text-white">
              or browse your library
            </PrefetchLink>
          </div>
        </div>
      </div>

      <div className="c1-art">
        <div className={`c1-deck${outgoing ? ' is-swapping' : ''}${pressed ? ' is-holding' : ''}`}>
          {outgoing?.map(({ track, cls }) => (
            <div key={`out-${track.videoId}`} className={`c1-cover ${cls} is-out`} aria-hidden="true">
              <span className="c1-cover-in">
                <Artwork src={track.thumbnail} displayWidth={212} radius={16} eager />
              </span>
            </div>
          ))}
          {deck.map(({ track, cls }) => (
            <button
              key={track.videoId}
              type="button"
              onClick={() => playTrack(track)}
              onPointerDown={(event) => setPressed(event.pointerType === 'mouse' ? null : track.videoId)}
              onPointerUp={() => setPressed(null)}
              onPointerCancel={() => setPressed(null)}
              onPointerLeave={() => setPressed(null)}
              aria-label={`Play ${track.title}`}
              className={`c1-cover ${cls}${outgoing ? ' is-in' : ''}${pressed === track.videoId ? ' is-pressed' : ''}`}
            >
              <span className="c1-cover-in">
                <Artwork src={track.thumbnail} displayWidth={212} radius={16} eager />
                <span className="c1-cover-play" aria-hidden="true">
                  <PlayIcon size={18} />
                </span>
              </span>
            </button>
          ))}
          <span className="c1-sheen" />
        </div>
      </div>
    </section>
  );
}
