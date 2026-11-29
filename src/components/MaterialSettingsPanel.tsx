import React, { useMemo, useState, useEffect } from 'react';
import { Sliders, RotateCcw, X } from 'lucide-react';
import { Voxel, VoxelMaterialProperties } from '../types/sprite';

export const DEFAULT_VOXEL_MATERIAL: VoxelMaterialProperties = {
  metallic: 0.08,
  roughness: 0.38
};

export interface MaterialPreset {
  id: string;
  label: string;
  metallic: number;
  roughness: number;
}

const MATERIAL_PRESETS: MaterialPreset[] = [
  { id: 'matte', label: 'Matte', metallic: 0.0, roughness: 0.88 },
  { id: 'satin', label: 'Satin', metallic: 0.08, roughness: 0.38 },
  { id: 'metal', label: 'Metal', metallic: 0.85, roughness: 0.24 },
  { id: 'chrome', label: 'Chrome', metallic: 1.0, roughness: 0.08 },
  { id: 'polished', label: 'Polished', metallic: 0.95, roughness: 0.16 }
];

export function normalizeVoxelColorKey(color: string): string {
  return color.trim().toLowerCase();
}

interface MaterialSettingsPanelProps {
  voxels: Voxel[];
  activeColor: string;
  voxelMaterials: Record<string, VoxelMaterialProperties>;
  onUpdateVoxelMaterials: (next: Record<string, VoxelMaterialProperties>) => void;
  onClose: () => void;
}

