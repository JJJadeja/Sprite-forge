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
  Palette,
  ChevronLeft,
  X,
  Sliders,
  Sparkles,
  FlipHorizontal,
  Plus,
  Ghost,
  Box,
  Paintbrush,
  Trash2,
  Camera
} from 'lucide-react';
import { ToolType, VoxelToolType, LayoutSettings, ToolSettings, SelectionArea } from '../types/sprite';
import { PRESET_PALETTES } from '../utils/palettes';
import {
  sortColorsByHue,
  sortColorsBySaturation,
  sortColorsByBrightness,
  generateComplementaryPalette,
  getComplementaryColor
} from '../utils/colorUtils';
import { useToolHold } from '../hooks/useToolHold';
import { ToolSetupPanel } from './ToolSetupPanel';
import { VoxelToolSetupPanel } from './VoxelToolSetupPanel';
import { ToolPresetsModal } from './ToolPresetsModal';
import { BrushLibrary } from './BrushLibrary';

interface ToolbarProps {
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
  layoutSettings: LayoutSettings;
  toolSettings: ToolSettings;
  onUpdateToolSettings: (settings: Partial<ToolSettings>) => void;
  mode: '2d' | '3d';
  onHideToolbar?: () => void;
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

export const Toolbar: React.FC<ToolbarProps> = ({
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
  layoutSettings,
  toolSettings,
  onUpdateToolSettings,
  mode,
  onHideToolbar,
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
  const [openFlyout, setOpenFlyout] = useState<ToolType | VoxelToolType | 'palette' | 'onionSkin' | null>(null);
  const [flyoutKind, setFlyoutKind] = useState<'2d' | '3d'>('2d');
  const [activeSort, setActiveSort] = useState<'hue' | 'sat' | 'bri' | null>(null);
  const [isPresetsModalOpen, setIsPresetsModalOpen] = useState(false);
  const [isBrushLibraryOpen, setIsBrushLibraryOpen] = useState(false);

  const tools: { type: ToolType; icon: React.ReactNode; label: string }[] = [
    { type: 'pencil', icon: <Pencil className="w-[18px] h-[18px]" />, label: 'Pencil (Hold / Right-click for setup)' },
    { type: 'mirror', icon: <FlipHorizontal className="w-[18px] h-[18px]" />, label: 'Mirror Brush (Hold for setup)' },
    { type: 'eraser', icon: <Eraser className="w-[18px] h-[18px]" />, label: 'Eraser (Hold for setup)' },
    { type: 'bucket', icon: <PaintBucket className="w-[18px] h-[18px]" />, label: 'Paint Bucket · G (Hold for setup)' },
    { type: 'picker', icon: <Pipette className="w-[18px] h-[18px]" />, label: 'Eyedropper · I (Hold for setup)' },
    { type: 'line', icon: <Minus className="w-[18px] h-[18px]" />, label: 'Line · L (Hold for setup)' },
    { type: 'rect', icon: <Square className="w-[18px] h-[18px]" />, label: 'Rectangle (Hold for setup)' },
    { type: 'circle', icon: <Circle className="w-[18px] h-[18px]" />, label: 'Circle (Hold for setup)' },
    { type: 'select', icon: <Scan className="w-[18px] h-[18px]" />, label: 'Marquee (Hold for setup)' },
    { type: 'dither', icon: <Grid2X2 className="w-[18px] h-[18px]" />, label: 'Dither Brush (Hold for setup)' }
  ];

  const voxelTools: { type: VoxelToolType; icon: React.ReactNode; label: string }[] = [
    { type: 'add', icon: <Plus className="w-[18px] h-[18px]" />, label: 'Add Voxel · A (Hold / Right-click for setup)' },
    { type: 'paint', icon: <Paintbrush className="w-[18px] h-[18px]" />, label: 'Paint Voxel · P (Hold for setup)' },
    { type: 'box', icon: <Box className="w-[18px] h-[18px]" />, label: '3D Box Fill/Carve · B (Hold for setup)' },
    { type: 'erase', icon: <Trash2 className="w-[18px] h-[18px]" />, label: 'Erase Voxel · E (Hold for setup)' },
    { type: 'picker', icon: <Pipette className="w-[18px] h-[18px]" />, label: 'Eyedropper · I (Hold for setup)' },
    { type: 'camera', icon: <Camera className="w-[18px] h-[18px]" />, label: 'Orbit Camera · C (Hold for setup)' }
  ];

  const isBottom = layoutSettings.toolbarPosition === 'bottom';

  const { getHandlers } = useToolHold<ToolType>(
    activeTool,
    (toolType) => {
      onSelectTool(toolType);
      setOpenFlyout(null);
    },
    (toolType) => {
      setFlyoutKind('2d');
      setOpenFlyout(prev => (prev === toolType ? null : toolType));
    },
    { holdDelayMs: 280, haptics: Boolean(toolSettings.haptics) }
  );

  const { getHandlers: getVoxelHandlers } = useToolHold<VoxelToolType>(
    activeVoxelTool,
    (toolType) => {
      onSelectVoxelTool?.(toolType);
      setOpenFlyout(null);
    },
    (toolType) => {
      setFlyoutKind('3d');
      setOpenFlyout(prev => (prev === toolType ? null : toolType));
    },
    { holdDelayMs: 280, haptics: Boolean(toolSettings.haptics) }
  );

  return (
    <>
      <aside
        className={`z-30 flex relative ${
          isBottom
            ? 'flex-row items-center justify-between w-full border-t border-slate-800 bg-slate-900/95 px-2 py-1.5'
            : 'flex-col justify-between h-full border-slate-800 bg-slate-900/95 py-2 px-1.5 w-13'
        } ${
          layoutSettings.toolbarPosition === 'left' ? 'border-r' : ''
        } ${
          layoutSettings.toolbarPosition === 'right' ? 'border-l' : ''
        } backdrop-blur-md select-none transition-all duration-300 ease-[cubic-bezier(0.16,1,0.3,1)]`}
      >
        {onHideToolbar && !isBottom && (
          <button
            onClick={onHideToolbar}
            title="Hide Toolbar (Maximize Canvas)"
            className="w-full h-7 flex items-center justify-center text-slate-500 hover:text-white rounded-lg hover:bg-slate-800 mb-1 transition-colors"
          >
            <ChevronLeft className="w-3.5 h-3.5" />
          </button>
        )}

        {/* 2D Tools List — Clean single-icon rail with tap-and-hold / right-click / re-tap setup */}
        {mode === '2d' ? (
          <div
            className={`flex ${
              isBottom
                ? 'flex-row items-center gap-1 overflow-x-auto py-0.5'
                : 'flex-col items-center gap-1 overflow-y-auto max-h-[calc(100vh-170px)]'
            }`}
          >
            {tools.map(tool => {
              const isActive = activeTool === tool.type;
              const holdHandlers = getHandlers(tool.type);

              return (
                <div key={tool.type} className="relative">
                  <button
                    {...holdHandlers}
                    title={tool.label}
                    aria-label={tool.label}
                    className={`relative w-10 h-10 rounded-xl transition-all flex items-center justify-center ${
                      isActive
                        ? 'bg-sky-500 text-white shadow-md shadow-sky-500/20'
                        : 'text-slate-400 hover:text-slate-100 hover:bg-slate-800/80 active:scale-95'
                    }`}
                  >
                    {tool.icon}
                  </button>
                </div>
              );
            })}

            <div className={`${isBottom ? 'w-px h-6 bg-slate-800 mx-0.5' : 'w-6 h-px bg-slate-800 my-1'}`} />

            {/* Onion Skin Toggle (Right-click for opacity) */}
            <button
              onClick={() => onUpdateToolSettings({ onionSkin: !toolSettings.onionSkin })}
              onContextMenu={(e) => {
                e.preventDefault();
                setOpenFlyout(openFlyout === 'onionSkin' ? null : 'onionSkin');
              }}
              title={
                toolSettings.onionSkin
                  ? 'Onion Skin: ON (Right-click for opacity)'
                  : 'Onion Skin: OFF (Click to toggle)'
              }
              className={`relative w-10 h-9 rounded-xl transition-all flex items-center justify-center ${
                toolSettings.onionSkin
                  ? 'bg-amber-500/20 text-amber-400 border border-amber-500/40'
                  : 'text-slate-400 hover:text-slate-100 hover:bg-slate-800/80 active:scale-95'
              }`}
            >
              <Ghost className="w-4 h-4" />
            </button>
          </div>
        ) : (
          <div
            className={`flex ${
              isBottom
                ? 'flex-row items-center gap-1 overflow-x-auto py-0.5'
                : 'flex-col items-center gap-1 overflow-y-auto max-h-[calc(100vh-170px)]'
            }`}
          >
            {voxelTools.map(tool => {
              const isActive = activeVoxelTool === tool.type;
              const holdHandlers = getVoxelHandlers(tool.type);

              return (
                <div key={tool.type} className="relative">
                  <button
                    {...holdHandlers}
                    title={tool.label}
                    aria-label={tool.label}
                    className={`relative w-10 h-10 rounded-xl transition-all flex items-center justify-center ${
                      isActive
                        ? tool.type === 'erase'
                          ? 'bg-rose-500 text-white shadow-md shadow-rose-500/20'
                          : tool.type === 'camera'
                          ? 'bg-indigo-500 text-white shadow-md shadow-indigo-500/20'
                          : 'bg-sky-500 text-white shadow-md shadow-sky-500/20'
                        : 'text-slate-400 hover:text-slate-100 hover:bg-slate-800/80 active:scale-95'
                    }`}
                  >
                    {tool.icon}
                  </button>
                </div>
              );
            })}

            {onOpen3DStage && (
              <>
                <div className={`${isBottom ? 'w-px h-6 bg-slate-800 mx-0.5' : 'w-6 h-px bg-slate-800 my-1'}`} />
                <button
                  onClick={onOpen3DStage}
                  title="3D Stage, Grid, Floor Elevation & 2D Extrude"
                  aria-label="3D Stage Settings"
                  className="w-10 h-9 rounded-xl text-slate-400 hover:text-indigo-300 hover:bg-slate-800/80 active:scale-95 transition-all flex items-center justify-center"
                >
                  <Sliders className="w-4 h-4" />
                </button>
              </>
            )}
          </div>
        )}

        {/* Color Swatch & Palette Section */}
        <div
          className={`flex ${
            isBottom
              ? 'flex-row items-center gap-2'
              : 'flex-col items-center gap-2 mt-auto pt-2 border-t border-slate-800'
          }`}
        >
          <div className="relative w-8 h-8">
            <div
              onClick={onSwapColors}
              title="Swap Primary & Secondary Colors (X)"
              className="absolute bottom-0 right-0 w-5 h-5 rounded-md border-2 border-slate-700 cursor-pointer shadow-md active:scale-90 transition-transform"
              style={{ backgroundColor: secondaryColor }}
            />
            <label
              title="Primary Color"
              className="absolute top-0 left-0 w-5 h-5 rounded-md border-2 border-white cursor-pointer shadow-lg active:scale-90 transition-transform overflow-hidden"
              style={{ backgroundColor: activeColor }}
            >
              <input
                type="color"
                value={activeColor}
                onChange={e => onSelectColor(e.target.value)}
                className="opacity-0 w-full h-full cursor-pointer"
              />
            </label>
          </div>

          <button
            onClick={() => setOpenFlyout(openFlyout === 'palette' ? null : 'palette')}
            title="Color Palette & Harmony"
            className={`w-9 h-9 rounded-xl flex items-center justify-center transition-colors ${
              openFlyout === 'palette'
                ? 'bg-amber-500 text-slate-950 font-bold shadow'
                : 'text-slate-400 hover:text-white hover:bg-slate-800'
            }`}
          >
            <Palette className="w-4 h-4" />
          </button>
        </div>
      </aside>

      {/* Floating Setup Popover (Never clipped, opened by Hold / Right-click / Re-tap) */}
      {openFlyout !== null && (
        <>
          <div
            className="fixed inset-0 z-40 bg-black/40 backdrop-blur-[1px] transition-opacity animate-scale-fade"
            onClick={() => setOpenFlyout(null)}
          />

          <div className="fixed z-50 bg-slate-900/98 border border-slate-700/80 rounded-2xl p-4 shadow-2xl backdrop-blur-2xl text-xs text-slate-200 max-w-[90vw] w-80 max-h-[82vh] overflow-y-auto bottom-16 left-3 right-3 sm:bottom-auto sm:right-auto sm:left-16 sm:top-14 animate-scale-fade">
            <div className="flex items-center justify-between pb-2.5 mb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Sliders className="w-4 h-4 text-sky-400" />
                <span className="font-semibold text-sm text-white capitalize">
                  {openFlyout === 'palette'
                    ? 'Color Palette'
                    : openFlyout === 'onionSkin'
                    ? 'Onion Skin Setup'
                    : `${openFlyout} Setup`}
                </span>
              </div>
              <button
                onClick={() => setOpenFlyout(null)}
                className="p-1 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800 transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {openFlyout === 'onionSkin' ? (
              <div className="space-y-3.5">
                <div className="flex items-center justify-between pb-2 border-b border-slate-800">
                  <div className="flex items-center gap-2">
                    <Ghost className="w-4 h-4 text-amber-400" />
                    <span className="text-xs font-semibold text-slate-200">Onion Skinning</span>
                  </div>
                  <button
                    onClick={() => onUpdateToolSettings({ onionSkin: !toolSettings.onionSkin })}
                    className={`px-2.5 py-1 rounded-lg text-xs font-semibold ${
                      toolSettings.onionSkin
                        ? 'bg-amber-500 text-slate-950'
                        : 'bg-slate-800 text-slate-400 hover:text-white'
                    }`}
                  >
                    {toolSettings.onionSkin ? 'Active' : 'Off'}
                  </button>
                </div>

                <div className="space-y-2">
                  <div className="space-y-1">
                    <div className="flex justify-between text-xs text-slate-300">
                      <span className="font-medium text-rose-300">Prev Opacity</span>
                      <span className="font-mono tabular-nums text-amber-400 font-bold">
                        {Math.round((toolSettings.onionSkinBackwardOpacity ?? toolSettings.onionSkinOpacity ?? 0.5) * 100)}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min="0"
                      max="1.0"
                      step="0.05"
                      value={toolSettings.onionSkinBackwardOpacity ?? toolSettings.onionSkinOpacity ?? 0.5}
                      onChange={(e) => onUpdateToolSettings({ onionSkinBackwardOpacity: parseFloat(e.target.value) })}
                      className="w-full accent-rose-500 h-1.5 bg-slate-800 rounded-lg cursor-pointer"
                    />
                    <div className="flex items-center justify-between text-[11px] text-slate-400 pt-0.5">
                      <span>Prev Frames</span>
                      <div className="flex gap-1">
                        {[0, 1, 2, 3, 4, 5].map(n => (
                          <button
                            key={n}
                            onClick={() => onUpdateToolSettings({ onionSkinBackwardRange: n })}
                            className={`px-1.5 py-0.5 rounded font-mono text-[10px] ${
                              (toolSettings.onionSkinBackwardRange ?? 1) === n
                                ? 'bg-rose-500 text-white font-bold'
                                : 'bg-slate-800 text-slate-400 hover:text-white'
                            }`}
                          >
                            {n}
                          </button>
                        ))}
                      </div>
                    </div>
                  </div>

                  <div className="space-y-1 pt-2 border-t border-slate-800/80">
                    <div className="flex justify-between text-xs text-slate-300">
                      <span className="font-medium text-sky-300">Next Opacity</span>
                      <span className="font-mono tabular-nums text-sky-400 font-bold">
                        {Math.round((toolSettings.onionSkinForwardOpacity ?? 0.3) * 100)}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min="0"
                      max="1.0"
                      step="0.05"
                      value={toolSettings.onionSkinForwardOpacity ?? 0.3}
                      onChange={(e) => onUpdateToolSettings({ onionSkinForwardOpacity: parseFloat(e.target.value) })}
                      className="w-full accent-sky-500 h-1.5 bg-slate-800 rounded-lg cursor-pointer"
                    />
                    <div className="flex items-center justify-between text-[11px] text-slate-400 pt-0.5">
                      <span>Next Frames</span>
                      <div className="flex gap-1">
                        {[0, 1, 2, 3, 4, 5].map(n => (
                          <button
                            key={n}
                            onClick={() => onUpdateToolSettings({ onionSkinForwardRange: n })}
                            className={`px-1.5 py-0.5 rounded font-mono text-[10px] ${
                              (toolSettings.onionSkinForwardRange ?? 1) === n
                                ? 'bg-sky-500 text-slate-950 font-bold'
                                : 'bg-slate-800 text-slate-400 hover:text-white'
                            }`}
                          >
                            {n}
                          </button>
                        ))}
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            ) : openFlyout === 'palette' ? (() => {
              const compColor = getComplementaryColor(activeColor);
              const isColorInPalette = palette.some(c => c.toLowerCase() === activeColor.toLowerCase());

              return (
                <div className="space-y-3">
                  <button
                    onClick={() => {
                      const newPalette = generateComplementaryPalette(activeColor);
                      setActiveSort(null);
                      if (onUpdatePalette) onUpdatePalette(newPalette);
                      else onSelectPalettePreset(newPalette);
                    }}
                    className="w-full py-2 px-2.5 rounded-xl bg-slate-800/80 border border-slate-700 hover:border-amber-500/40 text-amber-200 hover:text-white font-semibold text-xs flex items-center justify-between transition-all"
                  >
                    <div className="flex items-center gap-2">
                      <div className="flex items-center -space-x-1.5 shrink-0">
                        <div className="w-4 h-4 rounded-full border border-white/90" style={{ backgroundColor: activeColor }} />
                        <div className="w-4 h-4 rounded-full border border-white/60" style={{ backgroundColor: compColor }} />
                      </div>
                      <span>Harmony for {activeColor.toUpperCase()}</span>
                    </div>
                    <Sparkles className="w-4 h-4 text-amber-400 shrink-0" />
                  </button>

                  <div>
                    <div className="flex items-center justify-between text-xs font-semibold text-slate-300 mb-1.5">
                      <span>Preset Palettes</span>
                      <span className="text-slate-500 font-mono text-[10px]">{PRESET_PALETTES.length}</span>
                    </div>
                    <div className="space-y-1 max-h-32 overflow-y-auto pr-1">
                      {PRESET_PALETTES.map(preset => (
                        <button
                          key={preset.id}
                          onClick={() => {
                            setActiveSort(null);
                            onSelectPalettePreset(preset.colors);
                            setOpenFlyout(null);
                          }}
                          className="w-full text-left p-1.5 rounded-lg hover:bg-slate-800 transition-colors flex items-center justify-between"
                        >
                          <span className="text-xs font-medium text-slate-200 truncate max-w-[140px]">
                            {preset.name}
                          </span>
                          <div className="flex -space-x-1">
                            {preset.colors.slice(0, 4).map((c, i) => (
                              <div key={i} className="w-3.5 h-3.5 rounded-full border border-slate-800" style={{ backgroundColor: c }} />
                            ))}
                          </div>
                        </button>
                      ))}
                    </div>
                  </div>

                  <div className="pt-2 border-t border-slate-800 space-y-2">
                    <div className="flex items-center justify-between text-[11px]">
                      <span className="text-slate-400 font-medium">Palette ({palette.length})</span>
                      <div className="flex items-center gap-1 bg-slate-800/80 p-0.5 rounded-lg border border-slate-700/60">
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
                            className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${
                              activeSort === s.id ? 'bg-sky-500 text-white' : 'text-slate-300 hover:text-white'
                            }`}
                          >
                            {s.label}
                          </button>
                        ))}
                      </div>
                    </div>

                    {!isColorInPalette && (
                      <button
                        onClick={() => {
                          const updated = [...palette, activeColor];
                          if (onUpdatePalette) onUpdatePalette(updated);
                          else onSelectPalettePreset(updated);
                        }}
                        className="w-full py-1 px-2 rounded-lg bg-slate-800/80 hover:bg-slate-800 border border-slate-700 text-sky-400 text-[11px] font-medium flex items-center justify-center gap-1.5"
                      >
                        <Plus className="w-3.5 h-3.5" />
                        <span>Add {activeColor.toUpperCase()}</span>
                      </button>
                    )}

                    <div className="grid grid-cols-8 gap-1 max-h-36 overflow-y-auto p-1 bg-slate-950/40 rounded-xl border border-slate-800/60">
                      {palette.map((color, index) => (
                        <button
                          key={index}
                          onClick={() => {
                            onSelectColor(color);
                            setOpenFlyout(null);
                          }}
                          className={`w-6 h-6 rounded border hover:scale-125 transition-transform ${
                            color.toLowerCase() === activeColor.toLowerCase()
                              ? 'border-white scale-110 ring-1 ring-sky-400'
                              : 'border-slate-700/60'
                          }`}
                          style={{ backgroundColor: color }}
                          title={color}
                        />
                      ))}
                    </div>
                  </div>
                </div>
              );
            })() : flyoutKind === '3d' ? (
              <VoxelToolSetupPanel
                tool={openFlyout as VoxelToolType}
                toolSettings={toolSettings}
                gridSize={voxelGridSize}
                voxelsCount={voxelsCount}
                activeColor={activeColor}
                secondaryColor={secondaryColor}
                onUpdateToolSettings={onUpdateToolSettings}
                onSwapColors={onSwapColors}
                onClearScene={onClearVoxels}
                onOpenStageSheet={onOpen3DStage}
                onClose={() => setOpenFlyout(null)}
              />
            ) : (
              <ToolSetupPanel
                tool={openFlyout as ToolType}
                toolSettings={toolSettings}
                onUpdateToolSettings={onUpdateToolSettings}
                activeColor={activeColor}
                secondaryColor={secondaryColor}
                onSwapColors={onSwapColors}
                isTransparencyLocked={isTransparencyLocked}
                onToggleLockTransparency={onToggleLockTransparency}
                onOpenBrushLibrary={() => {
                  setOpenFlyout(null);
                  setIsBrushLibraryOpen(true);
                }}
                onOpenPresetsModal={() => {
                  setOpenFlyout(null);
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
                onClose={() => setOpenFlyout(null)}
              />
            )}
          </div>
        </>
      )}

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
