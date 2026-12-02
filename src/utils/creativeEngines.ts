import { Frame } from '../types/sprite';
import { getFrameCompositePixels } from './morphUtils';

export type ShatterStyleId = 'crumble' | 'bisect' | 'frost' | 'coin';

export type FactionGeneId = 'royal_gold' | 'inferno' | 'frost' | 'venom' | 'shadow';
export type GearHeadId = 'none' | 'crown' | 'visor' | 'mage_hat' | 'horns';
export type GearWeaponId = 'none' | 'sword' | 'staff' | 'axe';

export const SHATTER_STYLES: { id: ShatterStyleId; label: string }[] = [
  { id: 'crumble', label: 'Brick Crumble' },
  { id: 'bisect', label: 'Blade Bisect' },
  { id: 'frost', label: 'Ice Shatter' },
  { id: 'coin', label: 'Coin Pop' }
];

export const FACTION_GENES: {
  id: FactionGeneId;
  label: string;
  hueShift: number;
  primary: string;
  accent: string;
}[] = [
  { id: 'royal_gold', label: 'Royal Gold', hueShift: 0, primary: '#facc15', accent: '#ef4444' },
  { id: 'inferno', label: 'Inferno', hueShift: -28, primary: '#dc2626', accent: '#f97316' },
  { id: 'frost', label: 'Frostbite', hueShift: 165, primary: '#38bdf8', accent: '#e0f2fe' },
  { id: 'venom', label: 'Venom', hueShift: 88, primary: '#22c55e', accent: '#a3e635' },
  { id: 'shadow', label: 'Shadow', hueShift: 240, primary: '#7c3aed', accent: '#f43f5e' }
];

export const GEAR_HEADS: { id: GearHeadId; label: string }[] = [
  { id: 'none', label: 'No Helm' },
  { id: 'crown', label: 'Crown' },
  { id: 'visor', label: 'Visor' },
  { id: 'mage_hat', label: 'Mage Hat' },
  { id: 'horns', label: 'Horns' }
];

export const GEAR_WEAPONS: { id: GearWeaponId; label: string }[] = [
  { id: 'none', label: 'No Weapon' },
  { id: 'sword', label: 'Sword' },
  { id: 'staff', label: 'Staff' },
  { id: 'axe', label: 'Axe' }
];

function makeFrame(
  name: string,
  pixels: string[],
  durationMs = 100,
  sfx: Frame['sfx'] = 'none'
): Frame {
  return {
    id: `gen-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    name,
    durationMs,
    sfx,
    layers: [
      {
        id: `layer-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
        name: 'Generated',
        visible: true,
        locked: false,
        opacity: 1,
        blendMode: 'normal',
        pixels
      }
    ]
  };
}

function warpNearest(
  src: string[],
  w: number,
  h: number,
  shiftX: number,
  shiftY: number,
  scaleX: number,
  scaleY: number,
  angleDeg: number
): string[] {
  const out = new Array(w * h).fill('');
  const cx = w / 2;
  const cy = h / 2;
  const rad = (-angleDeg * Math.PI) / 180;
  const cosA = Math.cos(rad);
  const sinA = Math.sin(rad);

  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const dx = x - shiftX - cx;
      const dy = y - shiftY - cy;
      const rx = (dx * cosA - dy * sinA) / Math.max(0.5, scaleX);
      const ry = (dx * sinA + dy * cosA) / Math.max(0.5, scaleY);
      const sx = Math.round(rx + cx);
      const sy = Math.round(ry + cy);
      if (sx >= 0 && sx < w && sy >= 0 && sy < h) {
        const c = src[sy * w + sx];
        if (c) out[y * w + x] = c;
      }
    }
  }
  return out;
}

