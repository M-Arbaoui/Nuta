import { describe, expect, it } from 'vitest';
import { collectionsFor, dedupeTracks, splitHomeRows, startedAlbums } from './home-rows';
import type { BrowsePage, MusicItem, Track } from '@/data/music/types';

const track = (id: string, album: { id: string; name: string } | null): Track => ({
  videoId: id,
  title: `Song ${id}`,
  artists: [{ name: 'Artist', id: null }],
  album,
  durationSec: 200,
  explicit: false,
  thumbnail: null,
  index: null,
  plays: null,
});

const albumCard = (id: string): MusicItem => ({
  kind: 'album',
  id,
  title: `Album ${id}`,
  subtitle: 'Album',
  artists: [{ name: 'Artist', id: null }],
  album: { id, name: `Album ${id}` },
  thumbnail: null,
  wide: false,
  durationSec: null,
  explicit: false,
});

const page = (grid: MusicItem[], tracks: Track[]): BrowsePage => ({ title: 'Recently Played', shelves: [], grid, tracks });

describe('the two history rows', () => {
  it('never shows the same track twice', () => {
    const rows = splitHomeRows(undefined, [track('a', null), track('a', null), track('b', null)]);
    expect(rows.recent.map((t) => t.videoId)).toEqual(['a', 'b']);
  });

  it('keeps a track off the list when its album is on a card', () => {
    const tracks = [track('a', { id: 'A1', name: 'One' }), track('b', { id: 'A1', name: 'One' }), track('c', null)];
    const rows = splitHomeRows(undefined, tracks);
    expect(rows.jump.map((c) => c.id)).toEqual(['A1']);
    expect(rows.recent.map((t) => t.videoId)).toEqual(['c']);
  });

  it('leaves the track column empty rather than repeating the cards', () => {
    const tracks = [
      track('a', { id: 'A1', name: 'One' }),
      track('b', { id: 'A1', name: 'One' }),
      track('c', { id: 'A2', name: 'Two' }),
      track('d', { id: 'A2', name: 'Two' }),
    ];
    const rows = splitHomeRows(undefined, tracks);
    expect(rows.jump.map((c) => c.id)).toEqual(['A1', 'A2']);
    expect(rows.recent).toEqual([]);
  });

  it('caps both rows', () => {
    const many = Array.from({ length: 20 }, (_, i) => track(`s${i}`, null));
    expect(splitHomeRows(undefined, many).recent).toHaveLength(8);
    const albums = Array.from({ length: 12 }, (_, i) => [track(`x${i}a`, { id: `B${i}`, name: `B${i}` }), track(`x${i}b`, { id: `B${i}`, name: `B${i}` })]).flat();
    expect(splitHomeRows(undefined, albums).jump).toHaveLength(6);
  });

  it('takes the albums and playlists the history page already carries', () => {
    const grid = [albumCard('A1'), { ...albumCard('P1'), kind: 'playlist' as const }];
    const rows = splitHomeRows(page(grid, [track('a', { id: 'A1', name: 'One' }), track('b', null)]), [track('a', { id: 'A1', name: 'One' }), track('b', null)]);
    expect(rows.jump.map((c) => c.id)).toEqual(['A1', 'P1']);
  });

  it('does not call one played song a started album', () => {
    expect(startedAlbums([track('a', { id: 'A1', name: 'One' })])).toHaveLength(0);
    expect(startedAlbums([track('a', { id: 'A1', name: 'One' }), track('b', { id: 'A1', name: 'One' })])).toHaveLength(1);
  });

  it('has nothing to show for an empty history', () => {
    const rows = splitHomeRows(page([], []), []);
    expect(rows.jump).toEqual([]);
    expect(rows.recent).toEqual([]);
    expect(collectionsFor(undefined, [])).toEqual([]);
    expect(dedupeTracks([])).toEqual([]);
  });
});
