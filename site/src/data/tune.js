// The tune behind "Try it now": the finale of Piano Sonata No. 8, "Pathétique", by Ludwig van Beethoven (1770–1827),
// which is in the public domain. The arrangement is our own. It is played on the keys of the techno sound pack.

/** The keys of the notes, in semitones from the lowest C, and of the drums. */
export const NOTES = [
  'row4.1', 'row3.2', 'row4.2', 'row3.3', 'row4.3', 'row4.4', 'row3.5', 'row4.5', 'row3.6', 'row4.6', 'row3.7', 'row4.7',
  'row2.1', 'row1.2', 'row2.2', 'row1.3', 'row2.3', 'row2.4', 'row1.5', 'row2.5', 'row1.6', 'row2.6', 'row1.7', 'row2.7',
  'row2.8', 'row1.9', 'row2.9', 'row1.10', 'row2.10', 'row2.11',
];
export const DRUMS = { kick: 'row3.1', snare: 'row3.4', clap: 'row3.8', hat: 'row3.9', open_hat: 'row3.10' };

const BAR = 16; // sixteenths
const STEP = 60000 / 168 / 4; // at 168 beats a minute

// A bar to a line, in eighths. "-" holds the note before it, "." is a rest.
const MELODY = [
  '. . . . . 7 12 14',
  '15 - - 17 14 - - 15',
  '12 - - - 12 11 12 14',
  '15 14 15 17 19 - 19 -',
  '19 - - - - - 17 19',
  '20 - - - 14 - 15 17',
  '19 - - - 12 - 12 14',
  '15 - 15 17 14 - 14 15',
  '12 - . . . . 17 19',
  '20 - - - 14 - 15 17',
  '19 - - - 12 - 12 14',
  '15 - 15 17 14 - 14 15',
  '12 - 22 - - - 22 -',
  '22 20 19 17 15 14 12 11',
  '12 - 24 - - - 22 -',
  '22 20 19 17 15 14 12 11',
  '12 - 14 - 15 - 23 -',
];
const CHORDS = { Cm: [0, 3, 7], G: [7, 2, 11], Ab: [8, 3, 0], F: [5, 8, 0], C: [0, 4, 7] };
// The chords of each half bar, from the left hand
const HARMONY = [
  [], ['Cm', 'G'], ['Cm', 'Cm'], ['Cm', 'Ab'], ['G', 'G'], ['F', 'G'], ['Cm', 'Ab'], ['Cm', 'G'], ['Cm', 'Cm'],
  ['F', 'G'], ['Cm', 'Ab'], ['Cm', 'G'], ['Cm', 'C'], ['F', 'G'], ['Ab', 'C'], ['F', 'G'], ['Cm', 'G'],
];

function score() {
  const out = [];
  const START = 10; // the rests before the first note
  const add = (step, key, length = 1, sound) => {
    const at = step - START;
    // A key can't play two notes at once, so what was there first wins
    if (out.some((n) => n.key === key && at < n.at + n.length && n.at < at + length)) return;
    out.push({ at, key, length, ...(sound && { sound }) });
  };
  const note = (step, n, length) => add(step, NOTES[n], length);
  const drums = (step, ...names) => names.forEach((n) => add(step, DRUMS[n]));

  MELODY.forEach((line, bar) => {
    const eighths = line.split(' ');
    eighths.forEach((n, i) => {
      if (n === '-' || n === '.') return;
      let length = 1;
      while (eighths[i + length] === '-') length++;
      note(bar * BAR + i * 2, Number(n), length * 2);
    });
  });
  const end = MELODY.length * BAR;
  [0, 7, 12, 15, 24].forEach((n) => note(end, n, 3));
  [7, 19].forEach((n) => note(end + 6, n, 2));
  [0, 7, 12, 15, 19, 24].forEach((n) => note(end + 8, n, 12));

  // Beethoven left a gap here, and so it is filled
  const GAP = 8 * BAR;
  add(GAP + 4, 'space', 6, 'fah');
  drums(GAP, 'kick', 'clap', 'open_hat');
  [8, 10, 12, 13, 14, 15].forEach((s) => drums(GAP + s, 'snare'));

  for (let bar = 1; bar < MELODY.length; bar++) {
    if (bar === 8) continue;
    const full = bar > 8;
    for (let beat = 0; beat < 4; beat++) {
      const at = bar * BAR + beat * 4;
      const [root, ...others] = CHORDS[HARMONY[bar][beat >> 1]];
      drums(at, 'kick');
      if (beat % 2) drums(at, 'clap');
      drums(at + 2, 'open_hat');
      if (full) drums(at + 1, 'hat');
      if (full) drums(at + 3, 'hat');
      [2, 3].forEach((s) => note(at + s, root, 1));
      if (full) others.forEach((n) => note(at + 2, n, 1));
    }
    if (bar === 1 || bar === 9) drums(bar * BAR, 'clap');
    if (bar === 4) [12, 14, 15].forEach((s) => drums(bar * BAR + s, 'snare'));
  }
  for (let s = 0; s < BAR; s += s < 8 ? 2 : 1) drums(end - BAR + s, 'snare');
  for (const s of [0, 8]) drums(end + s, 'kick', 'clap', 'open_hat');
  drums(end + 6, 'snare');
  add(end + 8, 'space', 10, 'fah');

  return out
    .map((n) => ({ ...n, at: n.at * STEP, length: n.length * STEP }))
    .sort((a, b) => a.at - b.at);
}

/** [{at, key, length, sound?}] with times in milliseconds */
export const TUNE = score();
