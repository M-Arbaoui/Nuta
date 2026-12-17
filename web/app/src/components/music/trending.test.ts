// @vitest-environment happy-dom
import { beforeEach, describe, expect, it } from 'vitest';
import { pickTrending, trendingPool } from './trending';
import type { MusicItem, Shelf, Track } from '@/data/music/types';

function item(id: string, kind: MusicItem['kind'] = 'song'): MusicItem {
  return {
    kind,
    id,
    title: `Track ${id}`,
    subtitle: '',
    artists: [{ name: 'Artist', id: null }],
    album: null,
    thumbnail: `https://example.test/${id}.jpg`,
    wide: false,
    durationSec: 200,
    explicit: false,
  };
}

const shelf = (items: MusicItem[]): Shelf => ({
  title: 'Trending',
  strapline: null,
  layout: 'tracks',
  items,
  seeAll: null,
});

const tracks = (n: number): Track[] =>
  Array.from({ length: n }, (_, i) => ({
    videoId: `v${i}`,
    title: `Track v${i}`,
    artists: [{ name: 'Artist', id: null }],
    album: null,
    durationSec: 200,
    explicit: false,
    thumbnail: null,
    index: null,
    plays: null,
  }));

describe('trendingPool', () => {
  it('keeps only playable items with artwork', () => {
    const pool = trendingPool([shelf([item('a'), item('b', 'album'), item('c', 'artist')])], null);
    expect(pool.map((t) => t.videoId)).toEqual(['a']);
  });

  it('never offers what is playing', () => {
    const pool = trendingPool([shelf([item('a'), item('b')])], 'a');
    expect(pool.map((t) => t.videoId)).toEqual(['b']);
  });

  it('dedupes across shelves', () => {
    const pool = trendingPool([shelf([item('a')]), shelf([item('a'), item('b')])], null);
    expect(pool.map((t) => t.videoId)).toEqual(['a', 'b']);
  });
});

describe('pickTrending', () => {
  beforeEach(() => localStorage.clear());

  it('returns a full set of distinct tracks', () => {
    const { items, start } = pickTrending(tracks(20));
    expect(items).toHaveLength(5);
    expect(new Set(items.map((t) => t.videoId)).size).toBe(5);
    expect(start).toBeGreaterThanOrEqual(0);
    expect(start).toBeLessThan(5);
  });

  it('does not show the same track twice in a row while the pool lasts', () => {
    const pool = tracks(20);
    const first = pickTrending(pool).items.map((t) => t.videoId);
    const second = pickTrending(pool).items.map((t) => t.videoId);
    for (const id of second) expect(first).not.toContain(id);
  });

  it('starts the pool over rather than repeating when the unseen part runs out', () => {
    const pool = tracks(6);
    pickTrending(pool);
    const second = pickTrending(pool);
    expect(second.items).toHaveLength(5);
    expect(new Set(second.items.map((t) => t.videoId)).size).toBe(5);
  });

  it('copes with a pool smaller than the hero', () => {
    const { items } = pickTrending(tracks(3));
    expect(items).toHaveLength(3);
  });

  it('returns nothing for an empty pool', () => {
    expect(pickTrending([])).toEqual({ items: [], start: 0 });
  });
});
