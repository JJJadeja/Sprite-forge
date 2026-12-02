import { Project } from '../types/sprite';
import { renderFrameToCanvas } from './exporters';

export type WebBossCardType = 'PATROL' | 'TELEGRAPH' | 'DASH_LUNGE' | 'NOVA_RING' | 'STUN_WINDOW';

export type WebBossArchetypeId = 'slime_guard' | 'ember_mage' | 'iron_titan';

export type WebArenaMoodId = 'TORCH_NIGHT' | 'SUNSET' | 'CYBER_NEON' | 'POISON_MIST' | 'DAYLIGHT';

export type WebWeatherModeId = 'NONE' | 'FIREFLIES' | 'RAIN_SPLASH' | 'SNOW_DRIFT' | 'EMBER_ASH';

export const WEATHER_MODES: { id: WebWeatherModeId; label: string }[] = [
  { id: 'NONE', label: 'Clear' },
  { id: 'FIREFLIES', label: 'Fireflies' },
  { id: 'RAIN_SPLASH', label: 'Rain & Splash' },
  { id: 'SNOW_DRIFT', label: 'Snowfall' },
  { id: 'EMBER_ASH', label: 'Embers' }
];

export interface WebBossCard {
  type: WebBossCardType;
  label: string;
  dur: number;
  vuln: boolean;
}

export const BOSS_CARD_CATALOG: Record<WebBossCardType, WebBossCard> = {
  PATROL: { type: 'PATROL', label: 'Patrol', dur: 1.7, vuln: false },
  TELEGRAPH: { type: 'TELEGRAPH', label: 'Warn Ring', dur: 0.9, vuln: false },
  DASH_LUNGE: { type: 'DASH_LUNGE', label: 'Dash Lunge', dur: 0.7, vuln: false },
  NOVA_RING: { type: 'NOVA_RING', label: 'Nova Bolts', dur: 0.85, vuln: false },
  STUN_WINDOW: { type: 'STUN_WINDOW', label: 'Stun 2x', dur: 1.9, vuln: true }
};

export const BOSS_CARD_ORDER: WebBossCardType[] = [
  'PATROL',
  'TELEGRAPH',
  'DASH_LUNGE',
  'NOVA_RING',
  'STUN_WINDOW'
];

export const BOSS_PRESETS: Record<
  WebBossArchetypeId,
  {
    label: string;
    maxHp: number;
    color: string;
    accent: string;
    enrage: boolean;
    cards: WebBossCardType[];
  }
> = {
  slime_guard: {
    label: 'Slime King',
    maxHp: 6,
    color: '#22c55e',
    accent: '#86efac',
    enrage: false,
    cards: ['PATROL', 'TELEGRAPH', 'DASH_LUNGE', 'STUN_WINDOW']
  },
  ember_mage: {
    label: 'Ember Mage',
    maxHp: 8,
    color: '#f97316',
    accent: '#fde047',
    enrage: true,
    cards: ['PATROL', 'TELEGRAPH', 'NOVA_RING', 'STUN_WINDOW']
  },
  iron_titan: {
    label: 'Iron Titan',
    maxHp: 12,
    color: '#6366f1',
    accent: '#f43f5e',
    enrage: true,
    cards: ['PATROL', 'TELEGRAPH', 'DASH_LUNGE', 'NOVA_RING', 'STUN_WINDOW']
  }
};

