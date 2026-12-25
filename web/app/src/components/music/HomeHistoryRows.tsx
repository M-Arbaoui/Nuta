import { useMemo } from 'react';
import { PrefetchLink } from '@/components/PrefetchLink';
import { SquareLockup, TrackLockup } from '@/components/music/Lockups';
import { splitHomeRows } from '@/components/music/home-rows';
import { playList } from '@/components/music/play';
import { trackItem } from '@/components/music/ShelfView';
import type { BrowsePage, Track } from '@/data/music/types';

const RECENT_SOURCE = { title: 'Recently Played', type: 'home' as const };

/**
 * Home's history, split in two: the albums and playlists he was in the middle
 * of, and the tracks themselves. The split lives in home-rows.ts, which keeps a
 * record from appearing in both rows at once.
 */
export function HomeHistoryRows({ page, tracks }: { page: BrowsePage | undefined; tracks: Track[] }) {
  const rows = useMemo(() => splitHomeRows(page, tracks), [page, tracks]);
  if (rows.jump.length === 0 && rows.recent.length === 0) return null;
  return (
    <div
      className={`mt-9 grid grid-cols-1 gap-x-10 gap-y-10 px-(--body-gutter) ${
        rows.jump.length > 0 ? 'lg:grid-cols-[minmax(0,1fr)_380px]' : ''
      }`}
    >
      {rows.jump.length > 0 && (
        <section aria-label="Jump back in">
          <h2 className="mb-3 type-title-2-emphasized">Jump back in</h2>
          <ul className="grid grid-cols-2 gap-x-4 gap-y-6 sm:grid-cols-3">
            {rows.jump.map((card) => (
              <li key={`${card.kind}-${card.id}`} className="min-w-0">
                <SquareLockup item={card} width={200} />
              </li>
            ))}
          </ul>
        </section>
      )}
      {rows.recent.length > 0 && (
        <section aria-label="Recently played">
          <div className="mb-3 flex items-baseline justify-between gap-3">
            <h2 className="type-title-2-emphasized">Recently played</h2>
            <PrefetchLink to="/library/recent" className="type-callout text-secondary hover:text-primary">
              View all
            </PrefetchLink>
          </div>
          <ul className="flex flex-col">
            {rows.recent.map((track, i) => (
              <li key={track.videoId}>
                <TrackLockup
                  large
                  item={trackItem(track)}
                  onPlay={() => playList(rows.recent, i, { source: RECENT_SOURCE })}
                />
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}
