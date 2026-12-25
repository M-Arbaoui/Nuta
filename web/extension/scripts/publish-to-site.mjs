// Zips the built extension for the site's Extension page and writes the
// manifest the page checks for updates:
//
//   web/app/public/downloads/nuta-extension-chrome (<version>).zip
//   web/app/public/downloads/nuta-extension-firefox (<version>).zip
//   web/app/public/downloads/extension.json    { version, builtAt, files }
//
// Each zip holds the extension's own files, with manifest.json at its root and
// no folder wrapped around them: addons.mozilla.org rejects a zip whose root is
// a directory, and a browser's "load unpacked" only wants a folder on disk.
// Extracting the zip gives that folder, named after the zip.
//
//   corepack pnpm --dir web/extension package   (builds both, then runs this)

import { mkdirSync, readdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { join, relative, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { zipSync } from 'fflate';

const output = fileURLToPath(new URL('../.output/', import.meta.url));
const target = fileURLToPath(new URL('../../app/public/downloads/', import.meta.url));
mkdirSync(target, { recursive: true });
// Each version's zips are named for it; the previous ones go.
for (const name of readdirSync(target)) if (/^(nuta|bitchord)-extension-.*\.zip$/.test(name)) rmSync(join(target, name));

function filesUnder(dir) {
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    return statSync(path).isDirectory() ? filesUnder(path) : [path];
  });
}

const builds = { chrome: 'chrome-mv3', firefox: 'firefox-mv3' };
const files = {};
let version;

for (const [browser, folder] of Object.entries(builds)) {
  const root = join(output, folder);
  const manifest = JSON.parse(readFileSync(join(root, 'manifest.json'), 'utf8'));
  if (version && manifest.version !== version) {
    throw new Error(`Chrome and Firefox builds disagree on the version (${version} vs ${manifest.version}); rebuild both`);
  }
  version = manifest.version;

  // The version in brackets, on the zip only: "nuta-extension-chrome (0.4.4)".
  // The files inside sit at the root, so this zip is what Mozilla is given.
  const name = `nuta-extension-${browser} (${manifest.version}).zip`;
  const entries = {};
  for (const file of filesUnder(root)) {
    entries[relative(root, file).split(sep).join('/')] = readFileSync(file);
  }
  writeFileSync(join(target, name), zipSync(entries, { level: 9 }));
  files[browser] = name;
  console.log(`${folder} -> app/public/downloads/${name} (manifest.json at the root, v${version})`);
}

writeFileSync(
  join(target, 'extension.json'),
  `${JSON.stringify({ version, builtAt: new Date().toISOString(), files }, null, 2)}\n`,
);
console.log(`app/public/downloads/extension.json (v${version})`);
