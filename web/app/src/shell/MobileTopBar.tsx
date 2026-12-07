import { Menu } from 'lucide-react';
import { PrefetchLink } from '@/components/PrefetchLink';
import { Wordmark } from '@/components/icons/LogoMark';
import { useUi } from '@/state/ui';
import { BackButton } from './BackButton';

/** Below 484px the sidebar folds into this bar and a drawer (report §11). */
export function MobileTopBar() {
  const setDrawerOpen = useUi((s) => s.setDrawerOpen);
  return (
    <header className="hidden max-sm:absolute max-sm:inset-x-0 max-sm:top-0 max-sm:z-[calc(var(--z-web-chrome)-2)] max-sm:grid max-sm:h-(--mobile-top-bar-height) max-sm:grid-cols-[88px_1fr_88px] max-sm:items-center max-sm:px-3.5 max-sm:glass-material">
      <div className="flex items-center">
        <button className="grid size-11 place-items-center rounded-full" aria-label="Open menu" onClick={() => setDrawerOpen(true)}>
        <Menu size={22} strokeWidth={2} />
      </button>
        <BackButton size={44} />
      </div>
      <PrefetchLink to="/home" className="inline-flex items-center gap-1.5 justify-self-center type-[700_16px/20px]" aria-label="Nuta, Home">
        <Wordmark height={22} />
      </PrefetchLink>
      <span className="w-[88px]" />
    </header>
  );
}
