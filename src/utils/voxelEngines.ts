import { Frame, Voxel } from '../types/sprite';

export type DepthSculptProfile = 'hero-rounded' | 'armor-relief' | 'bevel-crest' | 'flat-slab';

export const DEPTH_SCULPT_PROFILES: {
  id: DepthSculptProfile;
  label: string;
  summary: string;
}[] = [
  { id: 'hero-rounded', label: 'Hero Sculpt', summary: 'Rounds torso & silhouette via Chamfer distance inflation' },
  { id: 'armor-relief', label: 'Armor Relief', summary: 'Pushes bright highlights forward while keeping crevices recessed' },
  { id: 'bevel-crest', label: 'Bevel Crest', summary: 'Stepped pyramidal bevel ideal for blades & shields' },
  { id: 'flat-slab', label: 'Flat Slab', summary: 'Uniform extrusion thickness matching exact 2D contour' }
];

function hexLuma01(hex: string): number {
  const clean = hex.replace('#', '');
  const full = clean.length === 3
    ? clean.split('').map(c => c + c).join('')
    : clean.padEnd(6, '0').slice(0, 6);
  const r = parseInt(full.slice(0, 2), 16) || 0;
  const g = parseInt(full.slice(2, 4), 16) || 0;
  const b = parseInt(full.slice(4, 6), 16) || 0;
  return (0.299 * r + 0.587 * g + 0.114 * b) / 255;
}

export function sculpt2DTo3DVoxels(
  frame: Frame,
  width: number,
  height: number,
  maxDepth: number = 4,
  profile: DepthSculptProfile = 'hero-rounded',
  symmetricZ: boolean = true,
  gridSize: number = 24
): Voxel[] {
  const safeW = Math.max(1, width);
  const safeH = Math.max(1, height);
  const clampedDepth = Math.max(1, Math.min(10, Math.round(maxDepth)));
  const composite = new Array<string>(safeW * safeH).fill('');

  for (const layer of frame.layers) {
    if (!layer.visible) continue;
    for (let i = 0; i < layer.pixels.length && i < composite.length; i++) {
      if (layer.pixels[i]) {
        composite[i] = layer.pixels[i];
      }
    }
  }

  const inf = safeW + safeH + 4;
  const dist = new Int32Array(safeW * safeH);
  const luma = new Float32Array(safeW * safeH);
  for (let i = 0; i < safeW * safeH; i++) {
    const c = composite[i];
    if (c && c.trim() !== '') {
      dist[i] = inf;
      luma[i] = hexLuma01(c);
    } else {
      dist[i] = 0;
    }
  }

  for (let y = 0; y < safeH; y++) {
    for (let x = 0; x < safeW; x++) {
      const i = y * safeW + x;
      if (dist[i] === 0) continue;
      let d = dist[i];
      d = x > 0 ? Math.min(d, dist[i - 1] + 1) : 1;
      d = y > 0 ? Math.min(d, dist[i - safeW] + 1) : 1;
      dist[i] = d;
    }
  }

  for (let y = safeH - 1; y >= 0; y--) {
    for (let x = safeW - 1; x >= 0; x--) {
      const i = y * safeW + x;
      if (dist[i] === 0) continue;
      let d = dist[i];
      if (x < safeW - 1) d = Math.min(d, dist[i + 1] + 1);
      else d = 1;
      if (y < safeH - 1) d = Math.min(d, dist[i + safeW] + 1);
      else d = 1;
      dist[i] = d;
    }
  }

  let maxDist = 1;
  for (let i = 0; i < dist.length; i++) {
    if (dist[i] > maxDist) maxDist = dist[i];
  }

  const centerZ = Math.floor(gridSize / 2);
  const xOffset = Math.max(0, Math.floor((gridSize - safeW) / 2));
  const voxelMap = new Map<string, Voxel>();

  for (let y = 0; y < safeH; y++) {
    for (let x = 0; x < safeW; x++) {
      const i = y * safeW + x;
      const color = composite[i];
      if (!color || color.trim() === '') continue;

      const dNorm = Math.min(1, Math.max(0, dist[i] / maxDist));
      const lum = luma[i];
      const isOutline = dist[i] <= 1 && lum < 0.28;

      let rawThick = clampedDepth;
      if (profile === 'hero-rounded') {
        rawThick = isOutline
          ? 1
          : Math.min(clampedDepth, Math.max(1, 1 + Math.sqrt(dNorm) * (clampedDepth - 1) + (lum - 0.35) * 1.4));
      } else if (profile === 'armor-relief') {
        rawThick = isOutline
          ? 1
          : Math.min(clampedDepth, Math.max(1, 1.4 + dNorm * (clampedDepth * 0.45) + lum * (clampedDepth * 0.55)));
      } else if (profile === 'bevel-crest') {
        rawThick = isOutline ? 1 : Math.min(clampedDepth, Math.max(1, 1 + dNorm * (clampedDepth - 1)));
      }

      const thickness = Math.max(1, Math.min(clampedDepth, Math.round(rawThick)));
      const vx = Math.min(gridSize - 1, Math.max(0, xOffset + x));
      const vy = Math.min(gridSize - 1, Math.max(0, safeH - 1 - y));
      const zStart = symmetricZ
        ? Math.max(0, centerZ - Math.floor(thickness / 2))
        : Math.max(0, centerZ - 1);

      for (let z = 0; z < thickness; z++) {
        const vz = Math.min(gridSize - 1, Math.max(0, zStart + z));
        voxelMap.set(`${vx},${vy},${vz}`, { x: vx, y: vy, z: vz, color });
      }
    }
  }

  return Array.from(voxelMap.values());
}

