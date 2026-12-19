// The app's textures, pixel for pixel, as in theme/Textures.kt: white or black tiles, more or less see-through.

export const SIZE = 128;
const { abs, hypot, floor, PI, sin } = Math;
const mod = (a, b) => ((a % b) + b) % b;
const wave = (turns) => sin(2 * PI * turns);

function random(x, y, seed) {
  let h = (Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(seed, 1274126177)) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) & 0xffff) / 32767.5 - 1;
}

function noise2(x, y, across, down, seed) {
  const u = (x * across) / SIZE;
  const v = (y * down) / SIZE;
  const left = floor(u);
  const top = floor(v);
  const at = (i, j) => random((left + i) % across, (top + j) % down, seed);
  const smooth = (t) => t * t * (3 - 2 * t);
  const mix = (a, b, t) => a + (b - a) * t;
  const s = smooth(u - left);
  return mix(mix(at(0, 0), at(1, 0), s), mix(at(0, 1), at(1, 1), s), smooth(v - top));
}
const noise = (x, y, cells, seed) => noise2(x, y, cells, cells, seed);

function cells(x, y) {
  const size = 16;
  const count = SIZE / size;
  let near = Infinity;
  let next = Infinity;
  for (let i = -1; i <= 1; i++) for (let j = -1; j <= 1; j++) {
    const column = floor(x / size) + i;
    const row = floor(y / size) + j;
    const a = mod(column, count);
    const b = mod(row, count);
    const distance = hypot((column + 0.5 + random(a, b, 11) * 0.45) * size - x, (row + 0.5 + random(a, b, 12) * 0.45) * size - y);
    if (distance < near) [near, next] = [distance, near];
    else if (distance < next) next = distance;
  }
  return [near, next];
}

/** Kotlin's Random(seed), so that the stars are in the same places as in the app. */
export class KotlinRandom {
  constructor(seed) {
    const high = seed >> 31;
    this.s = [seed, high, 0, 0, ~seed];
    this.add = (seed << 10) ^ (high >>> 4);
    for (let i = 0; i < 64; i++) this.int();
  }
  int() {
    const s = this.s;
    let t = s[0];
    t ^= t >>> 2;
    const v = s[4];
    s[0] = s[1]; s[1] = s[2]; s[2] = s[3]; s[3] = v;
    t = t ^ (t << 1) ^ v ^ (v << 4);
    s[4] = t;
    this.add = (this.add + 362437) | 0;
    return (t + this.add) | 0;
  }
  bits(n) { return this.int() >>> (32 - n); }
  /** Only for powers of two, which is all that the textures need. */
  below(n) { return n === 1 ? (this.int(), 0) : this.bits(Math.log2(n)); }
  bool() { return this.bits(1) !== 0; }
  float() { return this.bits(24) / (1 << 24); }
}

function circuit() {
  const map = new Float32Array(SIZE * SIZE);
  const dot = (x, y, radius, light) => {
    for (let i = -radius; i <= radius; i++) for (let j = -radius; j <= radius; j++) {
      if (i * i + j * j <= radius * radius + 1) map[mod(y + j, SIZE) * SIZE + mod(x + i, SIZE)] = light;
    }
  };
  const r = new KotlinRandom(7);
  for (let n = 0; n < 11; n++) {
    let x = r.below(8) * 16 + 8;
    let y = r.below(8) * 16 + 8;
    dot(x, y, 3, 0.6);
    let across = r.bool();
    for (let turn = 0; turn < 3; turn++) {
      const step = r.bool() ? 1 : -1;
      const length = 16 * (1 + r.below(2));
      for (let i = 0; i < length; i++) {
        if (across) x += step; else y += step;
        dot(x, y, 0, 0.45);
      }
      across = !across;
    }
    dot(x, y, 3, 0.6);
  }
  return map;
}

function stars() {
  const map = new Float32Array(SIZE * SIZE);
  const r = new KotlinRandom(5);
  for (let n = 0; n < 70; n++) {
    const x = r.below(SIZE);
    const y = r.below(SIZE);
    const light = 0.35 + r.float() * 0.65;
    const reach = n % 9 === 0 ? 4 : 1;
    for (let i = -reach; i <= reach; i++) {
      const faded = light * (1 - abs(i) / (reach + 1));
      for (const [a, b] of [[x + i, y], [x, y + i]]) {
        const at = mod(b, SIZE) * SIZE + mod(a, SIZE);
        map[at] = Math.max(map[at], faded);
      }
    }
  }
  return map;
}

const fromMap = (make) => {
  let map;
  return (x, y) => (map ??= make())[y * SIZE + x];
};

const patterns = {
  paper: (x, y) => noise(x, y, 64, 1) * 0.35 + noise(x, y, 32, 2) * 0.3,
  wood: (x, y) => wave(y / 16 + noise(x, y, 2, 3) * 0.9 + noise(x, y, 4, 4) * 0.35) * 0.4 + noise(x, y * 4, 8, 5) * 0.15,
  metal: (x, y) => noise2(x, y, 1, 64, 6) * 0.45 + noise2(x, y, 4, 128, 7) * 0.25,
  leather: (x, y) => {
    const [near, next] = cells(x, y);
    return next - near < 2.2 ? -0.6 : 0.28 - near * 0.04;
  },
  marble: (x, y) => {
    const vein = 1 - abs(wave((x + y) / 64 + noise(x, y, 3, 8) * 0.9 + noise(x, y, 8, 9) * 0.35));
    return -(vein ** 4) * 0.6 + noise(x, y, 4, 10) * 0.1;
  },
  carbon: (x, y) => {
    const across = (floor(x / 8) + floor(y / 8)) % 2 === 0;
    return (across ? 0.28 : -0.32) * (0.4 + 0.6 * wave((across ? x % 8 : y % 8) / 14));
  },
  circuit: fromMap(circuit),
  stars: fromMap(stars),
  dots: (x, y) => (hypot((x % 16) - 7.5, (y % 16) - 7.5) < 4.2 ? 0.5 : 0),
  stripes: (x, y) => ((x + y) % 16 < 8 ? 0.3 : -0.12),
  checks: (x, y) => ((floor(x / 16) + floor(y / 16)) % 2 === 0 ? 0.3 : -0.2),
  scanlines: (_, y) => (y % 8 < 4 ? -0.35 : 0.1),
};

export const TEXTURES = ['glass', ...Object.keys(patterns)];

/** RGBA bytes of a tile. */
export function pixels(name) {
  const out = new Uint8ClampedArray(SIZE * SIZE * 4);
  for (let i = 0; i < SIZE * SIZE; i++) {
    const light = Math.max(-1, Math.min(1, patterns[name](i % SIZE, floor(i / SIZE))));
    out.fill(light > 0 ? 255 : 0, i * 4, i * 4 + 3);
    out[i * 4 + 3] = floor(abs(light) * 255);
  }
  return out;
}

const tiles = new Map();
export function tile(name) {
  if (!Object.hasOwn(patterns, name)) return null;
  if (!tiles.has(name)) {
    const canvas = document.createElement('canvas');
    canvas.width = canvas.height = SIZE;
    canvas.getContext('2d').putImageData(new ImageData(pixels(name), SIZE, SIZE), 0, 0);
    tiles.set(name, canvas);
  }
  return tiles.get(name);
}
