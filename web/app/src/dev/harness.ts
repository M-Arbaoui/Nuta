/**
 * LOCAL DESIGN HARNESS ONLY - never shipped, never pushed.
 *
 * The real page reaches YouTube Music only through the Nuta extension (CORS
 * plus the extension's header rules) and its library only through a signed-in
 * Google session. To render the design directions in a headless browser:
 *
 *  - detection reports an extension that has `yt`, so the feed loads and the
 *    app browses YouTube Music anonymously, for real;
 *  - the library pages answer from the tracks the live feed already carries,
 *    so Recently Played / Jump back in have real rows to lay out;
 *  - the player can be seeded from the console for the player screenshots.
 */
import type { Bridge, DetectedExtension } from '@bitchord/shared/bridge';
import type { LibrarySection } from '@/data/music/library';
import type { BrowsePage, MusicItem, Shelf, Track } from '@/data/music/types';
import type { Paged } from '@/data/music/api';

export const HARNESS = true;

const bridge: Bridge = {
  transport: 'external',
  call: (async (method: string) => {
    throw new Error(`design harness: no extension (${method})`);
  }) as unknown as Bridge['call'],
  subscribe: () => () => {},
};

export function fakeExtension(): DetectedExtension | null {
  return {
    bridge,
    info: { version: '0.4.4', protocol: 1, browser: 'chromium', capabilities: ['yt'] },
  };
}

/**
 * The home feed the directions render: the live feed's own shelves, with a
 * shelf of real songs in front of them (the anonymous feed is often
 * playlist-only, and Home's hero, Jump back in and Recently Played all draw
 * their songs from it).
 */
export async function harnessHome(): Promise<Paged<Shelf[]>> {
  const { fetchHome, fetchSearch } = await import('@/data/music/api');
  const first = await fetchHome();
  const shelves = first.data.slice();
  const results = await fetchSearch('top hits').catch(() => null);
  const songs = (results?.songs ?? []).filter((item) => item.thumbnail).slice(0, 20);
  if (songs.length) {
    shelves.unshift({ title: 'Song mixes', strapline: null, layout: 'tracks', items: songs, seeAll: null });
    shelves.unshift({ title: 'Made for you', strapline: null, layout: 'square', items: songs.slice(0, 10), seeAll: null });
  }
  return { data: shelves, next: null };
}

interface Collected {
  tracks: Track[];
  items: MusicItem[];
}

let cache: Promise<Collected> | null = null;

/** The live home feed, flattened: songs as tracks, playlists and albums as items. */
function collect(): Promise<Collected> {
  cache ??= (async () => {
    const { data: shelves } = await harnessHome();
    const tracks: Track[] = [];
    const items: MusicItem[] = [];
    const seen = new Set<string>();
    for (const shelf of shelves as Shelf[]) {
      for (const item of shelf.items) {
        if (seen.has(item.id)) continue;
        if (item.kind === 'song') {
          seen.add(item.id);
          tracks.push({
            videoId: item.id,
            title: item.title,
            artists: item.artists,
            album: item.album,
            durationSec: item.durationSec,
            explicit: item.explicit,
            thumbnail: item.thumbnail,
            index: null,
            plays: null,
          });
        } else if (item.kind === 'playlist' || item.kind === 'album') {
          seen.add(item.id);
          items.push(item);
        }
      }
    }
    return { tracks, items };
  })();
  return cache;
}

export async function harnessLibrary(section: LibrarySection): Promise<BrowsePage> {
  const { tracks, items } = await collect();
  const grid = items.filter((item) => (section === 'albums' ? item.kind === 'album' : item.kind === 'playlist'));
  return { title: section, shelves: [], grid, tracks: section === 'recent' ? tracks.slice(0, 24) : [] };
}

/** Seeds the player so the pill and the Up Next panel have something real in them. */
export async function harnessPlay(): Promise<void> {
  const { tracks } = await collect();
  const { usePlayer } = await import('@/state/player');
  usePlayer.getState().playTracks(tracks.slice(0, 14), 0, { title: 'Recently Played', type: 'home' } as never);
  const settle = () => usePlayer.setState({ status: 'playing', error: null });
  window.setTimeout(settle, 1200);
  window.setTimeout(settle, 3500);
}

if (typeof window !== 'undefined') {
  (window as unknown as { __nutaHarnessPlay: typeof harnessPlay }).__nutaHarnessPlay = harnessPlay;
}
