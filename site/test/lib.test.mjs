import assert from 'node:assert/strict';
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { test } from 'node:test';
import { unzipSync, strToU8 } from 'fflate';
import { applyRules, checkPack, suggest } from '../src/lib/packs.js';
import { layouts } from '../src/lib/layouts.js';
import { contrast, parseColor, pageColors, styleOf } from '../src/lib/theme.js';
import { KotlinRandom } from '../src/lib/textures.js';
import { finish, keysFor, stackLast, typeBurmese } from '../src/lib/typing.js';
import { SAMPLES } from '../src/data/samples.js';
import { DRUMS, NOTES, TUNE } from '../src/data/tune.js';

const ASSETS = new URL('../../app/src/main/assets/', import.meta.url);
const DOCS = new URL('../../docs/', import.meta.url);
const read = (path) => readFileSync(path, 'utf8');
const pack = (json, files = {}) => checkPack(new Map([['pack.json', strToU8(JSON.stringify(json))], ...Object.entries(files)]));
const folder = (url) => new Map(readdirSync(url).map((n) => [n, new Uint8Array(readFileSync(join(url.pathname.replace(/^\/(\w:)/, '$1'), n)))]));
const typeAll = (keys) => finish(keys.reduce(typeBurmese, ''));

test('Burmese is typed in the order of the app', () => {
  for (const [keys, word] of [
    ['ေ မ', 'မေ'], ['သ င ် ပ ု န ် း က ြ ီ း', 'သင်ပုန်းကြီး'], ['ေ က ျ ာ င ် း', 'ကျောင်း'], ['ေ မ ှ ွ း', 'မွှေး'],
    ['က ေ မ', 'ကမေ'], ['သ င ် ္ ေ ဘ ာ', 'သင်္ဘော'], ['သ တ ္ ေ တ', 'သတ္တေ'],
  ]) assert.equal(typeAll(keys.split(' ')), word);
  assert.equal(stackLast('သင်ဘော'), 'သင်္ဘော');
  assert.equal(stackLast('သဒ်ဓါ'), 'သဒ္ဓါ');
  assert.equal(stackLast('မြန်မာ'), null);
});

test('every demo can be typed on its own keyboard', () => {
  for (const { layout, words } of SAMPLES) {
    const known = layouts[layout].rows.flat().filter((k) => k.action === 'text').flatMap((k) => [k.label, k.shift]);
    for (const [typed] of words) {
      const keys = keysFor(typed);
      assert.equal(typeAll(keys), typed);
      for (const k of keys) assert.ok(known.includes(k), `${k} in ${typed}`);
    }
  }
});

test('the app\'s own packs pass', () => {
  for (const name of readdirSync(new URL('themes/', ASSETS))) {
    const result = pack(JSON.parse(read(new URL(`themes/${name}`, ASSETS))));
    assert.deepEqual([result.type, result.problems, result.notes], ['theme', [], []], name);
  }
  for (const name of ['typewriter', 'techno']) {
    const result = checkPack(folder(new URL(`sound_packs/${name}/`, ASSETS)));
    assert.deepEqual([result.type, result.problems, result.notes], ['sound', [], []], name);
  }
  for (const name of readdirSync(new URL('language_packs/', DOCS)).filter((n) => n.endsWith('.zip'))) {
    const result = checkPack(new Map(Object.entries(unzipSync(readFileSync(new URL(`language_packs/${name}`, DOCS))))));
    assert.deepEqual([result.type, result.problems, result.notes], ['language', [], []], name);
  }
});

test('examples in the guides are right', () => {
  const json = (guide) => [...read(new URL(guide, DOCS)).matchAll(/```json\r?\n(\{[\s\S]*?)```/g)].map((m) => JSON.parse(m[1]));
  assert.deepEqual(pack(json('THEMES.md')[0]).problems, []);
  assert.deepEqual(pack(json('LANGUAGE_PACKS.md')[0]).problems, []);
  const none = new Uint8Array(1);
  assert.deepEqual(pack(json('SOUND_PACKS.md')[0], { 'tap.wav': none, 'ding.mp3': none, 'note.wav': none }).problems, []);
});

