// Gathers what the site shares with the app, so that there is only one copy to keep up to date:
// themes, sounds, packs, guides and the agent kit. Everything it writes is ignored by git.
import { cpSync, existsSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { zipSync, strToU8 } from 'fflate';

const site = join(dirname(fileURLToPath(import.meta.url)), '..');
const repo = join(site, '..');
const assets = join(repo, 'app/src/main/assets');
const raw = join(repo, 'app/src/main/res/raw');
const docs = join(repo, 'docs');
const out = join(site, 'public/files');
const URL_BASE = 'https://ikkensei.zayarmoekaung.dev';

if (!existsSync(assets)) {
  throw new Error('The app is missing. On Vercel, turn on "Include files outside the root directory in the Build Step".');
}
rmSync(out, { recursive: true, force: true });
const write = (path, data) => {
  mkdirSync(dirname(path), { recursive: true });
  writeFileSync(path, data);
};
const json = (path) => JSON.parse(readFileSync(path, 'utf8'));
// The same input always gives the same zip
const zip = (files) => zipSync(files, { level: 9, mtime: new Date('2026-01-01T12:00:00') });
const folder = (path) => Object.fromEntries(readdirSync(path).map((n) => [n, new Uint8Array(readFileSync(join(path, n)))]));
const kb = (bytes) => Math.max(1, Math.round(bytes.length / 1024));

const catalog = { themes: [], soundPacks: [], languages: [] };

// Themes
const addTheme = (id, theme, extra) => {
  const file = zip({ 'pack.json': strToU8(JSON.stringify(theme, null, 2)) });
  write(join(out, `themes/${id}.zip`), file);
  catalog.themes.push({ id, ...extra, kb: kb(file), theme });
};
for (const id of ['neko', 'typewriter', 'techno', 'galaxy', 'ikkensei']) addTheme(id, json(join(assets, `themes/${id}.json`)), { inApp: true });
for (const id of ['thingyan', 'teashop', 'honour', 'senior']) addTheme(id, json(join(site, `packs/themes/${id}/pack.json`)), { inApp: false });

// Sounds
for (const name of readdirSync(raw).filter((n) => /^sound_.*\.wav$/.test(n))) {
  mkdirSync(join(out, 'sounds'), { recursive: true });
  cpSync(join(raw, name), join(out, 'sounds', name.slice('sound_'.length)));
}
const addSoundPack = (id, files, extra) => {
  const pack = JSON.parse(new TextDecoder().decode(files['pack.json']));
  for (const [name, data] of Object.entries(files)) write(join(out, `sound-packs/${id}/${name}`), data);
  const file = zip(files);
  write(join(out, `sound-packs/${id}.zip`), file);
  catalog.soundPacks.push({ id, ...extra, kb: kb(file), name: pack.name, description: pack.description });
};
for (const id of ['typewriter', 'techno']) addSoundPack(id, folder(join(assets, `sound_packs/${id}`)), { inApp: true });
addSoundPack('fartsichord', fartsichord(), { inApp: false });
addSoundPack('sad-violin', folder(join(docs, 'sound_packs/sad-violin')), { inApp: false });

/** Three fart sounds over two octaves, on the same keys as the techno pack's notes. */
function fartsichord() {
  const techno = json(join(assets, 'sound_packs/techno/pack.json'));
  const sounds = { low: 'sound_fart_wet.wav', high: 'sound_fart_squeaky.wav', plain: 'sound_fart.wav', fah: 'sound_fah.wav' };
  const keys = { default: 'plain', enter: 'fah', space: { sound: 'plain', semitones: -7 } };
  for (const [spot, note] of Object.entries(techno.keys)) {
    if (!note.sound?.startsWith('lead')) continue;
    keys[spot] = { sound: note.sound === 'lead_low' ? 'low' : 'high', semitones: note.semitones, label: note.label };
  }
  const pack = {
    name: 'Fartsichord', description: 'Baroque. Two octaves. No apologies.',
    sounds: Object.fromEntries(Object.entries(sounds).map(([id, file]) => [id, { file }])), keys,
  };
  return {
    'pack.json': strToU8(JSON.stringify(pack, null, 2)),
    ...Object.fromEntries(Object.values(sounds).map((file) => [file, new Uint8Array(readFileSync(join(raw, file)))])),
  };
}

// Language packs
for (const id of ['korean-in-burmese', 'klingon', 'romaji', 'thai']) {
  const path = join(docs, `language_packs/${id}.zip`);
  mkdirSync(join(out, 'languages'), { recursive: true });
  cpSync(path, join(out, `languages/${id}.zip`));
  const pack = json(join(docs, `language_packs/${id}/pack.json`));
  catalog.languages.push({ id, kb: kb(readFileSync(path)), name: pack.name, description: pack.description });
}

// The agent kit: one text for each kind of pack, made from the guides
const guides = { theme: 'THEMES.md', sound: 'SOUND_PACKS.md', language: 'LANGUAGE_PACKS.md' };
const guide = (file) => readFileSync(join(docs, file), 'utf8').replace(/\r\n/g, '\n')
  .replaceAll('](THEMES.md)', `](${URL_BASE}/agents/theme.md)`)
  .replaceAll('](SOUND_PACKS.md)', `](${URL_BASE}/agents/sound.md)`)
  .replaceAll('](LANGUAGE_PACKS.md)', `](${URL_BASE}/agents/language.md)`)
  .replace(/\]\(language_packs\/([\w-]+\.zip)\)/g, `](${URL_BASE}/files/languages/$1)`)
  .replace(/\]\(\.\.\/([^)]+)\)/g, '](https://github.com/zayarmoekaung/ikkensei/tree/main/$1)');
for (const [kind, file] of Object.entries(guides)) {
  const intro = readFileSync(join(site, `src/data/agent-${kind}.md`), 'utf8').replace(/\r\n/g, '\n').trim();
  write(join(site, `public/agents/${kind}.md`), `${intro}\n\n---\n\n${guide(file).trim()}\n`);
}
write(join(site, 'public/llms.txt'), `# Ikkensei

> A Burmese-first Android keyboard with no internet permission. It also types Japanese, Chinese, English and Korean in Burmese letters, partly as a joke. People can make their own themes, sound packs and language packs: zip files with a pack.json, data only.

## Making packs

- [Themes](${URL_BASE}/agents/theme.md): the look and sound of every key
- [Sound packs](${URL_BASE}/agents/sound.md): sounds for the whole keyboard
- [Language packs](${URL_BASE}/agents/language.md): keys, typing rules and words
- [Pack workshop](${URL_BASE}/workshop/): checks, previews and zips a pack in the browser

## About

- [Privacy policy](${URL_BASE}/privacy/)
- [Source](https://github.com/zayarmoekaung/ikkensei)
`);

cpSync(join(docs, 'store/feature-graphic.png'), join(out, 'share.png'));
write(join(site, 'src/generated/catalog.json'), JSON.stringify(catalog, null, 1));
console.log(`Prepared ${catalog.themes.length} themes, ${catalog.soundPacks.length} sound packs and ${catalog.languages.length} language packs.`);