export type VoxelLimbZone =
  | 'HEAD'
  | 'TORSO'
  | 'ARM_LEFT'
  | 'ARM_RIGHT'
  | 'LEG_LEFT'
  | 'LEG_RIGHT'
  | 'CAPE_BACK';

export const ZONE_DEBUG_COLORS: Record<VoxelLimbZone, string> = {
  HEAD: '#facc15',
  TORSO: '#38bdf8',
  ARM_LEFT: '#f472b6',
  ARM_RIGHT: '#34d399',
  LEG_LEFT: '#fb923c',
  LEG_RIGHT: '#c084fc',
  CAPE_BACK: '#94a3b8'
};

export type VoxelMotionPreset = 'walk' | 'run' | 'slash' | 'idle' | 'recoil' | 'spin';

export const VOXEL_MOTION_PRESETS: { id: VoxelMotionPreset; label: string }[] = [
  { id: 'walk', label: 'Walk Cycle' },
  { id: 'run', label: 'Dash Run' },
  { id: 'slash', label: 'Sword Slash' },
  { id: 'idle', label: 'Idle Breathe' },
  { id: 'recoil', label: 'Hit Recoil' },
  { id: 'spin', label: 'Spin Jump' }
];

export function classifyVoxelLimbs(voxels: Voxel[]): Map<Voxel, VoxelLimbZone> {
  const result = new Map<Voxel, VoxelLimbZone>();
  if (voxels.length === 0) return result;

  let minX = Infinity, maxX = -Infinity;
  let minY = Infinity, maxY = -Infinity;
  let minZ = Infinity, maxZ = -Infinity;
  for (const v of voxels) {
    if (v.x < minX) minX = v.x;
    if (v.x > maxX) maxX = v.x;
    if (v.y < minY) minY = v.y;
    if (v.y > maxY) maxY = v.y;
    if (v.z < minZ) minZ = v.z;
    if (v.z > maxZ) maxZ = v.z;
  }

  const midX = (minX + maxX) * 0.5;
  const spanX = Math.max(1, maxX - minX);
  const spanY = Math.max(1, maxY - minY);
  const spanZ = Math.max(1, maxZ - minZ);
  const midZ = (minZ + maxZ) * 0.5;

  for (const v of voxels) {
    const ny = (v.y - minY) / spanY;
    const dxNorm = (v.x - midX) / Math.max(1, spanX * 0.5);
    const dzNorm = (v.z - midZ) / Math.max(1, spanZ * 0.5);

    let zone: VoxelLimbZone;
    if (ny >= 0.7) {
      zone = 'HEAD';
    } else if (ny <= 0.34) {
      zone = v.x <= midX ? 'LEG_LEFT' : 'LEG_RIGHT';
    } else if (dxNorm <= -0.45) {
      zone = 'ARM_LEFT';
    } else if (dxNorm >= 0.45) {
      zone = 'ARM_RIGHT';
    } else if (dzNorm <= -0.58) {
      zone = 'CAPE_BACK';
    } else {
      zone = 'TORSO';
    }
    result.set(v, zone);
  }
  return result;
}

