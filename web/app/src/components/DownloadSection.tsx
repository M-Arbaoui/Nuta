import { useAndroidRelease } from '@/data/androidRelease';
import { useDesktopRelease } from '@/data/desktopRelease';

/** Bytes as the one decimal a download size needs. */
function megabytes(bytes: number | null): string | null {
  return bytes === null ? null : `${(bytes / 1_000_000).toFixed(1)} MB`;
}

/** The small print under a platform's name: version and size, or why there is none. */
function detail(version: string | null, size: number | null, note?: string): string {
  const parts = [version ? `v${version}` : null, megabytes(size), note].filter(Boolean);
  return parts.join(' · ');
}

function Phone({ className = '' }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" className={className} aria-hidden="true">
      <rect x="7" y="2.5" width="10" height="19" rx="2.4" />
      <path d="M10.6 5.2h2.8" strokeLinecap="round" />
    </svg>
  );
}

function Monitor({ className = '' }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" className={className} aria-hidden="true">
      <rect x="2.6" y="4" width="18.8" height="12" rx="1.8" />
      <path d="M8.5 20h7M12 16v4" strokeLinecap="round" />
    </svg>
  );
}

/**
 * Get Nuta on a phone or on a computer.
 *
 * Both links come from their own repository's newest release, so neither can go
 * stale, and each platform degrades on its own: when a release carries no asset
 * for it, the button goes and one quiet line says so, rather than a control
 * that leads nowhere. Android is the filled action because most visitors are on
 * a phone; Windows is the outlined one beside it.
 */
export function DownloadSection() {
  const android = useAndroidRelease();
  const desktop = useDesktopRelease();
  const androidReady = android.version !== null;
  const desktopReady = desktop.url !== null;

  return (
    <section className="mt-6 mb-6" aria-label="Download Nuta">
      <h2 className="type-title-2-emphasized text-primary">Get Nuta</h2>
      <p className="mt-1 type-callout text-secondary">Pick the one for your device.</p>
      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        <div className="rounded-2xl bg-key-bg/15 p-5 artwork-stroke">
          <div className="flex items-center gap-2.5">
            <Phone className="size-5 text-key" />
            <span className="type-body-emphasized text-primary">Android</span>
          </div>
          <p className="mt-2 type-caption text-secondary">Phone and tablet, signed release build</p>
          <p className="mt-3 type-caption text-tertiary">
            {androidReady ? detail(android.version, android.size) : 'Not in this release yet'}
          </p>
          {androidReady && (
            <a
              href={android.url}
              className="mt-4 flex w-full items-center justify-center rounded-pill bg-key-bg px-4 py-2 type-callout-emphasized text-white hover:brightness-[1.08]"
            >
              Download for Android
            </a>
          )}
        </div>
        <div className="rounded-2xl bg-thin-material p-5 artwork-stroke">
          <div className="flex items-center gap-2.5">
            <Monitor className="size-5 text-key" />
            <span className="type-body-emphasized text-primary">Windows</span>
          </div>
          <p className="mt-2 type-caption text-secondary">Desktop app, 64-bit installer</p>
          <p className="mt-3 type-caption text-tertiary">
            {desktopReady
              ? detail(desktop.version, desktop.size, 'unsigned installer')
              : 'The Windows build is not published yet. It appears here the day it ships.'}
          </p>
          {desktopReady && (
            <a
              href={desktop.url!}
              className="mt-4 flex w-full items-center justify-center rounded-pill border border-divider px-4 py-2 type-callout-emphasized text-primary hover:bg-quinary"
            >
              Download for Windows
            </a>
          )}
        </div>
      </div>
    </section>
  );
}
