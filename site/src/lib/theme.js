// How a theme's styles add up, as in theme/Theme.kt and ime/KeyboardStyle.kt. Colors are [r, g, b, a].

export const SHAPES = ['rounded', 'square', 'soft', 'pill', 'circle', 'cut', 'hexagon', 'diamond', 'ticket', 'cat', 'ghost', 'cloud', 'heart', 'star', 'flower'];
export const FONTS = ['normal', 'bold', 'serif', 'mono', 'handwriting'];
export const ACTIONS = ['backspace', 'enter', 'space', 'shift', 'language', 'symbols', 'more_symbols', 'abc', 'emoji'];

const WHITE = [255, 255, 255, 1];
const DARK_TEXT = [0x1e, 0x1f, 0x22, 1];
const LIGHT = {
  background: [0xe4, 0xe7, 0xef, 1], key: WHITE, special: [0xcc, 0xd2, 0xe0, 1], text: DARK_TEXT, muted: [0x5a, 0x5e, 0x69, 1],
  accent: [0x5b, 0x6e, 0xe1, 1], onAccent: WHITE,
};

export function parseColor(text) {
  if (typeof text !== 'string') return null;
  const found = /^#([0-9a-f]{2})?([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})$/i.exec(text);
  if (!found) return null;
  const [a, r, g, b] = found.slice(1).map((x) => (x === undefined ? 255 : parseInt(x, 16)));
  return [r, g, b, a / 255];
}
export const css = ([r, g, b, a]) => `rgba(${r | 0}, ${g | 0}, ${b | 0}, ${a})`;
export const blend = (a, b, part) => a.map((x, i) => x + (b[i] - x) * part);
export const alpha = ([r, g, b], a) => [r, g, b, a];
const over = (top, below) => [0, 1, 2].map((i) => top[i] * top[3] + below[i] * (1 - top[3])).concat(1);

export function luminance([r, g, b]) {
  const [x, y, z] = [r, g, b].map((v) => ((v /= 255) <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4));
  return 0.2126 * x + 0.7152 * y + 0.0722 * z;
}
export const contrast = (a, b) => {
  const [x, y] = [luminance(a), luminance(b)].sort((m, n) => n - m);
  return (x + 0.05) / (y + 0.05);
};
/** Dark or white, whichever the app would pick. */
export const readableOn = (color) => (luminance(color) > 0.4 ? DARK_TEXT : WHITE);

/** A key's name in themes: the character it types, or what it does. */
export const themeName = (key) => (key.action === 'text' ? key.label : key.action);

/** Everything the theme says about a key. The narrower a style is, the more it counts. */
export function styleOf(theme, key, spot, anonymous = false) {
  const styles = theme.keys ?? {};
  const isLetter = key.action === 'text';
  const names = ['default', isLetter ? 'letters' : 'special', spot.split('.')[0], spot];
  if (!(isLetter && anonymous)) names.push(themeName(key));
  return Object.assign({}, ...names.filter((n) => n && Object.hasOwn(styles, n)).map((n) => styles[n]));
}

export function colorsOf(theme) {
  const background = parseColor(theme.background?.color);
  let colors = LIGHT;
  if (background) {
    const solid = alpha(background, 1);
    const text = readableOn(solid);
    colors = { ...LIGHT, background: solid, key: blend(solid, text, 0.16), special: blend(solid, text, 0.08), text, muted: blend(text, solid, 0.3) };
  }
  const enter = parseColor(styleOf(theme, { action: 'enter' }, '').color);
  if (enter) {
    const accent = over(enter, colors.background);
    colors = { ...colors, accent, onAccent: readableOn(accent) };
  }
  return colors;
}

/** @param pictures loaded images by the names that the theme gives them */
function textured(style, pictures) {
  const texture = style.texture && style.texture !== 'none' ? style.texture : null;
  const picture = (texture && pictures?.[texture]) || null;
  return { color2: parseColor(style.color2), texture, picture, strength: style.texture_strength ?? (picture ? 100 : 60) };
}

export function backgroundLook(theme, colors, pictures) {
  return { color: colors.background, ...textured(theme.background ?? {}, pictures) };
}

export function lookOf(theme, colors, key, spot, { anonymous = false, pictures } = {}) {
  const style = styleOf(theme, key, spot, anonymous);
  const own = style.color === 'none' ? [0, 0, 0, 0] : parseColor(style.color);
  const isText = key.action === 'text' || key.action === 'space';
  const plain = key.action === 'enter' ? colors.accent : isText ? colors.key : colors.special;
  const text = parseColor(style.text) ??
    (own ? readableOn(over(own, colors.background)) : key.action === 'enter' ? colors.onAccent : key.action === 'space' ? colors.muted : colors.text);
  const border = parseColor(style.border);
  return {
    ...textured(style, pictures),
    color: own ?? plain,
    text,
    border,
    borderWidth: border ? (style.border_width ?? 1) : 0,
    glow: parseColor(style.glow),
    depth: style.depth ?? 0,
    shape: style.shape ?? 'rounded',
    font: style.font ?? 'normal',
    textSize: style.text_size ?? 100,
    width: style.width ?? 100,
    height: style.height ?? 100,
    sound: style.sound ?? null,
  };
}

/** Colors for the web page around the keyboard, so that the whole site wears the theme. */
export function pageColors(theme) {
  const { background, accent, onAccent } = colorsOf(theme);
  const dark = luminance(background) < 0.2;
  const far = dark ? WHITE : DARK_TEXT;
  const near = dark ? [0, 0, 0, 1] : WHITE;
  const until = (color, towards, fits) => {
    for (let i = 0; i < 24 && !fits(color); i++) color = blend(color, towards, 0.1);
    return color;
  };
  // Middling backgrounds are fine behind keys, but not behind text
  const readable = (c) => contrast(c, far) >= 8;
  const page = until(background, near, readable);
  const page2 = until(blend(background, parseColor(theme.background?.color2) ?? background, dark ? 1 : 0.6), near, readable);
  const panel = dark ? blend(page, WHITE, 0.07) : blend(page, WHITE, 0.72);
  const onAll = (c) => [page, page2, panel].every((on) => contrast(c, on) >= 4.6);
  const ink = until(blend(far, accent, 0.12), far, (c) => [page, page2, panel].every((on) => contrast(c, on) >= 6.5));
  const soft = until(blend(ink, page, 0.25), ink, onAll);
  const link = until(accent, far, onAll);
  return {
    '--page': css(page),
    '--page2': css(page2),
    '--panel': css(panel),
    '--ink': css(ink),
    '--soft': css(soft),
    '--line': css(alpha(ink, 0.2)),
    '--accent': css(accent),
    '--accent-side': css(blend(accent, [0, 0, 0, 1], 0.45)),
    '--on-accent': css(onAccent),
    '--link': css(link),
  };
}