export const MaterialSettingsPanel: React.FC<MaterialSettingsPanelProps> = ({
  voxels,
  activeColor,
  voxelMaterials,
  onUpdateVoxelMaterials,
  onClose
}) => {
  const colorEntries = useMemo(() => {
    const counts = new Map<string, number>();
    for (const v of voxels) {
      const key = normalizeVoxelColorKey(v.color);
      counts.set(key, (counts.get(key) ?? 0) + 1);
    }
    const activeKey = normalizeVoxelColorKey(activeColor);
    if (!counts.has(activeKey)) {
      counts.set(activeKey, 0);
    }
    return Array.from(counts.entries()).map(([color, count]) => ({
      color,
      count,
      isCustomized: Boolean(voxelMaterials[color])
    }));
  }, [voxels, activeColor, voxelMaterials]);

  const [selectedColor, setSelectedColor] = useState<string>(() =>
    normalizeVoxelColorKey(activeColor)
  );

  // Follow newly picked activeColor automatically
  useEffect(() => {
    setSelectedColor(normalizeVoxelColorKey(activeColor));
  }, [activeColor]);

  // Keep selection valid if scene changes
  useEffect(() => {
    if (!colorEntries.some(e => e.color === selectedColor) && colorEntries.length > 0) {
      setSelectedColor(colorEntries[0].color);
    }
  }, [colorEntries, selectedColor]);

  const currentProps: VoxelMaterialProperties =
    voxelMaterials[selectedColor] ?? DEFAULT_VOXEL_MATERIAL;
  const customizedCount = Object.keys(voxelMaterials).length;

  const updateSelectedMaterial = (patch: Partial<VoxelMaterialProperties>) => {
    const nextMetallic = Math.max(0, Math.min(1, patch.metallic ?? currentProps.metallic));
    const nextRoughness = Math.max(0.04, Math.min(1, patch.roughness ?? currentProps.roughness));
    onUpdateVoxelMaterials({
      ...voxelMaterials,
      [selectedColor]: {
        metallic: Number(nextMetallic.toFixed(2)),
        roughness: Number(nextRoughness.toFixed(2))
      }
    });
  };

  const resetSelectedColor = () => {
    if (!voxelMaterials[selectedColor]) return;
    const next = { ...voxelMaterials };
    delete next[selectedColor];
    onUpdateVoxelMaterials(next);
  };

  const resetAllColors = () => {
    onUpdateVoxelMaterials({});
  };

  // Live CSS shading sphere preview approximating metallic specular & roughness falloff
  const specularSizePct = Math.round(14 + currentProps.roughness * 46);
  const specularAlpha = Number((0.18 + (1 - currentProps.roughness) * 0.72).toFixed(2));
  const shadeShadow = currentProps.metallic > 0.5 ? '#020617' : '#0f172a';
  const sphereBackground = `radial-gradient(circle at 32% 28%, rgba(255,255,255,${specularAlpha}) 0%, ${selectedColor} ${specularSizePct}%, ${shadeShadow} 100%)`;

  return (
    <div
      className="bg-slate-900 border border-slate-700/80 rounded-3xl p-3.5 shadow-2xl flex flex-col gap-3 w-[276px] max-w-[calc(100vw-24px)] select-none"
      onPointerDown={e => e.stopPropagation()}
    >
      {/* Panel Header */}
      <div className="flex items-center justify-between pb-2 border-b border-slate-800">
        <div className="min-w-0">
          <div className="flex items-center gap-2 text-xs font-semibold text-white">
            <Sliders className="w-4 h-4 text-sky-400 shrink-0" />
            <span className="truncate">Material Settings</span>
          </div>
          <div className="text-[11px] text-slate-400 font-mono tabular-nums mt-0.5">
            {colorEntries.length} colors · {customizedCount} custom
          </div>
        </div>
        <div className="flex items-center gap-1 shrink-0">
          {customizedCount > 0 && (
            <button
              onClick={resetAllColors}
              title="Reset all voxel materials"
              className="h-9 px-2 rounded-xl text-[11px] font-medium text-slate-400 hover:text-white hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
            >
              Reset All
            </button>
          )}
          <button
            onClick={onClose}
            aria-label="Close Material Settings"
            className="w-9 h-9 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800 flex items-center justify-center transition-colors shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      </div>

      {/* Voxel Color Swatch Selector */}
      <div className="flex items-center gap-1.5 overflow-x-auto pb-1">
        {colorEntries.map(entry => {
          const isSelected = entry.color === selectedColor;
          return (
            <button
              key={entry.color}
              onClick={() => setSelectedColor(entry.color)}
              title={`${entry.color.toUpperCase()} (${entry.count} voxels)`}
              className={`shrink-0 flex flex-col items-center gap-1 px-1.5 py-1 rounded-xl border transition-all ${
                isSelected
                  ? 'bg-slate-800 border-sky-400'
                  : 'bg-slate-950/60 border-slate-800 hover:border-slate-700'
              }`}
            >
              <span className="relative block w-6 h-6 rounded-lg border border-white/25" style={{ backgroundColor: entry.color }}>
                {entry.isCustomized && (
                  <span
                    className="absolute -top-1 -right-1 w-2.5 h-2.5 rounded-full bg-sky-400 border-2 border-slate-900"
                    aria-label="Custom material"
                  />
                )}
              </span>
              <span className="text-[9px] font-mono tabular-nums text-slate-400">
                {entry.count > 0 ? entry.count : 'brush'}
              </span>
            </button>
          );
        })}
      </div>

      {/* Selected Voxel Color & PBR Preview */}
      <div className="flex items-center justify-between gap-2.5 pt-1 border-t border-slate-800">
        <div className="flex items-center gap-2.5 min-w-0">
          <div
            className="w-10 h-10 rounded-full border border-slate-600 shadow-inner shrink-0"
            style={{ background: sphereBackground }}
            aria-hidden="true"
          />
          <div className="min-w-0">
            <div className="text-xs font-mono font-semibold text-white uppercase truncate">
              {selectedColor}
            </div>
            <div className="text-[11px] font-mono tabular-nums text-sky-400 whitespace-nowrap">
              M {Math.round(currentProps.metallic * 100)}% · R {Math.round(currentProps.roughness * 100)}%
            </div>
          </div>
        </div>

        <button
          onClick={resetSelectedColor}
          disabled={!voxelMaterials[selectedColor]}
          title="Reset selected color material"
          aria-label="Reset selected color material"
          className="w-9 h-9 rounded-xl bg-slate-800 hover:bg-slate-700 disabled:opacity-30 text-slate-300 hover:text-white flex items-center justify-center transition-colors shrink-0"
        >
          <RotateCcw className="w-3.5 h-3.5" />
        </button>
      </div>

      {/* Finish Presets */}
      <div className="grid grid-cols-3 gap-1.5">
        {MATERIAL_PRESETS.slice(0, 3).map(preset => {
          const active =
            Math.abs(preset.metallic - currentProps.metallic) < 0.04 &&
            Math.abs(preset.roughness - currentProps.roughness) < 0.04;
          return (
            <button
              key={preset.id}
              onClick={() => updateSelectedMaterial({ metallic: preset.metallic, roughness: preset.roughness })}
              className={`min-h-[36px] px-2 rounded-xl border text-xs font-medium whitespace-nowrap shrink-0 transition-all active:scale-95 ${
                active
                  ? 'bg-sky-500 text-white border-sky-400 font-semibold'
                  : 'bg-slate-800 hover:bg-slate-700 text-slate-300 border-slate-700/70'
              }`}
            >
              {preset.label}
            </button>
          );
        })}
      </div>
      <div className="grid grid-cols-2 gap-1.5 -mt-1.5">
        {MATERIAL_PRESETS.slice(3).map(preset => {
          const active =
            Math.abs(preset.metallic - currentProps.metallic) < 0.04 &&
            Math.abs(preset.roughness - currentProps.roughness) < 0.04;
          return (
            <button
              key={preset.id}
              onClick={() => updateSelectedMaterial({ metallic: preset.metallic, roughness: preset.roughness })}
              className={`min-h-[36px] px-2 rounded-xl border text-xs font-medium whitespace-nowrap shrink-0 transition-all active:scale-95 ${
                active
                  ? 'bg-sky-500 text-white border-sky-400 font-semibold'
                  : 'bg-slate-800 hover:bg-slate-700 text-slate-300 border-slate-700/70'
              }`}
            >
              {preset.label}
            </button>
          );
        })}
      </div>

      {/* Metallic & Roughness Sliders */}
      <div className="space-y-2.5 pt-1 border-t border-slate-800">
        <div className="space-y-1">
          <div className="flex items-center justify-between text-xs">
            <label htmlFor="voxel-mat-metallic" className="text-slate-300 font-medium">
              Metallic
            </label>
            <span className="font-mono tabular-nums text-sky-400 font-semibold">
              {currentProps.metallic.toFixed(2)}
            </span>
          </div>
          <input
            id="voxel-mat-metallic"
            type="range"
            min="0"
            max="1"
            step="0.01"
            value={currentProps.metallic}
            onChange={e => updateSelectedMaterial({ metallic: parseFloat(e.target.value) })}
            className="w-full h-2 accent-sky-500 bg-slate-800 rounded-lg cursor-pointer"
          />
        </div>

        <div className="space-y-1">
          <div className="flex items-center justify-between text-xs">
            <label htmlFor="voxel-mat-roughness" className="text-slate-300 font-medium">
              Roughness
            </label>
            <span className="font-mono tabular-nums text-sky-400 font-semibold">
              {currentProps.roughness.toFixed(2)}
            </span>
          </div>
          <input
            id="voxel-mat-roughness"
            type="range"
            min="0.04"
            max="1"
            step="0.01"
            value={currentProps.roughness}
            onChange={e => updateSelectedMaterial({ roughness: parseFloat(e.target.value) })}
            className="w-full h-2 accent-sky-500 bg-slate-800 rounded-lg cursor-pointer"
          />
        </div>
      </div>
    </div>
  );
};
