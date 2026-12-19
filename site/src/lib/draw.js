// Draws a whole keyboard on one canvas, as ime/KeyDrawable.kt and theme/KeyShape.kt do in the app.
import { backgroundLook, blend, colorsOf, css, alpha, lookOf } from './theme.js';
import { spots } from './layouts.js';
import { tile } from './textures.js';

const WIDTH_DP = 411; // a usual phone
const ROW_DP = 56;
const EDGE_DP = 4;
const GLOW_DP = 3;
const SINK = 0.7;

const FAMILIES = {
  normal: '500 SIZE "Noto Sans Myanmar Variable", system-ui, sans-serif',
  bold: '700 SIZE "Noto Sans Myanmar Variable", system-ui, sans-serif',
  serif: '700 SIZE Georgia, "Noto Serif", "Noto Sans Myanmar Variable", serif',
  mono: '700 SIZE ui-monospace, Consolas, Menlo, "Noto Sans Myanmar Variable", monospace',
  handwriting: '700 SIZE "Comic Sans MS", "Segoe Print", "Noto Sans Myanmar Variable", cursive',
};
/** How far the middle of a label is below the middle of the key. */
const LABEL_DROP = { cat: 0.1, ghost: -0.02, cloud: 0.08, heart: -0.04, star: 0.03 };
const NOT_WIDE = new Set(['circle', 'diamond', 'heart', 'star', 'flower']);

const ICONS = {
  shift: 'M12,4L4.5,12H8.5V19H15.5V12H19.5Z',
  backspace: 'M8.5,5.5H20A1.5,1.5 0 0 1 21.5,7V17A1.5,1.5 0 0 1 20,18.5H8.5L2.5,12ZM11.5,9.5L16.5,14.5M16.5,9.5L11.5,14.5',
  emoji: 'M3.5,12a8.5,8.5 0,1 1,17 0a8.5,8.5 0,1 1,-17 0M8,14.2c1,1.7 2.4,2.5 4,2.5s3,-0.8 4,-2.5M8.6,9.8h0.8M14.6,9.8h0.8',
  enter: 'M20,6V13H4.5M9,8.5L4.5,13L9,17.5',
  language: 'M12,3A9,9 0 1 1 12,21A9,9 0 1 1 12,3ZM3,12H21M12,3C17,8 17,16 12,21M12,3C7,8 7,16 12,21',
};

