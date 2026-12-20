// Checks packs with the same rules as the app, but lists every problem instead of stopping at the first.
// Keep in step with Theme.kt, KeyStyle.kt, Themes.kt, SoundPack.kt, LanguagePack.kt, TypingRules.kt and PackWords.kt.
import { ACTIONS, FONTS, SHAPES, parseColor } from './theme.js';
import { TEXTURES } from './textures.js';

export const APP_SOUNDS = ['click', 'pop', 'wood', 'drum', 'bell', 'organ', 'fah', 'fart', 'fart_squeaky', 'fart_wet', 'womp'];
export const APP_SOUND_PACKS = ['typewriter', 'techno'];
const MANIFEST = 'pack.json';
const MB = 1024 * 1024;
const SOUND_FILE = /\.(wav|mp3|ogg|oga|m4a|aac|flac|opus|amr|3gp|mp4)$/i;
const PICTURE_FILE = /\.(png|jpe?g|webp|gif|bmp|heic|heif|avif)$/i;

const isObject = (x) => typeof x === 'object' && x !== null && !Array.isArray(x);
const text = (x) => (x === undefined || x === null ? '' : String(x)).trim();
const decode = (bytes) => new TextDecoder().decode(bytes).replace(/^\uFEFF/, '');

/** Takes the files out of the folder that pack.json is in, as the app does. Returns null without a pack.json. */
export function rootOf(files) {
  const found = [...files.keys()].filter((n) => (n === MANIFEST || n.endsWith(`/${MANIFEST}`)) && !n.startsWith('__MACOSX/'));
  if (!found.length) return null;
  return inside(files, found.sort((a, b) => a.length - b.length)[0].slice(0, -MANIFEST.length));
}
const inside = (files, folder) =>
  new Map([...files].filter(([name]) => name.startsWith(folder)).map(([name, bytes]) => [name.slice(folder.length), bytes]));

/**
 * @param files Map of names to bytes
 * @returns {{type: ?string, json: ?object, pack: ?object, files: Map, problems: string[], notes: string[]}}
 *   problems stop the app from importing it, notes don't
 */
export function checkPack(files) {
  const result = { type: null, json: null, pack: null, files, problems: [], notes: [] };
  const root = rootOf(files);
  if (!root) return { ...result, problems: ['There is no pack.json in it.'] };
  result.files = root;
  const bytes = root.get(MANIFEST);
  if (bytes.length > 256 * 1024) result.problems.push('pack.json is bigger than 256 KB.');
  let json;
  try {
    json = JSON.parse(decode(bytes));
  } catch (e) {
    result.problems.push(`pack.json isn't written correctly: ${e.message}`);
    return result;
  }
  if (!isObject(json)) {
    result.problems.push('pack.json has to be an object, in { }.');
    return result;
  }
  result.json = json;
  const check = { files: root, problem: (p) => result.problems.push(p), note: (n) => result.notes.push(n) };
  if (json.type === 'theme') result.type = 'theme';
  else if ('rows' in json || 'keys_like' in json) result.type = 'language';
  else if ('sounds' in json) result.type = 'sound';
  else {
    check.problem('It isn\'t clear what this is. A theme needs "type": "theme", a sound pack needs "sounds", and a language pack needs "rows" or "keys_like".');
    return result;
  }
  if (!text(json.name)) check.problem('It has no "name".');
  let total = 0;
  for (const [name, data] of root) {
    total += data.length;
    if (data.length > 20 * MB) check.problem(`“${name}” is bigger than 20 MB.`);
  }
  if (total > 50 * MB) check.note('All files together are over 50 MB. The zip itself has to stay under that.');
  if (text(json.description).length > 80) check.note('The description is longer than 80 characters. The rest will be cut off.');
  result.pack = { theme: checkTheme, sound: checkSounds, language: checkLanguage }[result.type](json, check);
  return result;
}

// Themes

