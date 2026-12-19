// Plays key sounds like the app: the theme's sound, then the sound pack, then the standard click.
import { themeName } from './theme.js';

let context;
let output;
let muted = false;
const buffers = new Map();

export const isMuted = () => muted;
export function setMuted(value) {
  muted = value;
  if (muted) context?.suspend();
}

/** Browsers only allow sound after a tap, so this is called from one. */
function audio() {
  if (!context) {
    context = new AudioContext();
    // Keeps many keys at once from crackling
    output = new DynamicsCompressorNode(context, { threshold: -10, ratio: 12, attack: 0.002, release: 0.12 });
    output.connect(context.destination);
  }
  if (context.state === 'suspended' && !muted) context.resume();
  return context;
}

/** @param source a URL, or the bytes of a file */
function load(source) {
  if (!buffers.has(source)) {
    const bytes = typeof source === 'string' ? fetch(source).then((r) => r.arrayBuffer()) : Promise.resolve(source.slice().buffer);
    buffers.set(source, bytes.then((b) => audio().decodeAudioData(b)).catch(() => null));
  }
  return buffers.get(source);
}

/** Gets every sound of a pack ready, so that a tune starts on time. Call it from a tap. */
export function preload({ pack, source }, more = []) {
  audio();
  return Promise.all([...Object.values(pack.sounds).map(({ file }) => source(file)), ...more.map(builtIn)].map(load));
}

/** @returns a function that stops a held sound */
export function play(source, { semitones = 0, hold = false } = {}) {
  if (muted) return () => {};
  const ctx = audio();
  let node;
  let gain;
  let stopped = false;
  load(source).then((buffer) => {
    if (!buffer || (stopped && hold)) return;
    node = ctx.createBufferSource();
    gain = ctx.createGain();
    gain.gain.value = 0.6;
    node.buffer = buffer;
    node.loop = hold;
    node.playbackRate.value = 2 ** (semitones / 12);
    node.connect(gain).connect(output);
    node.start(0, 0, hold ? undefined : 2 * node.playbackRate.value);
  });
  return () => {
    stopped = true;
    if (!hold || !node) return;
    gain.gain.setTargetAtTime(0, ctx.currentTime, 0.02);
    node.stop(ctx.currentTime + 0.15);
  };
}

export const builtIn = (id) => `/files/sounds/${id}.wav`;

/** A sound pack from the site. @returns {{pack: object, source: (file: string) => string}} */
export async function fetchSoundPack(id) {
  const folder = `/files/sound-packs/${id}`;
  return { pack: await (await fetch(`${folder}/pack.json`)).json(), source: (file) => `${folder}/${file}` };
}

export function assignment(pack, key, spot) {
  const keys = pack.keys;
  // Themes call this key "abc", but sound packs call it "letters"
  const name = key.action === 'abc' ? 'letters' : themeName(key);
  const found = [name, spot, 'default'].find((n) => n && Object.hasOwn(keys, n));
  if (found === undefined) return null;
  const value = typeof keys[found] === 'string' ? { sound: keys[found] } : keys[found];
  return { ...value, ...pack.sounds[value.sound] };
}

/**
 * @param own files that a theme brings along, by the names that its keys use
 * @param anonymous every key sounds the same, as in password fields
 */
export function playKey(cell, { soundPack, own = {}, anonymous = false } = {}) {
  if (anonymous) return play(builtIn('click'));
  const id = cell.look.sound;
  if (id) return play(own[id] ?? builtIn(id));
  const found = soundPack && assignment(soundPack.pack, cell.key, cell.spot);
  if (found) return play(soundPack.source(found.file), { semitones: found.semitones, hold: found.play === 'hold' });
  return play(builtIn('click'));
}