export function generateMotionRigPoses(
  baseVoxels: Voxel[],
  gridSize: number,
  preset: VoxelMotionPreset,
  intensity: number = 1.0
): { frames: Voxel[][]; limbCounts: Record<VoxelLimbZone, number> } {
  const limbMap = classifyVoxelLimbs(baseVoxels);
  const limbCounts: Record<VoxelLimbZone, number> = {
    HEAD: 0,
    TORSO: 0,
    ARM_LEFT: 0,
    ARM_RIGHT: 0,
    LEG_LEFT: 0,
    LEG_RIGHT: 0,
    CAPE_BACK: 0
  };
  limbMap.forEach(z => {
    limbCounts[z] += 1;
  });

  if (baseVoxels.length === 0) {
    return { frames: [[], [], [], []], limbCounts };
  }

  let minX = Infinity, maxX = -Infinity;
  let minY = Infinity, maxY = -Infinity;
  let minZ = Infinity, maxZ = -Infinity;
  for (const v of baseVoxels) {
    if (v.x < minX) minX = v.x;
    if (v.x > maxX) maxX = v.x;
    if (v.y < minY) minY = v.y;
    if (v.y > maxY) maxY = v.y;
    if (v.z < minZ) minZ = v.z;
    if (v.z > maxZ) maxZ = v.z;
  }

  const cx = (minX + maxX) * 0.5;
  const cyMid = (minY + maxY) * 0.5;
  const cz = (minZ + maxZ) * 0.5;
  const hipY = minY + (maxY - minY) * 0.34;
  const shoulderY = minY + (maxY - minY) * 0.65;

  const frames: Voxel[][] = [];
  for (let f = 0; f < 4; f++) {
    const phase = (f / 4) * Math.PI * 2;
    const s = Math.sin(phase);
    const c = Math.cos(phase);
    const stepMap = new Map<string, Voxel>();

    for (const v of baseVoxels) {
      const zone = limbMap.get(v) ?? 'TORSO';
      let rx = v.x;
      let ry = v.y;
      let rz = v.z;

      if (preset === 'walk') {
        ry += Math.round(Math.abs(s) * 0.8 * intensity);
        if (zone === 'LEG_LEFT') {
          rz += Math.round(s * 1.4 * intensity);
          ry += Math.round(Math.max(0, s) * 0.9 * intensity);
        } else if (zone === 'LEG_RIGHT') {
          rz += Math.round(-s * 1.4 * intensity);
          ry += Math.round(Math.max(0, -s) * 0.9 * intensity);
        } else if (zone === 'ARM_LEFT') {
          rz += Math.round(-s * 1.5 * intensity);
        } else if (zone === 'ARM_RIGHT') {
          rz += Math.round(s * 1.5 * intensity);
        } else if (zone === 'CAPE_BACK') {
          rz -= Math.round(Math.abs(s) * 1.1 * intensity);
        }
      } else if (preset === 'run') {
        ry += Math.round(Math.abs(s) * 1.5 * intensity);
        rz += Math.round(((v.y - hipY) / Math.max(1, gridSize)) * 2.5 * intensity);
        if (zone === 'LEG_LEFT') {
          rz += Math.round(s * 2.3 * intensity);
          ry += Math.round(Math.max(0, s) * 1.5 * intensity);
        } else if (zone === 'LEG_RIGHT') {
          rz += Math.round(-s * 2.3 * intensity);
          ry += Math.round(Math.max(0, -s) * 1.5 * intensity);
        } else if (zone === 'ARM_LEFT') {
          rz += Math.round(-s * 2.2 * intensity);
        } else if (zone === 'ARM_RIGHT') {
          rz += Math.round(s * 2.2 * intensity);
        } else if (zone === 'CAPE_BACK') {
          rz -= Math.round((1.1 + Math.abs(c) * 1.2) * intensity);
        }
      } else if (preset === 'slash') {
        const swing = f === 0 ? -0.9 : f === 1 ? 0.45 : f === 2 ? 1.3 : 0.35;
        if (zone === 'ARM_RIGHT') {
          const dx = v.x - cx;
          const dy = v.y - shoulderY;
          const dz = v.z - cz;
          const rad = swing * 0.95 * intensity;
          const cs = Math.cos(rad);
          const sn = Math.sin(rad);
          rx = Math.round(cx + dx * cs - dz * sn);
          rz = Math.round(cz + dx * sn + dz * cs + 1.5 * Math.max(0, swing));
          ry = Math.round(shoulderY + dy * 0.9 + (f === 1 ? 1.5 : 0));
        } else if (zone === 'TORSO' || zone === 'HEAD') {
          rz += f === 1 || f === 2 ? Math.round(1.0 * intensity) : 0;
        }
      } else if (preset === 'idle') {
        const lift = f === 1 || f === 2 ? 1 : 0;
        if (zone === 'HEAD' || zone === 'TORSO' || zone === 'ARM_LEFT' || zone === 'ARM_RIGHT') {
          ry += Math.round(lift * intensity);
        }
        if (zone === 'CAPE_BACK' && f === 2) rz -= 1;
      } else if (preset === 'recoil') {
        const kick = f === 1 ? -1.8 : f === 2 ? -1.0 : 0;
        if (zone !== 'LEG_LEFT' && zone !== 'LEG_RIGHT') {
          rz += Math.round(kick * intensity);
          if (f === 1) ry += Math.round(0.8 * intensity);
        }
      } else if (preset === 'spin') {
        const angle = (f / 4) * Math.PI * 2;
        const dx = v.x - cx;
        const dz = v.z - cz;
        const cs = Math.cos(angle);
        const sn = Math.sin(angle);
        rx = Math.round(cx + dx * cs - dz * sn);
        rz = Math.round(cz + dx * sn + dz * cs);
        ry += Math.round(Math.abs(Math.sin(angle * 0.5)) * 3.0 * intensity);
      }

      const fx = Math.min(gridSize - 1, Math.max(0, Math.round(rx)));
      const fy = Math.min(gridSize - 1, Math.max(0, Math.round(ry)));
      const fz = Math.min(gridSize - 1, Math.max(0, Math.round(rz)));
      stepMap.set(`${fx},${fy},${fz}`, { x: fx, y: fy, z: fz, color: v.color });
    }
    frames.push(Array.from(stepMap.values()));
    void cyMid;
  }

  return { frames, limbCounts };
}