const color = [(v) => v === 'none' || parseColor(v) !== null, 'a color like #FF8800, or none'];
const number = (from, to) => [(v) => typeof v === 'number' && Math.trunc(v) >= from && Math.trunc(v) <= to, `a number from ${from} to ${to}`];
const choice = (names) => [(v) => names.includes(v), `one of: ${names.join(', ')}`];
const name = [(v) => typeof v === 'string' && v.trim() !== '', 'a name'];
const PARTS = {
  color, color2: color, text: color, border: color, border_width: number(0, 6), glow: color, depth: number(0, 8),
  shape: choice(SHAPES), texture: name, texture_strength: number(0, 100), font: choice(FONTS),
  text_size: number(50, 150), width: number(50, 200), height: number(60, 150), sound: name,
};

function checkTheme(json, { files, problem, note }) {
  if (text(json.name).length > 40) note('The name is longer than 40 characters. The rest will be cut off.');
  const keys = json.keys ?? {};
  if (!isObject(keys)) {
    problem('“keys” has to be an object, in { }.');
    return null;
  }
  if (Object.keys(keys).length > 1000) problem('It has styles for more than 1,000 keys.');
  const styles = Object.entries(keys);
  if (json.background !== undefined) styles.push(['background', json.background]);
  if ('background' in keys) problem('“background” belongs beside “keys”, not in it.');
  const textures = new Set();
  const sounds = new Set();
  for (const [target, style] of styles) {
    if (/^row./.test(target) && !/^row\d+(\.\d+)?$/.test(target)) problem(`“${target}” isn't a place. Write row2 or row2.1.`);
    if (!isObject(style)) {
      problem(`The style of “${target}” has to be an object, in { }.`);
      continue;
    }
    for (const [id, value] of Object.entries(style)) {
      if (!Object.hasOwn(PARTS, id)) {
        note(`“${id}” of “${target}” isn't something a style can have, so it does nothing.`);
        continue;
      }
      const [fits, expected] = PARTS[id];
      if (!fits(value)) problem(`“${id}” of “${target}” has to be ${expected}.`);
      else if (id === 'texture') textures.add(value.trim());
      else if (id === 'sound') sounds.add(value.trim());
    }
    const known = /^row\d|^(default|letters|special|background)$/.test(target) || ACTIONS.includes(target);
    if (!known && [...target].length > 4) note(`No key is called “${target}”.`);
  }

  const pictures = {};
  const ownSounds = {};
  for (const id of textures) {
    const file = text(json.pictures?.[id]);
    if (file) {
      pictures[id] = file;
      if (!files.has(file)) problem(`“${file}” is missing.`);
      else if (!PICTURE_FILE.test(file)) note(`“${file}” doesn't look like a picture.`);
    } else if (id !== 'none' && !TEXTURES.includes(id)) problem(`There is no texture “${id}”. Use a name from “pictures”, or one of: ${TEXTURES.join(', ')}.`);
  }
  for (const id of sounds) {
    const entry = json.sounds?.[id];
    const file = text(isObject(entry) ? entry.file : entry);
    if (file) {
      ownSounds[id] = file;
      if (!files.has(file)) problem(`“${file}” is missing.`);
      else if (!SOUND_FILE.test(file)) note(`“${file}” doesn't look like a sound.`);
    } else if (!APP_SOUNDS.includes(id)) problem(`There is no sound “${id}”. Use a name from “sounds”, or one of: ${APP_SOUNDS.join(', ')}.`);
  }
  if (Object.keys(pictures).length > 64 || Object.keys(ownSounds).length > 64) problem('It has more than 64 pictures or sounds.');

  let soundPack = null;
  const folder = text(json.sound_pack);
  if (folder && !APP_SOUND_PACKS.includes(folder)) {
    const bundled = inside(files, `${folder}/`);
    if (!bundled.has(MANIFEST)) problem(`There is no “${folder}/pack.json”. “sound_pack” is typewriter, techno or the name of a folder in the zip.`);
    else {
      soundPack = checkPack(bundled);
      soundPack.problems.forEach((p) => problem(`Sound pack: ${p}`));
      soundPack.notes.forEach((n) => note(`Sound pack: ${n}`));
      if (soundPack.type && soundPack.type !== 'sound') problem(`“${folder}” isn't a sound pack.`);
    }
  }
  return { theme: { name: text(json.name), background: json.background, keys }, pictures, sounds: ownSounds, soundPack, builtInPack: APP_SOUND_PACKS.includes(folder) ? folder : null };
}

