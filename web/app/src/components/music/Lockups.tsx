import { PrefetchLink } from '@/components/PrefetchLink';
import { PlayIcon } from '@/components/icons/Transport';
import type { MusicItem } from '@/data/music/types';
import { Artwork } from './Artwork';
import { ExplicitBadge } from './ExplicitBadge';
import { artistHref, hrefFor } from './links';
import { playTrack, toTrack } from './play';
import { TrackMenu } from './TrackMenu';

const isPlayable = (item: MusicItem) => item.kind === 'song' || item.kind === 'video';

/* Lockups (report §2). */
const lockup =
  'group/lockup flex min-w-0 flex-col transition-transform duration-200 ease-out hover:-translate-y-1 active:translate-y-0 active:scale-[0.995] motion-reduce:transform-none motion-reduce:transition-none';
const caption = 'mt-2 flex min-w-0 flex-col gap-px';
const title = 'flex min-w-0 items-center type-callout [&>:first-child]:truncate';
const subtitle = 'truncate type-callout text-secondary';
const overlayLink = 'absolute inset-0 z-1 rounded-[inherit]';

/** Artist names as links where YouTube links them, else the given subtitle. */
function Byline({ item }: { item: MusicItem }) {
  const linked = item.artists.some((a) => a.id);
  if (!linked || item.kind === 'album' || item.kind === 'playlist') return <>{item.subtitle}</>;
  return (
    <>
      {item.artists.map((artist, i) => {
        const href = artistHref(artist.id);
        return (
          <span key={`${artist.name}-${i}`}>
            {i > 0 && ', '}
            {href ? (
              <PrefetchLink to={href} className="hover:underline">
                {artist.name}
              </PrefetchLink>
            ) : (
              artist.name
            )}
          </span>
        );
      })}
    </>
  );
}

function PlayPlatter({ item }: { item: MusicItem }) {
  return (
    <button
      className="pointer-events-auto absolute bottom-2.5 left-2.5 z-2 grid size-[30px] place-items-center rounded-full bg-thin-material text-white opacity-0 transition-[opacity,transform] duration-200 ease-out [backdrop-filter:saturate(180%)_blur(60px)] group-hover/lockup:scale-110 group-hover/lockup:opacity-100 group-focus-visible/art:opacity-100 group-active/lockup:opacity-100 [@media(hover:none)]:opacity-100 hover:bg-key-bg motion-reduce:transition-none"
      aria-label={`Play ${item.title}`}
      onClick={(e) => {
        e.preventDefault();
        e.stopPropagation();
        playTrack(item);
      }}
    >
      <PlayIcon size={16} />
    </button>
  );
}

/** The artwork with its hover scrim, linking to the item or playing it. */
function LockupArtwork({ item, width, aspect }: { item: MusicItem; width: number; aspect: number }) {
  const href = hrefFor(item);
  return (
    <div className="group/art relative rounded-artwork-md transition-transform duration-300 ease-out group-hover/lockup:scale-[1.04] group-active/lockup:scale-[1.02] motion-reduce:transform-none motion-reduce:transition-none">
      {/* The shadow the card gains on hover: opacity only, so the lift costs no paint. */}
      <span
        aria-hidden="true"
        className="pointer-events-none absolute -inset-1 rounded-[inherit] opacity-0 transition-opacity duration-300 ease-out group-hover/lockup:opacity-100 [box-shadow:0_18px_40px_-12px_rgba(0,0,0,0.6)]"
      />
      <Artwork src={item.thumbnail} displayWidth={width} aspect={aspect} radius="var(--radius-artwork-medium)" />
      {/* The cover is the play target (his call: tapping it starts the song);
          the rest of the card, the title above all, still opens the album. */}
      {isPlayable(item) ? (
        <button type="button" className={overlayLink} aria-label={`Play ${item.title}`} onClick={() => playTrack(item)} />
      ) : href ? (
        <PrefetchLink to={href} className={overlayLink} aria-label={item.title} />
      ) : null}
      {/* Hover scrim and platter (report §2: --lockupHoverBGColor, opacity .1s ease-in). */}
      <div className="pointer-events-none absolute inset-0 z-2 rounded-[inherit] bg-lockup-hover opacity-0 transition-opacity duration-100 ease-in group-focus-visible/art:opacity-100 group-hover/lockup:opacity-100 group-active/lockup:opacity-100" />
      {isPlayable(item) && <PlayPlatter item={item} />}
      {/* The track menu (report §14) for playable items: top-right, the
          platter's counterpart in the same glass, revealed with the scrim
          and held visible while its menu is open. */}
      {isPlayable(item) && (
        <TrackMenu
          track={toTrack(item)}
          className="absolute top-2 right-2 z-3 grid size-7 place-items-center rounded-full bg-thin-material text-white opacity-0 transition-opacity duration-100 ease-in [backdrop-filter:saturate(180%)_blur(60px)] group-hover/art:opacity-100 focus-visible:opacity-100 hover:bg-key-bg data-open:opacity-100"
        />
      )}
    </div>
  );
}

