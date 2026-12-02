import React, { useState } from 'react';
import {
  Activity,
  Box,
  Compass,
  FlipHorizontal,
  Grid3X3,
  Layers,
  Minus,
  Plus,
  RotateCw,
  Trash2,
  Wand2,
  X
} from 'lucide-react';
import { ToolSettings } from '../types/sprite';
import {
  DEPTH_SCULPT_PROFILES,
  DepthSculptProfile,
  VOXEL_MOTION_PRESETS,
  VoxelMotionPreset
} from '../utils/voxelEngines';

interface VoxelStageSheetProps {
  isOpen: boolean;
  onClose: () => void;
  gridSize: number;
  voxelsCount: number;
  toolSettings: ToolSettings;
  onUpdateToolSettings: (updates: Partial<ToolSettings>) => void;
  onExtrude2D: (profile?: DepthSculptProfile, depth?: number, symmetricZ?: boolean) => void;
  onRotate90: () => void;
  onMirrorModelX: () => void;
  onMirrorModelZ: () => void;
  onClearVoxels: () => void;
  activeMotionPreset?: VoxelMotionPreset | null;
  onSelectMotionPreset?: (preset: VoxelMotionPreset | null) => void;
  showLimbZones?: boolean;
  onToggleLimbZones?: () => void;
}

