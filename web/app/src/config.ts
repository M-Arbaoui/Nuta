/** Build-time configuration, from Vite's `VITE_*` environment variables. */
export const config = {
  /** Pinned in development by the manifest `key` (web/extension/wxt.config.ts). */
  chromiumExtensionId: import.meta.env.VITE_EXTENSION_ID_CHROMIUM || DEV_EXTENSION_ID,
  /** The extension packages (web/extension: `pnpm package` copies them into public/downloads). */
  extensionChromeUrl: import.meta.env.VITE_EXTENSION_CHROME_URL || '/downloads/bitchord-extension-chrome.zip',
  extensionFirefoxUrl: import.meta.env.VITE_EXTENSION_FIREFOX_URL || '/downloads/bitchord-extension-firefox.zip',
  /** The version the zips above hold, for the "update available" notice. */
  extensionManifestUrl: import.meta.env.VITE_EXTENSION_MANIFEST_URL || '/downloads/extension.json',
  /* The Android download is resolved at runtime from the newest release
     (data/androidRelease.ts), so there is no pinned APK here to go stale. */
  /**
   * Nuta's Listen Together server (backend/, deployed on Render). It is fixed here
   * rather than read from a build variable: the deployed site's variable had been
   * set to the site's own origin, which serves this app and no party API, so a
   * party could never connect. Settings → Listen Together still accepts a custom
   * server at runtime, and that wins over this.
   */
  partyServerUrl: 'https://nuta-f5b9.onrender.com',
} as const;
