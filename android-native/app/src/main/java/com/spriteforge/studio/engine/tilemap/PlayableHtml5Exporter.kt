package com.spriteforge.studio.engine.tilemap

import android.graphics.Bitmap
import android.util.Base64
import com.spriteforge.studio.ui.tilemap.MapObjectPlacement
import com.spriteforge.studio.ui.tilemap.TileBrushEntry
import com.spriteforge.studio.ui.tilemap.TilePlacement
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/**
 * Playable HTML5 Micro-Game Exporter:
 * compiles the user's painted tilemap, collision grid, hero animation frames, HD-2D torch mood,
 * WebAudio 8-bit chiptune SFX, and No-Code Boss Pattern AI into a single offline .html file.
 */
object PlayableHtml5Exporter {

    private fun bitmapToDataUrl(bmp: Bitmap): String {
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        return "data:image/png;base64,$b64"
    }

    fun generateHtml(
        title: String,
        gridSize: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        collisionCells: List<Boolean>,
        palette: List<TileBrushEntry>,
        worldMood: WorldMoodPreset,
        hd2dTorchEnabled: Boolean,
        heroName: String,
        heroFrames: List<Bitmap>,
        heroDirections: Int,
        heroFrameDelayMs: Int,
        bossConfig: BossPatternConfig,
        weatherMode: LivingWeatherMode = LivingWeatherMode.FIREFLIES,
        livingTurfEnabled: Boolean = true,
        gridHeight: Int = gridSize,
        overheadCells: List<TilePlacement?> = emptyList(),
        objects: List<MapObjectPlacement> = emptyList()
    ): String {
        val tileUrls = JSONObject()
        palette.forEach { entry ->
            tileUrls.put(entry.id, bitmapToDataUrl(entry.bitmap))
        }

        val heroUrls = JSONArray()
        heroFrames.forEach { bmp ->
            heroUrls.put(bitmapToDataUrl(bmp))
        }

        fun encodeCells(cells: List<TilePlacement?>): JSONArray {
            val arr = JSONArray()
            cells.forEach { p ->
                if (p == null) arr.put(JSONObject.NULL)
                else arr.put(
                    JSONObject()
                        .put("id", p.tileId)
                        .put("rot", p.rotationSteps and 3)
                        .put("fx", p.flipX)
                        .put("fy", p.flipY)
                )
            }
            return arr
        }

        val groundJson = encodeCells(groundCells)
        val propJson = encodeCells(propCells)
        val overheadJson = encodeCells(overheadCells)

        val colJson = JSONArray()
        collisionCells.forEach { colJson.put(it) }

        val objJson = JSONArray()
        objects.forEach { o ->
            objJson.put(JSONObject().put("type", o.type.name).put("x", o.x).put("y", o.y))
        }

        val cardsJson = JSONArray()
        bossConfig.cards.forEach { c ->
            cardsJson.put(
                JSONObject()
                    .put("type", c.name)
                    .put("label", c.badge)
                    .put("dur", c.durationSec.toDouble())
                    .put("vuln", c.isVulnerable)
            )
        }

        val configJson = JSONObject()
            .put("title", title)
            .put("gridSize", gridSize)
            .put("gridHeight", gridHeight)
            .put("heroName", heroName)
            .put("heroDirs", heroDirections.coerceAtLeast(1))
            .put("heroDelayMs", heroFrameDelayMs.coerceIn(50, 500))
            .put("mood", worldMood.name)
            .put("torch", hd2dTorchEnabled)
            .put("weather", weatherMode.name)
            .put("turf", livingTurfEnabled)
            .put("tiles", tileUrls)
            .put("heroFrames", heroUrls)
            .put("ground", groundJson)
            .put("props", propJson)
            .put("overhead", overheadJson)
            .put("objects", objJson)
            .put("collision", colJson)
            .put(
                "boss",
                JSONObject()
                    .put("label", bossConfig.archetype.label)
                    .put("isDummy", bossConfig.isDummyOnly)
                    .put("maxHp", bossConfig.archetype.maxHp)
                    .put("color", String.format("#%06X", (bossConfig.archetype.primaryArgb and 0xFFFFFFL).toInt()))
                    .put("accent", String.format("#%06X", (bossConfig.archetype.accentArgb and 0xFFFFFFL).toInt()))
                    .put("enrage", bossConfig.phase2Enrage)
                    .put("tileId", bossConfig.bossSpriteTileId ?: JSONObject.NULL)
                    .put("cards", cardsJson)
            )

        val safeTitle = title
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
<title>$safeTitle — ShilpyPix Playable Game</title>
<style>
  * { box-sizing: border-box; user-select: none; -webkit-user-select: none; touch-action: none; }
  body { margin: 0; background: #040711; color: #e2e8f0; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 100vh; padding: 10px; gap: 10px; }
  .hud { width: min(94vw, 520px); background: #0f172a; border: 1px solid #38bdf8; border-radius: 10px; padding: 8px 12px; display: flex; justify-content: space-between; align-items: center; font-size: 12px; font-weight: bold; }
  .stage-wrap { position: relative; width: min(94vw, 520px); aspect-ratio: 1/1; border-radius: 14px; overflow: hidden; border: 2px solid #334155; background: #070c18; }
  canvas { width: 100%; height: 100%; image-rendering: pixelated; display: block; }
  .controls { width: min(94vw, 520px); display: flex; justify-content: space-between; align-items: center; background: #0f172a; border: 1px solid #1e293b; border-radius: 14px; padding: 10px 14px; }
  .joy { width: 108px; height: 108px; border-radius: 50%; background: #070c18; border: 2px solid #334155; position: relative; }
  .knob { width: 38px; height: 38px; border-radius: 50%; background: #38bdf8; position: absolute; left: 33px; top: 33px; pointer-events: none; }
  .btns { display: flex; gap: 10px; }
  .btn { width: 82px; height: 52px; border-radius: 12px; border: 2px solid; color: #fff; font-weight: bold; font-family: inherit; font-size: 13px; cursor: pointer; }
  .btn-slash { background: #7f1d1d; border-color: #ef4444; }
  .btn-dash { background: #1e293b; border-color: #38bdf8; }
  .banner { position: absolute; inset: 0; background: rgba(2,6,23,0.82); display: none; flex-direction: column; align-items: center; justify-content: center; gap: 12px; text-align: center; padding: 20px; }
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
<div class="stage-wrap" id="stageWrap">
  <canvas id="game" width="512" height="512"></canvas>
  <div class="banner" id="banner">
    <h2 id="bannerTitle">VICTORY!</h2>
    <div id="bannerSub" style="font-size:13px;color:#cbd5e1">Boss defeated</div>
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
<div class="hint">Controls: Drag Joystick / WASD + Space (Slash) + Shift (Dash) · Built in ShilpyPix Studio</div>

<script>
const CFG = ${configJson.toString()};
const cv = document.getElementById('game');
const ctx = cv.getContext('2d');
ctx.imageSmoothingEnabled = false;

const tileImgs = {};
for (const [k, url] of Object.entries(CFG.tiles)) {
  const img = new Image(); img.src = url; tileImgs[k] = img;
}
const heroImgs = CFG.heroFrames.map(u => { const i = new Image(); i.src = u; return i; });

let audioCtx = null;
function playSfx(kind) {
  try {
    if (!audioCtx) audioCtx = new (window.AudioContext || window.webkitAudioContext)();
    if (audioCtx.state === 'suspended') audioCtx.resume();
    const o = audioCtx.createOscillator();
    const g = audioCtx.createGain();
    const now = audioCtx.currentTime;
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

const NW = Math.max(4, CFG.gridSize);
const NH = Math.max(4, CFG.gridHeight || CFG.gridSize);
const N = NW;
cv.height = Math.round(cv.width * (NH / NW));
let px = 1.5, py = 1.5, vx = 0, vy = 0, aimX = 1, aimY = 0, facingLeft = false, dirIdx = 0;
let dashing = false, slashTimer = 0, hitStop = 0, shake = 0, hp = 99, combo = 0, invuln = 0, clock = 0, stepTimer = 0;
let boss = null, projectiles = [], sparks = [], victory = false;

function isWall(gx, gy) {
  if (gx < 0 || gy < 0 || gx >= NW || gy >= NH) return true;
  return !!CFG.collision[gy * NW + gx];
}
function collides(cx, cy) {
  const h = 0.28;
  return isWall(Math.floor(cx - h), Math.floor(cy - h)) ||
         isWall(Math.floor(cx + h), Math.floor(cy - h)) ||
         isWall(Math.floor(cx - h), Math.floor(cy + h)) ||
         isWall(Math.floor(cx + h), Math.floor(cy + h));
}

function findOpenTile(fromEnd) {
  const total = NW * NH;
  for (let i = 0; i < total; i++) {
    const idx = fromEnd ? (total - 1 - i) : i;
    const gx = idx % NW, gy = Math.floor(idx / NW);
    if (!isWall(gx, gy)) return [gx + 0.5, gy + 0.5];
  }
  return [NW / 2, NH / 2];
}

function findObj(type) {
  if (!CFG.objects) return null;
  const o = CFG.objects.find(it => it.type === type);
  return o ? [o.x + 0.5, o.y + 0.5] : null;
}

function drawTileObj(t, x, y, cell) {
  if (!t || !tileImgs[t.id] || !tileImgs[t.id].complete) return;
  const img = tileImgs[t.id];
  if (!t.rot && !t.fx && !t.fy) {
    ctx.drawImage(img, x * cell, y * cell, cell, cell);
    return;
  }
  ctx.save();
  ctx.translate((x + 0.5) * cell, (y + 0.5) * cell);
  if (t.rot) ctx.rotate((t.rot * Math.PI) / 2);
  if (t.fx || t.fy) ctx.scale(t.fx ? -1 : 1, t.fy ? -1 : 1);
  ctx.drawImage(img, -cell / 2, -cell / 2, cell, cell);
  ctx.restore();
}

function resetArena() {
  const sp = findObj('HERO_SPAWN') || findOpenTile(false);
  const bp = findObj('BOSS_SPAWN') || findOpenTile(true);
  px = sp[0]; py = sp[1];
  hp = 99; combo = 0; invuln = 0; slashTimer = 0; victory = false;
  projectiles = []; sparks = [];
  boss = {
    x: bp[0], y: bp[1],
    hp: CFG.boss.maxHp, maxHp: CFG.boss.maxHp,
    cardIdx: 0, cardTimer: 0, flash: 0,
    dashVx: 0, dashVy: 0, firedThisCard: false
  };
  document.getElementById('banner').classList.remove('show');
}
resetArena();

const keys = {};
window.addEventListener('keydown', e => {
  keys[e.code] = true;
  if (e.code === 'Space') { e.preventDefault(); triggerSlash(); }
  if (e.code === 'ShiftLeft' || e.code === 'ShiftRight') dashing = true;
});
window.addEventListener('keyup', e => {
  keys[e.code] = false;
  if (e.code === 'ShiftLeft' || e.code === 'ShiftRight') dashing = false;
});

const joy = document.getElementById('joy');
const knob = document.getElementById('knob');
let joyActive = false, jx = 0, jy = 0;
function updateJoy(e) {
  const r = joy.getBoundingClientRect();
  const pt = e.touches ? e.touches[0] : e;
  const cx = r.left + r.width / 2, cy = r.top + r.height / 2;
  const maxR = r.width / 2 - 14;
  const dx = pt.clientX - cx, dy = pt.clientY - cy;
  const d = Math.hypot(dx, dy) || 1;
  const m = Math.min(1, d / maxR);
  jx = (dx / d) * m; jy = (dy / d) * m;
  knob.style.left = (35 + jx * maxR * 0.72) + 'px';
  knob.style.top = (35 + jy * maxR * 0.72) + 'px';
}
joy.addEventListener('pointerdown', e => { joyActive = true; joy.setPointerCapture(e.pointerId); updateJoy(e); });
joy.addEventListener('pointermove', e => { if (joyActive) updateJoy(e); });
const endJoy = () => { joyActive = false; jx = 0; jy = 0; knob.style.left = '35px'; knob.style.top = '35px'; };
joy.addEventListener('pointerup', endJoy);
joy.addEventListener('pointercancel', endJoy);

document.getElementById('btnSlash').addEventListener('click', triggerSlash);
const dashBtn = document.getElementById('btnDash');
dashBtn.addEventListener('pointerdown', () => { dashing = true; });
dashBtn.addEventListener('pointerup', () => { dashing = false; });
dashBtn.addEventListener('pointercancel', () => { dashing = false; });

function spawnSparks(sx, sy, color, count) {
  for (let i = 0; i < count; i++) {
    const a = (i / count) * Math.PI * 2 + Math.random() * 0.4;
    const s = 2.0 + Math.random() * 3.0;
    sparks.push({ x: sx, y: sy, vx: Math.cos(a) * s, vy: Math.sin(a) * s, life: 0.36, max: 0.36, color });
  }
}

function triggerSlash() {
  if (victory) return;
  slashTimer = 0.22;
  playSfx('slash');
  if (boss && boss.hp > 0) {
    const sx = px + aimX * 0.9, sy = py + aimY * 0.9;
    if (Math.hypot(boss.x - sx, boss.y - sy) <= 1.35) {
      const card = CFG.boss.cards[boss.cardIdx] || { vuln: false };
      const dmg = card.vuln ? 2 : 1;
      boss.hp = Math.max(0, boss.hp - dmg);
      boss.flash = 0.16;
      combo += dmg;
      hitStop = 0.06;
      shake = 5;
      playSfx('hit');
      spawnSparks(boss.x, boss.y, card.vuln ? '#fde047' : '#38bdf8', 12);
      if (boss.hp <= 0) {
        if (CFG.boss.isDummy) {
          boss.hp = boss.maxHp;
        } else {
          victory = true;
          playSfx('win');
          spawnSparks(boss.x, boss.y, '#facc15', 24);
          document.getElementById('bannerTitle').textContent = 'BOSS DEFEATED!';
          document.getElementById('bannerSub').textContent = 'Combo x' + combo + ' · ' + CFG.boss.label + ' cleared';
          document.getElementById('banner').classList.add('show');
        }
      }
    }
  }
}

let lastT = performance.now();
function loop(now) {
  const dt = Math.min(0.05, (now - lastT) / 1000);
  lastT = now;

  if (shake > 0) shake = Math.max(0, shake - dt * 28);
  if (slashTimer > 0) slashTimer = Math.max(0, slashTimer - dt);
  if (invuln > 0) invuln = Math.max(0, invuln - dt);

  for (let i = sparks.length - 1; i >= 0; i--) {
    const s = sparks[i];
    s.x += s.vx * dt; s.y += s.vy * dt; s.life -= dt;
    if (s.life <= 0) sparks.splice(i, 1);
  }

  if (hitStop > 0) {
    hitStop = Math.max(0, hitStop - dt);
  } else if (!victory) {
    let ix = jx, iy = jy;
    if (keys['KeyA'] || keys['ArrowLeft']) ix -= 1;
    if (keys['KeyD'] || keys['ArrowRight']) ix += 1;
    if (keys['KeyW'] || keys['ArrowUp']) iy -= 1;
    if (keys['KeyS'] || keys['ArrowDown']) iy += 1;
    const mag = Math.hypot(ix, iy);
    if (mag > 0.08) {
      const nx = ix / mag, ny = iy / mag;
      aimX = nx; aimY = ny;
      const spd = dashing ? 5.6 : 3.2;
      if (!collides(px + nx * spd * dt, py)) px += nx * spd * dt;
      if (!collides(px, py + ny * spd * dt)) py += ny * spd * dt;
      if (nx < -0.15) facingLeft = true; else if (nx > 0.15) facingLeft = false;
      clock += dt * 1000 * (dashing ? 1.5 : 1);
      stepTimer += dt;
      if (stepTimer >= (dashing ? 0.18 : 0.28)) { stepTimer = 0; playSfx('step'); }
    }

    // Boss AI Pattern Execution
    if (boss && boss.hp > 0 && !CFG.boss.isDummy) {
      if (boss.flash > 0) boss.flash = Math.max(0, boss.flash - dt);
      const cards = CFG.boss.cards;
      const card = cards[boss.cardIdx % cards.length];
      const enraged = CFG.boss.enrage && boss.hp <= Math.ceil(boss.maxHp / 2);
      const speedMult = enraged ? 1.45 : 1.0;
      boss.cardTimer += dt * speedMult;

      if (card.type === 'PATROL') {
        const dx = px - boss.x, dy = py - boss.y;
        const d = Math.hypot(dx, dy) || 1;
        const step = 1.35 * speedMult * dt;
        if (!collides(boss.x + (dx / d) * step, boss.y)) boss.x += (dx / d) * step;
        if (!collides(boss.x, boss.y + (dy / d) * step)) boss.y += (dy / d) * step;
      } else if (card.type === 'TELEGRAPH') {
        const dx = px - boss.x, dy = py - boss.y;
        const d = Math.hypot(dx, dy) || 1;
        boss.dashVx = (dx / d) * (4.6 * speedMult);
        boss.dashVy = (dy / d) * (4.6 * speedMult);
      } else if (card.type === 'DASH_LUNGE') {
        if (!collides(boss.x + boss.dashVx * dt, boss.y)) boss.x += boss.dashVx * dt;
        if (!collides(boss.x, boss.y + boss.dashVy * dt)) boss.y += boss.dashVy * dt;
      } else if (card.type === 'NOVA_RING' && !boss.firedThisCard) {
        boss.firedThisCard = true;
        playSfx('nova');
        const bolts = enraged ? 10 : 6;
        for (let b = 0; b < bolts; b++) {
          const ang = (b / bolts) * Math.PI * 2;
          projectiles.push({ x: boss.x, y: boss.y, vx: Math.cos(ang) * 3.4, vy: Math.sin(ang) * 3.4, life: 2.2 });
        }
      }

      if (boss.cardTimer >= card.dur) {
        boss.cardTimer = 0;
        boss.firedThisCard = false;
        boss.cardIdx = (boss.cardIdx + 1) % cards.length;
      }

      if (invuln <= 0 && !card.vuln && Math.hypot(boss.x - px, boss.y - py) < 0.55) {
        hp = Math.max(0, hp - 12); invuln = 0.8; shake = 4; playSfx('hit');
      }
    }

    for (let i = projectiles.length - 1; i >= 0; i--) {
      const p = projectiles[i];
      p.x += p.vx * dt; p.y += p.vy * dt; p.life -= dt;
      if (p.life <= 0 || isWall(Math.floor(p.x), Math.floor(p.y))) {
        projectiles.splice(i, 1); continue;
      }
      if (invuln <= 0 && Math.hypot(p.x - px, p.y - py) < 0.42) {
        hp = Math.max(0, hp - 10); invuln = 0.7; shake = 3; playSfx('hit');
        projectiles.splice(i, 1);
      }
    }

    if (hp <= 0) {
      victory = true;
      document.getElementById('bannerTitle').textContent = 'DEFEATED!';
      document.getElementById('bannerSub').textContent = 'Press Play Again to rematch ' + CFG.boss.label;
      document.getElementById('banner').classList.add('show');
    }
  }

  // Render
  const cell = cv.width / NW;
  ctx.save();
  if (shake > 0.1) ctx.translate((Math.random() - 0.5) * shake * 2, (Math.random() - 0.5) * shake * 2);

  for (let y = 0; y < NH; y++) {
    for (let x = 0; x < NW; x++) {
      ctx.fillStyle = ((x + y) & 1) === 0 ? '#141e33' : '#0e1628';
      ctx.fillRect(x * cell, y * cell, Math.ceil(cell), Math.ceil(cell));
      drawTileObj(CFG.ground[y * NW + x], x, y, cell);
      drawTileObj(CFG.props[y * NW + x], x, y, cell);
    }
  }

  if (CFG.torch && CFG.mood !== 'DAYLIGHT') {
    ctx.fillStyle = CFG.mood === 'SUNSET' ? 'rgba(234,88,12,0.22)' : 'rgba(4,11,26,0.52)';
    ctx.fillRect(0, 0, cv.width, cv.height);
    ctx.globalCompositeOperation = 'screen';
    const grad = ctx.createRadialGradient(px * cell, py * cell, cell * 0.3, px * cell, py * cell, Math.min(cv.width, cv.height) * 0.42);
    grad.addColorStop(0, 'rgba(255,180,80,0.34)');
    grad.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = grad; ctx.fillRect(0, 0, cv.width, cv.height);
    if (CFG.objects) {
      CFG.objects.filter(o => o.type === 'TORCH').forEach(t => {
        const tx = (t.x + 0.5) * cell, ty = (t.y + 0.5) * cell;
        const tg = ctx.createRadialGradient(tx, ty, cell * 0.15, tx, ty, cell * 2.8);
        tg.addColorStop(0, 'rgba(251,146,60,0.45)');
        tg.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = tg; ctx.fillRect(0, 0, cv.width, cv.height);
      });
    }
    ctx.globalCompositeOperation = 'source-over';
  }

  // Draw Boss / Dummy
  if (boss && boss.hp > 0) {
    const bx = boss.x * cell, by = boss.y * cell, r = cell * 0.36;
    const card = CFG.boss.cards[boss.cardIdx % CFG.boss.cards.length];
    if (card && card.type === 'TELEGRAPH') {
      ctx.strokeStyle = 'rgba(239,68,68,0.85)'; ctx.lineWidth = 3;
      ctx.beginPath(); ctx.arc(bx, by, r * 1.45, 0, Math.PI * 2); ctx.stroke();
    }
    const bossImg = CFG.boss.tileId && tileImgs[CFG.boss.tileId];
    if (bossImg && bossImg.complete) {
      ctx.drawImage(bossImg, bx - r * 1.2, by - r * 1.2, r * 2.4, r * 2.4);
    } else {
      ctx.fillStyle = boss.flash > 0 ? '#ffffff' : CFG.boss.color;
      ctx.fillRect(bx - r, by - r * 0.7, r * 2, r * 1.6);
      ctx.fillStyle = CFG.boss.accent;
      ctx.beginPath(); ctx.arc(bx, by - r * 0.65, r * 0.55, 0, Math.PI * 2); ctx.fill();
    }
    ctx.fillStyle = '#0f172a'; ctx.fillRect(bx - r, by - r * 1.5, r * 2, 5);
    ctx.fillStyle = '#ef4444'; ctx.fillRect(bx - r, by - r * 1.5, (r * 2) * (boss.hp / boss.maxHp), 5);
  }

  // Projectiles
  projectiles.forEach(p => {
    ctx.fillStyle = '#f43f5e';
    ctx.beginPath(); ctx.arc(p.x * cell, p.y * cell, cell * 0.16, 0, Math.PI * 2); ctx.fill();
  });

  // Hero
  if (invuln <= 0 || Math.floor(invuln * 18) % 2 === 0) {
    const fi = Math.floor(clock / CFG.heroDelayMs) % Math.max(1, heroImgs.length);
    const img = heroImgs[fi];
    const sz = cell * 1.15;
    ctx.save();
    ctx.translate(px * cell, py * cell);
    if (facingLeft) ctx.scale(-1, 1);
    if (img && img.complete) ctx.drawImage(img, -sz / 2, -sz * 0.6, sz, sz);
    else { ctx.fillStyle = '#38bdf8'; ctx.fillRect(-sz / 3, -sz / 3, sz * 0.66, sz * 0.66); }
    ctx.restore();
  }

  if (slashTimer > 0) {
    const a = Math.atan2(aimY, aimX);
    ctx.strokeStyle = 'rgba(224,242,254,0.9)'; ctx.lineWidth = Math.max(4, cell * 0.18);
    ctx.beginPath(); ctx.arc(px * cell, py * cell, cell * 0.9, a - 0.9, a + 0.9); ctx.stroke();
  }

  sparks.forEach(s => {
    ctx.fillStyle = s.color;
    ctx.fillRect(s.x * cell - 3, s.y * cell - 3, 6, 6);
  });

  // Overhead layer rendered above Hero & Boss (roofs, tree canopies, arches)
  if (CFG.overhead && CFG.overhead.length) {
    for (let y = 0; y < NH; y++) {
      for (let x = 0; x < NW; x++) {
        drawTileObj(CFG.overhead[y * NW + x], x, y, cell);
      }
    }
  }

  const envT = now / 1000;
  if (CFG.turf) {
    for (let y = 0; y < NH; y++) {
      for (let x = 0; x < NW; x++) {
        const g = CFG.ground[y * NW + x];
        if (g && /grass|turf|moss|forest|bush/i.test(g.id)) {
          const dist = Math.hypot(px - (x + 0.5), py - (y + 0.5));
          const push = dist < 1.3 ? ((x + 0.5 >= px ? 1 : -1) * (1.3 - dist) * 7) : 0;
          const lean = Math.sin(envT * 2.6 + x + y) * 3 + push;
          ctx.strokeStyle = 'rgba(74,222,128,0.72)'; ctx.lineWidth = 2;
          ctx.beginPath(); ctx.moveTo(x * cell + cell * 0.35, (y + 0.85) * cell);
          ctx.lineTo(x * cell + cell * 0.35 + lean, (y + 0.58) * cell); ctx.stroke();
        }
      }
    }
  }
  if (CFG.weather === 'FIREFLIES') {
    for (let i = 0; i < 14; i++) {
      const fx = ((i * 73) % 100) / 100 * cv.width + Math.sin(envT * 1.4 + i) * 16;
      const fy = ((i * 41) % 100) / 100 * cv.height + Math.cos(envT * 1.1 + i * 2) * 14;
      ctx.fillStyle = 'rgba(253,224,71,0.7)'; ctx.fillRect(fx, fy, 4, 4);
    }
  } else if (CFG.weather === 'RAIN_SPLASH') {
    ctx.strokeStyle = 'rgba(125,211,252,0.55)'; ctx.lineWidth = 1.5;
    for (let i = 0; i < 24; i++) {
      const rx = (((i * 53) % 100) / 100 * cv.width + envT * 45) % cv.width;
      const ry = (((i * 37) % 100) / 100 * cv.height + envT * 280) % cv.height;
      ctx.beginPath(); ctx.moveTo(rx, ry); ctx.lineTo(rx - 3, ry + 10); ctx.stroke();
    }
  } else if (CFG.weather === 'SNOW_DRIFT') {
    ctx.fillStyle = 'rgba(255,255,255,0.8)';
    for (let i = 0; i < 20; i++) {
      const sx = (((i * 67) % 100) / 100 * cv.width + Math.sin(envT * 1.8 + i) * 14 + cv.width) % cv.width;
      const sy = (((i * 29) % 100) / 100 * cv.height + envT * 52) % cv.height;
      ctx.fillRect(sx, sy, 4, 4);
    }
  } else if (CFG.weather === 'EMBER_ASH') {
    ctx.fillStyle = 'rgba(249,115,22,0.85)';
    for (let i = 0; i < 18; i++) {
      const ex = (((i * 59) % 100) / 100 * cv.width + Math.sin(envT * 2 + i) * 14 + cv.width) % cv.width;
      const ey = cv.height - (((((i * 43) % 100) / 100 * cv.height + envT * 75) % cv.height));
      ctx.fillRect(ex, ey, 4, 4);
    }
  }
  ctx.restore();

  document.getElementById('hudHp').textContent = 'HP ' + hp;
  document.getElementById('hudCombo').textContent = 'COMBO x' + combo;
  const activeCard = boss ? CFG.boss.cards[boss.cardIdx % CFG.boss.cards.length] : null;
  document.getElementById('hudBoss').textContent = boss
    ? (CFG.boss.label + ' ' + boss.hp + '/' + boss.maxHp + (activeCard ? ' · ' + activeCard.label : ''))
    : CFG.mood;
  requestAnimationFrame(loop);
}
requestAnimationFrame(loop);
</script>
</body>
</html>"""
    }
}
