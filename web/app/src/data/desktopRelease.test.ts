// @vitest-environment happy-dom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { fetchDesktopRelease, windowsAsset } from './desktopRelease';

const EXE = { name: 'Nuta-1.11.1-win-x64.exe', browser_download_url: 'https://example.test/win.exe', size: 148_571_224 };
const BLOCKMAP = { name: 'Nuta-1.11.1-win-x64.exe.blockmap', browser_download_url: 'https://example.test/bm' };
const DMG = { name: 'Nuta-1.11.1-mac-arm64.dmg', browser_download_url: 'https://example.test/mac.dmg' };

function release(assets: { name: string; browser_download_url: string; size?: number }[], tag = 'v1.11.1') {
  return { ok: true, json: async () => ({ tag_name: tag, assets }) } as unknown as Response;
}

describe('windowsAsset', () => {
  it('takes the installer', () => {
    expect(windowsAsset([DMG, EXE])?.name).toBe('Nuta-1.11.1-win-x64.exe');
  });

  it('never takes a blockmap or another platform', () => {
    expect(windowsAsset([BLOCKMAP, DMG])).toBeNull();
  });
});

describe('fetchDesktopRelease', () => {
  beforeEach(() => sessionStorage.clear());
  afterEach(() => vi.restoreAllMocks());

  it('reports the installer, its version and its size', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => release([DMG, EXE])));
    await expect(fetchDesktopRelease()).resolves.toEqual({
      url: 'https://example.test/win.exe',
      version: '1.11.1',
      size: 148_571_224,
    });
  });

  it('is unavailable when the release carries no installer', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => release([DMG])));
    await expect(fetchDesktopRelease()).resolves.toEqual({ url: null, version: null, size: null });
  });

  it('is unavailable when the API refuses or the network throws', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => ({ ok: false, status: 403 }) as unknown as Response));
    await expect(fetchDesktopRelease()).resolves.toEqual({ url: null, version: null, size: null });
    vi.stubGlobal('fetch', vi.fn(async () => {
      throw new Error('offline');
    }));
    await expect(fetchDesktopRelease()).resolves.toEqual({ url: null, version: null, size: null });
  });
});
