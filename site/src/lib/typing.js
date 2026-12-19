// Typing Burmese in သင်ပုန်းကြီး order, as in engine/BurmeseEngine.kt, for text with the cursor at its end.

const E = '\u1031';
const VIRAMA = '\u1039';
const ASAT = '\u103A';
const WAIT = '\u200B';
const isConsonant = (c) => c !== undefined && ((c >= '\u1000' && c <= '\u1021') || c === '\u103F');
const isMedial = (c) => c >= '\u103B' && c <= '\u103E';

export function typeBurmese(text, typed) {
  const waiting = text.endsWith(WAIT + E);
  const cut = (n) => text.slice(0, text.length - n);
  if (typed === E) return waiting ? text : text + WAIT + E;
  if (isConsonant(typed) && typed.length === 1) {
    if (waiting) return cut(2) + typed + E;
    if (text.endsWith(VIRAMA + E)) return cut(1) + typed + E;
  }
  if (typed === VIRAMA && text.endsWith(E) && isConsonant(text.at(-2))) return cut(1) + VIRAMA + E;
  if (typed === VIRAMA && text.endsWith(ASAT) && isConsonant(text.at(-2)) && text.at(-2) !== 'င') return cut(1) + VIRAMA;
  if (typed.length === 1 && isMedial(typed)) {
    let n = 0;
    while (n < text.length && (isMedial(text.at(-1 - n)) || text.at(-1 - n) === E)) n++;
    if (isConsonant(text.at(-1 - n))) {
      const signs = text.slice(text.length - n);
      const medials = [...signs].filter(isMedial).concat(typed).sort().join('');
      return cut(n) + medials + (signs.includes(E) ? E : '');
    }
  }
  return finish(text) + typed;
}

/** Drops the mark that keeps a ေ apart while it waits for its letter. */
export const finish = (text) => (text.endsWith(WAIT + E) ? text.slice(0, -2) + E : text);

export function deleteBurmese(text) {
  if (!text.endsWith(E)) return [...text].slice(0, -1).join('');
  const last = text.at(-2);
  if (last === WAIT) return text.slice(0, -2);
  if (last !== undefined && (isMedial(last) || last === VIRAMA)) return text.slice(0, -2) + E;
  if (isConsonant(last)) return text.slice(0, -2) + (text.at(-3) === VIRAMA ? E : WAIT + E);
  return text.slice(0, -1);
}

const ROWS = ['ကခဂဃင', 'စဆဇဈဉ', 'ဋဌဍဎဏ', 'တထဒဓန', 'ပဖဗဘမ'];
function stackPair(upper, lower) {
  if (upper === 'င') return 'ကခဂဃဘ'.includes(lower) ? upper + ASAT + VIRAMA + lower : null;
  if (upper === 'သ' && lower === 'သ') return 'ဿ';
  if (upper === 'လ' && lower === 'လ') return upper + VIRAMA + lower;
  const row = ROWS.find((r) => r.includes(upper));
  const below = row?.indexOf(lower) ?? -1;
  const fits = { 0: below === 0 || below === 1, 2: below === 2 || below === 3, 4: below >= 0 }[row?.indexOf(upper)];
  return fits ? upper + VIRAMA + lower : null;
}

/** Stacks the last pair in the last word, as a double space does in the app. Null if there is none. */
export function stackLast(text) {
  const start = text.search(/[\u1000-\u103F]+$/);
  if (start < 0) return null;
  for (let i = text.length - 3; i >= start; i--) {
    const stacked = text[i + 1] === ASAT ? stackPair(text[i], text[i + 2]) : null;
    if (stacked) return text.slice(0, i) + stacked + text.slice(i + 3);
  }
  return null;
}

/** The keys to press for a Burmese word: ေ goes first, before its letter and everything stacked on it. */
export function keysFor(word) {
  const out = [];
  for (const c of word) {
    if (c !== E) {
      out.push(c);
      continue;
    }
    let at = out.length;
    while (at > 0 && isMedial(out[at - 1])) at--;
    out.splice(Math.max(0, at - 1), 0, E);
  }
  return out;
}
