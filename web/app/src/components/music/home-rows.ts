/**
 * Home's two history rows.
 *
 * They used to be the same eight songs printed twice, side by side: "Jump back
 * in" as compact tiles and "Recently played" as a track list. Now the page
 * splits the history between them - albums and playlists he was in the middle
 * of on the left, the tracks themselves on the right - and no item appears in
 * both rows at once.
 */
import type { BrowsePage, MusicItem, Track } from '@/data/music/types';

/** How many albums and playlists the Jump back in row holds. */
export const JUMP_LIMIT = 6;
/** How many tracks the Recently played column holds. */
export const RECENT_ROWS = 8;
const COLLECTION_KINDS = new Set(['album', 'playlist', 'spotify-playlist']);

/** Newest first, one row per song, as the history itself is. */
export function dedupeTracks(tracks: Track[]): Track[] {
  const seen = new Set<string>();
  return tracks.filter((track) => !seen.has(track.videoId) && seen.add(track.videoId));
}

/**
 * The albums and playlists YouTube's own history page carries, in its order.
 * When the history only lists songs this is empty and `startedAlbums` takes
 * over.
 */
export function historyCollections(page: BrowsePage | undefined): MusicItem[] {
  if (!page) return [];
  const items = [...page.grid, ...page.shelves.flatMap((shelf) => shelf.items)];
  const seen = new Set<string>();
  return items.filter(
    (item) => COLLECTION_KINDS.has(item.kind) && !seen.has(item.id) && seen.add(item.id),
  );
}

/**
 * Albums he played more than one track from: a single song is not "started",
 * two from the same record is. Order is the history's own, newest first.
 */
export function startedAlbums(tracks: Track[]): MusicItem[] {
  const albums = new Map<string, { item: MusicItem; count: number }>();
  for (const track of tracks) {
    const id = track.album?.id;
    const name = track.album?.name;
    if (!id || !name) continue;
    const found = albums.get(id);
    if (found) {
      found.count += 1;
      continue;
    }
    albums.set(id, {
      count: 1,
      item: {
        kind: 'album',
        id,
        title: name,
        subtitle: 'Album',
        artists: track.artists,
        album: track.album,
        thumbnail: track.thumbnail,
        wide: false,
        durationSec: null,
        explicit: false,
      },
    });
  }
  return [...albums.values()].filter((entry) => entry.count > 1).map((entry) => entry.item);
}

/** The collections row, from the history page when it has them, else from the albums in it. */
export function collectionsFor(page: BrowsePage | undefined, tracks: Track[]): MusicItem[] {
  const fromHistory = historyCollections(page);
  return fromHistory.length > 0 ? fromHistory : startedAlbums(tracks);
}

export interface HomeRows {
  /** Albums, playlists and mixes: what he was in the middle of. */
  jump: MusicItem[];
  /** Tracks from the same history that are not already carried by a card above. */
  recent: Track[];
}

/**
 * Split one history between the two rows. A track whose album is on a card is
 * left out of the track column, so the same record never shows up in both rows
 * at once. When the whole history belongs to albums he started, the track
 * column is empty and the page shows the cards alone rather than repeating
 * them.
 */
export function splitHomeRows(page: BrowsePage | undefined, tracks: Track[]): HomeRows {
  const all = dedupeTracks(tracks);
  const jump = collectionsFor(page, all).slice(0, JUMP_LIMIT);
  const onCards = new Set(jump.map((card) => card.id));
  const recent = all.filter((track) => !track.album?.id || !onCards.has(track.album.id));
  return { jump, recent: recent.slice(0, RECENT_ROWS) };
}
