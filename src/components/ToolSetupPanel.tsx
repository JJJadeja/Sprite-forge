import React from 'react';
import {
  BrushOverlayMode,
  BrushShape,
  DitherType,
  MirrorAxis,
  SelectionArea,
  SymmetryMode,
  ToolSettings,
  ToolType
} from '../types/sprite';
import { BRUSH_SHAPES, DEFAULT_CUSTOM_BRUSHES } from '../utils/brushShapes';
import { BrushShapeIcon } from './BrushShapeIcon';
import {
  ArrowLeftRight,
  Bookmark,
  ClipboardPaste,
  Compass,
  Copy,
  Layers,
  Magnet,
  Paintbrush,
  RotateCw,
  Scan,
  Scissors,
  Trash2,
  Waves,
  Gauge
} from 'lucide-react';

interface ToolSetupPanelProps {
  tool: ToolType;
  toolSettings: ToolSettings;
  onUpdateToolSettings: (updates: Partial<ToolSettings>) => void;
  activeColor: string;
  secondaryColor: string;
  onSwapColors?: () => void;
  isTransparencyLocked?: boolean;
  onToggleLockTransparency?: () => void;
  onOpenBrushLibrary?: () => void;
  onOpenPresetsModal?: () => void;
  selection?: SelectionArea | null;
  hasClipboard?: boolean;
  isLayerLocked?: boolean;
  onCut?: () => void;
  onCopy?: () => void;
  onPaste?: () => void;
  onDelete?: () => void;
  onSelectAll?: () => void;
  onDeselect?: () => void;
  onClose?: () => void;
}

const OVERLAY_MODES: { id: BrushOverlayMode; label: string; hint: string }[] = [
  { id: 'normal', label: 'Normal', hint: 'Standard pixel stroke' },
  { id: 'alpha-lock', label: 'Alpha', hint: 'Paint inside existing pixels only' },
  { id: 'overlay', label: 'Overlay', hint: 'Boost highlights & contrast' },
  { id: 'multiply', label: 'Shadow', hint: 'Darken / multiply tones' },
  { id: 'screen', label: 'Glow', hint: 'Lighten / screen highlights' }
];