/** Square lockup (report §2): artwork, hover scrim with play platter, title and subtitle. */
export function SquareLockup({ item, width = 220 }: { item: MusicItem; width?: number }) {
  const href = hrefFor(item);
  return (
    <div className={lockup}>
      <LockupArtwork item={item} width={width} aspect={1} />
      <div className={caption}>
        <div className={title}>
          {href ? (
            <PrefetchLink to={href} className="hover:underline">
              {item.title}
            </PrefetchLink>
          ) : (
            <span>{item.title}</span>
          )}
          {item.explicit && <ExplicitBadge />}
        </div>
        <div className={subtitle}>
          <Byline item={item} />
        </div>
      </div>
    </div>
  );
}

/** 16:9 video lockup (report §2, type C). */
export function VideoLockup({ item, width = 300 }: { item: MusicItem; width?: number }) {
  return (
    <div className={lockup}>
      <LockupArtwork item={item} width={width} aspect={16 / 9} />
      <div className={caption}>
        <div className={title}>
          <span>{item.title}</span>
          {item.explicit && <ExplicitBadge />}
        </div>
        <div className={subtitle}>{item.subtitle}</div>
      </div>
    </div>
  );
}

/** Circular artist lockup (report §2, type H). */
export function CircleLockup({ item, width = 160 }: { item: MusicItem; width?: number }) {
  return (
    <PrefetchLink to={hrefFor(item) ?? '#'} className="group/circle flex min-w-0 flex-col items-center gap-2.5">
      <Artwork src={item.thumbnail} displayWidth={width} radius="50%" />
      <span className="max-w-full truncate text-center type-body group-hover/circle:underline">{item.title}</span>
    </PrefetchLink>
  );
}

/** A song row inside a shelf (report §2, track lockup): 40px art, title, byline. */
export function TrackLockup({ item, onPlay, large = false }: { item: MusicItem; onPlay?: () => void; large?: boolean }) {
  const play = onPlay ?? (() => playTrack(item));
  return (
    // 52px art column (40 + 12 gap), content, menu; 55px tall. Large: 56px art, 68px tall.
    <div
      className={`group/track grid items-center gap-x-3 py-[7.5px] pr-3.5 pl-0 ${large ? 'h-[68px] grid-cols-[56px_minmax(0,1fr)_auto] gap-x-4' : 'h-[55px] grid-cols-[40px_minmax(0,1fr)_auto]'}`}
    >
      <button className={`group/art relative rounded-artwork-sm ${large ? 'w-14' : 'w-10'}`} aria-label={`Play ${item.title}`} onClick={play}>
        <Artwork src={item.thumbnail} displayWidth={large ? 56 : 40} radius="var(--radius-artwork-small)" />
        <span
          className="absolute inset-0 grid place-items-center rounded-[inherit] bg-lockup-hover text-white opacity-0 transition-opacity duration-100 ease-in group-hover/track:opacity-100 group-focus-visible/art:opacity-100"
          aria-hidden="true"
        >
          <PlayIcon size={16} />
        </span>
      </button>
      <div className="flex min-w-0 flex-col gap-px px-1">
        <div className={`flex min-w-0 items-center ${large ? 'type-body-emphasized' : 'type-body'}`}>
          <button className="min-w-0 truncate text-left" onClick={play}>
            {item.title}
          </button>
          {item.explicit && <ExplicitBadge />}
        </div>
        <div className="truncate type-callout text-secondary">
          <Byline item={item} />
        </div>
      </div>
      {/* The track row's ⋯ (report §14), at the card's end: revealed on hover
          or focus, and held visible while its menu is open. The space is
          always reserved so the title doesn't jump when it appears. */}
      {isPlayable(item) && (
        <TrackMenu
          track={toTrack(item)}
          className="grid size-7 place-items-center rounded-full text-key opacity-0 transition-opacity duration-100 ease-in group-hover/track:opacity-100 focus-visible:opacity-100 hover:bg-quinary data-open:opacity-100"
        />
      )}
    </div>
  );
}