// Sound packs

function checkSounds(json, { files, problem, note }) {
  if (!isObject(json.sounds)) {
    problem('The pack lists no sounds.');
    return null;
  }
  const entries = Object.entries(json.sounds);
  if (entries.length > 64) problem('It has more than 64 sounds.');
  for (const [id, sound] of entries) {
    const file = isObject(sound) ? text(sound.file) : '';
    if (!file) {
      problem(`The sound “${id}” needs a file, as in { "file": "${id}.wav" }.`);
      continue;
    }
    if (!files.has(file)) problem(`“${file}” is missing.`);
    else if (!SOUND_FILE.test(file)) note(`“${file}” doesn't look like a sound.`);
    if (sound.play !== undefined && !['once', 'hold'].includes(sound.play)) problem(`“${sound.play}” isn't a way to play a sound. Use once or hold.`);
  }
  if (!isObject(json.keys) || !Object.keys(json.keys).length) {
    problem('The pack gives no key a sound.');
    return null;
  }
  for (const [key, value] of Object.entries(json.keys)) {
    const sound = isObject(value) ? value.sound : value;
    if (typeof sound !== 'string' || !Object.hasOwn(json.sounds, sound)) problem(`Key “${key}” uses “${sound}”, which isn't in the list of sounds.`);
    if (isObject(value)) {
      if (Math.abs(value.semitones ?? 0) > 12) note(`“semitones” of “${key}” is limited to -12 to 12.`);
      if (text(value.label).length > 4) note(`The label of “${key}” is cut to 4 characters.`);
    }
    if (/^row./.test(key) && !/^row\d+\.\d+$/.test(key)) note(`“${key}” matches no key. Places look like row2.1.`);
  }
  if (!('default' in json.keys)) note('There is no “default”, so keys that aren\'t named keep the standard click.');
  return { name: text(json.name), sounds: json.sounds, keys: json.keys };
}

// Language packs

