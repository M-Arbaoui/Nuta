import { useEffect, useState } from 'react';

/**
 * The Android download, resolved at runtime rather than pinned in the build.
 *
 * A pinned URL goes stale the moment a release is cut, and a stale one is worse
 * than none: the button hands out an old APK, or a 404 for an asset that was
 * renamed. So the newest release is read from GitHub's own API and the button
 * follows it. When that call fails, is rate limited, or returns a release with
 * no phone asset, the button points at the releases page — never at a fixed
 * APK, so a fallback can never be older than what is published.
 */

/** Where the download goes when the API cannot answer. */
export const ANDROID_RELEASES_PAGE = 'https://github.com/M-Arbaoui/Nuta/releases/latest';

const API = 'https://api.github.com/repos/M-Arbaoui/Nuta/releases/latest';
const CACHE_KEY = 'nuta.androidRelease';
/** Long enough that the API is not asked on every page load, short enough that a
 *  fresh release shows up within one coffee. */
const CACHE_TTL_MS = 10 * 60 * 1000;

export interface AndroidRelease {
  /** The newest release's APK, or the releases page when it could not be resolved. */
  url: string;
  /** The tag without its `v`, when it was resolved. */
  version: string | null;
  /** The APK's size in bytes, so the page can say how big the download is. */
  size: number | null;
}

const FALLBACK: AndroidRelease = { url: ANDROID_RELEASES_PAGE, version: null, size: null };

interface Asset {
  name: string;
  browser_download_url: string;
  size?: number;
}

/**
 * The phone build out of a release's assets. The watch and TV builds sit beside
 * it and would install on the wrong device, so they are excluded by name.
 */
export function apkAsset(assets: Asset[]): Asset | null {
  return assets.find((asset) => /^nuta-.*\.apk$/i.test(asset.name) && !/wear|tv/i.test(asset.name)) ?? null;
}

function readCache(): AndroidRelease | null {
  try {
    const raw = sessionStorage.getItem(CACHE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as { at: number; release: AndroidRelease };
    if (!parsed?.release?.url || Date.now() - parsed.at > CACHE_TTL_MS) return null;
    return parsed.release;
  } catch {
    return null;
  }
}

function writeCache(release: AndroidRelease) {
  try {
    sessionStorage.setItem(CACHE_KEY, JSON.stringify({ at: Date.now(), release }));
  } catch {
    // A browser with storage disabled still gets the download; it just asks again.
  }
}

let inFlight: Promise<AndroidRelease> | null = null;

/** The newest release's APK. Cached per tab, and shared by every caller on the page. */
export function fetchAndroidRelease(): Promise<AndroidRelease> {
  const cached = readCache();
  if (cached) return Promise.resolve(cached);
  if (inFlight) return inFlight;
  inFlight = (async () => {
    try {
      const response = await fetch(API, { headers: { Accept: 'application/vnd.github+json' } });
      if (!response.ok) return FALLBACK;
      const body = (await response.json()) as { tag_name?: string; assets?: Asset[] };
      const asset = apkAsset(body.assets ?? []);
      if (!asset) return FALLBACK;
      const release: AndroidRelease = {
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

/**
 * The download as the page should show it. Starts on the releases page rather
 * than a pinned APK, so the first paint is already safe, and swaps to the
 * direct asset once the release is known.
 */
export function useAndroidRelease(): AndroidRelease {
  const [release, setRelease] = useState<AndroidRelease>(() => readCache() ?? FALLBACK);
  useEffect(() => {
    let alive = true;
    void fetchAndroidRelease().then((resolved) => {
      if (alive) setRelease(resolved);
    });
    return () => {
      alive = false;
    };
  }, []);
  return release;
}
