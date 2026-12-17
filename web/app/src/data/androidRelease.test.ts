// @vitest-environment happy-dom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ANDROID_RELEASES_PAGE, apkAsset, fetchAndroidRelease } from './androidRelease';

const PHONE = { name: 'Nuta-v1.11.1.apk', browser_download_url: 'https://example.test/Nuta-v1.11.1.apk', size: 85_034_494 };
const WATCH = { name: 'Nuta-wear-v1.11.1.apk', browser_download_url: 'https://example.test/wear.apk' };
const TV = { name: 'Nuta-tv-v1.11.1.apk', browser_download_url: 'https://example.test/tv.apk' };

function release(assets: { name: string; browser_download_url: string; size?: number }[], tag = 'v1.11.1') {
  return { ok: true, json: async () => ({ tag_name: tag, assets }) } as unknown as Response;
}

describe('apkAsset', () => {
  it('takes the phone build', () => {
    expect(apkAsset([PHONE])?.name).toBe('Nuta-v1.11.1.apk');
  });

  it('never takes the watch or TV build', () => {
    expect(apkAsset([WATCH, TV])).toBeNull();
    expect(apkAsset([WATCH, PHONE, TV])?.name).toBe('Nuta-v1.11.1.apk');
  });

  it('ignores anything that is not an APK', () => {
    expect(apkAsset([{ name: 'Nuta-v1.11.1.aab', browser_download_url: 'x' }])).toBeNull();
  });
});

describe('fetchAndroidRelease', () => {
  beforeEach(() => {
    sessionStorage.clear();
    vi.restoreAllMocks();
  });
  afterEach(() => vi.restoreAllMocks());

  it('points at the newest release asset and reports its version', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => release([WATCH, PHONE])));
    await expect(fetchAndroidRelease()).resolves.toEqual({
      url: PHONE.browser_download_url,
      version: '1.11.1',
      size: PHONE.size,
    });
  });

  it('falls back to the releases page when the API refuses, never to a pinned APK', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => ({ ok: false, status: 403 }) as unknown as Response));
    await expect(fetchAndroidRelease()).resolves.toEqual({ url: ANDROID_RELEASES_PAGE, version: null, size: null });
  });

  it('falls back when the network throws', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => {
      throw new Error('offline');
    }));
    await expect(fetchAndroidRelease()).resolves.toEqual({ url: ANDROID_RELEASES_PAGE, version: null, size: null });
  });

  it('falls back when the release carries no phone asset', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => release([WATCH])));
    await expect(fetchAndroidRelease()).resolves.toEqual({ url: ANDROID_RELEASES_PAGE, version: null, size: null });
  });

  it('asks the API once, then answers from the cache', async () => {
    const spy = vi.fn(async () => release([PHONE]));
    vi.stubGlobal('fetch', spy);
    await fetchAndroidRelease();
    await fetchAndroidRelease();
    expect(spy).toHaveBeenCalledTimes(1);
  });
});
