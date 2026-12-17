import { useEffect, useRef, useState } from 'react';
import { Greeting } from '@/components/Greeting';
import { Artwork } from '@/components/music/Artwork';
import { playList, toTrack } from '@/components/music/play';
import { HomeHero } from '@/components/music/HomeHero';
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

const FILTERS = ['All', 'Music', 'Artists', 'Playlists'] as const;
type Filter = (typeof FILTERS)[number];

const hasKind = (shelf: Shelf, kinds: string[]) => shelf.items.some((i) => kinds.includes(i.kind));

/** What each chip keeps: visual filter over the feed's own shelves. */
function matchesFilter(shelf: Shelf, filter: Filter): boolean {
  if (filter === 'All') return true;
  if (filter === 'Artists') return shelf.layout === 'circle' || hasKind(shelf, ['artist']);
  if (filter === 'Playlists') return hasKind(shelf, ['playlist', 'album', 'spotify-playlist']);
  return shelf.layout !== 'circle' && hasKind(shelf, ['song', 'video']);
}

function Chips({ value, onChange }: { value: Filter; onChange: (f: Filter) => void }) {
  return (
    <div className="mx-(--body-gutter) flex gap-2 pt-5" role="tablist" aria-label="Filter home">
      {FILTERS.map((f) => (
        <button
          key={f}
          role="tab"
          aria-selected={value === f}
          onClick={() => onChange(f)}
          className={`rounded-pill px-3.5 py-1.5 type-callout-emphasized transition-colors ${
            value === f ? 'bg-key-bg text-white' : 'bg-quinary text-primary hover:bg-quaternary'
          }`}
        >
          {f}
        </button>
      ))}
    </div>
  );
}

const JUMP_LIMIT = 8;

/** Compact tiles for the last songs played, Spotify-style; any tile plays the history from there. */
function JumpBackIn({ tracks }: { tracks: Track[] }) {
  const items = tracks.slice(0, JUMP_LIMIT);
  if (items.length === 0) return null;
  return (
    <section className="pt-9" aria-label="Jump back in">
      <h2 className="mx-(--body-gutter) mb-3.5 type-title-2-emphasized">Jump back in</h2>
      <div className="mx-(--body-gutter) grid grid-cols-1 gap-2.5 sm:grid-cols-2 lg:grid-cols-3 min-[1260px]:grid-cols-4">
        {items.map((track, i) => (
          <button
            key={track.videoId}
            className="group/tile flex h-14 min-w-0 items-center gap-3 overflow-hidden rounded-[10px] bg-quinary pr-3 text-left transition-colors hover:bg-quaternary"
            onClick={() => playList(tracks, i, { source: RECENT_SOURCE })}
            aria-label={`Play ${track.title}`}
          >
            <div className="w-14 flex-none">
              <Artwork src={track.thumbnail} displayWidth={56} radius="0px" />
            </div>
            <span className="min-w-0 flex-1 truncate type-body-emphasized">{track.title}</span>
            <span className="grid size-8 flex-none place-items-center rounded-full bg-key-bg text-white opacity-0 transition-opacity group-hover/tile:opacity-100">
              <PlayIcon size={14} />
            </span>
          </button>
        ))}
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

/** YouTube Music's home feed, as a clean Spotify-style Home: greeting, chips,
 *  the moment's own mix, Jump back in, the feed's shelves, the
 *  Spotify playlists, and the listening history. */
export default function HomePage() {
  const { missing } = useYouTubeReady();
  const home = useHome();
  const recent = useRecentlyPlayed();
  const [filter, setFilter] = useState<Filter>('All');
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
  const asCovers = (shelf: Shelf): Shelf => (shelf.layout === 'tracks' ? { ...shelf, layout: 'square' } : shelf);
  const visible = feed.filter((shelf) => matchesFilter(shelf, filter)).map(asCovers);
  const pick = filter === 'All' || filter === 'Music' ? timePick(visible, new Date()) : null;
  const rest = pick ? visible.filter((shelf) => shelf !== pick.shelf) : visible;
  // Spotify-like order: song mixes, made for you, popular artists, then everything else.
  const find = (re: RegExp, from: Shelf[]) => from.find((shelf) => re.test(shelf.title.toLowerCase()));
  const mixes = find(/mix/, rest);
  const made = find(/made for|for you|recommended|your daily|picked/, rest.filter((s) => s !== mixes));
  const artists = rest.find((shelf) => shelf.layout === 'circle');
  const lead = [mixes, made, artists].filter((s): s is Shelf => !!s);
  const others = rest.filter((shelf) => !lead.includes(shelf));
  const showAll = filter === 'All';
  const showMusic = showAll || filter === 'Music';

  // The hero resumes the newest history entry; with no history yet it offers the
  // first thing the feed does, which is the only honest "start here" there is.
  const resuming = recent[0];
  const firstInFeed = feed.flatMap((shelf) => shelf.items)[0];
  const hero = resuming ?? firstInFeed;
  return (
    <>
      <Greeting />
      {hero && (
        <HomeHero
          track={toTrack(hero)}
          eyebrow={resuming ? 'Pick up where you left off' : 'Start here'}
          subtitle={'subtitle' in hero ? hero.subtitle : null}
        />
      )}
      <Chips value={filter} onChange={setFilter} />
      {(showAll || filter === 'Playlists') && <SpotifyShelf />}
      {pick && (
        <div>
          <p className="mx-(--body-gutter) pt-9 type-callout text-secondary">{pick.note}</p>
          <div className="[&>section]:pt-1.5">
            <ShelfView shelf={pick.shelf} />
          </div>
        </div>
      )}
      {showMusic && recent.length > 0 && <JumpBackIn tracks={recent} />}
      <Shelves shelves={lead} />
      <Shelves shelves={others} />
      {showMusic && recent.length > 0 && <TrackShelf title={RECENT_TITLE} to="/library/recent" tracks={recent} source={RECENT_SOURCE} />}
      <div ref={sentinel} />
      {home.isFetchingNextPage && <ShelfSkeleton kind="square" />}
      {home.isFetchNextPageError && <LoadMoreError onRetry={() => void home.fetchNextPage()} />}
    </>
  );
}