function checkLanguage(json, { files, problem, note }) {
  const pack = {
    name: text(json.name).slice(0, 24),
    letters: (text(json.letters) || text(json.name)).slice(0, 4),
    comma: text(json.comma) || ', !',
    stop: text(json.stop) || '. ?',
    keysLike: text(json.keys_like) || null,
    rows: null,
    rules: {},
    words: null,
    spaces: json.spaces !== false,
  };
  if (text(json.name).length > 24) note('The name is longer than 24 characters. The rest will be cut off.');
  const split = (value, where) => {
    const keys = text(value).split(/\s+/).filter(Boolean);
    keys.filter((k) => k.length > 8).forEach((k) => problem(`“${k}” in ${where} is too long for a key. Put spaces between keys.`));
    return keys;
  };
  split(pack.comma, 'comma');
  split(pack.stop, 'stop');

  const capital = (row) => row.split(' ').map((k) => [k, k.toUpperCase()]);
  if (pack.keysLike === 'english') pack.rows = ['1 2 3 4 5 6 7 8 9 0', 'q w e r t y u i o p', 'a s d f g h j k l', 'z x c v b n m'].map(capital);
  else if (pack.keysLike) {
    if (pack.keysLike !== 'burmese') problem(`“${pack.keysLike}” isn't a keyboard to copy. Use english or burmese.`);
  } else if (!Array.isArray(json.rows)) problem('The pack lists no keys.');
  else {
    const rows = json.rows.map((row, i) => {
      const where = `row ${i + 1}`;
      const keys = split(isObject(row) ? row.keys : row, where);
      if (!keys.length) problem(`${where} has no keys.`);
      const shift = isObject(row) && text(row.shift) ? split(row.shift, where) : null;
      if (shift && shift.length !== keys.length) problem(`${where} has ${keys.length} keys, but ${shift.length} with shift.`);
      return keys.map((k, n) => [k, shift?.[n] ?? k.toUpperCase()]);
    });
    if (rows.length !== 3 && rows.length !== 4) problem(`It has ${rows.length} rows of keys. It needs 4, or 3 to get 1 to 0 above them.`);
    rows.forEach((row, i) => {
      const most = i === rows.length - 1 ? 10 : 12;
      if (row.length > most) problem(`row ${i + 1} has ${row.length} keys. There is room for ${most}.`);
    });
    pack.rows = rows.length === 3 ? [capital('1 2 3 4 5 6 7 8 9 0'), ...rows] : rows;
  }

  if (json.rules !== undefined) {
    if (!isObject(json.rules)) problem('“rules” has to be an object, in { }.');
    else {
      pack.rules = json.rules;
      const rules = Object.entries(json.rules);
      if (rules.length > 5000) problem('It has more than 5,000 rules.');
      for (const [typed, result] of rules) {
        if (!typed || /\s/.test(typed)) problem('A rule can\'t be empty or have a space in what is typed.');
        else if (typeof result !== 'string' || !result) problem(`The rule “${typed}” turns into nothing.`);
        else if (typed.length > 24 || result.length > 24) problem(`The rule “${typed.slice(0, 24)}” is too long.`);
      }
    }
  }
  const file = text(json.words);
  if (file) {
    if (!files.has(file)) problem(`“${file}” is missing.`);
    else pack.words = checkWords(decode(files.get(file)), { problem, note });
  }
  return pack;
}

function checkWords(list, { problem, note }) {
  if (list.includes('\uFFFD')) problem('The word list isn\'t saved as UTF-8.');
  const words = new Map();
  let bad = 0;
  list.split(/\r\n|\r|\n/).forEach((line, i) => {
    if (!line.trim() || line.startsWith('#')) return;
    const [spelling, ...found] = line.split('\t').map((f) => f.trim()).filter(Boolean);
    const all = found.length ? found : [spelling];
    if ((spelling.length > 32 || all.some((w) => w.length > 64)) && bad++ < 5) {
      problem(`Line ${i + 1} of the word list is too long. Spellings can have 32 characters, and words 64.`);
    }
    if (!found.length && / {2,}|[^\x00-\x7F] [^\x00-\x7F]/.test(spelling)) note(`Line ${i + 1} of the word list has no tab. Is there a tab between what is typed and the word?`);
    words.set(spelling, [...new Set([...(words.get(spelling) ?? []), ...all])]);
  });
  if (!words.size) problem('The word list is empty.');
  if (words.size > 200_000) problem('The word list has more than 200,000 lines.');
  return words;
}

/** Turns typed letters into others. The longest rule that fits wins. */
export function applyRules(rules, typed) {
  const longest = Math.max(0, ...Object.keys(rules).map((r) => r.length));
  let out = '';
  for (let at = 0; at < typed.length;) {
    let size = Math.min(longest, typed.length - at);
    while (size > 0 && !Object.hasOwn(rules, typed.slice(at, at + size))) size--;
    out += size ? rules[typed.slice(at, at + size)] : typed[at];
    at += size || 1;
  }
  return out;
}

/** The first words for what was typed, then those that start like it. */
export function suggest(words, typed, count = 4) {
  if (!typed || !words) return [];
  const found = new Set(words.get(typed) ?? []);
  for (const [spelling, all] of words) {
    if (found.size >= count) break;
    if (spelling !== typed && spelling.startsWith(typed)) found.add(all[0]);
  }
  return [...found].slice(0, count);
}
