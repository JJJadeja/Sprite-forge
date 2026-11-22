import React, { useState } from 'react';
import {
  ArrowLeftRight,
  Box,
  Compass,
  Grid3X3,
  Layers,
  Minus,
  Paintbrush,
  Pipette,
  Plus,
  RotateCw,
  Trash2,
  Camera
} from 'lucide-react';
import { ToolSettings, VoxelToolType } from '../types/sprite';

interface VoxelToolSetupPanelProps {
  tool: VoxelToolType;
  toolSettings: ToolSettings;
  gridSize: number;
  voxelsCount: number;
  activeColor: string;
  secondaryColor: string;
  onUpdateToolSettings: (updates: Partial<ToolSettings>) => void;
  onSwapColors?: () => void;
  onClearScene?: () => void;
  onOpenStageSheet?: () => void;
  onClose?: () => void;
}

export const VoxelToolSetupPanel: React.FC<VoxelToolSetupPanelProps> = ({
  tool,
  toolSettings,
  gridSize,
  voxelsCount,
  activeColor,
  secondaryColor,
  onUpdateToolSettings,
  onSwapColors,
  onClearScene,
  onOpenStageSheet,
  onClose
}) => {
  const [confirmClear, setConfirmClear] = useState(false);

  const brushSize = toolSettings.voxelBrushSize ?? 1;
  const sliceY = Math.min(gridSize - 1, Math.max(0, toolSettings.voxelSliceY ?? 0));
  const paintScope = toolSettings.voxelPaintScope ?? 'single';
  const boxAction = toolSettings.voxelBoxAction ?? 'fill';
  const boxHollow = Boolean(toolSettings.voxelBoxHollow);
  const pickerAutoSwitch = toolSettings.voxelPickerAutoSwitch !== false;
  const showGrid = toolSettings.voxelShowGrid !== false;
  const autoRotate = Boolean(toolSettings.voxelAutoRotate);

  const showBrushSize = tool === 'add' || tool === 'erase' || (tool === 'paint' && paintScope === 'single');
  const showSymmetry = tool === 'add' || tool === 'erase' || tool === 'paint' || tool === 'box';

  return (
    <div className="space-y-4 text-xs">
      {/* Tool Header Summary */}
      <div className="flex items-center justify-between gap-3 p-3 rounded-2xl bg-slate-950/75 border border-slate-800">
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-10 h-10 rounded-xl bg-sky-500/15 border border-sky-500/30 flex items-center justify-center shrink-0 text-sky-400">
            {tool === 'add' && <Plus className="w-5 h-5" />}
            {tool === 'paint' && <Paintbrush className="w-5 h-5" />}
            {tool === 'box' && <Box className="w-5 h-5" />}
            {tool === 'erase' && <Trash2 className="w-5 h-5 text-rose-400" />}
            {tool === 'picker' && <Pipette className="w-5 h-5 text-amber-400" />}
            {tool === 'camera' && <Camera className="w-5 h-5 text-indigo-400" />}
          </div>
          <div className="min-w-0">
            <div className="font-semibold text-white capitalize truncate">
              {tool === 'camera' ? 'Orbit & View' : `${tool} Tool`}
            </div>
            <div className="text-[11px] text-slate-400 truncate">
              {tool === 'add' && 'Tap voxel face or grid to build'}
              {tool === 'paint' && 'Tap voxels to recolor surface'}
              {tool === 'box' && 'Tap two corners to fill or carve box'}
              {tool === 'erase' && 'Tap voxels to remove blocks'}
              {tool === 'picker' && 'Tap any voxel to sample its color'}
              {tool === 'camera' && 'Drag safely to inspect without editing'}
            </div>
          </div>
        </div>

        {tool !== 'erase' && tool !== 'camera' && (
          <button
            onClick={onSwapColors}
            title="Swap Primary & Secondary Color"
            className="min-h-[40px] px-2.5 rounded-xl bg-slate-800 hover:bg-slate-700 border border-slate-700 flex items-center gap-1.5 shrink-0 active:scale-95 transition-transform"
          >
            <span className="w-4 h-4 rounded border border-white/80" style={{ backgroundColor: activeColor }} />
            <ArrowLeftRight className="w-3 h-3 text-slate-400" />
            <span className="w-3.5 h-3.5 rounded border border-slate-500" style={{ backgroundColor: secondaryColor }} />
          </button>
        )}
      </div>

      {/* Voxel Brush Size (Add / Erase / Single Paint) */}
      {showBrushSize && (
        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium">Voxel Brush Cluster</span>
            <span className="font-mono tabular-nums text-sky-400 font-semibold">
              {brushSize}×{brushSize}×{brushSize}
            </span>
          </div>
          <div className="grid grid-cols-3 gap-2">
            {[
              { size: 1, label: '1×1 Single' },
              { size: 2, label: '2×2 Block' },
              { size: 3, label: '3×3 Mass' }
            ].map(opt => (
              <button
                key={opt.size}
                onClick={() => onUpdateToolSettings({ voxelBrushSize: opt.size })}
                className={`min-h-[42px] rounded-xl font-medium transition-all active:scale-95 ${
                  brushSize === opt.size
                    ? 'bg-sky-500 text-white font-semibold shadow-sm'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/60'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Paint Scope */}
      {tool === 'paint' && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <span className="text-slate-300 font-medium block">Paint Target Mode</span>
          <div className="grid grid-cols-3 gap-1.5">
            {([
              { id: 'single', label: 'Brush' },
              { id: 'connected', label: 'Connected' },
              { id: 'color', label: 'Same Color' }
            ] as const).map(opt => (
              <button
                key={opt.id}
                onClick={() => onUpdateToolSettings({ voxelPaintScope: opt.id })}
                className={`min-h-[42px] px-2 rounded-xl font-medium transition-all active:scale-95 ${
                  paintScope === opt.id
                    ? 'bg-emerald-500 text-slate-950 font-bold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/60'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* 3D Box Tool Settings */}
      {tool === 'box' && (
        <div className="space-y-3">
          <div className="space-y-2">
            <span className="text-slate-300 font-medium block">Box Operation</span>
            <div className="grid grid-cols-2 gap-2">
              <button
                onClick={() => onUpdateToolSettings({ voxelBoxAction: 'fill' })}
                className={`min-h-[42px] rounded-xl font-medium transition-all active:scale-95 ${
                  boxAction === 'fill'
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/60'
                }`}
              >
                Fill Voxels
              </button>
              <button
                onClick={() => onUpdateToolSettings({ voxelBoxAction: 'erase' })}
                className={`min-h-[42px] rounded-xl font-medium transition-all active:scale-95 ${
                  boxAction === 'erase'
                    ? 'bg-rose-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/60'
                }`}
              >
                Carve Box
              </button>
            </div>
          </div>

          <div className="space-y-2 pt-2 border-t border-slate-800">
            <span className="text-slate-300 font-medium block">Box Volume</span>
            <div className="grid grid-cols-2 gap-2">
              <button
                onClick={() => onUpdateToolSettings({ voxelBoxHollow: false })}
                className={`min-h-[42px] rounded-xl font-medium transition-all active:scale-95 ${
                  !boxHollow
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/60'
                }`}
              >
                Solid Block
              </button>
              <button
                onClick={() => onUpdateToolSettings({ voxelBoxHollow: true })}
                className={`min-h-[42px] rounded-xl font-medium transition-all active:scale-95 ${
                  boxHollow
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/60'
                }`}
              >
                Hollow Shell
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Eyedropper Settings */}
      {tool === 'picker' && (
        <div className="space-y-3">
          <div className="flex items-center justify-between p-3 rounded-2xl bg-slate-950/75 border border-slate-800">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl border-2 border-white shadow" style={{ backgroundColor: activeColor }} />
              <div>
                <div className="text-[11px] text-slate-400">Active Primary Color</div>
                <div className="font-mono text-sm font-bold text-white uppercase">{activeColor}</div>
              </div>
            </div>
          </div>

          <div className="space-y-2 pt-2 border-t border-slate-800">
            <span className="text-slate-300 font-medium block">After Sampling Color</span>
            <div className="grid grid-cols-2 gap-2">
              <button
                onClick={() => onUpdateToolSettings({ voxelPickerAutoSwitch: true })}
                className={`min-h-[42px] rounded-xl font-medium transition-all active:scale-95 ${
                  pickerAutoSwitch
                    ? 'bg-amber-500 text-slate-950 font-bold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/60'
                }`}
              >
                Return to Add
              </button>
              <button
                onClick={() => onUpdateToolSettings({ voxelPickerAutoSwitch: false })}
                className={`min-h-[42px] rounded-xl font-medium transition-all active:scale-95 ${
                  !pickerAutoSwitch
                    ? 'bg-amber-500 text-slate-950 font-bold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/60'
                }`}
              >
                Stay on Picker
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Mirror Symmetry Axes (X / Y / Z) */}
      {showSymmetry && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium flex items-center gap-1.5">
              <Compass className="w-4 h-4 text-sky-400" />
              <span>3D Mirror Symmetry</span>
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
                className="text-[11px] text-slate-400 hover:text-white font-medium"
              >
                Reset
              </button>
            )}
          </div>
          <div className="grid grid-cols-3 gap-2">
            <button
              onClick={() => onUpdateToolSettings({ voxelSymmetryX: !toolSettings.voxelSymmetryX })}
              className={`min-h-[42px] rounded-xl font-mono font-semibold transition-all active:scale-95 border ${
                toolSettings.voxelSymmetryX
                  ? 'bg-rose-500/20 border-rose-500/60 text-rose-300'
                  : 'bg-slate-800/80 border-slate-700/60 text-slate-300 hover:bg-slate-700'
              }`}
            >
              X Mirror
            </button>
            <button
              onClick={() => onUpdateToolSettings({ voxelSymmetryY: !toolSettings.voxelSymmetryY })}
              className={`min-h-[42px] rounded-xl font-mono font-semibold transition-all active:scale-95 border ${
                toolSettings.voxelSymmetryY
                  ? 'bg-emerald-500/20 border-emerald-500/60 text-emerald-300'
                  : 'bg-slate-800/80 border-slate-700/60 text-slate-300 hover:bg-slate-700'
              }`}
            >
              Y Mirror
            </button>
            <button
              onClick={() => onUpdateToolSettings({ voxelSymmetryZ: !toolSettings.voxelSymmetryZ })}
              className={`min-h-[42px] rounded-xl font-mono font-semibold transition-all active:scale-95 border ${
                toolSettings.voxelSymmetryZ
                  ? 'bg-sky-500/20 border-sky-500/60 text-sky-300'
                  : 'bg-slate-800/80 border-slate-700/60 text-slate-300 hover:bg-slate-700'
              }`}
            >
              Z Mirror
            </button>
          </div>
        </div>
      )}

      {/* Build Floor Elevation Y (Add / Box) */}
      {(tool === 'add' || tool === 'box') && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium flex items-center gap-1.5">
              <Layers className="w-4 h-4 text-indigo-400" />
              <span>Build Floor Height</span>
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
              aria-label="Lower Floor"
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
              aria-label="Raise Floor"
              className="w-11 h-11 rounded-xl bg-slate-800 hover:bg-slate-700 disabled:opacity-35 text-white flex items-center justify-center shrink-0 active:scale-95"
            >
              <Plus className="w-4 h-4" />
            </button>
          </div>
        </div>
      )}

      {/* Orbit / Camera Tool Setup */}
      {tool === 'camera' && (
        <div className="space-y-3">
          <div className="grid grid-cols-2 gap-2">
            <button
              onClick={() => onUpdateToolSettings({ voxelShowGrid: !showGrid })}
              className={`min-h-[42px] px-3 rounded-xl border flex items-center justify-center gap-2 font-medium ${
                showGrid
                  ? 'bg-sky-500/15 border-sky-500/50 text-sky-300'
                  : 'bg-slate-800/80 border-slate-700 text-slate-300'
              }`}
            >
              <Grid3X3 className="w-4 h-4" />
              <span>Floor Grid</span>
            </button>

            <button
              onClick={() => onUpdateToolSettings({ voxelAutoRotate: !autoRotate })}
              className={`min-h-[42px] px-3 rounded-xl border flex items-center justify-center gap-2 font-medium ${
                autoRotate
                  ? 'bg-indigo-500/20 border-indigo-500/60 text-indigo-300'
                  : 'bg-slate-800/80 border-slate-700 text-slate-300'
              }`}
            >
              <RotateCw className="w-4 h-4" />
              <span>Turntable</span>
            </button>
          </div>

          <p className="text-[11px] text-slate-400 leading-relaxed bg-slate-950/60 p-3 rounded-xl border border-slate-800">
            1-finger drag orbits smoothly around the model. 2-finger pinch zooms and pans at any time, even while building.
          </p>
        </div>
      )}

      {/* Safe Clear Scene (on Erase setup) */}
      {tool === 'erase' && onClearScene && voxelsCount > 0 && (
        <div className="pt-2 border-t border-slate-800">
          {!confirmClear ? (
            <button
              onClick={() => setConfirmClear(true)}
              className="w-full min-h-[42px] rounded-xl bg-rose-950/50 hover:bg-rose-950/80 border border-rose-800/50 text-rose-300 font-medium flex items-center justify-center gap-2"
            >
              <Trash2 className="w-4 h-4" />
              <span>Clear All Voxels ({voxelsCount})</span>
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
                  onClearScene();
                  setConfirmClear(false);
                  onClose?.();
                }}
                className="min-h-[42px] rounded-xl bg-rose-600 hover:bg-rose-500 text-white font-semibold"
              >
                Confirm Clear
              </button>
            </div>
          )}
        </div>
      )}

      {/* Shortcut to full 3D Stage & Transform sheet */}
      {onOpenStageSheet && (
        <div className="pt-2 border-t border-slate-800">
          <button
            onClick={() => {
              onClose?.();
              onOpenStageSheet();
            }}
            className="w-full min-h-[42px] rounded-xl bg-slate-800 hover:bg-slate-700 border border-slate-700 text-slate-200 font-medium flex items-center justify-center gap-2"
          >
            <Grid3X3 className="w-4 h-4 text-sky-400" />
            <span>Stage, Grid & 2D Extrude</span>
          </button>
        </div>
      )}
    </div>
  );
};
