// The app's keyboards, as in layout/KeyboardLayout.kt.

const split = (s) => s.split(' ');
const keys = (plain, shifted) => {
  const shift = shifted ? split(shifted) : null;
  return split(plain).map((label, i) => ({ label, shift: shift ? shift[i] : label.toUpperCase(), action: 'text', weight: 1 }));
};
const special = (action, weight, label = '') => ({ label, shift: label, action, weight });
const sign = (pair) => {
  const [label, shift = label] = split(pair);
  return { label, shift, action: 'text', weight: 1 };
};

const bottom = (mode, comma, stop) => [
  mode, special('language', 1.1), special('emoji', 1.1), sign(comma), special('space', 2.8), sign(stop), special('enter', 1.5),
];
const letterRow = (row, edge = 1.5) => [special('shift', edge), ...row, special('backspace', edge)];
const symbolsKey = special('symbols', 1.5, '?123');

const burmeseRows = (digits, comma, stop) => [
  keys(digits, 'ဍ ဎ ဋ ၏ ဩ ဪ ရ * ( )'),
  keys('ဆ တ န မ အ ပ က င သ စ ဟ', 'ဈ ဝ ဣ ၎င်း ဤ ၌ ဥ ၍ ဿ ဏ ဧ'),
  keys('ေ ျ ိ ် ါ ့ ြ ု ူ း', 'ဗ ှ ီ ္ ွ ံ ဲ ဒ ဓ ဂ'),
  letterRow(keys('ဖ ထ ခ လ ဘ ည ာ', 'ဇ ဌ ဃ ဠ ယ ဉ ဦ')),
  bottom(symbolsKey, comma, stop),
];
const DIGITS = '1 2 3 4 5 6 7 8 9 0';

export const layouts = {
  burmese: { id: 'burmese', name: 'မြန်မာ', letters: 'ကခဂ', rows: burmeseRows('၁ ၂ ၃ ၄ ၅ ၆ ၇ ၈ ၉ ၀', '၊ !', '။ ?') },
  english: {
    id: 'english', name: 'English', letters: 'ABC',
    rows: [
      keys(DIGITS), keys('q w e r t y u i o p'), keys('a s d f g h j k l'), letterRow(keys('z x c v b n m')),
      bottom(symbolsKey, ', !', '. ?'),
    ],
  },
  burglish: { id: 'burglish', name: 'ဘားဂလစ်ရှ်', letters: 'ကခဂ', rows: burmeseRows(DIGITS, ', !', '. ?') },
  burkana: { id: 'burkana', name: 'ဘားခနာ かな', letters: 'ကခဂ', rows: burmeseRows(DIGITS, '、 ！', '。 ？') },
  buryin: { id: 'buryin', name: 'ဘားယင်း 拼音', letters: 'ကခဂ', rows: burmeseRows(DIGITS, '， ！', '。 ？') },
  burrean: { id: 'burrean', name: 'ဘားရီးယန်း 한글', letters: 'ကခဂ', rows: burmeseRows(DIGITS, ', !', '. ?') },
};

export function symbolsOf(layout) {
  return {
    ...layout,
    rows: [
      keys(DIGITS), keys('@ # $ % & - + ( ) /'), keys('* " \' : ; ! ? _ = ~'),
      [special('symbols', 1.5, '?123'), ...keys('[ ] { } < > \\'), special('backspace', 1.5)],
      bottom(special('abc', 1.5, layout.letters), ',', '.'),
    ],
  };
}

/** A layout from a checked language pack, see packs.js. */
export function layoutOfPack(pack) {
  if (pack.keysLike === 'burmese') {
    return { id: 'pack', keys: 'burmese', name: pack.name, letters: pack.letters, rows: burmeseRows(DIGITS, pack.comma, pack.stop) };
  }
  const rows = pack.rows.map((row) => row.map(([label, shift]) => ({ label, shift, action: 'text', weight: 1 })));
  const last = rows.pop();
  return {
    id: 'pack', name: pack.name, letters: pack.letters,
    rows: [...rows, letterRow(last, last.length > 8 ? 1.1 : 1.5), bottom(symbolsKey, pack.comma, pack.stop)],
  };
}

/** Every key with its place, as in "row2.1". Columns count only the keys that type a character. */
export function spots(layout) {
  return layout.rows.map((row, i) => {
    let column = 0;
    return row.map((key) => ({ key, spot: key.action === 'text' ? `row${i + 1}.${++column}` : '' }));
  });
}

/** Moves every key that types a character to a random place, like the app's shuffle mode. */
export function shuffled(layout) {
  const all = layout.rows.flat().filter((k) => k.action === 'text');
  for (let i = all.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [all[i], all[j]] = [all[j], all[i]];
  }
  return { ...layout, rows: layout.rows.map((row) => row.map((k) => (k.action === 'text' ? all.pop() : k))) };
}
