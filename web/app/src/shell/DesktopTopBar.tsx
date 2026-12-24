import { Menu } from 'lucide-react';
import { useLocation, useNavigate } from 'react-router';
import { PrefetchLink } from '@/components/PrefetchLink';
import { Wordmark } from '@/components/icons/LogoMark';
import { SearchField } from '@/components/music/SearchField';
import { useUi } from '@/state/ui';
import { AccountButton } from './AccountButton';
import { BackButton } from './BackButton';

/**
 * At 484px and up, where the sidebar is a hidden drawer: a slim glass bar with
 * the menu button, the wordmark, the centred search field and the account.
 * The Search page keeps its own field, so the bar's is dropped there.
 */
export function DesktopTopBar() {
  const drawerOpen = useUi((s) => s.drawerOpen);
  const setDrawerOpen = useUi((s) => s.setDrawerOpen);
  const navigate = useNavigate();
  const pathname = useLocation().pathname;
  const onSearchPage = pathname.startsWith('/search');
  const onHome = pathname === '/home';

  return (
    <header className={`absolute inset-x-0 top-0 z-[calc(var(--z-web-chrome)-2)] hidden h-(--desktop-top-bar-height) grid-cols-[auto_auto_minmax(0,1fr)_minmax(0,auto)] items-center gap-3 px-4 sm:grid lg:transition-[left] lg:duration-(--duration-panel) lg:ease-panel ${drawerOpen ? 'lg:left-(--web-navigation-width)' : 'lg:left-0'} ${onHome ? 'bg-(--pageBG)/65 backdrop-blur-xl [border-image:none]' : 'glass-material'}`}>
      <div className="flex items-center gap-0.5">
      <button
          className="grid size-9 place-items-center rounded-full text-primary hover:bg-quinary"
          aria-label={drawerOpen ? 'Close menu' : 'Open menu'}
          aria-expanded={drawerOpen}
          onClick={() => setDrawerOpen(!drawerOpen)}
        >
          <Menu size={20} strokeWidth={2} />
        </button>
        <BackButton />
      </div>
      <PrefetchLink to="/home" className="inline-flex items-center gap-1.5 type-[700_16px/20px]" aria-label="Nuta, Home">
        <Wordmark height={24} />
      </PrefetchLink>
      <div className="flex min-w-0 justify-center">
        {!onSearchPage && (
          <SearchField initial="" onSearch={(q) => void navigate(q ? `/search?q=${encodeURIComponent(q)}` : '/search')} />
        )}
      </div>
      <div className="w-48 min-w-0">
        <AccountButton menuPlacement="below-end" />
      </div>
    </header>
  );
}
