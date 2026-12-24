import { lazy, Suspense, useEffect } from 'react';
import { resumeSession } from '@/party/listenTogether';
import { startPartySync } from '@/party/partySync';
import { useDiscordPresence } from '@/playback/discordPresence';
import { startHistoryReporting } from '@/playback/historyReporting';
import { startLivePresence } from '@/playback/livePresence';
import { Outlet, useLocation } from 'react-router';
import { PrefetchLink } from '@/components/PrefetchLink';
import { config } from '@/config';
import { useAndroidRelease } from '@/data/androidRelease';
import { useExtension } from '@/extension/useExtension';
import { useDaypartAccent } from '@/lib/daypart';
import { useScrollRestoration } from '@/lib/useScrollRestoration';
import { isMobileBrowser } from '@/lib/platform';
import { useUi } from '@/state/ui';
import { useKeyboardShortcuts } from './useKeyboardShortcuts';
import { Banner, bannerButtonClass } from './Banner';
import { DesktopTopBar } from './DesktopTopBar';
import { MobileTopBar } from './MobileTopBar';
import { PlayerBar } from './PlayerBar';
import { SidePanel } from './SidePanel';
import { Sidebar } from './Sidebar';

const mobile = isMobileBrowser();

// It carries am-lyrics; loaded the first time it opens, as the side panel's lyrics are.
const FullScreenPlayer = lazy(() => import('./FullScreenPlayer').then((m) => ({ default: m.FullScreenPlayer })));

/**
 * The app frame (report §1): the sidebar as a hidden drawer behind the top
 * bars' menu button, the scrolling page, the floating player pill, the side
 * panel, and the bottom band when there is one.
 */
export function AppShell() {
  useKeyboardShortcuts();
  useDiscordPresence();
  // Time-of-day accent: re-tints the key-colour tokens app-wide (tokens.css).
  useDaypartAccent();
  useScrollRestoration();
  // Listen Together: pick a party back up after a reload, and keep the player in step with it.
  useEffect(() => {
    resumeSession();
    return startPartySync();
  }, []);
  // Plays into the account's YouTube Music history (Settings › Share Listening Activity).
  useEffect(() => startHistoryReporting(), []);
  // Counts this tab in the "listening now" figure beside the phone and PC apps.
  useEffect(() => startLivePresence(), []);
  const extension = useExtension();
  // The banner's download follows the newest release, not a pinned APK.
  const android = useAndroidRelease();
  const bannerDismissed = useUi((s) => s.installBannerDismissed);
  const { pathname } = useLocation();
  // Home already carries the extension pitch in its own words, and saying it
  // twice on one screen reads as an advert. Home's block is the one that stays:
  // it cannot be dismissed, so the way to the extension is still there after
  // this banner is. Every other page keeps the banner.
  const homePitchesExtension = pathname === '/home';
  const dismissBanner = useUi((s) => s.dismissInstallBanner);
  const fullScreen = useUi((s) => s.fullScreen);
  const drawerOpen = useUi((s) => s.drawerOpen);

  let banner = null;
  if (mobile) {
    banner = (
      <Banner
        title="Nuta is better in the app."
        detail="Phone browsers can’t run the Nuta extension. The Android app has everything."
        action={
          <a className={bannerButtonClass} href={android.url} target="_blank" rel="noreferrer">
            Download for Android
            {android.version && <span className="opacity-70"> · {android.version}</span>}
          </a>
        }
      />
    );
  } else if (extension.state === 'missing' && !bannerDismissed && !homePitchesExtension) {
    banner = (
      <Banner
        title="Play YouTube Music with the Nuta extension."
        detail="Playback, YouTube Music sign-in, Spotify and Discord need the extension. Addons and lyrics work without it."
        action={
          <PrefetchLink className={bannerButtonClass} to="/extension">
            Get the Extension
          </PrefetchLink>
        }
        onDismiss={dismissBanner}
      />
    );
  }

  return (
    <div className="grid h-full grid-rows-[minmax(0,1fr)_auto]">
      {/* The side panel slides in from beyond the right edge; never let it scroll the page. */}
      <div className="relative min-h-0 overflow-hidden">
        <Sidebar />
        <DesktopTopBar />
        <MobileTopBar />
        {/* The page scrolls under the drawer sidebar, the top bars and the floating player. */}
        <main
          id="scrollable-page"
          className={`absolute inset-y-0 right-0 left-0 overflow-x-hidden overflow-y-auto [scrollbar-gutter:stable] lg:transition-[left] lg:duration-(--duration-panel) lg:ease-panel ${drawerOpen ? 'lg:left-(--web-navigation-width)' : 'lg:left-0'} data-tint:bg-(--page-tint) data-tint:transition-[background-color] data-tint:duration-300 data-tint:ease-in max-sm:pt-(--mobile-top-bar-height) sm:pt-(--desktop-top-bar-height)`}
        >
          {/* In the page's own flow, above everything: a banner pinned to the
              window bottom used to sit on the player pill and cut the last rows
              of the page on a phone. Here it cannot cover either, and dismissing
              it simply removes a block instead of shifting a fixed layer. */}
          {banner}
          {/* Clears the floating pill: its height, its offset, and some air. */}
          <div className="min-h-full pb-[calc(var(--player-pill-height)+var(--player-bottom-offset)+40px)] max-sm:pb-[calc(var(--player-pill-height-sm)+var(--player-bottom-offset)+28px)]">
            <Outlet />
          </div>
        </main>
        <PlayerBar />
        <SidePanel />
      </div>
      {fullScreen && (
        <Suspense fallback={null}>
          <FullScreenPlayer />
        </Suspense>
      )}
    </div>
  );
}
