import { useEffect, useRef } from 'react';
import { Greeting } from '@/components/Greeting';
import { Artwork } from '@/components/music/Artwork';
import { playList } from '@/components/music/play';
import { Shelves, ShelfView, TrackShelf } from '@/components/music/ShelfView';
import { SpotifyShelf } from '@/components/music/SpotifyShelf';
import { LoadError, LoadMoreError, NeedsExtension } from '@/components/music/States';
import { PlayIcon } from '@/components/icons/Transport';
import { useHome, useLibrary, useYouTubeReady } from '@/data/music/queries';
import type { Shelf, Track } from '@/data/music/types';
import { HomeSkeleton } from '@/skeletons/PageSkeletons';
import { ShelfSkeleton } from '@/skeletons/ShelfSkeleton';

const RECENT_TITLE = 'Recently Played';
const RECENT_LIMIT = 20;
const RECENT_SOURCE = { title: RECENT_TITLE, type: 'home' as const };

/**
 * The account's listening history, newest first, one row per song
 * (YtMusicRepository.recentlyPlayed): the first 20, signed in only. The same
 * query as Library's Recently Played, so either page warms the other.
 */
function useRecentlyPlayed(): Track[] {
  const history = useLibrary('recent');
  const first = history.data?.pages[0]?.data.tracks ?? [];
  const seen = new Set<string>();
  return first.filter((t) => !seen.has(t.videoId) && seen.add(t.videoId)).slice(0, RECENT_LIMIT);
}

/**
 * The wide card under the greeting: the last song played, over its own
 * blurred artwork, with Resume picking the history back up from the top.
 */
function ContinueListening({ tracks }: { tracks: Track[] }) {
  const track = tracks[0];
  if (!track) return null;
  const artists = track.artists.map((a) => a.name).join(', ');
  return (
    <section className="mx-(--body-gutter) mt-6" aria-label="Continue listening">
      <div className="relative overflow-hidden rounded-[12px]">
        {track.thumbnail && (
          <img
            className="absolute inset-0 size-full scale-150 object-cover opacity-60 blur-2xl"
            src={track.thumbnail}
            alt=""
            referrerPolicy="no-referrer"
            loading="lazy"
            decoding="async"
            draggable={false}
            aria-hidden="true"
          />
        )}
        <div
          className="absolute inset-0"
          style={{
            background:
              'linear-gradient(90deg, color-mix(in srgb, var(--pageBG) 92%, transparent) 15%, color-mix(in srgb, var(--pageBG) 55%, transparent) 60%, color-mix(in srgb, var(--pageBG) 30%, transparent))',
          }}
          aria-hidden="true"
        />
        <div className="relative flex items-center gap-5 p-5">
          <div className="w-24 flex-none sm:w-28">
            <Artwork src={track.thumbnail} displayWidth={112} radius="var(--radius-artwork-medium)" eager />
          </div>
          <div className="min-w-0 flex-1">
            <p className="type-callout-emphasized tracking-[0.08em] text-secondary uppercase">Continue listening</p>
            <h2 className="mt-1 truncate type-title-1-emphasized">{track.title}</h2>
            <p className="mt-0.5 truncate type-body-reduced text-secondary">{artists || track.album?.name || ''}</p>
            <button
              className="mt-3 inline-flex items-center gap-1.5 rounded-pill bg-key px-4 py-1.5 type-body-emphasized text-white hover:brightness-[1.12]"
              onClick={() => playList(tracks, 0, { source: RECENT_SOURCE })}
            >
              <PlayIcon size={16} />
              Resume
            </button>
          </div>
        </div>
      </div>
    </section>
  );
}

interface TimePick {
  /** Hour of the day this pick starts and ends, [from, to). */
  from: number;
  to: number;
  /** Shelf titles (lowercased) that suit this part of the day. */
  words: string[];
  note: string;
}

