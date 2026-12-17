import type { MusicItem, Shelf, Track } from '@/data/music/types';
import { toTrack } from '@/components/music/play';

/** How many slides the hero holds. */
export const TRENDING_SIZE = 5;
/** The pool is drawn from further than the five shown, so a second open differs. */
const SEEN_LIMIT = 40;
const SEEN_KEY = 'nuta.trendingSeen';

const playable = (item: MusicItem) => (item.kind === 'song' || item.kind === 'video') && Boolean(item.thumbnail);

/**
 * What the hero may draw from: the feed's own songs and videos, in the order the
 * feed gives them, minus whatever is playing. The player already shows that one,
 * and a hero that repeats it is the duplication this replaced.
 */
export function trendingPool(shelves: Shelf[], nowPlayingId: string | null): Track[] {
  const seen = new Set<string>();
  const pool: Track[] = [];
  for (const shelf of shelves) {
    for (const item of shelf.items) {
      if (!playable(item) || item.id === nowPlayingId || seen.has(item.id)) continue;
      seen.add(item.id);
      pool.push(toTrack(item));
    }
  }
  return pool;
}

function readSeen(): string[] {
  try {
    const raw = localStorage.getItem(SEEN_KEY);
    const parsed: unknown = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? parsed.filter((id): id is string => typeof id === 'string') : [];
  } catch {
    return [];
  }
}

function writeSeen(ids: string[]) {
  try {
    localStorage.setItem(SEEN_KEY, JSON.stringify(ids.slice(-SEEN_LIMIT)));
  } catch {
    // Storage off: the hero still rotates, it just may repeat across reloads.
  }
}

/** Fisher-Yates over a copy, so the caller's array is never reordered. */
function shuffled<T>(items: T[]): T[] {
  const out = items.slice();
  for (let i = out.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [out[i], out[j]] = [out[j]!, out[i]!];
  }
  return out;
}

export interface TrendingSet {
  items: Track[];
  /** Where the hero starts this time, so opening the app twice does not open on the same slide. */
  start: number;
}

/**
 * A shuffled set for this open, preferring tracks this user has not been shown
 * yet. Once the unseen part of the pool is too small to fill the hero, the
 * seen-list is cleared and the pool starts again, which is what keeps the hero
 * from settling into the same handful of songs.
 */
export function pickTrending(pool: Track[], size = TRENDING_SIZE): TrendingSet {
  if (pool.length === 0) return { items: [], start: 0 };
  const seen = readSeen();
  const unseen = pool.filter((track) => !seen.includes(track.videoId));
  const source = unseen.length >= size ? unseen : pool;
  if (unseen.length < size) writeSeen([]);
  const items = shuffled(source).slice(0, Math.min(size, source.length));
  writeSeen([...readSeen(), ...items.map((track) => track.videoId)]);
  return { items, start: Math.floor(Math.random() * items.length) };
}