export const ToolSetupPanel: React.FC<ToolSetupPanelProps> = ({
  tool,
  toolSettings,
  onUpdateToolSettings,
  activeColor,
  secondaryColor,
  onSwapColors,
  isTransparencyLocked,
  onToggleLockTransparency,
  onOpenBrushLibrary,
  onOpenPresetsModal,
  selection,
  hasClipboard,
  isLayerLocked,
  onCut,
  onCopy,
  onPaste,
  onDelete,
  onSelectAll,
  onDeselect,
  onClose
}) => {
  const isBrushLike = tool === 'pencil' || tool === 'eraser' || tool === 'mirror' || tool === 'dither';
  const isShape = tool === 'line' || tool === 'rect' || tool === 'circle';
  const hardnessPct = Math.round((toolSettings.brushHardness ?? 1.0) * 100);
  const opacityPct = Math.round((toolSettings.opacity ?? 1.0) * 100);
  const overlayMode: BrushOverlayMode = toolSettings.brushOverlayMode || 'normal';

  const previewBlurPx = Math.max(0, Math.round(((100 - hardnessPct) / 100) * 6));
  const previewDotSize = Math.min(34, Math.max(6, toolSettings.brushSize * 2.2));

  return (
    <div className="space-y-4 text-xs">
      {/* Live Stroke Preview (for Pencil / Eraser / Mirror / Dither) */}
      {isBrushLike && (
        <div className="flex items-center justify-between gap-3 p-3 rounded-2xl bg-slate-950/75 border border-slate-800/80">
          <div className="flex items-center gap-3">
            <div className="w-12 h-12 rounded-xl checker-bg border border-slate-700/80 flex items-center justify-center overflow-hidden shrink-0">
              <div
                className="transition-all duration-150"
                style={{
                  width: `${previewDotSize}px`,
                  height: `${previewDotSize}px`,
                  borderRadius:
                    toolSettings.brushShape === 'circle'
                      ? '9999px'
                      : toolSettings.brushShape === 'diamond'
                      ? '4px'
                      : '3px',
                  transform: toolSettings.brushShape === 'diamond' ? 'rotate(45deg) scale(0.8)' : undefined,
                  backgroundColor: tool === 'eraser' ? '#f87171' : activeColor,
                  opacity: toolSettings.opacity ?? 1,
                  filter: previewBlurPx > 0 ? `blur(${previewBlurPx * 0.45}px)` : undefined
                }}
              />
            </div>
            <div>
              <div className="text-slate-200 font-semibold capitalize flex items-center gap-1.5">
                <span>{tool} Preview</span>
                <span className="text-[11px] font-mono tabular-nums text-sky-400">
                  {toolSettings.brushSize}px
                </span>
              </div>
              <div className="text-[11px] text-slate-400 font-mono tabular-nums mt-0.5">
                Hardness {hardnessPct}% · Opacity {opacityPct}%
              </div>
            </div>
          </div>

          {tool !== 'eraser' && (
            <button
              onClick={onSwapColors}
              title="Swap Primary / Secondary Color"
              className="p-2 rounded-xl bg-slate-800/90 hover:bg-slate-700 border border-slate-700 text-slate-200 flex items-center gap-1.5 shrink-0"
            >
              <span className="w-4 h-4 rounded border border-white/70" style={{ backgroundColor: activeColor }} />
              <ArrowLeftRight className="w-3 h-3 text-slate-400" />
              <span className="w-3.5 h-3.5 rounded border border-slate-500" style={{ backgroundColor: secondaryColor }} />
            </button>
          )}
        </div>
      )}

      {/* Size Slider & Quick Steps (Brush-like & Shape stroke) */}
      {(isBrushLike || isShape) && (
        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium">
              {isShape ? 'Stroke Width' : 'Size'}
            </span>
            <span className="font-mono tabular-nums font-semibold text-sky-400">
              {toolSettings.brushSize}px
            </span>
          </div>
          <input
            type="range"
            min="1"
            max={isShape ? 8 : 16}
            step="1"
            value={toolSettings.brushSize}
            onChange={e => onUpdateToolSettings({ brushSize: parseInt(e.target.value, 10) })}
            className="w-full accent-sky-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
          />
          <div className="grid grid-cols-6 gap-1.5">
            {(isShape ? [1, 2, 3, 4, 6, 8] : [1, 2, 4, 6, 8, 12]).map(sz => (
              <button
                key={sz}
                onClick={() => onUpdateToolSettings({ brushSize: sz })}
                className={`min-h-[36px] rounded-xl font-mono tabular-nums font-semibold transition-colors ${
                  toolSettings.brushSize === sz
                    ? 'bg-sky-500 text-white'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
                }`}
              >
                {sz}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Hardness Slider (Pencil / Eraser / Mirror) */}
      {(tool === 'pencil' || tool === 'eraser' || tool === 'mirror') && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium">Hardness</span>
            <span className="font-mono tabular-nums font-semibold text-sky-400">
              {hardnessPct}% {hardnessPct === 100 ? '(Pixel)' : '(Soft)'}
            </span>
          </div>
          <input
            type="range"
            min="0.1"
            max="1"
            step="0.05"
            value={toolSettings.brushHardness ?? 1.0}
            onChange={e => onUpdateToolSettings({ brushHardness: parseFloat(e.target.value) })}
            className="w-full accent-sky-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
          />
        </div>
      )}

      {/* Opacity Slider (Brush, Shape, Bucket) */}
      {(isBrushLike || isShape || tool === 'bucket') && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium">
              {tool === 'eraser' ? 'Erase Strength' : 'Opacity'}
            </span>
            <span className="font-mono tabular-nums font-semibold text-sky-400">
              {opacityPct}%
            </span>
          </div>
          <input
            type="range"
            min="0.1"
            max="1"
            step="0.05"
            value={toolSettings.opacity ?? 1.0}
            onChange={e => onUpdateToolSettings({ opacity: parseFloat(e.target.value) })}
            className="w-full accent-sky-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
          />
        </div>
      )}

      {/* Stroke Overlay / Blend Mode (Pencil, Mirror, Dither, Shapes, Bucket) */}
      {tool !== 'eraser' && tool !== 'picker' && tool !== 'select' && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium">Overlay & Blend</span>
            {onToggleLockTransparency && (
              <button
                onClick={onToggleLockTransparency}
                className={`text-[11px] font-medium px-2 py-0.5 rounded-lg border transition-colors ${
                  isTransparencyLocked
                    ? 'bg-amber-500/20 border-amber-500/40 text-amber-300'
                    : 'bg-slate-800 border-slate-700 text-slate-400 hover:text-white'
                }`}
              >
                Layer Alpha {isTransparencyLocked ? 'Locked' : 'Unlocked'}
              </button>
            )}
          </div>
          <div className="grid grid-cols-5 gap-1">
            {OVERLAY_MODES.map(mode => (
              <button
                key={mode.id}
                onClick={() => onUpdateToolSettings({ brushOverlayMode: mode.id })}
                title={mode.hint}
                className={`min-h-[38px] px-1 rounded-xl text-[11px] font-medium transition-colors ${
                  overlayMode === mode.id
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
                }`}
              >
                {mode.label}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Shape Fill vs Outline (Rect & Circle) */}
      {(tool === 'rect' || tool === 'circle') && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <span className="text-slate-300 font-medium block">Shape Style</span>
          <div className="grid grid-cols-2 gap-1.5">
            <button
              onClick={() => onUpdateToolSettings({ shapeFilled: false })}
              className={`min-h-[38px] rounded-xl font-medium transition-colors ${
                !toolSettings.shapeFilled
                  ? 'bg-sky-500 text-white font-semibold'
                  : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
              }`}
            >
              Outline Only
            </button>
            <button
              onClick={() => onUpdateToolSettings({ shapeFilled: true })}
              className={`min-h-[38px] rounded-xl font-medium transition-colors ${
                toolSettings.shapeFilled
                  ? 'bg-sky-500 text-white font-semibold'
                  : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
              }`}
            >
              Solid Fill
            </button>
          </div>
        </div>
      )}

      {/* Shape & Select Grid Snapping */}
      {(isShape || tool === 'select') && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium flex items-center gap-1.5">
              <Magnet className="w-4 h-4 text-emerald-400" />
              <span>Snap to Grid</span>
            </span>
            <button
              onClick={() => {
                const nextSnap = !toolSettings.snapToGrid;
                onUpdateToolSettings({
                  snapToGrid: nextSnap,
                  ...(nextSnap && (!toolSettings.gridSpacing || toolSettings.gridSpacing <= 1)
                    ? { gridSpacing: 8, gridVisible: true }
                    : {}),
                  ...(nextSnap && !toolSettings.gridVisible ? { gridVisible: true } : {})
                });
              }}
              className={`px-3 py-1.5 rounded-xl font-mono text-[11px] font-semibold ${
                toolSettings.snapToGrid
                  ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40'
                  : 'bg-slate-800 text-slate-400'
              }`}
            >
              {toolSettings.snapToGrid ? `ON (${toolSettings.gridSpacing || 8}px)` : 'OFF'}
            </button>
          </div>

          {toolSettings.snapToGrid && (
            <div className="grid grid-cols-5 gap-1">
              {[2, 4, 8, 16, 32].map(sp => (
                <button
                  key={sp}
                  onClick={() => onUpdateToolSettings({ gridSpacing: sp, gridVisible: true })}
                  className={`min-h-[34px] rounded-lg font-mono text-[11px] font-semibold ${
                    (toolSettings.gridSpacing ?? 8) === sp
                      ? 'bg-emerald-500 text-slate-950 font-bold'
                      : 'bg-slate-800 text-slate-300 hover:bg-slate-700'
                  }`}
                >
                  {sp}px
                </button>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Bucket Specific Options */}
      {tool === 'bucket' && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <span className="text-slate-300 font-medium block">Fill Scope</span>
          <div className="grid grid-cols-2 gap-1.5">
            <button
              onClick={() => onUpdateToolSettings({ fillContiguous: true })}
              className={`min-h-[40px] rounded-xl font-medium transition-colors ${
                toolSettings.fillContiguous !== false
                  ? 'bg-sky-500 text-white font-semibold'
                  : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
              }`}
            >
              Contiguous Region
            </button>
            <button
              onClick={() => onUpdateToolSettings({ fillContiguous: false })}
              className={`min-h-[40px] rounded-xl font-medium transition-colors ${
                toolSettings.fillContiguous === false
                  ? 'bg-sky-500 text-white font-semibold'
                  : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
              }`}
            >
              Replace Color (All)
            </button>
          </div>
        </div>
      )}

      {/* Eyedropper Specific Options */}
      {tool === 'picker' && (
        <div className="space-y-3">
          <div className="flex items-center justify-between gap-3 p-3 rounded-2xl bg-slate-950/75 border border-slate-800">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl border-2 border-white shadow" style={{ backgroundColor: activeColor }} />
              <div>
                <div className="text-[11px] text-slate-400">Sampled Primary</div>
                <div className="font-mono text-sm font-bold text-white uppercase">{activeColor}</div>
              </div>
            </div>
            {onSwapColors && (
              <button
                onClick={onSwapColors}
                className="min-h-[38px] px-3 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-200 flex items-center gap-1.5"
              >
                <ArrowLeftRight className="w-3.5 h-3.5 text-sky-400" />
                <span>Swap</span>
              </button>
            )}
          </div>

          <div className="space-y-2 pt-2 border-t border-slate-800">
            <span className="text-slate-300 font-medium flex items-center gap-1.5">
              <Layers className="w-4 h-4 text-sky-400" />
              <span>Sample Source</span>
            </span>
            <div className="grid grid-cols-2 gap-1.5">
              <button
                onClick={() => onUpdateToolSettings({ pickerSampleAllLayers: true })}
                className={`min-h-[40px] rounded-xl font-medium ${
                  toolSettings.pickerSampleAllLayers !== false
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
                }`}
              >
                All Layers
              </button>
              <button
                onClick={() => onUpdateToolSettings({ pickerSampleAllLayers: false })}
                className={`min-h-[40px] rounded-xl font-medium ${
                  toolSettings.pickerSampleAllLayers === false
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
                }`}
              >
                Active Layer Only
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Marquee Selection Operations */}
      {tool === 'select' && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium">Selection Actions</span>
            <span className="font-mono tabular-nums text-[11px] text-sky-400">
              {selection
                ? `${Math.abs(selection.endX - selection.startX) + 1}×${Math.abs(selection.endY - selection.startY) + 1}px`
                : 'Drag on canvas'}
            </span>
          </div>
          <div className="grid grid-cols-3 gap-1.5">
            <button
              onClick={() => {
                onCut?.();
                onClose?.();
              }}
              disabled={!selection || isLayerLocked}
              className="min-h-[40px] px-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-200 disabled:opacity-35 flex items-center justify-center gap-1.5 font-medium"
            >
              <Scissors className="w-3.5 h-3.5 text-sky-400" />
              <span>Cut</span>
            </button>
            <button
              onClick={() => {
                onCopy?.();
                onClose?.();
              }}
              disabled={!selection}
              className="min-h-[40px] px-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-200 disabled:opacity-35 flex items-center justify-center gap-1.5 font-medium"
            >
              <Copy className="w-3.5 h-3.5 text-sky-400" />
              <span>Copy</span>
            </button>
            <button
              onClick={() => {
                onPaste?.();
                onClose?.();
              }}
              disabled={!hasClipboard || isLayerLocked}
              className="min-h-[40px] px-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-emerald-300 disabled:opacity-35 flex items-center justify-center gap-1.5 font-medium"
            >
              <ClipboardPaste className="w-3.5 h-3.5" />
              <span>Paste</span>
            </button>
            <button
              onClick={() => {
                onSelectAll?.();
                onClose?.();
              }}
              className="min-h-[40px] px-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-200 flex items-center justify-center gap-1.5 font-medium"
            >
              <Scan className="w-3.5 h-3.5" />
              <span>Select All</span>
            </button>
            <button
              onClick={() => {
                onDeselect?.();
                onClose?.();
              }}
              disabled={!selection}
              className="min-h-[40px] px-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-300 disabled:opacity-35 font-medium"
            >
              Clear
            </button>
            <button
              onClick={() => {
                onDelete?.();
                onClose?.();
              }}
              disabled={!selection || isLayerLocked}
              className="min-h-[40px] px-2 rounded-xl bg-rose-950/60 hover:bg-rose-900/70 text-rose-300 disabled:opacity-35 flex items-center justify-center gap-1.5 font-medium"
            >
              <Trash2 className="w-3.5 h-3.5" />
              <span>Delete</span>
            </button>
          </div>
        </div>
      )}

      {/* Brush Shape Selector (Brush-like tools) */}
      {isBrushLike && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium">Brush Tip Shape</span>
            {onOpenBrushLibrary && (
              <button
                onClick={onOpenBrushLibrary}
                className="text-[11px] text-purple-300 hover:text-purple-200 font-medium flex items-center gap-1"
              >
                <Paintbrush className="w-3.5 h-3.5" />
                <span>Custom Stamps</span>
              </button>
            )}
          </div>
          <div className="grid grid-cols-4 gap-1.5">
            {BRUSH_SHAPES.map(shp => (
              <button
                key={shp.id}
                onClick={() => {
                  if (shp.id === 'custom' && !toolSettings.customBrushPattern && DEFAULT_CUSTOM_BRUSHES[0]) {
                    onUpdateToolSettings({
                      brushShape: 'custom',
                      customBrushPattern: DEFAULT_CUSTOM_BRUSHES[0]
                    });
                  } else {
                    onUpdateToolSettings({ brushShape: shp.id as BrushShape });
                  }
                }}
                className={`min-h-[42px] px-2 rounded-xl flex flex-col items-center justify-center gap-1 text-[10px] font-medium transition-colors ${
                  toolSettings.brushShape === shp.id
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
                }`}
              >
                <BrushShapeIcon shape={shp.id} className="w-4 h-4" />
                <span className="truncate max-w-full">{shp.shortLabel}</span>
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Dither Matrix */}
      {tool === 'dither' && (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <span className="text-slate-300 font-medium block">Dither Pattern</span>
          <div className="grid grid-cols-2 gap-1.5">
            {([
              { id: 'checker', label: 'Checker (50%)' },
              { id: 'light', label: 'Light (25%)' },
              { id: 'dense', label: 'Dense (75%)' },
              { id: 'bayer', label: 'Bayer 4×4' }
            ] as { id: DitherType; label: string }[]).map(pat => (
              <button
                key={pat.id}
                onClick={() => onUpdateToolSettings({ ditherPattern: pat.id })}
                className={`min-h-[38px] rounded-xl font-medium ${
                  toolSettings.ditherPattern === pat.id
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
                }`}
              >
                {pat.label}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Mirror Axis or Symmetry */}
      {tool === 'mirror' ? (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <span className="text-slate-300 font-medium block">Mirror Reflection Axis</span>
          <div className="grid grid-cols-3 gap-1.5">
            {([
              { id: 'horizontal', label: 'Horizontal' },
              { id: 'vertical', label: 'Vertical' },
              { id: 'both', label: '4-Way' }
            ] as { id: MirrorAxis; label: string }[]).map(ax => (
              <button
                key={ax.id}
                onClick={() => onUpdateToolSettings({ mirrorAxis: ax.id })}
                className={`min-h-[38px] rounded-xl font-medium ${
                  toolSettings.mirrorAxis === ax.id
                    ? 'bg-amber-500 text-slate-950 font-bold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
                }`}
              >
                {ax.label}
              </button>
            ))}
          </div>
        </div>
      ) : (isBrushLike || isShape) ? (
        <div className="space-y-2 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium flex items-center gap-1.5">
              <Compass className="w-4 h-4 text-sky-400" />
              <span>Symmetry</span>
            </span>
            <span className="font-mono text-amber-400 capitalize">{toolSettings.symmetry}</span>
          </div>
          <div className="grid grid-cols-5 gap-1">
            {(['none', 'horizontal', 'vertical', 'quad', 'radial'] as SymmetryMode[]).map(sym => (
              <button
                key={sym}
                onClick={() => onUpdateToolSettings({ symmetry: sym })}
                className={`min-h-[36px] rounded-xl text-[11px] font-medium capitalize ${
                  toolSettings.symmetry === sym
                    ? 'bg-amber-500 text-slate-950 font-bold'
                    : 'bg-slate-800/80 hover:bg-slate-700 text-slate-300'
                }`}
              >
                {sym === 'none' ? 'Off' : sym.slice(0, 5)}
              </button>
            ))}
          </div>
          {toolSettings.symmetry !== 'none' && (
            <div className="pt-1 space-y-1">
              <div className="flex justify-between text-[11px] text-slate-400">
                <span className="flex items-center gap-1">
                  <RotateCw className="w-3 h-3" />
                  <span>Guide Angle</span>
                </span>
                <span className="font-mono tabular-nums text-sky-400">{toolSettings.symmetryAngle || 0}°</span>
              </div>
              <input
                type="range"
                min="0"
                max="360"
                step="5"
                value={toolSettings.symmetryAngle || 0}
                onChange={e => onUpdateToolSettings({ symmetryAngle: parseInt(e.target.value, 10) })}
                className="w-full accent-sky-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
              />
            </div>
          )}
        </div>
      ) : null}

      {/* Stabilization, Pressure & Presets (Brush-like tools) */}
      {isBrushLike && (
        <div className="space-y-3 pt-2 border-t border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium flex items-center gap-1.5">
              <Waves className="w-4 h-4 text-emerald-400" />
              <span>Stroke Stabilizer</span>
            </span>
            <button
              onClick={() => onUpdateToolSettings({ stabilization: !toolSettings.stabilization })}
              className={`px-3 py-1.5 rounded-xl font-mono text-[11px] font-semibold ${
                toolSettings.stabilization
                  ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40'
                  : 'bg-slate-800 text-slate-400'
              }`}
            >
              {toolSettings.stabilization ? `ON (${toolSettings.stabilizationWeight || 6})` : 'OFF'}
            </button>
          </div>

          {toolSettings.stabilization && (
            <input
              type="range"
              min="1"
              max="20"
              step="1"
              value={toolSettings.stabilizationWeight || 6}
              onChange={e => onUpdateToolSettings({ stabilizationWeight: Number(e.target.value) })}
              className="w-full accent-emerald-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
            />
          )}

          <div className="flex items-center justify-between">
            <span className="text-slate-300 font-medium flex items-center gap-1.5">
              <Gauge className="w-4 h-4 text-sky-400" />
              <span>Stylus Pressure</span>
            </span>
            <button
              onClick={() => onUpdateToolSettings({ pressureSensitivity: !toolSettings.pressureSensitivity })}
              className={`px-3 py-1.5 rounded-xl font-mono text-[11px] font-semibold ${
                toolSettings.pressureSensitivity
                  ? 'bg-sky-500/20 text-sky-300 border border-sky-500/40'
                  : 'bg-slate-800 text-slate-400'
              }`}
            >
              {toolSettings.pressureSensitivity ? 'ON' : 'OFF'}
            </button>
          </div>

          {onOpenPresetsModal && (
            <button
              onClick={onOpenPresetsModal}
              className="w-full min-h-[42px] rounded-xl bg-slate-800 hover:bg-slate-700 text-white font-medium flex items-center justify-center gap-2 border border-slate-700"
            >
              <Bookmark className="w-4 h-4 text-sky-400" />
              <span>Saved Tool Presets</span>
            </button>
          )}
        </div>
      )}
    </div>
  );
};