/**
 * Mix by the time of day, tied to the greeting: the home feed's own shelf
 * that fits the moment (calmer in the morning, chill at night), pinned right
 * under the banner instead of down the page. Nothing is invented; when no
 * shelf fits, nothing is pinned.
 */
const TIME_PICKS: TimePick[] = [
  { from: 5, to: 12, words: ['energy', 'wake', 'morning', 'upbeat', 'workout'], note: 'Picked for your morning' },
  { from: 12, to: 18, words: ['discover', 'chart', 'new music', 'top hits', 'release'], note: 'Picked for your afternoon' },
  { from: 18, to: 24, words: ['chill', 'relax', 'evening', 'unwind', 'mellow', 'acoustic'], note: 'Picked for your evening' },
  { from: 0, to: 5, words: ['night', 'sleep', 'calm', 'lofi', 'lo-fi', 'chill'], note: 'Picked for late night' },
];

function timePick(shelves: Shelf[], now: Date): { shelf: Shelf; note: string } | null {
  const pick = TIME_PICKS.find((p) => now.getHours() >= p.from && now.getHours() < p.to);
  if (!pick) return null;
  const shelf = shelves.find((s) => pick.words.some((w) => s.title.toLowerCase().includes(w)));
  return shelf ? { shelf, note: pick.note } : null;
}

/** YouTube Music's home feed, as a clean Spotify-style Home: greeting, the wide
 *  Continue listening card, the moment's own mix, the feed's shelves, the
 *  Spotify playlists, and the listening history. */
export default function HomePage() {
  const { missing } = useYouTubeReady();
  const home = useHome();
  const recent = useRecentlyPlayed();
  const sentinel = useRef<HTMLDivElement>(null);

  // Loads the next shelves before the bottom comes into view; after a failed
  // page it waits for Try Again rather than retrying on every scroll.
  useEffect(() => {
    const el = sentinel.current;
    if (!el || !home.hasNextPage || home.isFetchNextPageError) return;
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry?.isIntersecting && !home.isFetchingNextPage) void home.fetchNextPage();
      },
      { root: document.getElementById('scrollable-page'), rootMargin: '600px' },
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, [home.hasNextPage, home.isFetchingNextPage, home.isFetchNextPageError, home.fetchNextPage]);

  if (missing) {
    return (
      <>
        <Greeting />
        <NeedsExtension />
      </>
    );
  }
  // Only a failed first page replaces the feed; a later one is shown under it.
  if (home.isError && !home.data) {
    return (
      <>
        <Greeting />
        <LoadError error={home.error} onRetry={() => void home.refetch()} />
      </>
    );
  }
  if (!home.data) return <HomeSkeleton />;

  // YouTube's feed can carry its own, older Recently Played; the history wins, as on the phone.
  const feed = home.data.pages
    .flatMap((page) => page.data)
    .filter((shelf) => !(recent.length > 0 && shelf.title.trim().toLowerCase() === RECENT_TITLE.toLowerCase()));
  const pick = timePick(feed, new Date());
  const shelves = pick ? feed.filter((shelf) => shelf !== pick.shelf) : feed;

  return (
    <>
      <Greeting />
      {recent.length > 0 && <ContinueListening tracks={recent} />}
      {pick && (
        <div>
          <p className="mx-(--body-gutter) pt-9 type-callout text-secondary">{pick.note}</p>
          <div className="[&>section]:pt-1.5">
            <ShelfView shelf={pick.shelf} />
          </div>
        </div>
      )}
      <Shelves shelves={shelves} />
      <SpotifyShelf />
      {recent.length > 0 && <TrackShelf title={RECENT_TITLE} to="/library/recent" tracks={recent} source={RECENT_SOURCE} />}
      <div ref={sentinel} />
      {home.isFetchingNextPage && <ShelfSkeleton kind="square" />}
      {home.isFetchNextPageError && <LoadMoreError onRetry={() => void home.fetchNextPage()} />}
    </>
  );
}