// Engine #1: Finger-Path Puppet Choreographer
export function choreographFingerPath(
  sourceFrame: Frame,
  width: number,
  height: number,
  rawPath: { x: number; y: number }[],
  options: {
    frameCount?: number;
    squashStretch?: boolean;
    addSmearTrail?: boolean;
    autoAttachSfx?: boolean;
  } = {}
): Frame[] {
  if (rawPath.length < 2) return [];
  const count = Math.max(3, Math.min(12, options.frameCount ?? 6));
  const squash = options.squashStretch ?? true;
  const smear = options.addSmearTrail ?? true;
  const attachSfx = options.autoAttachSfx ?? true;
  const base = getFrameCompositePixels(sourceFrame, width, height);

  const cum: number[] = [0];
  for (let i = 1; i < rawPath.length; i++) {
    cum.push(
      cum[i - 1] + Math.hypot(rawPath[i].x - rawPath[i - 1].x, rawPath[i].y - rawPath[i - 1].y)
    );
  }
  const totalLen = Math.max(0.001, cum[cum.length - 1]);
  const samples: { x: number; y: number }[] = [];
  for (let k = 0; k < count; k++) {
    const targetD = (k / Math.max(1, count - 1)) * totalLen;
    let seg = 0;
    while (seg < cum.length - 2 && cum[seg + 1] < targetD) seg++;
    const segLen = Math.max(1e-5, cum[seg + 1] - cum[seg]);
    const t = Math.max(0, Math.min(1, (targetD - cum[seg]) / segLen));
    samples.push({
      x: rawPath[seg].x + (rawPath[seg + 1].x - rawPath[seg].x) * t,
      y: rawPath[seg].y + (rawPath[seg + 1].y - rawPath[seg].y) * t
    });
  }

  return samples.map((pt, idx) => {
    const prev = samples[Math.max(0, idx - 1)];
    const next = samples[Math.min(samples.length - 1, idx + 1)];
    const vx = (next.x - prev.x) * width;
    const vy = (next.y - prev.y) * height;
    const speed = Math.hypot(vx, vy);
    const shiftX = Math.round((pt.x - 0.5) * width * 0.78);
    const shiftY = Math.round((pt.y - 0.5) * height * 0.78);

    const stretch = squash ? Math.min(0.24, speed * 0.032) : 0;
    const horiz = Math.abs(vx) >= Math.abs(vy);
    const scaleX = !squash
      ? 1
      : idx === samples.length - 1 && speed < 2.2
        ? 1.15
        : horiz
          ? 1 + stretch
          : 1 - stretch * 0.65;
    const scaleY = !squash
      ? 1
      : idx === samples.length - 1 && speed < 2.2
        ? 0.85
        : horiz
          ? 1 - stretch * 0.65
          : 1 + stretch;

    const px = warpNearest(
      base,
      width,
      height,
      shiftX,
      shiftY,
      scaleX,
      scaleY,
      speed > 2.5 ? Math.max(-16, Math.min(16, vx * 1.4)) : 0
    );

    if (smear && speed >= 2.0) {
      const tx = vx > 0.6 ? -1 : vx < -0.6 ? 1 : 0;
      const ty = vy > 0.6 ? -1 : vy < -0.6 ? 1 : 0;
      for (let step = 1; step <= 2; step++) {
        for (let y = 0; y < height; y++) {
          for (let x = 0; x < width; x++) {
            const sx = x - tx * step;
            const sy = y - ty * step;
            if (sx < 0 || sx >= width || sy < 0 || sy >= height) continue;
            if (!px[y * width + x] && px[sy * width + sx]) {
              px[y * width + x] = '#7dd3fc';
            }
          }
        }
      }
    }

    let sfx: Frame['sfx'] = 'none';
    if (attachSfx) {
      if (vy < -2.2) sfx = 'jump';
      else if (speed >= 4.2) sfx = 'slash';
      else if (idx === samples.length - 1 && pt.y > 0.55) sfx = 'step';
    }
    return makeFrame(`Puppet_${idx + 1}`, px, speed > 3.8 ? 85 : 110, sfx);
  });
}