export const VoxelStageSheet: React.FC<VoxelStageSheetProps> = ({
  isOpen,
  onClose,
  gridSize,
  voxelsCount,
  toolSettings,
  onUpdateToolSettings,
  onExtrude2D,
  onRotate90,
  onMirrorModelX,
  onMirrorModelZ,
  onClearVoxels,
  activeMotionPreset = null,
  onSelectMotionPreset,
  showLimbZones = false,
  onToggleLimbZones
}) => {
  const [confirmClear, setConfirmClear] = useState(false);
  const [sculptProfile, setSculptProfile] = useState<DepthSculptProfile>('hero-rounded');
  const [sculptDepth, setSculptDepth] = useState<number>(4);
  const [sculptSymmetricZ, setSculptSymmetricZ] = useState<boolean>(true);

  if (!isOpen) return null;

  const showGrid = toolSettings.voxelShowGrid !== false;
  const autoRotate = Boolean(toolSettings.voxelAutoRotate);
  const sliceY = Math.min(gridSize - 1, Math.max(0, toolSettings.voxelSliceY ?? 0));

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-start sm:justify-end sm:pt-14 sm:pr-4 bg-black/60 select-none"
      onClick={() => {
        setConfirmClear(false);
        onClose();
      }}
    >
      <div
        onClick={e => e.stopPropagation()}
        className="w-full sm:w-96 bg-slate-900 border-t sm:border border-slate-800 rounded-t-3xl sm:rounded-2xl shadow-2xl overflow-hidden flex flex-col max-h-[85vh] animate-scale-fade"
      >
        <div className="sm:hidden w-10 h-1 bg-slate-700 rounded-full mx-auto mt-2.5" />

        <div className="flex items-center justify-between px-4 py-3 border-b border-slate-800">
          <div className="flex items-center gap-2">
            <Box className="w-4 h-4 text-indigo-400" />
            <div>
              <h3 className="text-sm font-semibold text-white leading-tight">3D Stage & Engines</h3>
              <p className="text-[11px] text-slate-400 font-mono tabular-nums">
                {voxelsCount} voxels · {gridSize}³ volume
              </p>
            </div>
          </div>
          <button
            onClick={() => {
              setConfirmClear(false);
              onClose();
            }}
            aria-label="Close Stage Menu"
            className="p-2 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800 transition-colors"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-4 space-y-4 overflow-y-auto text-xs">
          {/* Grid & Turntable */}
          <div className="grid grid-cols-2 gap-2">
            <button
              onClick={() => onUpdateToolSettings({ voxelShowGrid: !showGrid })}
              className={`min-h-[44px] px-3 rounded-xl border flex items-center justify-between transition-all active:scale-95 ${
                showGrid
                  ? 'bg-sky-500/15 border-sky-500/50 text-white'
                  : 'bg-slate-950/60 border-slate-800 text-slate-400 hover:text-slate-200'
              }`}
            >
              <span className="flex items-center gap-2 font-medium">
                <Grid3X3 className={`w-4 h-4 ${showGrid ? 'text-sky-400' : 'text-slate-500'}`} />
                <span>Floor Grid</span>
              </span>
              <span className={`font-mono text-[11px] font-semibold ${showGrid ? 'text-sky-400' : 'text-slate-500'}`}>
                {showGrid ? 'ON' : 'OFF'}
              </span>
            </button>

            <button
              onClick={() => onUpdateToolSettings({ voxelAutoRotate: !autoRotate })}
              className={`min-h-[44px] px-3 rounded-xl border flex items-center justify-between transition-all active:scale-95 ${
                autoRotate
                  ? 'bg-indigo-500/15 border-indigo-500/50 text-white'
                  : 'bg-slate-950/60 border-slate-800 text-slate-400 hover:text-slate-200'
              }`}
            >
              <span className="flex items-center gap-2 font-medium">
                <RotateCw className={`w-4 h-4 ${autoRotate ? 'text-indigo-400' : 'text-slate-500'}`} />
                <span>Turntable</span>
              </span>
              <span className={`font-mono text-[11px] font-semibold ${autoRotate ? 'text-indigo-400' : 'text-slate-500'}`}>
                {autoRotate ? 'ON' : 'OFF'}
              </span>
            </button>
          </div>

          {/* Zero-Rig Auto-Limb & Physics Animator */}
          {onSelectMotionPreset && (
            <div className="space-y-2 pt-2 border-t border-slate-800">
              <div className="flex items-center justify-between">
                <span className="text-slate-200 font-semibold flex items-center gap-1.5">
                  <Activity className="w-4 h-4 text-emerald-400" />
                  <span>Zero-Rig Auto-Limb Animator</span>
                </span>
                {onToggleLimbZones && (
                  <button
                    onClick={onToggleLimbZones}
                    className={`px-2 py-1 rounded-lg text-[10px] font-semibold border transition-colors ${
                      showLimbZones
                        ? 'bg-amber-500/20 border-amber-500/60 text-amber-300'
                        : 'bg-slate-800 border-slate-700 text-slate-400 hover:text-white'
                    }`}
                  >
                    {showLimbZones ? 'Zones ON' : 'Inspect Limbs'}
                  </button>
                )}
              </div>

              <div className="grid grid-cols-3 gap-1.5">
                {VOXEL_MOTION_PRESETS.map(p => {
                  const active = activeMotionPreset === p.id;
                  return (
                    <button
                      key={p.id}
                      disabled={voxelsCount === 0}
                      onClick={() => onSelectMotionPreset(active ? null : p.id)}
                      className={`min-h-[36px] px-2 rounded-xl border text-[11px] font-medium transition-all active:scale-95 disabled:opacity-35 ${
                        active
                          ? 'bg-emerald-500/20 border-emerald-500/60 text-emerald-300 font-semibold'
                          : 'bg-slate-800/80 border-slate-700/60 text-slate-300 hover:bg-slate-700'
                      }`}
                    >
                      {p.label}
                    </button>
                  );
                })}
              </div>
              {activeMotionPreset && (
                <button
                  onClick={() => onSelectMotionPreset(null)}
                  className="w-full py-1.5 rounded-lg bg-slate-800 text-slate-300 hover:text-white text-[11px]"
                >
                  Stop Motion Loop
                </button>
              )}
            </div>
          )}

          {/* Build Floor Elevation Y */}
          <div className="space-y-2 pt-2 border-t border-slate-800">
            <div className="flex items-center justify-between">
              <span className="text-slate-300 font-medium flex items-center gap-1.5">
                <Layers className="w-4 h-4 text-indigo-400" />
                <span>Build Floor Elevation</span>
              </span>
              <div className="flex items-center gap-2">
                <span className="font-mono tabular-nums font-semibold text-indigo-300">Y = {sliceY}</span>
                {sliceY > 0 && (
                  <button
                    onClick={() => onUpdateToolSettings({ voxelSliceY: 0 })}
                    className="text-[11px] text-slate-400 hover:text-white underline"
                  >
                    Ground
                  </button>
                )}
              </div>
            </div>

            <div className="flex items-center gap-2">
              <button
                onClick={() => onUpdateToolSettings({ voxelSliceY: Math.max(0, sliceY - 1) })}
                disabled={sliceY <= 0}
                aria-label="Decrease Y floor"
                className="w-11 h-11 rounded-xl bg-slate-800 hover:bg-slate-700 disabled:opacity-35 text-white flex items-center justify-center shrink-0 active:scale-95"
              >
                <Minus className="w-4 h-4" />
              </button>
              <input
                type="range"
                min="0"
                max={Math.max(1, gridSize - 1)}
                step="1"
                value={sliceY}
                onChange={e => onUpdateToolSettings({ voxelSliceY: parseInt(e.target.value, 10) })}
                className="flex-1 accent-indigo-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
              />
              <button
                onClick={() => onUpdateToolSettings({ voxelSliceY: Math.min(gridSize - 1, sliceY + 1) })}
                disabled={sliceY >= gridSize - 1}
                aria-label="Increase Y floor"
                className="w-11 h-11 rounded-xl bg-slate-800 hover:bg-slate-700 disabled:opacity-35 text-white flex items-center justify-center shrink-0 active:scale-95"
              >
                <Plus className="w-4 h-4" />
              </button>
            </div>
          </div>

          {/* 3D Mirror Symmetry */}
          <div className="space-y-2 pt-2 border-t border-slate-800">
            <div className="flex items-center justify-between">
              <span className="text-slate-300 font-medium flex items-center gap-1.5">
                <Compass className="w-4 h-4 text-sky-400" />
                <span>Live Mirror Axes</span>
              </span>
              {(toolSettings.voxelSymmetryX || toolSettings.voxelSymmetryY || toolSettings.voxelSymmetryZ) && (
                <button
                  onClick={() =>
                    onUpdateToolSettings({
                      voxelSymmetryX: false,
                      voxelSymmetryY: false,
                      voxelSymmetryZ: false
                    })
                  }
                  className="text-[11px] text-slate-400 hover:text-white"
                >
                  Clear All
                </button>
              )}
            </div>
            <div className="grid grid-cols-3 gap-2">
              <button
                onClick={() => onUpdateToolSettings({ voxelSymmetryX: !toolSettings.voxelSymmetryX })}
                className={`min-h-[42px] rounded-xl font-mono font-semibold border transition-all active:scale-95 ${
                  toolSettings.voxelSymmetryX
                    ? 'bg-rose-500/20 border-rose-500/60 text-rose-300'
                    : 'bg-slate-800/80 border-slate-700/60 text-slate-300 hover:bg-slate-700'
                }`}
              >
                X Mirror
              </button>
              <button
                onClick={() => onUpdateToolSettings({ voxelSymmetryY: !toolSettings.voxelSymmetryY })}
                className={`min-h-[42px] rounded-xl font-mono font-semibold border transition-all active:scale-95 ${
                  toolSettings.voxelSymmetryY
                    ? 'bg-emerald-500/20 border-emerald-500/60 text-emerald-300'
                    : 'bg-slate-800/80 border-slate-700/60 text-slate-300 hover:bg-slate-700'
                }`}
              >
                Y Mirror
              </button>
              <button
                onClick={() => onUpdateToolSettings({ voxelSymmetryZ: !toolSettings.voxelSymmetryZ })}
                className={`min-h-[42px] rounded-xl font-mono font-semibold border transition-all active:scale-95 ${
                  toolSettings.voxelSymmetryZ
                    ? 'bg-sky-500/20 border-sky-500/60 text-sky-300'
                    : 'bg-slate-800/80 border-slate-700/60 text-slate-300 hover:bg-slate-700'
                }`}
              >
                Z Mirror
              </button>
            </div>
          </div>

          {/* 2D -> 3D Depth Sculptor & Model Transforms */}
          <div className="space-y-2.5 pt-2 border-t border-slate-800">
            <div className="flex items-center justify-between">
              <span className="text-slate-200 font-semibold">2D → 3D Depth Sculptor</span>
              <span className="font-mono text-[11px] text-sky-400">{sculptDepth} vox</span>
            </div>

            <div className="grid grid-cols-2 gap-1.5">
              {DEPTH_SCULPT_PROFILES.map(p => (
                <button
                  key={p.id}
                  onClick={() => setSculptProfile(p.id)}
                  className={`min-h-[34px] px-2 rounded-lg border text-[11px] font-medium transition-colors ${
                    sculptProfile === p.id
                      ? 'bg-sky-500/20 border-sky-500/60 text-sky-300'
                      : 'bg-slate-800/70 border-slate-700/60 text-slate-400 hover:text-white'
                  }`}
                >
                  {p.label}
                </button>
              ))}
            </div>

            <div className="flex items-center gap-2">
              <input
                type="range"
                min="2"
                max="10"
                step="1"
                value={sculptDepth}
                onChange={e => setSculptDepth(parseInt(e.target.value, 10))}
                className="flex-1 accent-sky-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
              />
              <button
                onClick={() => setSculptSymmetricZ(s => !s)}
                className={`px-2 py-1 rounded-lg border text-[10px] font-semibold ${
                  sculptSymmetricZ
                    ? 'bg-indigo-500/20 border-indigo-500/50 text-indigo-300'
                    : 'bg-slate-800 border-slate-700 text-slate-400'
                }`}
              >
                {sculptSymmetricZ ? 'Mirror Z' : 'Flat Back'}
              </button>
            </div>

            <button
              onClick={() => {
                onExtrude2D(sculptProfile, sculptDepth, sculptSymmetricZ);
                onClose();
              }}
              className="w-full min-h-[44px] px-3 rounded-xl bg-indigo-600 hover:bg-indigo-500 text-white font-semibold flex items-center justify-center gap-2 transition-all active:scale-95 shadow-md shadow-indigo-500/20"
            >
              <Wand2 className="w-4 h-4" />
              <span>Sculpt Active 2D Frame to 3D</span>
            </button>

            <div className="grid grid-cols-3 gap-2">
              <button
                onClick={onRotate90}
                disabled={voxelsCount === 0}
                className="min-h-[42px] px-2 rounded-xl bg-slate-800 hover:bg-slate-700 disabled:opacity-35 border border-slate-700 text-slate-200 font-medium flex items-center justify-center gap-1.5 active:scale-95"
              >
                <RotateCw className="w-3.5 h-3.5 text-sky-400" />
                <span>Rot 90°</span>
              </button>
              <button
                onClick={onMirrorModelX}
                disabled={voxelsCount === 0}
                className="min-h-[42px] px-2 rounded-xl bg-slate-800 hover:bg-slate-700 disabled:opacity-35 border border-slate-700 text-slate-200 font-medium flex items-center justify-center gap-1.5 active:scale-95"
              >
                <FlipHorizontal className="w-3.5 h-3.5 text-rose-400" />
                <span>Flip X</span>
              </button>
              <button
                onClick={onMirrorModelZ}
                disabled={voxelsCount === 0}
                className="min-h-[42px] px-2 rounded-xl bg-slate-800 hover:bg-slate-700 disabled:opacity-35 border border-slate-700 text-slate-200 font-medium flex items-center justify-center gap-1.5 active:scale-95"
              >
                <FlipHorizontal className="w-3.5 h-3.5 text-sky-400 rotate-90" />
                <span>Flip Z</span>
              </button>
            </div>
          </div>

          {/* Safe Clear All */}
          {voxelsCount > 0 && (
            <div className="pt-2 border-t border-slate-800">
              {!confirmClear ? (
                <button
                  onClick={() => setConfirmClear(true)}
                  className="w-full min-h-[42px] rounded-xl bg-rose-950/50 hover:bg-rose-950/80 border border-rose-800/50 text-rose-300 font-medium flex items-center justify-center gap-2"
                >
                  <Trash2 className="w-4 h-4" />
                  <span>Clear 3D Scene</span>
                </button>
              ) : (
                <div className="grid grid-cols-2 gap-2">
                  <button
                    onClick={() => setConfirmClear(false)}
                    className="min-h-[42px] rounded-xl bg-slate-800 text-slate-300 font-medium"
                  >
                    Cancel
                  </button>
                  <button
                    onClick={() => {
                      onClearVoxels();
                      setConfirmClear(false);
                      onClose();
                    }}
                    className="min-h-[42px] rounded-xl bg-rose-600 hover:bg-rose-500 text-white font-semibold"
                  >
                    Confirm Clear
                  </button>
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