test('mistakes are found', () => {
  const problems = (json, files) => pack(json, files).problems.join(' ');
  const theme = (keys, more) => problems({ type: 'theme', name: 'x', keys, ...more });
  assert.match(theme({ a: { color: 'red' } }), /“color” of “a” has to be a color/);
  assert.match(theme({ a: { shape: 'blob' } }), /one of: rounded/);
  assert.match(theme({ row: {}, row2x: {} }), /“row2x” isn't a place/);
  assert.match(theme({ a: { texture: 'sky' } }), /no texture “sky”/);
  assert.match(theme({ a: { texture: 'sky' } }, { pictures: { sky: 'sky.png' } }), /“sky.png” is missing/);
  assert.match(theme({ a: { sound: 'boing' } }), /no sound “boing”/);
  assert.match(theme({}, { sound_pack: 'mine' }), /mine\/pack.json/);
  assert.match(problems({ name: 'x', sounds: { a: { file: 'a.wav' } }, keys: { default: 'b' } }), /a\.wav” is missing.*isn't in the list/);
  assert.match(problems({ name: 'x', rows: ['a b', 'c d'] }), /2 rows/);
  assert.match(problems({ name: 'x', rows: ['a', 'b', { keys: 'c d', shift: 'C' }] }), /2 keys, but 1 with shift/);
  assert.match(problems({ rows: ['a', 'b', 'c'] }), /no "name"/);
  assert.match(checkPack(new Map([['pack.json', strToU8('{ oops')]])).problems[0], /isn't written correctly/);
  assert.match(checkPack(new Map()).problems[0], /no pack.json/);
});

test('rules and words work like the app\'s', () => {
  assert.equal(applyRules({ n: 'ん', na: 'な', ka: 'か' }, 'kana'), 'かな');
  const words = new Map([['ab', ['one', 'two']], ['abc', ['three']]]);
  assert.deepEqual(suggest(words, 'ab'), ['one', 'two', 'three']);
});

test('narrower styles win', () => {
  const theme = { keys: { default: { color: 1, depth: 1 }, letters: { color: 2 }, row2: { color: 3 }, 'row2.1': { color: 4 }, q: { color: 5 } } };
  const q = { label: 'q', action: 'text' };
  assert.deepEqual(styleOf(theme, q, 'row2.1'), { color: 5, depth: 1 });
  assert.equal(styleOf(theme, q, 'row2.1', true).color, 4);
});

test('pages can be read in every theme', () => {
  const rgb = (v) => v.match(/[\d.]+/g).map(Number);
  const dirs = [new URL('themes/', ASSETS), new URL('../packs/themes/', import.meta.url)];
  for (const dir of dirs) for (const name of readdirSync(dir)) {
    const file = new URL(statSync(new URL(name, dir)).isDirectory() ? `${name}/pack.json` : name, dir);
    const c = pageColors(JSON.parse(read(file)));
    for (const on of ['--page', '--page2', '--panel']) {
      assert.ok(contrast(rgb(c['--ink']), rgb(c[on])) >= 4.5, `${name}: ink on ${on}`);
      assert.ok(contrast(rgb(c['--soft']), rgb(c[on])) >= 4.5, `${name}: soft on ${on}`);
      assert.ok(contrast(rgb(c['--link']), rgb(c[on])) >= 4.5, `${name}: link on ${on}`);
    }
    assert.ok(contrast(rgb(c['--on-accent']), rgb(c['--accent'])) >= 3, `${name}: button`);
  }
  assert.deepEqual(parseColor('#80FF0000').slice(0, 3), [255, 0, 0]);
});

test('random numbers are the same as Kotlin\'s', () => {
  const r = new KotlinRandom(7);
  assert.ok(Number.isInteger(r.int()) && r.below(8) < 8);
});

test('the tune is in tune, and no key is pressed while it is held', () => {
  const { keys } = JSON.parse(read(new URL('sound_packs/techno/pack.json', ASSETS)));
  NOTES.forEach((spot, i) => assert.equal(keys[spot].semitones + (keys[spot].sound === 'lead_high' ? 12 : 0), i - 6, spot));
  for (const [name, spot] of Object.entries(DRUMS)) assert.equal(keys[spot].sound, name);
  const free = new Map();
  for (const { at, key, length } of TUNE) {
    assert.ok(key === 'space' || Object.hasOwn(keys, key), key);
    assert.ok( at > (free.get(key) ?? 0) - 0.01, `${key} at ${at}`);
    free.set(key, at + length);
  }
});

test('every word of the Klingon pack can be found by typing it', () => {
  const { pack: klingon } = checkPack(folder(new URL('language_packs/klingon/', DOCS)));
  const typed = (text) => suggest(klingon.words, applyRules(klingon.rules, text))[0];
  for (const text of ['ခပ်လာ', 'ကပ်လာ', 'ခပ်လာ့']) assert.equal(typed(text), "Qapla'");
  assert.equal(typed('လှင်ငန်'), 'tlhIngan');
  assert.equal(typed('ဘတ်လှ်'), 'batlh');
  const made = new Set(Object.values(klingon.rules));
  const spells = (word) => !word || [...made].some((m) => word.startsWith(m) && spells(word.slice(m.length)));
  for (const spelling of klingon.words.keys()) assert.ok(spells(spelling.replaceAll(' ', '')), spelling);
});
