// A keyboard to play with: one canvas for the looks, and a real button over each key.
import { drawKeyboard, labelOf } from './draw.js';
import { layouts, shuffled, symbolsOf } from './layouts.js';
import { assignment, builtIn, fetchSoundPack, play, playKey } from './sounds.js';
import { deleteBurmese, finish, stackLast, typeBurmese } from './typing.js';

const NAMES = {
  shift: 'Shift', backspace: 'Delete', enter: 'Enter', space: 'Space', language: 'Switch language', emoji: 'Emoji',
  symbols: 'Symbols', abc: 'Letters',
};
const EMOJI = ['😺', '🔥', '🫡', '💅', '🤡', '🙏', '✨', '🖖'];
const DOUBLE_SPACE_MILLIS = 500;

const packs = new Map();
const soundPack = (id) => {
  if (!packs.has(id)) packs.set(id, fetchSoundPack(id));
  return packs.get(id);
};

export class Keyboard {
  /**
   * @param root an empty element that is as wide as the keyboard should be
   * @param options.onText called with everything typed so far, on each change
   * @param options.onLanguage called when 🌐 is tapped. Without it, the key switches between Burmese and English.
   */
  constructor(root, { layout = layouts.burmese, theme, onText, onLanguage } = {}) {
    Object.assign(this, { root, layout, theme, onText, onLanguage });
    this.text = '';
    this.shift = false;
    this.symbols = false;
    this.modes = { shuffle: false, password: false };
    this.pressed = new Set();
    this.extra = {};
    this.canvas = document.createElement('canvas');
    this.canvas.setAttribute('aria-hidden', 'true');
    this.keys = document.createElement('div');
    this.keys.className = 'kb-keys';
    this.keys.setAttribute('role', 'group');
    this.keys.setAttribute('aria-label', 'Keyboard. Use the arrow keys to move.');
    root.classList.add('kb');
    root.append(this.canvas, this.keys);
    this.#listen();
    this.setTheme(theme);
    new ResizeObserver(() => this.draw()).observe(root);
    document.fonts?.ready.then(() => this.draw());
    document.fonts?.load('700 20px "Noto Sans Myanmar Variable"', 'ကခဂ').then(() => this.draw());
  }

  get anonymous() { return this.modes.shuffle || this.modes.password; }

  /** @param extra pictures, sounds and a sound pack that aren't from the site, for the pack workshop */
  setTheme(theme, extra = {}) {
    this.theme = theme;
    this.extra = extra;
    this.sounds = extra.soundPack ?? null;
    if (!extra.soundPack && theme.sound_pack) {
      soundPack(theme.sound_pack).then((pack) => {
        if (this.theme !== theme) return;
        this.sounds = pack;
        this.draw();
      });
    }
    this.draw();
  }

  setLayout(layout) {
    this.layout = layout;
    this.symbols = this.shift = false;
    this.#arrange();
  }

  setMode(name, on) {
    this.modes[name] = on;
    this.#arrange();
  }

  setText(text) {
    this.text = text;
    this.onText?.(this.text.replaceAll('\u200B', ''), this);
  }

