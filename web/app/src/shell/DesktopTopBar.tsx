import { Menu } from 'lucide-react';
import { useLocation, useNavigate } from 'react-router';
import { PrefetchLink } from '@/components/PrefetchLink';
import { LogoMark } from '@/components/icons/LogoMark';
import { SearchField } from '@/components/music/SearchField';
import { useUi } from '@/state/ui';
import { AccountButton } from './AccountButton';

/**
 * At 484px and up, where the sidebar is a hidden drawer: a slim glass bar with
 * the menu button, the wordmark, the centred search field and the account.
 * The Search page keeps its own field, so the bar's is dropped there.
 */
export function DesktopTopBar() {
  const drawerOpen = useUi((s) => s.drawerOpen);
  const setDrawerOpen = useUi((s) => s.setDrawerOpen);
  const navigate = useNavigate();
  const onSearchPage = useLocation().pathname.startsWith('/search');

  return (
    <header className="absolute inset-x-0 top-0 z-[calc(var(--z-web-chrome)-2)] hidden h-(--desktop-top-bar-height) grid-cols-[auto_auto_minmax(0,1fr)_minmax(0,auto)] items-center gap-3 px-4 glass-material sm:grid">
      <button
        className="grid size-9 place-items-center rounded-full text-primary hover:bg-quinary"
        aria-label={drawerOpen ? 'Close menu' : 'Open menu'}
        aria-expanded={drawerOpen}
        onClick={() => setDrawerOpen(!drawerOpen)}
      >
        <Menu size={20} strokeWidth={2} />
      </button>
      <PrefetchLink to="/home" className="inline-flex items-center gap-1.5 type-[700_16px/20px]" aria-label="Nuta, Home">
        <LogoMark size={20} className="text-[#8B8CFF]" />
        <span>Nuta</span>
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
