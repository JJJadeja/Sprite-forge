import React, { useState } from 'react';
import {
  Pencil,
  Eraser,
  PaintBucket,
  Pipette,
  Minus,
  Square,
  Circle,
  Scan,
  Grid2X2,
  FlipHorizontal,
  Layers as LayersIcon,
  Film,
  SlidersHorizontal,
  X,
  Plus,
  Sparkles,
  ArrowLeftRight,
  Check,
  Box,
  Paintbrush,
  Camera,
  Trash2,
  Sliders
} from 'lucide-react';
import {
  ToolType,
  VoxelToolType,
  ToolSettings,
  SelectionArea
} from '../types/sprite';
import { PRESET_PALETTES } from '../utils/palettes';
import {
  sortColorsByHue,
  sortColorsBySaturation,
  sortColorsByBrightness,
  generateComplementaryPalette,
  getComplementaryColor
} from '../utils/colorUtils';
import { ToolPresetsModal } from './ToolPresetsModal';
import { BrushLibrary } from './BrushLibrary';
import { ToolSetupPanel } from './ToolSetupPanel';
import { VoxelToolSetupPanel } from './VoxelToolSetupPanel';
import { useToolHold } from '../hooks/useToolHold';

interface MobileStudioDockProps {
  mode: '2d' | '3d';
  activeTool: ToolType;
  onSelectTool: (tool: ToolType) => void;
  activeVoxelTool?: VoxelToolType;
  onSelectVoxelTool?: (tool: VoxelToolType) => void;
  onOpen3DStage?: () => void;
  onClearVoxels?: () => void;
  voxelGridSize?: number;
  voxelsCount?: number;
  activeColor: string;
  secondaryColor: string;
  onSelectColor: (color: string) => void;
  onSwapColors: () => void;
  palette: string[];
  onSelectPalettePreset: (colors: string[]) => void;
  onUpdatePalette?: (colors: string[]) => void;
  toolSettings: ToolSettings;
  onUpdateToolSettings: (updates: Partial<ToolSettings>) => void;
  layersCount: number;
  framesCount: number;
  onOpenLayers: () => void;
  onOpenTimeline: () => void;
  onOpenGridMenu?: () => void;
  selection?: SelectionArea | null;
  hasClipboard?: boolean;
  onCut?: () => void;
  onCopy?: () => void;
  onPaste?: () => void;
  onDelete?: () => void;
  onSelectAll?: () => void;
  onDeselect?: () => void;
  isLayerLocked?: boolean;
  isTransparencyLocked?: boolean;
  onToggleLockTransparency?: () => void;
  activeLayerPixels?: string[];
  canvasWidth?: number;
  canvasHeight?: number;
}

const TOOLS: { type: ToolType; icon: React.ReactNode; label: string }[] = [
  { type: 'pencil', icon: <Pencil className="w-[19px] h-[19px]" />, label: 'Pencil' },
  { type: 'eraser', icon: <Eraser className="w-[19px] h-[19px]" />, label: 'Eraser' },
  { type: 'bucket', icon: <PaintBucket className="w-[19px] h-[19px]" />, label: 'Fill' },
  { type: 'picker', icon: <Pipette className="w-[19px] h-[19px]" />, label: 'Pick' },
  { type: 'line', icon: <Minus className="w-[19px] h-[19px]" />, label: 'Line' },
  { type: 'rect', icon: <Square className="w-[19px] h-[19px]" />, label: 'Rect' },
  { type: 'circle', icon: <Circle className="w-[19px] h-[19px]" />, label: 'Circle' },
  { type: 'mirror', icon: <FlipHorizontal className="w-[19px] h-[19px]" />, label: 'Mirror' },
  { type: 'dither', icon: <Grid2X2 className="w-[19px] h-[19px]" />, label: 'Dither' },
  { type: 'select', icon: <Scan className="w-[19px] h-[19px]" />, label: 'Select' },
];