/** @param dp pixels in a dp */
export function shapePath(shape, { x: left, y: top, w, h }, dp) {
  const p = new Path2D();
  if (w <= 0 || h <= 0) return p;
  if (NOT_WIDE.has(shape) && w > h * 1.5) shape = 'pill';
  const right = left + w;
  const bottom = top + h;
  const X = (part) => left + w * part;
  const Y = (part) => top + h * part;
  const r = Math.min(w, h) / 2;
  const cx = left + w / 2;
  const cy = top + h / 2;
  const round = (radius) => p.roundRect(left, top, w, h, Math.min(radius, r));
  const polygon = (...points) => {
    points.forEach(([a, b], i) => (i ? p.lineTo(a, b) : p.moveTo(a, b)));
    p.closePath();
  };
  const around = (degrees, radius) => [cx + Math.cos((degrees * Math.PI) / 180) * radius, cy + Math.sin((degrees * Math.PI) / 180) * radius];

  switch (shape) {
    case 'square': round(1.5 * dp); break;
    case 'soft': round(14 * dp); break;
    case 'pill': round(r); break;
    case 'circle': p.arc(cx, cy, r, 0, 2 * Math.PI); break;
    case 'cut': {
      const c = Math.min(8 * dp, r * 0.6);
      polygon([left + c, top], [right - c, top], [right, top + c], [right, bottom - c], [right - c, bottom], [left + c, bottom], [left, bottom - c], [left, top + c]);
      break;
    }
    case 'hexagon':
      if (w > h * 1.2) {
        const c = h * 0.28;
        polygon([left + c, top], [right - c, top], [right, cy], [right - c, bottom], [left + c, bottom], [left, cy]);
      } else polygon([cx, top], [right, Y(0.22)], [right, Y(0.78)], [cx, bottom], [left, Y(0.78)], [left, Y(0.22)]);
      break;
    case 'diamond': polygon([cx, top], [right, cy], [cx, bottom], [left, cy]); break;
    case 'ticket': {
      const c = Math.min(7 * dp, r * 0.5);
      const q = Math.PI / 2;
      p.moveTo(left + c, top);
      p.arc(right, top, c, 2 * q, q, true);
      p.arc(right, bottom, c, 3 * q, 2 * q, true);
      p.arc(left, bottom, c, 0, -q, true);
      p.arc(left, top, c, q, 0, true);
      p.closePath();
      break;
    }
    case 'cat': {
      const ear = Math.min(w * 0.38, h * 0.5);
      const brow = Y(0.2);
      const c = Math.min(Math.min(w, h * 0.8) * 0.42, 18 * dp);
      p.moveTo(left, brow + c);
      p.lineTo(left + ear * 0.08, top);
      p.lineTo(left + ear, brow);
      p.lineTo(right - ear, brow);
      p.lineTo(right - ear * 0.08, top);
      p.lineTo(right, brow + c);
      p.lineTo(right, bottom - c);
      p.quadraticCurveTo(right, bottom, right - c, bottom);
      p.lineTo(left + c, bottom);
      p.quadraticCurveTo(left, bottom, left, bottom - c);
      p.closePath();
      break;
    }
    case 'ghost': {
      const c = Math.min(w / 2, h * 0.5);
      const waves = Math.max(3, Math.floor((w / h) * 4));
      const step = w / waves;
      p.moveTo(left, Y(0.9));
      p.lineTo(left, top + c);
      p.quadraticCurveTo(left, top, left + c, top);
      p.lineTo(right - c, top);
      p.quadraticCurveTo(right, top, right, top + c);
      p.lineTo(right, Y(0.9));
      for (let i = 0; i < waves; i++) {
        const from = right - i * step;
        p.quadraticCurveTo(from - step * 0.25, Y(1.08), from - step * 0.5, Y(0.91));
        p.quadraticCurveTo(from - step * 0.75, Y(0.78), from - step, Y(0.9));
      }
      p.closePath();
      break;
    }
    case 'cloud':
      p.moveTo(X(0.2), bottom);
      p.bezierCurveTo(X(-0.06), bottom, X(-0.06), Y(0.42), X(0.17), Y(0.4));
      p.bezierCurveTo(X(0.14), Y(0.02), X(0.46), Y(-0.1), X(0.55), Y(0.2));
      p.bezierCurveTo(X(0.74), Y(0.02), X(0.92), Y(0.18), X(0.86), Y(0.42));
      p.bezierCurveTo(X(1.06), Y(0.46), X(1.04), bottom, X(0.8), bottom);
      p.closePath();
      break;
    case 'heart':
      p.moveTo(cx, Y(0.95));
      p.bezierCurveTo(X(-0.3), Y(0.52), X(0.06), Y(-0.12), cx, Y(0.2));
      p.bezierCurveTo(X(0.94), Y(-0.12), X(1.3), Y(0.52), cx, Y(0.95));
      p.closePath();
      break;
    case 'star': polygon(...Array.from({ length: 10 }, (_, i) => around(-90 + i * 36, i % 2 ? r * 0.72 : r * 1.15))); break;
    case 'flower':
      // The outline of six circles around a middle one
      polygon(...Array.from({ length: 120 }, (_, i) => {
        const off = ((((i * 3) % 60) + 90) % 60 - 30) * (Math.PI / 180);
        const d = r * 0.62;
        return around(-90 + i * 3, d * Math.cos(off) + Math.sqrt(Math.max(0, (r * 0.4) ** 2 - (d * Math.sin(off)) ** 2)));
      }));
      break;
    default: round(8 * dp);
  }
  return p;
}