// Engine #2: Destructible Shatter & Break Physics Lab
export function generateShatterFrames(
  sourceFrame: Frame,
  width: number,
  height: number,
  style: ShatterStyleId,
  frameCount = 6
): Frame[] {
  const base = getFrameCompositePixels(sourceFrame, width, height);
  let minX = width, minY = height, maxX = -1, maxY = -1;
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      if (base[y * width + x]) {
        if (x < minX) minX = x;
        if (x > maxX) maxX = x;
        if (y < minY) minY = y;
        if (y > maxY) maxY = y;
      }
    }
  }
  if (maxX < minX) return [];
  const cx = (minX + maxX) / 2;
  const cy = (minY + maxY) / 2;
  const floorY = Math.min(height - 1, maxY);

  const chunks: { sx: number; sy: number; c: string; vx: number; vy: number }[] = [];
  for (let y = minY; y <= maxY; y++) {
    for (let x = minX; x <= maxX; x++) {
      const c = base[y * width + x];
      if (!c) continue;
      const hash = ((x * 73856093) ^ (y * 19349663)) & 0xff;
      const dx = x - cx;
      const dy = y - cy;
      const dist = Math.max(0.5, Math.hypot(dx, dy));
      let vx = 0, vy = 0, col = c;
      if (style === 'crumble') {
        vx = (dx / dist) * (1.2 + (hash % 7) * 0.35);
        vy = -1.6 - (hash % 5) * 0.45;
      } else if (style === 'bisect') {
        const up = dx + dy * 0.8 < 0;
        vx = up ? -2.4 : 2.4;
        vy = up ? -1.8 : 0.7;
      } else if (style === 'frost') {
        const rSpd = 2.8 + (hash % 6) * 0.55;
        vx = (dx / dist) * rSpd;
        vy = (dy / dist) * rSpd - 0.8;
        col = (hash & 1) === 0 ? '#7dd3fc' : '#e0f2fe';
      } else {
        const ang = (hash / 255) * Math.PI * 2;
        vx = Math.cos(ang) * 2.5;
        vy = -3.2 + Math.sin(ang) * 1.4;
        col = (hash & 1) === 0 ? '#facc15' : '#f59e0b';
      }
      chunks.push({ sx: x, sy: y, c: col, vx, vy });
    }
  }

  const out: Frame[] = [];
  const gravity = style === 'frost' ? 3.4 : 6.8;
  for (let f = 0; f < frameCount; f++) {
    const t = f * 0.28;
    const buf = new Array(width * height).fill('');
    chunks.forEach(ch => {
      const px = Math.round(ch.sx + ch.vx * t);
      let pyF = ch.sy + ch.vy * t + 0.5 * gravity * t * t;
      if (pyF > floorY && style !== 'frost') {
        pyF = floorY - (pyF - floorY) * 0.45;
      }
      const py = Math.round(pyF);
      if (px >= 0 && px < width && py >= 0 && py < height) {
        buf[py * width + px] = ch.c;
      }
    });
    if (style === 'bisect' && f === 0) {
      for (let k = 0; k < Math.min(width, height); k++) {
        buf[(height - 1 - k) * width + k] = '#ffffff';
      }
    }
    const sfx: Frame['sfx'] =
      f === 0
        ? style === 'bisect'
          ? 'slash'
          : style === 'coin'
            ? 'coin'
            : 'boom'
        : f === 2 && style === 'crumble'
          ? 'hit'
          : 'none';
    out.push(makeFrame(`${style}_${f + 1}`, buf, 95, sfx));
  }
  return out;
}

function shiftHexHue(hex: string, deg: number): string {
  const m = /^#?([0-9a-f]{6})$/i.exec(hex.trim());
  if (!m) return hex;
  const num = parseInt(m[1], 16);
  const r = ((num >> 16) & 255) / 255;
  const g = ((num >> 8) & 255) / 255;
  const b = (num & 255) / 255;
  const max = Math.max(r, g, b), min = Math.min(r, g, b);
  const d = max - min;
  const v = max;
  const s = max === 0 ? 0 : d / max;
  if (s < 0.24 || v < 0.18) return hex;
  let h = 0;
  if (d !== 0) {
    if (max === r) h = ((g - b) / d + (g < b ? 6 : 0)) * 60;
    else if (max === g) h = ((b - r) / d + 2) * 60;
    else h = ((r - g) / d + 4) * 60;
  }
  h = (((h + deg) % 360) + 360) % 360;
  const c = v * s;
  const x = c * (1 - Math.abs(((h / 60) % 2) - 1));
  const mVal = v - c;
  let rr = 0, gg = 0, bb = 0;
  if (h < 60) [rr, gg, bb] = [c, x, 0];
  else if (h < 120) [rr, gg, bb] = [x, c, 0];
  else if (h < 180) [rr, gg, bb] = [0, c, x];
  else if (h < 240) [rr, gg, bb] = [0, x, c];
  else if (h < 300) [rr, gg, bb] = [x, 0, c];
  else [rr, gg, bb] = [c, 0, x];
  const toHex = (n: number) => Math.round((n + mVal) * 255).toString(16).padStart(2, '0');
  return `#${toHex(rr)}${toHex(gg)}${toHex(bb)}`;
}