export type ChiptuneSfxPreset =
  | 'none'
  | 'slash'
  | 'hit'
  | 'jump'
  | 'step'
  | 'coin'
  | 'laser'
  | 'boom'
  | 'powerup';

export const CHIPTUNE_SFX_PRESETS: { id: ChiptuneSfxPreset; label: string }[] = [
  { id: 'none', label: 'Silent' },
  { id: 'slash', label: 'Slash' },
  { id: 'hit', label: 'Hit!' },
  { id: 'jump', label: 'Jump' },
  { id: 'step', label: 'Step' },
  { id: 'coin', label: 'Coin' },
  { id: 'laser', label: 'Laser' },
  { id: 'boom', label: 'Boom' },
  { id: 'powerup', label: 'PowerUp' }
];

let sharedAudioCtx: AudioContext | null = null;

export function playChiptuneSfx(preset?: ChiptuneSfxPreset): void {
  if (!preset || preset === 'none' || typeof window === 'undefined') return;
  const Ctor =
    window.AudioContext ||
    (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
  if (!Ctor) return;

  try {
    if (!sharedAudioCtx || sharedAudioCtx.state === 'closed') {
      sharedAudioCtx = new Ctor();
    }
    if (sharedAudioCtx.state === 'suspended') {
      void sharedAudioCtx.resume();
    }

    const ctx = sharedAudioCtx;
    const now = ctx.currentTime;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.connect(gain);
    gain.connect(ctx.destination);

    if (preset === 'slash') {
      osc.type = 'sawtooth';
      osc.frequency.setValueAtTime(760, now);
      osc.frequency.exponentialRampToValueAtTime(160, now + 0.13);
      gain.gain.setValueAtTime(0.18, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.14);
      osc.start(now);
      osc.stop(now + 0.14);
    } else if (preset === 'hit') {
      osc.type = 'square';
      osc.frequency.setValueAtTime(220, now);
      osc.frequency.exponentialRampToValueAtTime(52, now + 0.12);
      gain.gain.setValueAtTime(0.22, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.12);
      osc.start(now);
      osc.stop(now + 0.12);
    } else if (preset === 'jump') {
      osc.type = 'square';
      osc.frequency.setValueAtTime(240, now);
      osc.frequency.exponentialRampToValueAtTime(720, now + 0.17);
      gain.gain.setValueAtTime(0.15, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.18);
      osc.start(now);
      osc.stop(now + 0.18);
    } else if (preset === 'step') {
      osc.type = 'triangle';
      osc.frequency.setValueAtTime(140, now);
      osc.frequency.exponentialRampToValueAtTime(75, now + 0.055);
      gain.gain.setValueAtTime(0.12, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.06);
      osc.start(now);
      osc.stop(now + 0.06);
    } else if (preset === 'coin') {
      osc.type = 'square';
      osc.frequency.setValueAtTime(987.77, now);
      osc.frequency.setValueAtTime(1318.51, now + 0.065);
      gain.gain.setValueAtTime(0.16, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.22);
      osc.start(now);
      osc.stop(now + 0.22);
    } else if (preset === 'laser') {
      osc.type = 'sawtooth';
      osc.frequency.setValueAtTime(1220, now);
      osc.frequency.exponentialRampToValueAtTime(140, now + 0.18);
      gain.gain.setValueAtTime(0.16, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.19);
      osc.start(now);
      osc.stop(now + 0.19);
    } else if (preset === 'boom') {
      osc.type = 'sawtooth';
      osc.frequency.setValueAtTime(110, now);
      osc.frequency.exponentialRampToValueAtTime(28, now + 0.32);
      gain.gain.setValueAtTime(0.24, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.33);
      osc.start(now);
      osc.stop(now + 0.33);
    } else if (preset === 'powerup') {
      osc.type = 'square';
      osc.frequency.setValueAtTime(440, now);
      osc.frequency.setValueAtTime(554.37, now + 0.08);
      osc.frequency.setValueAtTime(659.25, now + 0.16);
      osc.frequency.setValueAtTime(880, now + 0.24);
      gain.gain.setValueAtTime(0.16, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.35);
      osc.start(now);
      osc.stop(now + 0.35);
    }
  } catch {
    // Ignore autoplay blocks gracefully
  }
}