function paint(ctx, look, path, box, dp, seed) {
  if (look.color2) {
    const face = ctx.createLinearGradient(0, box.y, 0, box.y + box.h);
    face.addColorStop(0, css(look.color));
    face.addColorStop(1, css(look.color2));
    ctx.fillStyle = face;
  } else ctx.fillStyle = css(look.color);
  ctx.fill(path);
  if (!look.texture) return;

  ctx.save();
  ctx.globalAlpha = look.strength / 100;
  if (look.picture) {
    const { width, height } = look.picture;
    const scale = Math.max(box.w / width, box.h / height);
    ctx.clip(path);
    ctx.drawImage(look.picture, box.x + (box.w - width * scale) / 2, box.y + (box.h - height * scale) / 2, width * scale, height * scale);
  } else if (look.texture === 'glass') {
    const glass = ctx.createLinearGradient(0, box.y, 0, box.y + box.h);
    [[0, 0.7], [0.48, 0.25], [0.5, 0]].forEach(([at, a]) => glass.addColorStop(at, `rgba(255,255,255,${a})`));
    glass.addColorStop(0.501, 'rgba(0,0,0,0)');
    glass.addColorStop(1, 'rgba(0,0,0,0.2)');
    ctx.fillStyle = glass;
    ctx.fill(path);
  } else {
    const image = tile(look.texture);
    if (image) {
      const pattern = ctx.createPattern(image, 'repeat');
      pattern.setTransform(new DOMMatrix().translate(((seed * 37) % 64) * dp, ((seed * 23) % 64) * dp).scale(dp / 2));
      ctx.fillStyle = pattern;
      ctx.fill(path);
    }
  }
  ctx.restore();
}

function drawKey(ctx, look, cell, dp, seed, down) {
  const depth = look.depth * dp;
  const edge = Math.max((look.borderWidth * dp) / 2, look.glow ? GLOW_DP * dp : 0);
  const spare = Math.max(0, cell.h * (1 - look.height / cell.percent)) / 2;
  const sink = down ? Math.max(depth * SINK, 1 * dp) : 0;
  const box = { x: cell.x + edge, y: cell.y + edge + spare + sink, w: cell.w - 2 * edge, h: cell.h - 2 * (edge + spare) - depth };
  const path = shapePath(look.shape, box, dp);
  ctx.lineJoin = 'round';

  if (look.glow) {
    ctx.strokeStyle = css(alpha(look.glow, 0.18 * look.glow[3]));
    for (let step = 4; step >= 1; step--) {
      ctx.lineWidth = look.borderWidth * dp + (2 * GLOW_DP * dp * step) / 4;
      ctx.stroke(path);
    }
  }
  const side = down ? depth * (1 - SINK) : depth;
  if (side > 0 && look.color[3] > 0) {
    ctx.fillStyle = css(alpha(blend(look.color2 ?? look.color, [0, 0, 0, 1], 0.45), 1));
    for (let d = side; d > 0; d -= 2 * dp) {
      ctx.save();
      ctx.translate(0, d);
      ctx.fill(path);
      ctx.restore();
    }
  }
  paint(ctx, look, path, box, dp, seed);
  if (look.borderWidth > 0) {
    ctx.strokeStyle = css(look.border);
    ctx.lineWidth = look.borderWidth * dp;
    ctx.stroke(path);
  }
  if (down) {
    ctx.fillStyle = css(alpha(look.text, 0.18));
    ctx.fill(path);
  }
  return box;
}

