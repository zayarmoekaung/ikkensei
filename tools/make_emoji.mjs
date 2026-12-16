// Generates app/src/main/assets/emoji.txt from the Unicode data built into Node (20 or newer).
// Run from the project root: node tools/make_emoji.mjs
//
// One emoji per line, followed by its skin tone and gender variants, separated by tabs.
// Lines with only "#" start the next group. Phones hide the ones their font can't draw.
import { writeFileSync } from "node:fs";

const rgi = /^\p{RGI_Emoji}$/v; // "recommended for general interchange": the official emoji list
const TONES = ["🏻", "🏼", "🏽", "🏾", "🏿"];
const LOOSE = [...TONES, "🦰", "🦱", "🦲", "🦳"]; // only useful as part of another emoji
const ZWJ = "‍", VS = "️", MALE = `${ZWJ}♂${VS}`, FEMALE = `${ZWJ}♀${VS}`;
const PEOPLE = ["🧑", "👨", "👩"], CHILDREN = ["🧒", "👦", "👧"];
const toned = (e, tone) => { const [first, ...rest] = e; if (rest[0] === VS) rest.shift(); return first + tone + rest.join(""); };

const found = new Set();
const tryAdd = (e) => { if (rgi.test(e)) found.add(e); };

// Single characters, keycaps and flags
const singles = [];
for (let cp = 0x23; cp < 0x1FB00; cp++) {
  if (cp >= 0xD800 && cp < 0xE000) continue;
  const c = String.fromCodePoint(cp);
  for (const e of [c, c + VS]) if (rgi.test(e)) { found.add(e); singles.push(e); }
  if (cp < 0x40) tryAdd(c + VS + "⃣");
}
const letters = Array.from({ length: 26 }, (_, i) => String.fromCodePoint(0x1F1E6 + i));
for (const a of letters) for (const b of letters) tryAdd(a + b);
for (const region of ["gbeng", "gbsct", "gbwls"]) {
  tryAdd("🏴" + [...region].map((c) => String.fromCodePoint(0xE0000 + c.codePointAt(0))).join("") + "\u{E007F}");
}

// Two joined characters, then the longer combinations, which all follow a few patterns
for (const a of singles) for (const b of singles) tryAdd(a + ZWJ + b);
for (const a of PEOPLE) for (const b of PEOPLE) {
  tryAdd(a + ZWJ + "🤝" + ZWJ + b);
  tryAdd(a + ZWJ + "❤" + VS + ZWJ + b);
  tryAdd(a + ZWJ + "❤" + VS + ZWJ + "💋" + ZWJ + b);
}
const parents = [...PEOPLE.map((p) => [p]), ...PEOPLE.flatMap((a) => PEOPLE.map((b) => [a, b]))];
for (const p of parents) for (const c of CHILDREN) {
  tryAdd([...p, c].join(ZWJ));
  for (const d of CHILDREN) tryAdd([...p, c, d].join(ZWJ));
}

// Gather skin tones and genders under one neutral emoji
const neutral = (e) => {
  for (const g of [MALE, FEMALE]) if (e.endsWith(g) && found.has(e.slice(0, -g.length))) return e.slice(0, -g.length);
  // A sign may lose its variation selector when joined: ⛹️ + ♀️
  for (const g of [MALE, FEMALE]) if (e.endsWith(g) && found.has(e.slice(0, -g.length) + VS)) return e.slice(0, -g.length) + VS;
  for (const p of ["👨", "👩"]) {
    const n = "🧑" + e.slice(p.length);
    const job = e.startsWith(p + ZWJ) && !PEOPLE.concat(CHILDREN).some((x) => e.slice(p.length).includes(x));
    if (job && found.has(n)) return n;
  }
  return e;
};
const order = new Intl.Collator("en-u-co-emoji").compare;
const sorted = [...found].filter((e) => !LOOSE.includes(e)).sort(order);
const families = new Map();
for (const e of sorted) {
  const key = neutral(e);
  if (!families.has(key)) families.set(key, []);
  families.get(key).push(e);
}

// Unicode's order already keeps groups together, so only the first of each is needed
const groupStarts = ["😀", "👋", "🐵", "🍇", "🌍", "🎃", "👓", "🏧", "🏁"];
const out = [];
let group = 0, count = 0;
for (const base of sorted) {
  const family = families.get(base);
  if (!family) continue;
  while (group < groupStarts.length && order(base, groupStarts[group]) >= 0) { out.push("#"); group++; }
  family.sort((a, b) => (a === base ? -1 : b === base ? 1 : order(a, b)));
  const variants = family.flatMap((e) => {
    const tones = TONES.map((t) => toned(e, t)).filter((t) => rgi.test(t));
    return tones.length === 5 ? [e, ...tones] : [e];
  });
  out.push((variants.length > 1 ? [base, ...variants] : [base]).join("\t"));
  count += variants.length;
}
writeFileSync("app/src/main/assets/emoji.txt", out.join("\n") + "\n");
console.log(`${out.length - group} emoji in ${group} groups, ${count} with variants (Unicode ${process.versions.unicode})`);