// Engine #3: Swap-Gear Genetics Forge
export function generateSwapGearVariant(
  sourceFrame: Frame,
  width: number,
  height: number,
  geneId: FactionGeneId,
  headId: GearHeadId,
  weaponId: GearWeaponId
): Frame {
  const gene = FACTION_GENES.find(g => g.id === geneId) || FACTION_GENES[0];
  const base = getFrameCompositePixels(sourceFrame, width, height);
  let minX = width, minY = height, maxX = -1, maxY = -1;
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      if (base[y * width + x]) {
        if (x < minX) minX = x;
        if (x > maxX) maxX = x;
        if (y < minY) minY = y;
        if (y > maxY) maxY = y;
      }
    }
  }
  const out = base.map(c => (c && gene.hueShift !== 0 ? shiftHexHue(c, gene.hueShift) : c));
  const hx = maxX >= minX ? Math.round((minX + maxX) / 2) : Math.floor(width / 2);
  const hy = maxY >= minY ? minY : Math.floor(height / 4);
  const wx = maxX >= minX ? Math.min(width - 2, maxX + 1) : Math.floor((width * 3) / 4);
  const wy = maxY >= minY ? Math.round(minY + (maxY - minY) * 0.55) : Math.floor(height / 2);

  const put = (x: number, y: number, col: string) => {
    if (x >= 0 && x < width && y >= 0 && y < height) out[y * width + x] = col;
  };

  if (headId === 'crown') {
    for (let dx = -2; dx <= 2; dx++) put(hx + dx, hy - 1, gene.primary);
    put(hx - 2, hy - 2, gene.primary);
    put(hx, hy - 2, gene.accent);
    put(hx + 2, hy - 2, gene.primary);
  } else if (headId === 'visor') {
    for (let dx = -2; dx <= 2; dx++) {
      put(hx + dx, hy - 1, gene.primary);
      put(hx + dx, hy, '#090d16');
    }
    put(hx, hy - 2, gene.accent);
  } else if (headId === 'mage_hat') {
    for (let dx = -3; dx <= 3; dx++) put(hx + dx, hy - 1, gene.primary);
    for (let dx = -2; dx <= 2; dx++) put(hx + dx, hy - 2, gene.primary);
    for (let dx = -1; dx <= 1; dx++) put(hx + dx, hy - 3, gene.accent);
  } else if (headId === 'horns') {
    put(hx - 2, hy - 1, gene.accent);
    put(hx - 3, hy - 2, gene.primary);
    put(hx + 2, hy - 1, gene.accent);
    put(hx + 3, hy - 2, gene.primary);
  }

  if (weaponId === 'sword') {
    put(wx, wy, '#94a3b8');
    put(wx - 1, wy - 1, gene.accent);
    put(wx + 1, wy + 1, gene.accent);
    for (let k = 1; k <= 4; k++) put(wx + k, wy - k, '#e2e8f0');
    put(wx + 4, wy - 4, gene.primary);
  } else if (weaponId === 'staff') {
    for (let k = -2; k <= 2; k++) put(wx, wy + k, '#92400e');
    put(wx, wy - 3, gene.primary);
    put(wx - 1, wy - 3, gene.accent);
    put(wx + 1, wy - 3, gene.accent);
    put(wx, wy - 4, '#ffffff');
  } else if (weaponId === 'axe') {
    for (let k = -2; k <= 2; k++) put(wx, wy + k, '#78350f');
    put(wx + 1, wy - 2, gene.primary);
    put(wx + 2, wy - 2, gene.accent);
    put(wx + 2, wy - 1, gene.accent);
    put(wx + 1, wy - 1, gene.primary);
  }

  return makeFrame(`${gene.label.split(' ')[0]}_${headId.slice(0, 3)}`, out, sourceFrame.durationMs || 120);
}

export function generateSwapGearSquad(sourceFrame: Frame, width: number, height: number): Frame[] {
  const recipes: [FactionGeneId, GearHeadId, GearWeaponId][] = [
    ['royal_gold', 'crown', 'sword'],
    ['inferno', 'horns', 'axe'],
    ['frost', 'mage_hat', 'staff'],
    ['venom', 'visor', 'sword'],
    ['shadow', 'horns', 'staff']
  ];
  return recipes.map(([g, h, w]) => generateSwapGearVariant(sourceFrame, width, height, g, h, w));
}