function drawLabel(ctx, look, key, box, dp, label, small) {
  const cx = box.x + box.w / 2;
  const cy = box.y + box.h * (0.5 + (LABEL_DROP[look.shape] ?? 0));
  ctx.fillStyle = ctx.strokeStyle = css(look.text);
  const icon = ICONS[key.action];
  if (icon && label === null) {
    const scale = (22 * dp * look.textSize) / 100 / 24;
    ctx.save();
    ctx.translate(cx - 12 * scale, cy - 12 * scale);
    ctx.scale(scale, scale);
    ctx.lineWidth = 1.8;
    ctx.lineCap = ctx.lineJoin = 'round';
    ctx.stroke(new Path2D(icon));
    ctx.restore();
  } else if (label) {
    const usual = key.action === 'text' ? 22 : 14;
    let size = (usual * dp * look.textSize) / 100;
    const font = FAMILIES[look.font] ?? FAMILIES.normal;
    ctx.font = font.replace('SIZE', `${size}px`);
    const room = box.w * 0.86;
    const width = ctx.measureText(label).width;
    if (width > room) ctx.font = font.replace('SIZE', `${(size *= room / width)}px`);
    ctx.textAlign = 'center';
    ctx.textBaseline = 'alphabetic';
    ctx.fillText(label, cx, cy + size * 0.34);
  }
  if (small) {
    ctx.globalAlpha = 0.7;
    ctx.font = `600 ${9 * dp}px system-ui, sans-serif`;
    ctx.textAlign = 'right';
    ctx.textBaseline = 'top';
    ctx.fillText(small, box.x + box.w - 2.5 * dp, box.y + 2 * dp);
    ctx.globalAlpha = 1;
  }
}

/** Burmese and Thai signs need something to hold on to. */
const withCircle = (label) => (/^\p{M}/u.test(label) ? '\u25CC' + label : label);

export function labelOf(key, layout, { shifted, masked } = {}) {
  if (masked && (key.action === 'text' || key.action === 'space' || key.label)) return '*';
  if (key.action === 'space') return layout.name;
  if (key.action === 'text') return withCircle(shifted ? key.shift : key.label);
  return key.label || null;
}

/**
 * Where every key goes when the keyboard is [width] wide, in the same unit.
 * @returns {{dp: number, height: number, cells: Array}}
 */
export function arrange(layout, theme, width, { anonymous = false, pictures } = {}) {
  const dp = width / WIDTH_DP;
  const colors = colorsOf(theme);
  const edge = EDGE_DP * dp;
  const gap = 2.5 * dp;
  const cells = [];
  let y = edge;
  for (const row of spots(layout)) {
    const looks = row.map(({ key, spot }) => lookOf(theme, colors, key, spot, { anonymous, pictures }));
    const percent = Math.max(...looks.map((l) => l.height));
    const total = row.reduce((sum, { key }, i) => sum + (key.weight * looks[i].width) / 100, 0);
    const height = (ROW_DP * dp * percent) / 100;
    let x = edge;
    row.forEach(({ key, spot }, i) => {
      const w = ((width - 2 * edge) * key.weight * looks[i].width) / 100 / total;
      cells.push({ key, spot, look: looks[i], percent, x: x + gap / 2, y: y + gap, w: w - gap, h: height - 2 * gap });
      x += w;
    });
    y += height;
  }
  return { dp, height: y + edge, cells };
}

/**
 * @param options.pressed cells that are down, by index
 * @param options.smallLabel gives the note or drum of a key, for sound packs that name them
 */
export function drawKeyboard(canvas, layout, theme, width, options = {}) {
  const place = arrange(layout, theme, width, options);
  const ratio = Math.min(globalThis.devicePixelRatio || 1, 3);
  const w = Math.round(width * ratio);
  const h = Math.round(place.height * ratio);
  if (canvas.width !== w || canvas.height !== h) {
    canvas.width = w;
    canvas.height = h;
  }
  const ctx = canvas.getContext('2d');
  ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
  ctx.clearRect(0, 0, width, place.height);
  const all = new Path2D();
  all.rect(0, 0, width, place.height);
  paint(ctx, backgroundLook(theme, colorsOf(theme), options.pictures), all, { x: 0, y: 0, w: width, h: place.height }, place.dp, 0);
  place.cells.forEach((cell, i) => {
    const down = options.pressed?.has(i) ?? false;
    const box = drawKey(ctx, cell.look, cell, place.dp, i + 1, down);
    drawLabel(ctx, cell.look, cell.key, box, place.dp, labelOf(cell.key, layout, options), options.smallLabel?.(cell.key, cell.spot));
  });
  return place;
}
