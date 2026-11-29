import React from 'react';
import {
  Grid3X3,
  Magnet,
  Columns,
  Ghost,
  X,
  Sun,
  Moon,
  Check
} from 'lucide-react';
import { ToolSettings } from '../types/sprite';

interface GridMenuPopoverProps {
  isOpen: boolean;
  onClose: () => void;
  settings: ToolSettings;
  onUpdateSettings: (updates: Partial<ToolSettings>) => void;
}

const GRID_COLOR_OPTIONS = [
  { label: 'White', value: '#ffffff', swatch: '#ffffff' },
  { label: 'Slate', value: '#0f172a', swatch: '#1e293b' },
  { label: 'Sky', value: '#38bdf8', swatch: '#38bdf8' },
  { label: 'Amber', value: '#f59e0b', swatch: '#f59e0b' },
  { label: 'Emerald', value: '#10b981', swatch: '#10b981' },
];

export const GridMenuPopover: React.FC<GridMenuPopoverProps> = ({
  isOpen,
  onClose,
  settings,
  onUpdateSettings
}) => {
  if (!isOpen) return null;

  const spacing = settings.gridSpacing ?? 1;
  const opacityPct = Math.round((settings.gridOpacity ?? 0.25) * 100);
  const currentGridColor = settings.gridColor?.startsWith('#') ? settings.gridColor : '#ffffff';

  return (
    <div className="fixed inset-0 z-50 flex items-end sm:items-start sm:justify-end sm:pt-14 sm:pr-4 bg-black/50 backdrop-blur-[2px] select-none" onClick={onClose}>
      <div
        onClick={e => e.stopPropagation()}
        className="w-full sm:w-80 bg-slate-900 border-t sm:border border-slate-800 rounded-t-3xl sm:rounded-2xl shadow-2xl overflow-hidden flex flex-col max-h-[85vh] animate-scale-fade"
      >
        {/* Mobile drag handle */}
        <div className="sm:hidden w-10 h-1 bg-slate-700 rounded-full mx-auto mt-2.5" />

        {/* Header */}
        <div className="flex items-center justify-between px-4 py-3 border-b border-slate-800">
          <div className="flex items-center gap-2">
            <Grid3X3 className="w-4 h-4 text-sky-400" />
            <h3 className="text-sm font-semibold text-white">Grid & View Guides</h3>
          </div>
          <button
            onClick={onClose}
            aria-label="Close Grid Menu"
            className="p-2 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800 transition-colors"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Body */}
        <div className="p-4 space-y-4 overflow-y-auto text-xs">
          {/* Primary Toggles: Grid Visibility & Snap to Grid */}
          <div className="grid grid-cols-2 gap-2">
            <button
              onClick={() => onUpdateSettings({ gridVisible: !settings.gridVisible })}
              className={`min-h-[44px] px-3 py-2 rounded-xl border flex items-center justify-between transition-all ${
                settings.gridVisible
                  ? 'bg-sky-500/15 border-sky-500/50 text-white'
                  : 'bg-slate-950/60 border-slate-800 text-slate-400 hover:text-slate-200'
              }`}
            >
              <span className="flex items-center gap-2 font-medium">
                <Grid3X3 className={`w-4 h-4 ${settings.gridVisible ? 'text-sky-400' : 'text-slate-500'}`} />
                <span>Grid</span>
              </span>
              <span className={`text-[11px] font-mono tabular-nums font-semibold ${settings.gridVisible ? 'text-sky-400' : 'text-slate-500'}`}>
                {settings.gridVisible ? 'ON' : 'OFF'}
              </span>
            </button>

            <button
              onClick={() => {
                const nextSnap = !settings.snapToGrid;
                onUpdateSettings({
                  snapToGrid: nextSnap,
                  ...(nextSnap && spacing <= 1 ? { gridSpacing: 8, gridVisible: true } : {}),
                  ...(nextSnap && !settings.gridVisible ? { gridVisible: true } : {})
                });
              }}
              className={`min-h-[44px] px-3 py-2 rounded-xl border flex items-center justify-between transition-all ${
                settings.snapToGrid
                  ? 'bg-emerald-500/15 border-emerald-500/50 text-white'
                  : 'bg-slate-950/60 border-slate-800 text-slate-400 hover:text-slate-200'
              }`}
            >
              <span className="flex items-center gap-2 font-medium">
                <Magnet className={`w-4 h-4 ${settings.snapToGrid ? 'text-emerald-400' : 'text-slate-500'}`} />
                <span>Snap</span>
              </span>
              <span className={`text-[11px] font-mono tabular-nums font-semibold ${settings.snapToGrid ? 'text-emerald-400' : 'text-slate-500'}`}>
                {settings.snapToGrid ? 'ON' : 'OFF'}
              </span>
            </button>
          </div>

          {/* Grid Spacing Presets + Slider */}
          <div className="space-y-2 pt-1 border-t border-slate-800/80">
            <div className="flex items-center justify-between">
              <span className="text-slate-300 font-medium">Grid Spacing</span>
              <span className="font-mono tabular-nums font-semibold text-sky-400">{spacing}px</span>
            </div>

            <div className="grid grid-cols-6 gap-1 bg-slate-950/80 p-1 rounded-xl border border-slate-800">
              {[1, 2, 4, 8, 16, 32].map(px => (
                <button
                  key={px}
                  onClick={() => onUpdateSettings({ gridSpacing: px, gridVisible: true })}
                  className={`min-h-[36px] rounded-lg font-mono tabular-nums text-[11px] font-semibold transition-all ${
                    spacing === px
                      ? 'bg-sky-500 text-white shadow-sm'
                      : 'text-slate-400 hover:text-white hover:bg-slate-800'
                  }`}
                >
                  {px}
                </button>
              ))}
            </div>

            <input
              type="range"
              min="1"
              max="32"
              step="1"
              value={spacing}
              onChange={e => onUpdateSettings({ gridSpacing: Math.max(1, parseInt(e.target.value, 10) || 1), gridVisible: true })}
              className="w-full accent-sky-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
            />

            {spacing > 1 && (
              <label className="flex items-center justify-between py-1 cursor-pointer text-slate-300">
                <span>Show subtle 1×1 sub-pixel lines</span>
                <input
                  type="checkbox"
                  checked={settings.subPixelGrid !== false}
                  onChange={e => onUpdateSettings({ subPixelGrid: e.target.checked })}
                  className="w-4 h-4 rounded accent-sky-500 cursor-pointer"
                />
              </label>
            )}
          </div>

          {/* Grid Color & Opacity */}
          <div className="space-y-2.5 pt-2 border-t border-slate-800/80">
            <div className="flex items-center justify-between">
              <span className="text-slate-300 font-medium">Grid Color</span>
              <div className="flex items-center gap-1.5">
                {GRID_COLOR_OPTIONS.map(opt => {
                  const selected = currentGridColor.toLowerCase() === opt.value.toLowerCase();
                  return (
                    <button
                      key={opt.value}
                      onClick={() => onUpdateSettings({ gridColor: opt.value, gridVisible: true })}
                      title={opt.label}
                      className={`w-7 h-7 rounded-lg border flex items-center justify-center transition-transform ${
                        selected ? 'border-white scale-110 ring-2 ring-sky-500/60' : 'border-slate-700 hover:scale-105'
                      }`}
                      style={{ backgroundColor: opt.swatch }}
                    >
                      {selected && (
                        <Check className={`w-3.5 h-3.5 ${opt.value === '#ffffff' ? 'text-slate-900' : 'text-white'}`} />
                      )}
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="space-y-1.5">
              <div className="flex items-center justify-between">
                <span className="text-slate-300 font-medium">Grid Opacity</span>
                <span className="font-mono tabular-nums font-semibold text-sky-400">{opacityPct}%</span>
              </div>
              <input
                type="range"
                min="0.05"
                max="1"
                step="0.05"
                value={settings.gridOpacity ?? 0.25}
                onChange={e => onUpdateSettings({ gridOpacity: parseFloat(e.target.value), gridVisible: true })}
                className="w-full accent-sky-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
              />
            </div>
          </div>

          {/* Tile Boundaries & Backdrop */}
          <div className="space-y-2.5 pt-2 border-t border-slate-800/80">
            <div className="flex items-center justify-between">
              <button
                onClick={() => onUpdateSettings({ tileGridVisible: !settings.tileGridVisible })}
                className="flex items-center gap-2 text-slate-300 hover:text-white font-medium"
              >
                <Columns className={`w-4 h-4 ${settings.tileGridVisible ? 'text-amber-400' : 'text-slate-500'}`} />
                <span>Tile Boundaries</span>
              </button>

              <div className="flex items-center gap-1 bg-slate-950/80 p-0.5 rounded-lg border border-slate-800">
                <button
                  onClick={() => onUpdateSettings({ tileGridVisible: false })}
                  className={`px-2 py-1 rounded text-[11px] font-medium transition-colors ${
                    !settings.tileGridVisible ? 'bg-slate-800 text-white' : 'text-slate-400 hover:text-white'
                  }`}
                >
                  Off
                </button>
                {[8, 16, 32].map(sz => (
                  <button
                    key={sz}
                    onClick={() => onUpdateSettings({ tileGridVisible: true, tileGridSize: sz })}
                    className={`px-2 py-1 rounded font-mono tabular-nums text-[11px] font-semibold transition-colors ${
                      settings.tileGridVisible && settings.tileGridSize === sz
                        ? 'bg-amber-500 text-slate-950'
                        : 'text-slate-400 hover:text-white'
                    }`}
                  >
                    {sz}
                  </button>
                ))}
              </div>
            </div>

            {/* Canvas Checkerboard Contrast */}
            <div className="flex items-center justify-between">
              <span className="text-slate-300 font-medium">Canvas Backdrop</span>
              <div className="flex items-center gap-1 bg-slate-950/80 p-0.5 rounded-lg border border-slate-800">
                <button
                  onClick={() => onUpdateSettings({ checkerTheme: 'dark' })}
                  className={`px-2.5 py-1 rounded flex items-center gap-1.5 text-[11px] font-medium transition-colors ${
                    (settings.checkerTheme ?? 'dark') === 'dark'
                      ? 'bg-slate-800 text-white'
                      : 'text-slate-400 hover:text-white'
                  }`}
                >
                  <Moon className="w-3 h-3" />
                  <span>Dark</span>
                </button>
                <button
                  onClick={() => onUpdateSettings({ checkerTheme: 'light' })}
                  className={`px-2.5 py-1 rounded flex items-center gap-1.5 text-[11px] font-medium transition-colors ${
                    settings.checkerTheme === 'light'
                      ? 'bg-slate-200 text-slate-950 font-semibold'
                      : 'text-slate-400 hover:text-white'
                  }`}
                >
                  <Sun className="w-3 h-3" />
                  <span>Light</span>
                </button>
              </div>
            </div>
          </div>

          {/* Onion Skinning */}
          <div className="space-y-2 pt-2 border-t border-slate-800/80">
            <div className="flex items-center justify-between">
              <span className="flex items-center gap-2 text-slate-300 font-medium">
                <Ghost className={`w-4 h-4 ${settings.onionSkin ? 'text-amber-400' : 'text-slate-500'}`} />
                <span>Onion Skinning</span>
              </span>
              <button
                onClick={() => onUpdateSettings({ onionSkin: !settings.onionSkin })}
                className={`px-3 py-1 rounded-lg font-mono text-[11px] font-semibold border transition-colors ${
                  settings.onionSkin
                    ? 'bg-amber-500/20 text-amber-300 border-amber-500/40'
                    : 'bg-slate-950 text-slate-400 border-slate-800 hover:text-white'
                }`}
              >
                {settings.onionSkin ? 'ON' : 'OFF'}
              </button>
            </div>

            {settings.onionSkin && (
              <div className="space-y-2.5">
                <div className="space-y-1">
                  <div className="flex justify-between text-[11px] text-slate-400">
                    <span className="text-rose-300">Backward Opacity</span>
                    <span className="font-mono tabular-nums text-amber-400 font-semibold">
                      {Math.round((settings.onionSkinBackwardOpacity ?? settings.onionSkinOpacity ?? 0.5) * 100)}%
                    </span>
                  </div>
                  <input
                    type="range"
                    min="0"
                    max="1"
                    step="0.05"
                    value={settings.onionSkinBackwardOpacity ?? settings.onionSkinOpacity ?? 0.5}
                    onChange={e => onUpdateSettings({ onionSkinBackwardOpacity: parseFloat(e.target.value) })}
                    className="w-full accent-rose-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
                  />
                  <div className="flex items-center justify-between text-[10px] text-slate-400">
                    <span>Back Frames</span>
                    <div className="flex gap-1">
                      {[0, 1, 2, 3, 4, 5].map(n => (
                        <button
                          key={n}
                          onClick={() => onUpdateSettings({ onionSkinBackwardRange: n })}
                          className={`px-1.5 py-0.5 rounded font-mono ${
                            (settings.onionSkinBackwardRange ?? 1) === n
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

                <div className="space-y-1 pt-1.5 border-t border-slate-800/70">
                  <div className="flex justify-between text-[11px] text-slate-400">
                    <span className="text-sky-300">Forward Opacity</span>
                    <span className="font-mono tabular-nums text-sky-400 font-semibold">
                      {Math.round((settings.onionSkinForwardOpacity ?? 0.3) * 100)}%
                    </span>
                  </div>
                  <input
                    type="range"
                    min="0"
                    max="1"
                    step="0.05"
                    value={settings.onionSkinForwardOpacity ?? 0.3}
                    onChange={e => onUpdateSettings({ onionSkinForwardOpacity: parseFloat(e.target.value) })}
                    className="w-full accent-sky-500 h-2 bg-slate-800 rounded-lg cursor-pointer"
                  />
                  <div className="flex items-center justify-between text-[10px] text-slate-400">
                    <span>Forward Frames</span>
                    <div className="flex gap-1">
                      {[0, 1, 2, 3, 4, 5].map(n => (
                        <button
                          key={n}
                          onClick={() => onUpdateSettings({ onionSkinForwardRange: n })}
                          className={`px-1.5 py-0.5 rounded font-mono ${
                            (settings.onionSkinForwardRange ?? 1) === n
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
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