  #arrange() {
    const base = this.symbols ? symbolsOf(this.layout) : this.layout;
    this.shown = this.modes.shuffle ? shuffled(base) : base;
    this.untilShuffle = 3 + Math.floor(Math.random() * 4);
    this.draw();
  }

  draw() {
    const width = this.root.clientWidth;
    if (!width || !this.theme) return;
    this.shown ??= this.layout;
    const state = { shifted: this.shift, masked: this.modes.password };
    this.place = drawKeyboard(this.canvas, this.shown, this.theme, width, {
      ...state,
      anonymous: this.anonymous,
      pictures: this.extra.pictures,
      pressed: this.pressed,
      smallLabel: (key, spot) => (this.sounds && !this.anonymous ? assignment(this.sounds.pack, key, spot)?.label : null),
    });
    this.root.style.height = `${this.place.height}px`;
    const { cells, height } = this.place;
    while (this.keys.children.length > cells.length) this.keys.lastChild.remove();
    while (this.keys.children.length < cells.length) {
      const button = document.createElement('button');
      button.type = 'button';
      button.tabIndex = this.keys.children.length ? -1 : 0;
      this.keys.append(button);
    }
    cells.forEach((cell, i) => {
      const button = this.keys.children[i];
      button.style.cssText = `left:${(cell.x / width) * 100}%;top:${(cell.y / height) * 100}%;width:${(cell.w / width) * 100}%;height:${(cell.h / height) * 100}%`;
      const name = NAMES[cell.key.action] ?? labelOf(cell.key, this.shown, state);
      if (button.ariaLabel !== name) button.ariaLabel = name;
    });
  }

  #listen() {
    const indexOf = (target) => [...this.keys.children].indexOf(target);
    const held = new Map();
    this.keys.addEventListener('pointerdown', (e) => {
      const i = indexOf(e.target);
      if (i < 0 || e.button) return;
      e.target.setPointerCapture(e.pointerId);
      held.set(e.pointerId, this.press(i));
    });
    const up = (e) => {
      held.get(e.pointerId)?.();
      held.delete(e.pointerId);
    };
    this.keys.addEventListener('pointerup', up);
    this.keys.addEventListener('pointercancel', up);
    this.keys.addEventListener('contextmenu', (e) => e.preventDefault());
    this.keys.addEventListener('keydown', (e) => {
      const i = indexOf(e.target);
      if (i < 0) return;
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        if (!e.repeat) setTimeout(this.press(i), 120);
        return;
      }
      const next = this.#neighbour(i, e.key);
      if (next === null) return;
      e.preventDefault();
      e.target.tabIndex = -1;
      this.keys.children[next].tabIndex = 0;
      this.keys.children[next].focus();
    });
  }

  #neighbour(i, arrow) {
    const { cells } = this.place;
    if (arrow === 'ArrowLeft') return Math.max(0, i - 1);
    if (arrow === 'ArrowRight') return Math.min(cells.length - 1, i + 1);
    if (arrow !== 'ArrowUp' && arrow !== 'ArrowDown') return null;
    const middle = (c) => c.x + c.w / 2;
    const others = cells.map((c, n) => [c, n]).filter(([c]) => (arrow === 'ArrowUp' ? c.y < cells[i].y - 1 : c.y > cells[i].y + 1));
    if (!others.length) return i;
    const row = (arrow === 'ArrowUp' ? Math.max : Math.min)(...others.map(([c]) => c.y));
    return others.filter(([c]) => c.y === row).sort(([a], [b]) => Math.abs(middle(a) - middle(cells[i])) - Math.abs(middle(b) - middle(cells[i])))[0][1];
  }

  /** Presses a key. @returns a function that lets it go */
  press(i) {
    const cell = this.place.cells[i];
    const stop = playKey(cell, { soundPack: this.sounds, own: this.extra.sounds, anonymous: this.anonymous });
    this.pressed.add(i);
    this.draw();
    this.#act(cell.key);
    return () => {
      stop();
      this.pressed.delete(i);
      if (this.modes.shuffle && cell.key.action === 'text' && --this.untilShuffle <= 0) this.#arrange();
      else this.draw();
    };
  }

  #act(key) {
    const burmese = this.layout.id === 'burmese' || this.layout.keys === 'burmese' || this.layout.id.startsWith('bur');
    const lastSpace = this.lastSpace;
    this.lastSpace = null;
    switch (key.action) {
      case 'text': {
        const typed = this.shift ? key.shift : key.label;
        this.shift = false;
        this.setText(burmese ? typeBurmese(this.text, typed) : this.text + typed);
        break;
      }
      case 'space': {
        const now = performance.now();
        const stacked = burmese && lastSpace && now - lastSpace < DOUBLE_SPACE_MILLIS && stackLast(this.text.slice(0, -1));
        this.lastSpace = stacked ? null : now;
        this.setText(stacked || `${finish(this.text)} `);
        break;
      }
      case 'backspace': this.setText(burmese ? deleteBurmese(this.text) : [...this.text].slice(0, -1).join('')); break;
      case 'enter': this.setText(''); break;
      case 'shift': this.shift = !this.shift; break;
      case 'emoji': this.setText(finish(this.text) + EMOJI[Math.floor(Math.random() * EMOJI.length)]); break;
      case 'language':
        if (this.onLanguage) this.onLanguage();
        else this.setLayout(this.layout.id === 'burmese' ? layouts.english : layouts.burmese);
        break;
      case 'symbols': case 'abc':
        this.symbols = !this.symbols;
        this.#arrange();
        break;
    }
    this.draw();
  }

  /**
   * Plays a tune by itself, without typing anything.
   * @param tune [{at, key, length, sound}] in order, with times in milliseconds and keys by place, such as "row2.1",
   *   or "space". With a sound, the key plays that one of the app's sounds instead of its own.
   */
  async perform(tune, { signal } = {}) {
    const places = new Map(this.place.cells.map((cell, i) => [cell.key.action === 'space' ? 'space' : cell.spot, i]));
    const steps = new Map();
    const at = (n) => steps.get(n) ?? steps.set(n, { on: [], off: [] }).get(n);
    tune.forEach((note) => {
      at(note.at).on.push(note);
      at(note.at + note.length * 0.85).off.push(note);
    });
    const held = new Map();
    const letGo = (note) => {
      held.get(note)?.();
      held.delete(note);
      this.pressed.delete(places.get(note.key));
    };
    const start = performance.now();
    for (const when of [...steps.keys()].sort((a, b) => a - b)) {
      // Counted from the start, so that small delays don't add up
      const left = start + when - performance.now();
      if (left > 0) await new Promise((done) => setTimeout(done, left));
      if (signal?.aborted) break;
      const { on, off } = steps.get(when);
      off.forEach(letGo);
      for (const note of on) {
        const i = places.get(note.key);
        held.set(note, note.sound ? play(builtIn(note.sound)) : playKey(this.place.cells[i], { soundPack: this.sounds }));
        this.pressed.add(i);
      }
      this.draw();
    }
    [...held.keys()].forEach(letGo);
    this.draw();
    return !signal?.aborted;
  }

  /** Types by itself, one key at a time. Stops early if [signal] is aborted. */
  async demo(keys, { signal, pause = 170 } = {}) {
    const wait = (ms) => new Promise((done) => setTimeout(done, ms));
    for (const k of keys) {
      if (signal?.aborted) return false;
      let i = this.place.cells.findIndex(({ key }) => key.action === 'text' && key.label === k);
      if (i < 0) {
        i = this.place.cells.findIndex(({ key }) => key.action === 'text' && key.shift === k);
        const shift = this.place.cells.findIndex(({ key }) => key.action === 'shift');
        if (i < 0 || shift < 0) continue;
        const letGo = this.press(shift);
        await wait(70);
        letGo();
        await wait(60);
      }
      const letGo = this.press(i);
      await wait(80);
      letGo();
      await wait(pause - 80);
    }
    return !signal?.aborted;
  }
}