const VOXEL_TOOLS: { type: VoxelToolType; icon: React.ReactNode; label: string }[] = [
  { type: 'add', icon: <Plus className="w-[19px] h-[19px]" />, label: 'Add' },
  { type: 'paint', icon: <Paintbrush className="w-[19px] h-[19px]" />, label: 'Paint' },
  { type: 'box', icon: <Box className="w-[19px] h-[19px]" />, label: 'Box' },
  { type: 'erase', icon: <Trash2 className="w-[19px] h-[19px]" />, label: 'Erase' },
  { type: 'picker', icon: <Pipette className="w-[19px] h-[19px]" />, label: 'Pick' },
  { type: 'camera', icon: <Camera className="w-[19px] h-[19px]" />, label: 'Orbit' }
];

export const MobileStudioDock: React.FC<MobileStudioDockProps> = ({
  mode,
  activeTool,
  onSelectTool,
  activeVoxelTool = 'add',
  onSelectVoxelTool,
  onOpen3DStage,
  onClearVoxels,
  voxelGridSize = 24,
  voxelsCount = 0,
  activeColor,
  secondaryColor,
  onSelectColor,
  onSwapColors,
  palette,
  onSelectPalettePreset,
  onUpdatePalette,
  toolSettings,
  onUpdateToolSettings,
  layersCount,
  framesCount,
  onOpenLayers,
  onOpenTimeline,
  selection,
  hasClipboard,
  onCut,
  onCopy,
  onPaste,
  onDelete,
  onSelectAll,
  onDeselect,
  isLayerLocked,
  isTransparencyLocked,
  onToggleLockTransparency,
  activeLayerPixels,
  canvasWidth,
  canvasHeight
}) => {
  const [activeSheet, setActiveSheet] = useState<'none' | 'tune' | 'tune3d' | 'color'>('none');
  const [setupTool, setSetupTool] = useState<ToolType>(activeTool);
  const [setupVoxelTool, setSetupVoxelTool] = useState<VoxelToolType>(activeVoxelTool);
  const [isPresetsModalOpen, setIsPresetsModalOpen] = useState(false);
  const [isBrushLibraryOpen, setIsBrushLibraryOpen] = useState(false);
  const [activeSort, setActiveSort] = useState<'hue' | 'sat' | 'bri' | null>(null);

  const { getHandlers } = useToolHold<ToolType>(
    activeTool,
    onSelectTool,
    (heldTool) => {
      setSetupTool(heldTool);
      setActiveSheet('tune');
    },
    { holdDelayMs: 280, haptics: Boolean(toolSettings.haptics) }
  );

  const { getHandlers: getVoxelHandlers } = useToolHold<VoxelToolType>(
    activeVoxelTool,
    (tool) => onSelectVoxelTool?.(tool),
    (heldTool) => {
      setSetupVoxelTool(heldTool);
      setActiveSheet('tune3d');
    },
    { holdDelayMs: 280, haptics: Boolean(toolSettings.haptics) }
  );

  return (
    <>
      {/* Minimal Thumb-Zone Bottom Dock (Zero extra size/setting buttons cluttering canvas) */}
      <div className="shrink-0 z-30 bg-slate-900/98 border-t border-slate-800 backdrop-blur-md select-none">
        <div className="h-[58px] px-2 flex items-center gap-1.5">
          {mode === '2d' ? (
            <div className="flex-1 flex items-center gap-1 overflow-x-auto py-1">
              {TOOLS.map(tool => {
                const isActive = activeTool === tool.type;
                const holdHandlers = getHandlers(tool.type);
                return (
                  <button
                    key={tool.type}
                    {...holdHandlers}
                    aria-label={`${tool.label} (Hold for setup)`}
                    title={`${tool.label} · Hold or re-tap for setup`}
                    className={`relative min-w-[44px] h-[44px] px-2 rounded-xl flex flex-col items-center justify-center shrink-0 transition-all active:scale-95 touch-manipulation ${
                      isActive
                        ? 'bg-sky-500 text-white shadow-md shadow-sky-500/20'
                        : 'text-slate-400 hover:text-white hover:bg-slate-800/80'
                    }`}
                  >
                    {tool.icon}
                    <span className="text-[9px] font-medium mt-0.5 leading-none">{tool.label}</span>
                  </button>
                );
              })}
            </div>
          ) : (
            <div className="flex-1 flex items-center gap-1 overflow-x-auto py-1">
              {VOXEL_TOOLS.map(tool => {
                const isActive = activeVoxelTool === tool.type;
                const holdHandlers = getVoxelHandlers(tool.type);
                return (
                  <button
                    key={tool.type}
                    {...holdHandlers}
                    aria-label={`${tool.label} (Hold for setup)`}
                    title={`${tool.label} · Hold or re-tap for setup`}
                    className={`relative min-w-[44px] h-[44px] px-2 rounded-xl flex flex-col items-center justify-center shrink-0 transition-all active:scale-95 touch-manipulation ${
                      isActive
                        ? tool.type === 'erase'
                          ? 'bg-rose-500 text-white shadow-md shadow-rose-500/20'
                          : tool.type === 'camera'
                          ? 'bg-indigo-500 text-white shadow-md shadow-indigo-500/20'
                          : 'bg-sky-500 text-white shadow-md shadow-sky-500/20'
                        : 'text-slate-400 hover:text-white hover:bg-slate-800/80'
                    }`}
                  >
                    {tool.icon}
                    <span className="text-[9px] font-medium mt-0.5 leading-none">{tool.label}</span>
                  </button>
                );
              })}
            </div>
          )}

          {/* Fixed Studio Right Cluster: Color + Mode Actions */}
          <div className="flex items-center gap-1.5 pl-1.5 border-l border-slate-800 shrink-0">
            <button
              onClick={() => setActiveSheet(prev => (prev === 'color' ? 'none' : 'color'))}
              aria-label="Open Color & Palette"
              className="relative w-11 h-11 rounded-xl bg-slate-800/80 border border-slate-700 flex items-center justify-center active:scale-95 transition-transform"
            >
              <div
                className="w-4 h-4 rounded border border-slate-600 absolute bottom-1.5 right-1.5"
                style={{ backgroundColor: secondaryColor }}
              />
              <div
                className="w-5 h-5 rounded-md border-2 border-white shadow absolute top-1.5 left-1.5"
                style={{ backgroundColor: activeColor }}
              />
            </button>

            {mode === '2d' ? (
              <>
                <button
                  onClick={onOpenLayers}
                  aria-label="Open Layers"
                  className="relative min-w-[44px] h-11 px-2 rounded-xl bg-slate-800/80 hover:bg-slate-800 border border-slate-700/80 text-slate-300 flex flex-col items-center justify-center active:scale-95"
                >
                  <LayersIcon className="w-4 h-4 text-sky-400" />
                  <span className="text-[9px] font-mono tabular-nums text-slate-300 mt-0.5 leading-none">
                    {layersCount}
                  </span>
                </button>

                <button
                  onClick={onOpenTimeline}
                  aria-label="Open Frames Timeline"
                  className="relative min-w-[44px] h-11 px-2 rounded-xl bg-slate-800/80 hover:bg-slate-800 border border-slate-700/80 text-slate-300 flex flex-col items-center justify-center active:scale-95"
                >
                  <Film className="w-4 h-4 text-indigo-400" />
                  <span className="text-[9px] font-mono tabular-nums text-slate-300 mt-0.5 leading-none">
                    {framesCount}
                  </span>
                </button>
              </>
            ) : (
              onOpen3DStage && (
                <button
                  onClick={onOpen3DStage}
                  aria-label="3D Stage, Grid & Extrude"
                  className="relative min-w-[44px] h-11 px-2 rounded-xl bg-slate-800/80 hover:bg-slate-800 border border-slate-700/80 text-slate-300 flex flex-col items-center justify-center active:scale-95"
                >
                  <Sliders className="w-4 h-4 text-indigo-400" />
                  <span className="text-[9px] font-medium text-slate-300 mt-0.5 leading-none">Stage</span>
                </button>
              )
            )}
          </div>
        </div>
      </div>

      {/* Bottom Sheet: Tool Setup (Opened via Tap & Hold or Re-tap on any tool) */}
      {activeSheet === 'tune' && (
        <div
          className="fixed inset-0 z-50 bg-black/60 backdrop-blur-[2px] flex items-end justify-center select-none"
          onClick={() => setActiveSheet('none')}
        >
          <div
            onClick={e => e.stopPropagation()}
            className="w-full max-w-lg bg-slate-900 border-t border-slate-800 rounded-t-3xl shadow-2xl flex flex-col max-h-[82vh] animate-scale-fade"
          >
            <div className="w-10 h-1 bg-slate-700 rounded-full mx-auto mt-2.5" />
            <div className="flex items-center justify-between px-5 py-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <SlidersHorizontal className="w-4 h-4 text-sky-400" />
                <div>
                  <h3 className="text-sm font-semibold text-white capitalize leading-tight">
                    {setupTool} Setup
                  </h3>
                  <p className="text-[11px] text-slate-400">Tap & hold any tool icon to configure</p>
                </div>
              </div>
              <button
                onClick={() => setActiveSheet('none')}
                className="p-2 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-5 overflow-y-auto">
              <ToolSetupPanel
                tool={setupTool}
                toolSettings={toolSettings}
                onUpdateToolSettings={onUpdateToolSettings}
                activeColor={activeColor}
                secondaryColor={secondaryColor}
                onSwapColors={onSwapColors}
                isTransparencyLocked={isTransparencyLocked}
                onToggleLockTransparency={onToggleLockTransparency}
                onOpenBrushLibrary={() => {
                  setActiveSheet('none');
                  setIsBrushLibraryOpen(true);
                }}
                onOpenPresetsModal={() => {
                  setActiveSheet('none');
                  setIsPresetsModalOpen(true);
                }}
                selection={selection}
                hasClipboard={hasClipboard}
                isLayerLocked={isLayerLocked}
                onCut={onCut}
                onCopy={onCopy}
                onPaste={onPaste}
                onDelete={onDelete}
                onSelectAll={onSelectAll}
                onDeselect={onDeselect}
                onClose={() => setActiveSheet('none')}
              />
            </div>
          </div>
        </div>
      )}

      {/* Bottom Sheet: 3D Tool Setup (Opened via Tap & Hold or Re-tap on any 3D tool) */}
      {activeSheet === 'tune3d' && (
        <div
          className="fixed inset-0 z-50 bg-black/60 flex items-end justify-center select-none"
          onClick={() => setActiveSheet('none')}
        >
          <div
            onClick={e => e.stopPropagation()}
            className="w-full max-w-lg bg-slate-900 border-t border-slate-800 rounded-t-3xl shadow-2xl flex flex-col max-h-[82vh] animate-scale-fade"
          >
            <div className="w-10 h-1 bg-slate-700 rounded-full mx-auto mt-2.5" />
            <div className="flex items-center justify-between px-5 py-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <SlidersHorizontal className="w-4 h-4 text-indigo-400" />
                <div>
                  <h3 className="text-sm font-semibold text-white capitalize leading-tight">
                    {setupVoxelTool === 'camera' ? 'Orbit' : setupVoxelTool} Setup
                  </h3>
                  <p className="text-[11px] text-slate-400">Tap & hold any 3D tool icon to configure</p>
                </div>
              </div>
              <button
                onClick={() => setActiveSheet('none')}
                className="p-2 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-5 overflow-y-auto">
              <VoxelToolSetupPanel
                tool={setupVoxelTool}
                toolSettings={toolSettings}
                gridSize={voxelGridSize}
                voxelsCount={voxelsCount}
                activeColor={activeColor}
                secondaryColor={secondaryColor}
                onUpdateToolSettings={onUpdateToolSettings}
                onSwapColors={onSwapColors}
                onClearScene={onClearVoxels}
                onOpenStageSheet={onOpen3DStage}
                onClose={() => setActiveSheet('none')}
              />
            </div>
          </div>
        </div>
      )}

      {/* Bottom Sheet: Color Picker & Palette Manager */}
      {activeSheet === 'color' && (
        <div
          className="fixed inset-0 z-50 bg-black/60 backdrop-blur-[2px] flex items-end justify-center select-none"
          onClick={() => setActiveSheet('none')}
        >
          <div
            onClick={e => e.stopPropagation()}
            className="w-full max-w-lg bg-slate-900 border-t border-slate-800 rounded-t-3xl shadow-2xl flex flex-col max-h-[82vh] animate-scale-fade"
          >
            <div className="w-10 h-1 bg-slate-700 rounded-full mx-auto mt-2.5" />
            <div className="flex items-center justify-between px-5 py-3 border-b border-slate-800">
              <h3 className="text-sm font-semibold text-white">Colors & Palette</h3>
              <button
                onClick={() => setActiveSheet('none')}
                className="p-2 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-5 space-y-4 overflow-y-auto text-xs">
              <div className="flex items-center justify-between gap-3 bg-slate-950/70 p-3 rounded-2xl border border-slate-800">
                <div className="flex items-center gap-3">
                  <label className="w-12 h-12 rounded-xl border-2 border-white shadow-lg overflow-hidden cursor-pointer relative shrink-0" style={{ backgroundColor: activeColor }}>
                    <input
                      type="color"
                      value={activeColor}
                      onChange={e => onSelectColor(e.target.value)}
                      className="opacity-0 w-full h-full cursor-pointer"
                    />
                  </label>
                  <div>
                    <div className="text-[11px] text-slate-400">Primary Color</div>
                    <div className="font-mono text-sm font-bold text-white uppercase">{activeColor}</div>
                  </div>
                </div>

                <button
                  onClick={onSwapColors}
                  className="min-h-[42px] px-3 rounded-xl bg-slate-800 hover:bg-slate-700 border border-slate-700 text-slate-200 flex items-center gap-2 font-medium"
                >
                  <ArrowLeftRight className="w-4 h-4 text-sky-400" />
                  <span className="w-4 h-4 rounded border border-slate-500" style={{ backgroundColor: secondaryColor }} />
                </button>
              </div>

              <div className="flex items-center gap-2">
                <button
                  onClick={() => {
                    const comp = generateComplementaryPalette(activeColor);
                    setActiveSort(null);
                    if (onUpdatePalette) onUpdatePalette(comp);
                    else onSelectPalettePreset(comp);
                  }}
                  className="flex-1 min-h-[42px] px-3 rounded-xl bg-slate-800 hover:bg-slate-700 border border-slate-700 text-slate-200 flex items-center justify-center gap-2 font-medium"
                >
                  <Sparkles className="w-4 h-4 text-amber-400" />
                  <span>Harmony for {activeColor.toUpperCase()}</span>
                  <span
                    className="w-3.5 h-3.5 rounded-full border border-white/60"
                    style={{ backgroundColor: getComplementaryColor(activeColor) }}
                  />
                </button>

                {!palette.some(c => c.toLowerCase() === activeColor.toLowerCase()) && (
                  <button
                    onClick={() => {
                      const updated = [...palette, activeColor];
                      if (onUpdatePalette) onUpdatePalette(updated);
                      else onSelectPalettePreset(updated);
                    }}
                    className="min-h-[42px] px-3 rounded-xl bg-sky-500 text-white font-semibold flex items-center gap-1.5"
                  >
                    <Plus className="w-4 h-4" />
                    <span>Save Color</span>
                  </button>
                )}
              </div>

              <div className="space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-slate-300 font-medium">Active Palette · {palette.length} colors</span>
                  <div className="flex items-center gap-1 bg-slate-950 p-0.5 rounded-lg border border-slate-800">
                    {([
                      { id: 'hue', label: 'Hue', fn: sortColorsByHue },
                      { id: 'sat', label: 'Sat', fn: sortColorsBySaturation },
                      { id: 'bri', label: 'Bri', fn: sortColorsByBrightness }
                    ] as const).map(s => (
                      <button
                        key={s.id}
                        onClick={() => {
                          const sorted = s.fn(palette);
                          setActiveSort(s.id);
                          if (onUpdatePalette) onUpdatePalette(sorted);
                          else onSelectPalettePreset(sorted);
                        }}
                        className={`px-2 py-1 rounded text-[11px] font-medium ${
                          activeSort === s.id ? 'bg-sky-500 text-white' : 'text-slate-400 hover:text-white'
                        }`}
                      >
                        {s.label}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="grid grid-cols-6 sm:grid-cols-8 gap-2 p-2 bg-slate-950/60 rounded-2xl border border-slate-800">
                  {palette.map((color, idx) => {
                    const selected = color.toLowerCase() === activeColor.toLowerCase();
                    return (
                      <button
                        key={`${color}-${idx}`}
                        onClick={() => {
                          onSelectColor(color);
                          setActiveSheet('none');
                        }}
                        style={{ backgroundColor: color }}
                        className={`h-10 rounded-xl border flex items-center justify-center transition-transform active:scale-95 ${
                          selected ? 'border-white ring-2 ring-sky-400 scale-105' : 'border-slate-700/70'
                        }`}
                      >
                        {selected && <Check className="w-4 h-4 text-white drop-shadow" />}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="space-y-2 pt-2 border-t border-slate-800">
                <span className="text-slate-300 font-medium block">Preset Palettes</span>
                <div className="grid grid-cols-2 gap-2">
                  {PRESET_PALETTES.map(preset => (
                    <button
                      key={preset.id}
                      onClick={() => {
                        setActiveSort(null);
                        onSelectPalettePreset(preset.colors);
                      }}
                      className="p-2.5 rounded-xl bg-slate-950/60 hover:bg-slate-800 border border-slate-800 flex items-center justify-between text-left"
                    >
                      <span className="text-xs font-medium text-slate-200 truncate pr-2">{preset.name}</span>
                      <div className="flex -space-x-1 shrink-0">
                        {preset.colors.slice(0, 4).map((c, i) => (
                          <span key={i} className="w-3.5 h-3.5 rounded-full border border-slate-900" style={{ backgroundColor: c }} />
                        ))}
                      </div>
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Tool Presets Modal */}
      <ToolPresetsModal
        isOpen={isPresetsModalOpen}
        onClose={() => setIsPresetsModalOpen(false)}
        currentTool={activeTool}
        currentSettings={toolSettings}
        onApplyPreset={(preset) => {
          if (preset.tool) onSelectTool(preset.tool);
          onUpdateToolSettings({
            brushSize: preset.brushSize,
            brushShape: preset.brushShape,
            opacity: preset.opacity,
            symmetry: preset.symmetry,
            symmetryAngle: preset.symmetryAngle,
            symmetryRays: preset.symmetryRays,
            ditherPattern: preset.ditherPattern,
            mirrorAxis: preset.mirrorAxis,
            ...(preset.customBrushPattern !== undefined && { customBrushPattern: preset.customBrushPattern }),
            ...(preset.stabilization !== undefined && {
              stabilization: preset.stabilization,
              stabilizationWeight: preset.stabilizationWeight ?? toolSettings.stabilizationWeight
            }),
            ...(preset.pressureSensitivity !== undefined && {
              pressureSensitivity: preset.pressureSensitivity,
              pressureAffectsSize: preset.pressureAffectsSize ?? toolSettings.pressureAffectsSize,
              pressureAffectsOpacity: preset.pressureAffectsOpacity ?? toolSettings.pressureAffectsOpacity
            })
          });
        }}
      />

      {/* Brush Pattern Library Modal */}
      <BrushLibrary
        isOpen={isBrushLibraryOpen}
        onClose={() => setIsBrushLibraryOpen(false)}
        currentCustomBrush={toolSettings.customBrushPattern}
        onSelectBrush={(brush) => {
          onUpdateToolSettings({
            brushShape: 'custom',
            customBrushPattern: brush
          });
        }}
        selection={selection}
        activeLayerPixels={activeLayerPixels}
        canvasWidth={canvasWidth}
        canvasHeight={canvasHeight}
        activeColor={activeColor}
      />
    </>
  );
};
