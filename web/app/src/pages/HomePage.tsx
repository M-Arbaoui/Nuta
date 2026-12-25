import { useEffect, useMemo, useRef, useState } from 'react';
import { Greeting } from '@/components/Greeting';
import { Artwork } from '@/components/music/Artwork';
import { playList } from '@/components/music/play';
import { TrendingHero } from '@/components/music/TrendingHero';
import { Shelves, ShelfView, trackItem } from '@/components/music/ShelfView';
import { SquareLockup, TrackLockup } from '@/components/music/Lockups';
import { HomeHistoryRows } from '@/components/music/HomeHistoryRows';
import { PrefetchLink } from '@/components/PrefetchLink';
import { SpotifyShelf } from '@/components/music/SpotifyShelf';
import { LoadError, LoadMoreError, NeedsExtension } from '@/components/music/States';
import { PlayIcon } from '@/components/icons/Transport';
import { useHome, useLibrary, useYouTubeReady } from '@/data/music/queries';
import type { BrowsePage, Shelf, Track } from '@/data/music/types';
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
function useRecentlyPlayed(): { page: BrowsePage | undefined; tracks: Track[] } {
  const history = useLibrary('recent');
  const page = history.data?.pages[0]?.data;
  const first = page?.tracks ?? [];
  const seen = new Set<string>();
  return {
    page,
    tracks: first.filter((t) => !seen.has(t.videoId) && seen.add(t.videoId)).slice(0, RECENT_LIMIT),
  };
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
    <div className="mx-(--body-gutter) flex gap-2 pt-6" role="tablist" aria-label="Filter home">
      {FILTERS.map((f) => (
        <button
          key={f}
          role="tab"
          aria-selected={value === f}
          onClick={() => onChange(f)}
          className={`rounded-pill px-4 py-2 type-callout-emphasized transition-colors ${
            value === f ? 'bg-key-bg text-white' : 'bg-quinary text-primary hover:bg-quaternary'
          }`}
        >
          {f}
        </button>
      ))}
    </div>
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
  const history = useRecentlyPlayed();
  const recent = history.tracks;
  const [filter, setFilter] = useState<Filter>('All');
  const sentinel = useRef<HTMLDivElement>(null);

  // YouTube's feed can carry its own, older Recently Played; the history wins, as on the phone.
  // Memoised because a new array per render would re-shuffle the hero mid-view.
  const pages = home.data?.pages;
  const feed = useMemo(() => {
    const all = pages?.flatMap((page) => page.data) ?? [];
    // YouTube repeats shelves across pages, and the history has a row of its own
    // further down: one of each title is enough for the page to read cleanly.
    const seen = new Set<string>();
    return all.filter((shelf) => {
      const title = shelf.title.trim().toLowerCase();
      if (recent.length > 0 && title === RECENT_TITLE.toLowerCase()) return false;
      if (seen.has(title)) return false;
      seen.add(title);
      return true;
    });
  }, [pages, recent.length]);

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

  const asCovers = (shelf: Shelf): Shelf => (shelf.layout === 'tracks' ? { ...shelf, layout: 'square' } : shelf);
  const visible = feed.filter((shelf) => matchesFilter(shelf, filter)).map(asCovers);
  const pick = filter === 'All' || filter === 'Music' ? timePick(visible, new Date()) : null;
  // A chip that matches nothing leaves a blank page; say so instead.
  const nothingForFilter = filter !== 'All' && visible.length === 0;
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
  // The heading is only worth its space when a row follows it.
  const hasDiscover =
    Boolean(pick) || (showAll || filter === 'Playlists') || lead.length > 0 || others.length > 0;

  return (
    <>
      {/* The greeting row is the page's first row: the hero starts under it. */}
      <div className="mx-auto w-full max-w-[1180px]">
        <div className="flex flex-wrap items-start justify-between gap-x-8">
          <Greeting />
          <div className="mt-9 shrink-0">
            <Chips value={filter} onChange={setFilter} />
          </div>
        </div>
      </div>

      <div className="mx-auto w-full max-w-[1180px]">
        <TrendingHero shelves={feed} />
      </div>

      <div className="mx-auto w-full max-w-[1180px]">
        {showMusic && <HomeHistoryRows page={history.page} tracks={history.tracks} />}

        {hasDiscover && (
          <div className="mx-auto w-full max-w-[1180px]">
            <h2 className="mx-(--body-gutter) pt-12 type-title-2-emphasized">Discover</h2>
          </div>
        )}
        {pick && (
          <div>
            <p className="mx-(--body-gutter) pt-8 type-callout text-secondary">{pick.note}</p>
            <div className="[&>section]:pt-1.5">
              <ShelfView shelf={pick.shelf} />
            </div>
          </div>
        )}
        {nothingForFilter && (
          <p className="mx-(--body-gutter) pt-8 type-body text-secondary">
            Nothing in {filter.toLowerCase()} on this feed yet. Try All.
          </p>
        )}
        {(showAll || filter === 'Playlists') && <SpotifyShelf />}
        <Shelves shelves={lead} />
        <Shelves shelves={others} />
        <div ref={sentinel} />
      </div>
      {home.isFetchingNextPage && <ShelfSkeleton kind="square" />}
      {home.isFetchNextPageError && <LoadMoreError onRetry={() => void home.fetchNextPage()} />}
    </>
  );
}
