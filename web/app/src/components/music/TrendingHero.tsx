import { ChevronLeft, ChevronRight } from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { PrefetchLink } from '@/components/PrefetchLink';
import { PlayIcon } from '@/components/icons/Transport';
import { Artwork } from '@/components/music/Artwork';
import { playTrack } from '@/components/music/play';
import { pickTrending, trendingPool } from '@/components/music/trending';
import type { Shelf } from '@/data/music/types';
import { useReducedMotion } from '@/data/spotify/canvas';
import { sizedArtwork } from '@/lib/artwork';
import { usePlayer } from '@/state/player';

/** Long enough to read a title and an artist without feeling stuck. */
const SLIDE_MS = 8_000;

/**
 * The top of Home: a small catalogue that turns itself over.
 *
 * It is not "what you were playing" — the player bar already says that — but a
 * set of trending tracks drawn from a wider pool, shuffled per open, skipping
 * anything this user has seen recently, and starting on a different slide each
 * time. It fades to the next every eight seconds, stops while the pointer is
 * over it, and under Reduce Motion it never advances on its own: the arrows are
 * the only way through.
 */
export function TrendingHero({ shelves }: { shelves: Shelf[] }) {
  const reduceMotion = useReducedMotion();
  const nowPlayingId = usePlayer((state) => state.nowPlaying?.videoId ?? null);
  const pool = useMemo(() => trendingPool(shelves, nowPlayingId), [shelves, nowPlayingId]);
  // One set per pool: the shuffle must not re-run on every render.
  const set = useMemo(() => pickTrending(pool), [pool]);
  // The first render can land before the feed does (empty pool, start 0), so the
  // set's own starting slide is applied when a real set arrives.
  const [index, setIndex] = useState(0);
  useEffect(() => {
    setIndex(set.start);
  }, [set]);
  const [hovering, setHovering] = useState(false);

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

  if (count === 0) return null;
  const active = Math.min(index, count - 1);
  const slide = set.items[active]!;

  return (
    <section
      className="mx-(--body-gutter) mt-7"
      aria-label="Trending now"
      onMouseEnter={() => setHovering(true)}
      onMouseLeave={() => setHovering(false)}
    >
      <div className="relative isolate overflow-hidden rounded-3xl bg-thin-material artwork-stroke">
        {set.items.map((track, i) => (
          <img
            key={track.videoId}
            src={track.thumbnail ? sizedArtwork(track.thumbnail, 1400) : undefined}
            alt=""
            aria-hidden="true"
            className={`pointer-events-none absolute inset-0 size-full scale-150 object-cover blur-3xl transition-opacity duration-700 ${
              i === active ? 'opacity-20' : 'opacity-0'
            }`}
          />
        ))}
        {/* The card's own light: a wash of the accent behind the copy, so the
            feature reads as a panel rather than as a darker patch of page. */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 bg-[radial-gradient(130%_150%_at_10%_12%,rgba(var(--keyColor-rgb),0.34),transparent_62%)]"
        />
        <div className="relative flex min-h-[300px] items-center gap-12 p-10 max-sm:min-h-0 max-sm:gap-5 max-sm:p-6 sm:min-h-[340px]">
          <div className="min-w-0 flex-1">
            <p className="type-subhead-emphasized tracking-[0.16em] text-key uppercase">Trending now</p>
            <div className="relative mt-3">
              {set.items.map((track, i) => (
                <div
                  key={track.videoId}
                  aria-hidden={i !== active}
                  className={`transition-opacity duration-700 ${i === active ? 'opacity-100' : 'pointer-events-none absolute inset-0 opacity-0'}`}
                >
                  <h2 className="line-clamp-2 type-large-title-emphasized text-primary">{track.title}</h2>
                  <p className="mt-2 truncate type-body text-secondary">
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
                className="flex items-center gap-2 rounded-pill bg-key-bg px-6 py-2.5 type-callout-emphasized text-white hover:brightness-[1.08]"
              >
                <PlayIcon size={14} />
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
                    className={`h-[7px] rounded-full transition-all ${i === active ? 'w-[22px] bg-key-bg' : 'w-[7px] bg-quaternary hover:bg-tertiary'}`}
                  />
                ))}
              </div>
              <button
                type="button"
                onClick={() => step(-1)}
                aria-label="Previous"
                className="grid size-8 place-items-center rounded-full border border-divider text-secondary hover:text-primary"
              >
                <ChevronLeft size={16} />
              </button>
              <button
                type="button"
                onClick={() => step(1)}
                aria-label="Next"
                className="grid size-8 place-items-center rounded-full border border-divider text-secondary hover:text-primary"
              >
                <ChevronRight size={16} />
              </button>
              <PrefetchLink to="/library" className="type-callout text-secondary hover:text-primary">
                or browse your library
              </PrefetchLink>
            </div>
          </div>
          <div className="hidden w-[240px] shrink-0 sm:block lg:w-[280px]">
            <Artwork src={slide.thumbnail} displayWidth={280} radius={18} eager className="shadow-2xl" />
          </div>
        </div>
      </div>
    </section>
  );
}
