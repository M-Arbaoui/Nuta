import { ChevronRight } from 'lucide-react';
import { PrefetchLink } from '@/components/PrefetchLink';
import { shelfHeader, shelfSection } from '@/components/shelf';
import type { MusicItem } from '@/data/music/types';
import { useSpotifyPlaylists } from '@/data/spotify/queries';
import { useSpotifySignedIn } from '@/extension/useSpotifyAuth';
import { SquareLockup } from './Lockups';
import { ShelfScroller } from './ShelfView';

const LIMIT = 12;

/**
 * Home's Spotify Playlists row: the account's own Spotify playlists as square
 * lockups, each opening its Nuta page. Only once Spotify is signed in through
 * the extension; nothing renders otherwise.
 */
export function SpotifyShelf() {
  const signedIn = useSpotifySignedIn();
  const playlists = useSpotifyPlaylists();

  if (!signedIn || !playlists.data?.length) return null;

  const items: MusicItem[] = playlists.data.slice(0, LIMIT).map((playlist) => ({
    kind: 'spotify-playlist',
    id: playlist.id,
    title: playlist.name,
    subtitle: playlist.owner ?? 'Spotify',
    artists: [],
    album: null,
    thumbnail: playlist.imageUrl,
    wide: false,
    durationSec: null,
    explicit: false,
  }));

  return (
    <section className={shelfSection} aria-label="Spotify Playlists">
      <div className={shelfHeader}>
        <h2 className="type-title-2-emphasized">
          <PrefetchLink to="/spotify" className="group/title inline-flex items-center gap-0.5">
            Spotify Playlists
            <ChevronRight size={18} strokeWidth={2.6} className="text-secondary group-hover/title:text-primary" />
          </PrefetchLink>
        </h2>
      </div>
      <ShelfScroller key={items.length} kind="square">
        {items.map((item) => (
          <li key={item.id}>
            <SquareLockup item={item} />
          </li>
        ))}
      </ShelfScroller>
    </section>
  );
}