export function generatePlayableHtml5BossArena(
  project: Project,
  options: {
    archetype: WebBossArchetypeId;
    cards: WebBossCardType[];
    phase2Enrage: boolean;
    mood: WebArenaMoodId;
    weather?: WebWeatherModeId;
    livingTurf?: boolean;
  }
): string {
  const preset = BOSS_PRESETS[options.archetype];
  const heroFrames = project.frames.map(f =>
    renderFrameToCanvas(f, project.width, project.height, 4, null).toDataURL('image/png')
  );
  const frameSfx = project.frames.map(f => f.sfx || 'none');

  const cards = (options.cards.length > 0 ? options.cards : preset.cards).map(
    t => BOSS_CARD_CATALOG[t]
  );

  const cfg = {
    title: `${project.name} vs ${preset.label}`,
    heroName: project.name,
    heroFrames,
    frameSfx,
    heroDelayMs: Math.max(60, project.frames[0]?.durationMs || 140),
    mood: options.mood,
    weather: options.weather || 'FIREFLIES',
    livingTurf: options.livingTurf !== false,
    boss: {
      label: preset.label,
      maxHp: preset.maxHp,
      color: preset.color,
      accent: preset.accent,
      enrage: options.phase2Enrage,
      cards
    }
  };

  const safeTitle = cfg.title
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');

  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
<title>${safeTitle} — ShilpyPix Playable Boss Arena</title>
<style>
  * { box-sizing: border-box; user-select: none; -webkit-user-select: none; touch-action: none; }
  body { margin: 0; background: #040711; color: #e2e8f0; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 100vh; padding: 10px; gap: 10px; }
  .hud { width: min(94vw, 520px); background: #0f172a; border: 1px solid #38bdf8; border-radius: 10px; padding: 8px 12px; display: flex; justify-content: space-between; font-size: 12px; font-weight: bold; }
  .stage-wrap { position: relative; width: min(94vw, 520px); aspect-ratio: 1/1; border-radius: 14px; overflow: hidden; border: 2px solid #334155; background: #070c18; }
  canvas { width: 100%; height: 100%; image-rendering: pixelated; display: block; }
  .controls { width: min(94vw, 520px); display: flex; justify-content: space-between; align-items: center; background: #0f172a; border: 1px solid #1e293b; border-radius: 14px; padding: 10px 14px; }
  .joy { width: 108px; height: 108px; border-radius: 50%; background: #070c18; border: 2px solid #334155; position: relative; }
  .knob { width: 38px; height: 38px; border-radius: 50%; background: #38bdf8; position: absolute; left: 33px; top: 33px; pointer-events: none; }
  .btns { display: flex; gap: 10px; }
  .btn { width: 82px; height: 52px; border-radius: 12px; border: 2px solid; color: #fff; font-weight: bold; font-family: inherit; font-size: 13px; cursor: pointer; }
  .btn-slash { background: #7f1d1d; border-color: #ef4444; }
  .btn-dash { background: #1e293b; border-color: #38bdf8; }
  .banner { position: absolute; inset: 0; background: rgba(2,6,23,0.84); display: none; flex-direction: column; align-items: center; justify-content: center; gap: 12px; text-align: center; padding: 20px; }
  .banner.show { display: flex; }
  .banner h2 { margin: 0; font-size: 22px; color: #facc15; }
  .banner button { background: #0ea5e9; color: #020617; border: none; border-radius: 10px; padding: 10px 18px; font-weight: bold; font-family: inherit; cursor: pointer; }
  .hint { font-size: 11px; color: #94a3b8; text-align: center; }
</style>
</head>
<body>
<div class="hud">
  <span id="hudHp" style="color:#34d399">HP 99</span>
  <span id="hudCombo" style="color:#facc15">COMBO x0</span>
  <span id="hudBoss" style="color:#f472b6">BOSS</span>
</div>
<div class="stage-wrap">
  <canvas id="game" width="512" height="512"></canvas>
  <div class="banner" id="banner">
    <h2 id="bannerTitle">BOSS DEFEATED!</h2>
    <div id="bannerSub" style="font-size:13px;color:#cbd5e1">Victory</div>
    <button onclick="resetArena()">PLAY AGAIN</button>
  </div>
</div>
<div class="controls">
  <div class="joy" id="joy"><div class="knob" id="knob"></div></div>
  <div class="btns">
    <button class="btn btn-slash" id="btnSlash">SLASH</button>
    <button class="btn btn-dash" id="btnDash">DASH</button>
  </div>
</div>
<div class="hint">Drag Joystick or WASD + Space (Slash) + Shift (Dash) · Exported from ShilpyPix Studio</div>
<script>
const CFG = ${JSON.stringify(cfg)};
const cv = document.getElementById('game');
const ctx = cv.getContext('2d');
ctx.imageSmoothingEnabled = false;
const heroImgs = CFG.heroFrames.map(u => { const i = new Image(); i.src = u; return i; });

let audioCtx = null;
function playSfx(kind) {
  try {
    if (!audioCtx) audioCtx = new (window.AudioContext || window.webkitAudioContext)();
    if (audioCtx.state === 'suspended') audioCtx.resume();
    const o = audioCtx.createOscillator(), g = audioCtx.createGain(), now = audioCtx.currentTime;
    o.connect(g); g.connect(audioCtx.destination);
    if (kind === 'slash') {
      o.type = 'sawtooth'; o.frequency.setValueAtTime(520, now); o.frequency.exponentialRampToValueAtTime(140, now + 0.11);
      g.gain.setValueAtTime(0.14, now); g.gain.exponentialRampToValueAtTime(0.001, now + 0.12);
      o.start(now); o.stop(now + 0.12);
    } else if (kind === 'hit') {
      o.type = 'square'; o.frequency.setValueAtTime(190, now); o.frequency.exponentialRampToValueAtTime(65, now + 0.12);
      g.gain.setValueAtTime(0.18, now); g.gain.exponentialRampToValueAtTime(0.001, now + 0.13);
      o.start(now); o.stop(now + 0.13);
    } else if (kind === 'nova') {
      o.type = 'triangle'; o.frequency.setValueAtTime(340, now); o.frequency.exponentialRampToValueAtTime(780, now + 0.18);
      g.gain.setValueAtTime(0.14, now); g.gain.exponentialRampToValueAtTime(0.001, now + 0.19);
      o.start(now); o.stop(now + 0.19);
    } else if (kind === 'win') {
      o.type = 'square'; o.frequency.setValueAtTime(440, now); o.frequency.setValueAtTime(660, now + 0.1); o.frequency.setValueAtTime(880, now + 0.2);
      g.gain.setValueAtTime(0.15, now); g.gain.exponentialRampToValueAtTime(0.001, now + 0.36);
      o.start(now); o.stop(now + 0.36);
    } else {
      o.type = 'triangle'; o.frequency.setValueAtTime(110, now);
      g.gain.setValueAtTime(0.06, now); g.gain.exponentialRampToValueAtTime(0.001, now + 0.05);
      o.start(now); o.stop(now + 0.05);
    }
  } catch (_) {}
}

const N = 10;
const walls = new Set(['0,0','9,0','0,9','9,9','3,3','6,6']);
let px = 2, py = 5, aimX = 1, aimY = 0, facingLeft = false;
let dashing = false, slashTimer = 0, hitStop = 0, shake = 0, hp = 99, combo = 0, invuln = 0, clock = 0, stepTimer = 0;
let boss = null, projectiles = [], sparks = [], ended = false;
const weatherParts = Array.from({ length: 42 }, (_, i) => ({
  x: Math.random() * 512, y: Math.random() * 512,
  vx: ((i % 7) - 3) * 12, vy: 120 + (i % 5) * 45, phase: Math.random() * Math.PI * 2
}));
let ambientClock = 0;

function isWall(gx, gy) { return gx < 0 || gy < 0 || gx >= N || gy >= N || walls.has(gx + ',' + gy); }
function collides(cx, cy) {
  const h = 0.28;
  return isWall(Math.floor(cx - h), Math.floor(cy - h)) || isWall(Math.floor(cx + h), Math.floor(cy - h)) ||
         isWall(Math.floor(cx - h), Math.floor(cy + h)) || isWall(Math.floor(cx + h), Math.floor(cy + h));
}
function resetArena() {
  px = 2.0; py = 5.0; hp = 99; combo = 0; invuln = 0; slashTimer = 0; ended = false;
  projectiles = []; sparks = [];
  boss = { x: 7.5, y: 5.0, hp: CFG.boss.maxHp, maxHp: CFG.boss.maxHp, cardIdx: 0, cardTimer: 0, flash: 0, dashVx: 0, dashVy: 0, fired: false };
  document.getElementById('banner').classList.remove('show');
}
resetArena();

const keys = {};
window.addEventListener('keydown', e => {
  keys[e.code] = true;
  if (e.code === 'Space') { e.preventDefault(); triggerSlash(); }
  if (e.code === 'ShiftLeft' || e.code === 'ShiftRight') dashing = true;
});
window.addEventListener('keyup', e => { keys[e.code] = false; if (e.code === 'ShiftLeft' || e.code === 'ShiftRight') dashing = false; });

const joy = document.getElementById('joy'), knob = document.getElementById('knob');
let joyActive = false, jx = 0, jy = 0;
function updateJoy(e) {
  const r = joy.getBoundingClientRect(), pt = e.touches ? e.touches[0] : e;
  const cx = r.left + r.width / 2, cy = r.top + r.height / 2, maxR = r.width / 2 - 14;
  const dx = pt.clientX - cx, dy = pt.clientY - cy, d = Math.hypot(dx, dy) || 1, m = Math.min(1, d / maxR);
  jx = (dx / d) * m; jy = (dy / d) * m;
  knob.style.left = (35 + jx * maxR * 0.72) + 'px';
  knob.style.top = (35 + jy * maxR * 0.72) + 'px';
}
joy.addEventListener('pointerdown', e => { joyActive = true; joy.setPointerCapture(e.pointerId); updateJoy(e); });
joy.addEventListener('pointermove', e => { if (joyActive) updateJoy(e); });
const endJoy = () => { joyActive = false; jx = 0; jy = 0; knob.style.left = '35px'; knob.style.top = '35px'; };
joy.addEventListener('pointerup', endJoy); joy.addEventListener('pointercancel', endJoy);
document.getElementById('btnSlash').addEventListener('click', triggerSlash);
const dashBtn = document.getElementById('btnDash');
dashBtn.addEventListener('pointerdown', () => { dashing = true; });
dashBtn.addEventListener('pointerup', () => { dashing = false; });
dashBtn.addEventListener('pointercancel', () => { dashing = false; });

function spawnSparks(sx, sy, color, count) {
  for (let i = 0; i < count; i++) {
    const a = (i / count) * Math.PI * 2 + Math.random() * 0.4, s = 2.0 + Math.random() * 3.0;
    sparks.push({ x: sx, y: sy, vx: Math.cos(a) * s, vy: Math.sin(a) * s, life: 0.36, color });
  }
}

function triggerSlash() {
  if (ended) return;
  slashTimer = 0.22; playSfx('slash');
  if (boss && boss.hp > 0) {
    const sx = px + aimX * 0.9, sy = py + aimY * 0.9;
    if (Math.hypot(boss.x - sx, boss.y - sy) <= 1.35) {
      const card = CFG.boss.cards[boss.cardIdx % CFG.boss.cards.length];
      const dmg = card.vuln ? 2 : 1;
      boss.hp = Math.max(0, boss.hp - dmg); boss.flash = 0.16; combo += dmg; hitStop = 0.06; shake = 5;
      playSfx('hit'); spawnSparks(boss.x, boss.y, card.vuln ? '#fde047' : '#38bdf8', 12);
      if (boss.hp <= 0) {
        ended = true; playSfx('win'); spawnSparks(boss.x, boss.y, '#facc15', 24);
        document.getElementById('bannerTitle').textContent = 'BOSS DEFEATED!';
        document.getElementById('bannerSub').textContent = 'Combo x' + combo + ' · ' + CFG.boss.label + ' cleared';
        document.getElementById('banner').classList.add('show');
      }
    }
  }
}

let lastT = performance.now();
function loop(now) {
  const dt = Math.min(0.05, (now - lastT) / 1000); lastT = now;
  ambientClock += dt;
  if (shake > 0) shake = Math.max(0, shake - dt * 28);
  if (slashTimer > 0) slashTimer = Math.max(0, slashTimer - dt);
  if (invuln > 0) invuln = Math.max(0, invuln - dt);
  for (let i = sparks.length - 1; i >= 0; i--) {
    sparks[i].x += sparks[i].vx * dt; sparks[i].y += sparks[i].vy * dt; sparks[i].life -= dt;
    if (sparks[i].life <= 0) sparks.splice(i, 1);
  }
  if (hitStop > 0) hitStop = Math.max(0, hitStop - dt);
  else if (!ended) {
    let ix = jx, iy = jy;
    if (keys['KeyA'] || keys['ArrowLeft']) ix -= 1;
    if (keys['KeyD'] || keys['ArrowRight']) ix += 1;
    if (keys['KeyW'] || keys['ArrowUp']) iy -= 1;
    if (keys['KeyS'] || keys['ArrowDown']) iy += 1;
    const mag = Math.hypot(ix, iy);
    if (mag > 0.08) {
      const nx = ix / mag, ny = iy / mag; aimX = nx; aimY = ny;
      const spd = dashing ? 5.6 : 3.2;
      if (!collides(px + nx * spd * dt, py)) px += nx * spd * dt;
      if (!collides(px, py + ny * spd * dt)) py += ny * spd * dt;
      if (nx < -0.15) facingLeft = true; else if (nx > 0.15) facingLeft = false;
      clock += dt * 1000 * (dashing ? 1.5 : 1); stepTimer += dt;
      if (stepTimer >= (dashing ? 0.18 : 0.28)) { stepTimer = 0; playSfx('step'); }
    }
    if (boss && boss.hp > 0) {
      if (boss.flash > 0) boss.flash = Math.max(0, boss.flash - dt);
      const card = CFG.boss.cards[boss.cardIdx % CFG.boss.cards.length];
      const enraged = CFG.boss.enrage && boss.hp <= Math.ceil(boss.maxHp / 2);
      const sm = enraged ? 1.45 : 1.0;
      boss.cardTimer += dt * sm;
      if (card.type === 'PATROL') {
        const dx = px - boss.x, dy = py - boss.y, d = Math.hypot(dx, dy) || 1;
        if (!collides(boss.x + (dx / d) * 1.35 * sm * dt, boss.y)) boss.x += (dx / d) * 1.35 * sm * dt;
        if (!collides(boss.x, boss.y + (dy / d) * 1.35 * sm * dt)) boss.y += (dy / d) * 1.35 * sm * dt;
      } else if (card.type === 'TELEGRAPH') {
        const dx = px - boss.x, dy = py - boss.y, d = Math.hypot(dx, dy) || 1;
        boss.dashVx = (dx / d) * 4.5 * sm; boss.dashVy = (dy / d) * 4.5 * sm;
      } else if (card.type === 'DASH_LUNGE') {
        if (!collides(boss.x + boss.dashVx * dt, boss.y)) boss.x += boss.dashVx * dt;
        if (!collides(boss.x, boss.y + boss.dashVy * dt)) boss.y += boss.dashVy * dt;
      } else if (card.type === 'NOVA_RING' && !boss.fired) {
        boss.fired = true; playSfx('nova');
        const bolts = enraged ? 10 : 6;
        for (let b = 0; b < bolts; b++) {
          const ang = (b / bolts) * Math.PI * 2;
          projectiles.push({ x: boss.x, y: boss.y, vx: Math.cos(ang) * 3.3, vy: Math.sin(ang) * 3.3, life: 2.3 });
        }
      }
      if (boss.cardTimer >= card.dur) { boss.cardTimer = 0; boss.fired = false; boss.cardIdx = (boss.cardIdx + 1) % CFG.boss.cards.length; }
      if (invuln <= 0 && !card.vuln && Math.hypot(boss.x - px, boss.y - py) < 0.55) { hp = Math.max(0, hp - 12); invuln = 0.8; shake = 4; playSfx('hit'); }
    }
    for (let i = projectiles.length - 1; i >= 0; i--) {
      const p = projectiles[i]; p.x += p.vx * dt; p.y += p.vy * dt; p.life -= dt;
      if (p.life <= 0 || isWall(Math.floor(p.x), Math.floor(p.y))) { projectiles.splice(i, 1); continue; }
      if (invuln <= 0 && Math.hypot(p.x - px, p.y - py) < 0.42) { hp = Math.max(0, hp - 10); invuln = 0.7; shake = 3; playSfx('hit'); projectiles.splice(i, 1); }
    }
    if (hp <= 0) {
      ended = true;
      document.getElementById('bannerTitle').textContent = 'DEFEATED!';
      document.getElementById('bannerSub').textContent = 'Press Play Again to rematch ' + CFG.boss.label;
      document.getElementById('banner').classList.add('show');
    }
  }

  const cell = cv.width / N;
  ctx.save();
  if (shake > 0.1) ctx.translate((Math.random() - 0.5) * shake * 2, (Math.random() - 0.5) * shake * 2);
  for (let y = 0; y < N; y++) {
    for (let x = 0; x < N; x++) {
      if (walls.has(x + ',' + y)) ctx.fillStyle = '#334155';
      else ctx.fillStyle = ((x + y) & 1) === 0 ? '#141e33' : '#0f172a';
      ctx.fillRect(x * cell, y * cell, Math.ceil(cell), Math.ceil(cell));
      if (CFG.livingTurf && !walls.has(x + ',' + y) && ((x * 7 + y * 13) % 3 === 0)) {
        const tx = (x + 0.5) * cell, ty = (y + 0.72) * cell;
        const dHero = Math.hypot(px - (x + 0.5), py - (y + 0.5));
        const push = dHero < 1.15 ? ((px < x + 0.5 ? 1 : -1) * (1.15 - dHero) * 10) : 0;
        const sway = Math.sin(ambientClock * 3.1 + x * 0.9 + y * 0.6) * 4.5 + push;
        ctx.strokeStyle = '#22c55e'; ctx.lineWidth = 2;
        for (let b = -1; b <= 1; b++) {
          ctx.beginPath();
          ctx.moveTo(tx + b * 6, ty);
          ctx.lineTo(tx + b * 6 + sway, ty - 10 - (b === 0 ? 4 : 0));
          ctx.stroke();
        }
      }
    }
  }
  if (CFG.mood !== 'DAYLIGHT') {
    ctx.fillStyle = CFG.mood === 'SUNSET' ? 'rgba(234,88,12,0.2)' : CFG.mood === 'CYBER_NEON' ? 'rgba(23,10,50,0.45)' : 'rgba(4,11,26,0.5)';
    ctx.fillRect(0, 0, cv.width, cv.height);
    const g = ctx.createRadialGradient(px * cell, py * cell, cell * 0.3, px * cell, py * cell, cv.width * 0.44);
    g.addColorStop(0, 'rgba(255,180,80,0.34)'); g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.globalCompositeOperation = 'screen'; ctx.fillStyle = g; ctx.fillRect(0, 0, cv.width, cv.height); ctx.globalCompositeOperation = 'source-over';
  }
  if (boss && boss.hp > 0) {
    const bx = boss.x * cell, by = boss.y * cell, r = cell * 0.38;
    const card = CFG.boss.cards[boss.cardIdx % CFG.boss.cards.length];
    if (card.type === 'TELEGRAPH') { ctx.strokeStyle = 'rgba(239,68,68,0.88)'; ctx.lineWidth = 3; ctx.beginPath(); ctx.arc(bx, by, r * 1.45, 0, Math.PI * 2); ctx.stroke(); }
    ctx.fillStyle = boss.flash > 0 ? '#fff' : CFG.boss.color; ctx.fillRect(bx - r, by - r * 0.7, r * 2, r * 1.6);
    ctx.fillStyle = CFG.boss.accent; ctx.beginPath(); ctx.arc(bx, by - r * 0.65, r * 0.55, 0, Math.PI * 2); ctx.fill();
    ctx.fillStyle = '#0f172a'; ctx.fillRect(bx - r, by - r * 1.5, r * 2, 5);
    ctx.fillStyle = '#ef4444'; ctx.fillRect(bx - r, by - r * 1.5, (r * 2) * (boss.hp / boss.maxHp), 5);
  }
  projectiles.forEach(p => { ctx.fillStyle = '#f43f5e'; ctx.beginPath(); ctx.arc(p.x * cell, p.y * cell, cell * 0.16, 0, Math.PI * 2); ctx.fill(); });
  if (invuln <= 0 || Math.floor(invuln * 18) % 2 === 0) {
    const fi = Math.floor(clock / CFG.heroDelayMs) % Math.max(1, heroImgs.length);
    const img = heroImgs[fi], sz = cell * 1.18;
    ctx.save(); ctx.translate(px * cell, py * cell); if (facingLeft) ctx.scale(-1, 1);
    if (img && img.complete) ctx.drawImage(img, -sz / 2, -sz * 0.6, sz, sz);
    else { ctx.fillStyle = '#38bdf8'; ctx.fillRect(-sz / 3, -sz / 3, sz * 0.66, sz * 0.66); }
    ctx.restore();
  }
  if (slashTimer > 0) {
    const a = Math.atan2(aimY, aimX);
    ctx.strokeStyle = 'rgba(224,242,254,0.9)'; ctx.lineWidth = 8;
    ctx.beginPath(); ctx.arc(px * cell, py * cell, cell * 0.9, a - 0.9, a + 0.9); ctx.stroke();
  }
  sparks.forEach(s => { ctx.fillStyle = s.color; ctx.fillRect(s.x * cell - 3, s.y * cell - 3, 6, 6); });
  if (CFG.weather && CFG.weather !== 'NONE') {
    weatherParts.forEach(wp => {
      if (CFG.weather === 'FIREFLIES') {
        wp.x = (wp.x + Math.sin(ambientClock * 1.4 + wp.phase) * 24 * dt + 512) % 512;
        wp.y = (wp.y + Math.cos(ambientClock * 1.1 + wp.phase) * 18 * dt + 512) % 512;
        const a = 0.35 + 0.55 * (0.5 + 0.5 * Math.sin(ambientClock * 4 + wp.phase));
        ctx.fillStyle = 'rgba(253,224,71,' + a.toFixed(2) + ')';
        ctx.fillRect(wp.x, wp.y, 4, 4);
      } else if (CFG.weather === 'RAIN_SPLASH') {
        wp.x = (wp.x - 95 * dt + 512) % 512; wp.y = (wp.y + 420 * dt) % 512;
        ctx.strokeStyle = 'rgba(125,211,252,0.55)'; ctx.lineWidth = 1.5;
        ctx.beginPath(); ctx.moveTo(wp.x, wp.y); ctx.lineTo(wp.x - 4, wp.y + 11); ctx.stroke();
        if (wp.y > 495) { ctx.strokeRect(wp.x - 4, wp.y - 2, 8, 3); }
      } else if (CFG.weather === 'SNOW_DRIFT') {
        wp.x = (wp.x + Math.sin(ambientClock + wp.phase) * 26 * dt + 512) % 512; wp.y = (wp.y + 52 * dt) % 512;
        ctx.fillStyle = 'rgba(241,245,249,0.75)'; ctx.fillRect(wp.x, wp.y, 4, 4);
      } else if (CFG.weather === 'EMBER_ASH') {
        wp.x = (wp.x + Math.sin(ambientClock * 2 + wp.phase) * 32 * dt + 512) % 512; wp.y = (wp.y - 68 * dt + 512) % 512;
        ctx.fillStyle = 'rgba(251,146,60,0.8)'; ctx.fillRect(wp.x, wp.y, 4, 4);
      }
    });
  }
  ctx.restore();
  document.getElementById('hudHp').textContent = 'HP ' + hp;
  document.getElementById('hudCombo').textContent = 'COMBO x' + combo;
  const ac = boss ? CFG.boss.cards[boss.cardIdx % CFG.boss.cards.length] : null;
  document.getElementById('hudBoss').textContent = boss ? (CFG.boss.label + ' ' + boss.hp + '/' + boss.maxHp + (ac ? ' · ' + ac.label : '')) : '';
  requestAnimationFrame(loop);
}
requestAnimationFrame(loop);
</script>
</body>
</html>`;
}
