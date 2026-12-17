import { PlayIcon } from '@/components/icons/Transport';
import { PrefetchLink } from '@/components/PrefetchLink';
import { Artwork } from '@/components/music/Artwork';
import { playTrack } from '@/components/music/play';
import type { Track } from '@/data/music/types';
import { sizedArtwork } from '@/lib/artwork';

/**
 * The top of Home: the one thing worth resuming, set against its own cover.
 *
 * An ordinary block in the page, not a pinned banner, so it scrolls away and
 * leaves the shelves the screen once you start browsing. One primary action,
 * and a quiet link for anyone who would rather go somewhere else. The panel is
 * tinted by a blurred copy of the track's real artwork, because a gradient
 * placeholder reads as a missing image the day it ships.
 */
export function HomeHero({ track, eyebrow, subtitle }: { track: Track; eyebrow: string; subtitle?: string | null }) {
  const artists = track.artists.map((artist) => artist.name).filter(Boolean).join(', ');
  const line = [artists, track.album?.name].filter(Boolean).join(' \u00b7 ') || subtitle || '';
  return (
    <section className="mx-(--body-gutter) mt-6" aria-label="Resume">
      <div className="relative isolate overflow-hidden rounded-3xl bg-thin-material artwork-stroke">
        {track.thumbnail && (
          <img
            src={sizedArtwork(track.thumbnail, 1400)}
            alt=""
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 size-full scale-150 object-cover opacity-20 blur-3xl"
          />
        )}
        <div className="relative flex items-center gap-10 p-8 max-sm:gap-5 max-sm:p-5">
          <div className="min-w-0 flex-1">
            <p className="type-caption-emphasized text-secondary">{eyebrow}</p>
            <h2 className="mt-2 line-clamp-2 type-large-title-emphasized text-primary">{track.title}</h2>
            {line && <p className="mt-1 truncate type-callout text-secondary">{line}</p>}
            <div className="mt-6 flex flex-wrap items-center gap-x-5 gap-y-3">
              <button
                type="button"
                onClick={() => playTrack(track)}
                className="flex items-center gap-2 rounded-pill bg-key-bg px-5 py-2 type-callout-emphasized text-white hover:brightness-[1.08]"
              >
                <PlayIcon size={14} />
                Resume
              </button>
              <PrefetchLink to="/library" className="type-callout text-secondary hover:text-primary">
                or browse your library
              </PrefetchLink>
            </div>
          </div>
          {/* The frame is w-full by design, so the cover is boxed rather than sized. */}
          <div className="hidden w-[200px] shrink-0 sm:block">
            <Artwork src={track.thumbnail} displayWidth={200} radius={14} eager className="shadow-2xl" />
          </div>
        </div>
      </div>
    </section>
  );
}
