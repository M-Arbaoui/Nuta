import { useEffect, useState } from 'react';

/**
 * The Windows download, resolved the same way as the Android one: from the PC
 * repo's newest release rather than a pinned link.
 *
 * The desktop app is a separate repository with its own releases, so this is a
 * second lookup rather than a second asset of the same one. When the call fails
 * or the release carries no Windows installer, the answer is "not available",
 * which the download section shows as a quiet line instead of a button that
 * 404s.
 */

const API = 'https://api.github.com/repos/M-Arbaoui/Nuta-PC/releases/latest';
const CACHE_KEY = 'nuta.desktopRelease';
const CACHE_TTL_MS = 10 * 60 * 1000;

export interface DesktopRelease {
  /** The newest Windows installer, or null when the release does not carry one. */
  url: string | null;
  version: string | null;
  size: number | null;
}

const FALLBACK: DesktopRelease = { url: null, version: null, size: null };

interface Asset {
  name: string;
  browser_download_url: string;
  size?: number;
}

/** The Windows installer out of a release's assets: an .exe, never a blockmap or a checksum. */
export function windowsAsset(assets: Asset[]): Asset | null {
  return assets.find((asset) => /\.exe$/i.test(asset.name) && !/blockmap/i.test(asset.name)) ?? null;
}

function readCache(): DesktopRelease | null {
  try {
    const raw = sessionStorage.getItem(CACHE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as { at: number; release: DesktopRelease };
    if (!parsed?.release || Date.now() - parsed.at > CACHE_TTL_MS) return null;
    return parsed.release;
  } catch {
    return null;
  }
}

function writeCache(release: DesktopRelease) {
  try {
    sessionStorage.setItem(CACHE_KEY, JSON.stringify({ at: Date.now(), release }));
  } catch {
    // Storage off: the page still works, it just asks again.
  }
}

let inFlight: Promise<DesktopRelease> | null = null;

export function fetchDesktopRelease(): Promise<DesktopRelease> {
  const cached = readCache();
  if (cached) return Promise.resolve(cached);
  if (inFlight) return inFlight;
  inFlight = (async () => {
    try {
      const response = await fetch(API, { headers: { Accept: 'application/vnd.github+json' } });
      if (!response.ok) return FALLBACK;
      const body = (await response.json()) as { tag_name?: string; assets?: Asset[] };
      const asset = windowsAsset(body.assets ?? []);
      if (!asset) return FALLBACK;
      const release: DesktopRelease = {
        url: asset.browser_download_url,
        version: (body.tag_name ?? '').replace(/^v/, '') || null,
        size: typeof asset.size === 'number' ? asset.size : null,
      };
      writeCache(release);
      return release;
    } catch {
      return FALLBACK;
    } finally {
      inFlight = null;
    }
  })();
  return inFlight;
}

/** The Windows download as the page should show it, starting from "not available". */
export function useDesktopRelease(): DesktopRelease {
  const [release, setRelease] = useState<DesktopRelease>(() => readCache() ?? FALLBACK);
  useEffect(() => {
    let alive = true;
    void fetchDesktopRelease().then((resolved) => {
      if (alive) setRelease(resolved);
    });
    return () => {
      alive = false;
    };
  }, []);
  return release;
}
