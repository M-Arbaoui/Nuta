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
      className="relative isolate -mt-(--desktop-top-bar-height) overflow-hidden max-sm:-mt-(--mobile-top-bar-height)"
      aria-label="Trending now"
      onMouseEnter={() => setHovering(true)}
      onMouseLeave={() => setHovering(false)}
    >
      {set.items.map((track, i) => (
        <img
          key={track.videoId}
          src={track.thumbnail ? sizedArtwork(track.thumbnail, 1600) : undefined}
          alt=""
          aria-hidden="true"
          className={`pointer-events-none absolute inset-0 size-full object-cover transition-opacity duration-700 ${
            i === active ? 'opacity-40' : 'opacity-0'
          }`}
        />
      ))}
      <div aria-hidden="true" className="absolute inset-0 bg-[linear-gradient(90deg,rgba(8,8,16,0.94)_0%,rgba(8,8,16,0.72)_46%,rgba(8,8,16,0.35)_100%)]" />
      <div aria-hidden="true" className="absolute inset-0 bg-[linear-gradient(0deg,var(--pageBG)_0%,transparent_38%)]" />

      <div className="relative flex h-[560px] items-end gap-12 px-(--body-gutter) pb-16 max-sm:h-auto max-sm:min-h-[320px] max-sm:flex-col max-sm:items-start max-sm:justify-end max-sm:gap-6 max-sm:pt-[calc(var(--mobile-top-bar-height)+20px)] max-sm:pb-8">
        <div className="min-w-0 flex-1 pt-(--desktop-top-bar-height) max-sm:pt-0">
          <p className="type-subhead-emphasized tracking-[0.22em] text-key uppercase">Trending now</p>
          <div className="relative mt-4">
            {set.items.map((track, i) => (
              <div
                key={track.videoId}
                aria-hidden={i !== active}
                className={`transition-opacity duration-700 ${i === active ? 'opacity-100' : 'pointer-events-none absolute inset-0 opacity-0'}`}
              >
                <h2 className="line-clamp-2 type-[700_56px/62px] text-primary max-sm:type-[700_32px/36px]">{track.title}</h2>
                <p className="mt-3 truncate type-title-3 text-secondary">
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
              className="flex items-center gap-2 rounded-pill bg-key-bg px-7 py-3 type-body-emphasized text-white hover:brightness-[1.08]"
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
            <PrefetchLink to="/library" className="type-callout text-white/70 hover:text-white">
              or browse your library
            </PrefetchLink>
          </div>
        </div>
        <div className="w-[300px] shrink-0 max-sm:hidden">
          <Artwork src={slide.thumbnail} displayWidth={300} radius={20} eager className="shadow-2xl" />
        </div>
      </div>
    </section>
  );
}
