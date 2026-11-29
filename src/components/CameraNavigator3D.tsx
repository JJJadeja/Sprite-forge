import React, { useState } from 'react';
import {
  ChevronUp,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Plus,
  Minus,
  Rotate3d,
  Move,
  Maximize2,
  Compass,
  X,
  Camera,
  Gamepad2,
  SlidersHorizontal,
  Sliders,
  RotateCw,
  Contrast
} from 'lucide-react';
import { useContinuousPress } from '../hooks/useContinuousPress';
import { useVirtualJoystick } from '../hooks/useVirtualJoystick';

export type ViewPreset = 'iso' | 'front' | 'back' | 'left' | 'right' | 'top';

interface CameraNavigator3DProps {
  onRotateCamera: (deltaAzimuth: number, deltaPolar: number) => void;
  onPanCamera: (deltaX: number, deltaY: number) => void;
  onZoomCamera: (delta: number) => void;
  onResetCamera: () => void;
  onSetViewPreset: (preset: ViewPreset) => void;
  isInspectMode: boolean;
  onToggleInspectMode: () => void;
  autoRotate?: boolean;
  onToggleAutoRotate?: () => void;
  depthPreview?: boolean;
  onToggleDepthPreview?: () => void;
  showMaterialPanel?: boolean;
  onToggleMaterialPanel?: () => void;
}

const VIEW_PRESETS: { id: ViewPreset; label: string }[] = [
  { id: 'iso', label: 'Iso' },
  { id: 'front', label: 'Front' },
  { id: 'back', label: 'Back' },
  { id: 'left', label: 'Left' },
  { id: 'right', label: 'Right' },
  { id: 'top', label: 'Top' }
];

export const CameraNavigator3D: React.FC<CameraNavigator3DProps> = ({
  onRotateCamera,
  onPanCamera,
  onZoomCamera,
  onResetCamera,
  onSetViewPreset,
  isInspectMode,
  onToggleInspectMode,
  autoRotate = false,
  onToggleAutoRotate,
  depthPreview = false,
  onToggleDepthPreview,
  showMaterialPanel = false,
  onToggleMaterialPanel
}) => {
  const [isExpanded, setIsExpanded] = useState<boolean>(false);
  const [navMode, setNavMode] = useState<'orbit' | 'pan'>('orbit');
  const [padControlMode, setPadControlMode] = useState<'joystick' | 'dpad'>('joystick');
  const [activePreset, setActivePreset] = useState<ViewPreset>('iso');

  const ROTATE_STEP = 0.08;
  const PAN_STEP = 0.8;
  const ZOOM_STEP = 1.6;

  const handleUp = () => {
    if (navMode === 'orbit') onRotateCamera(0, -ROTATE_STEP);
    else onPanCamera(0, PAN_STEP);
  };

  const handleDown = () => {
    if (navMode === 'orbit') onRotateCamera(0, ROTATE_STEP);
    else onPanCamera(0, -PAN_STEP);
  };

  const handleLeft = () => {
    if (navMode === 'orbit') onRotateCamera(-ROTATE_STEP, 0);
    else onPanCamera(-PAN_STEP, 0);
  };

  const handleRight = () => {
    if (navMode === 'orbit') onRotateCamera(ROTATE_STEP, 0);
    else onPanCamera(PAN_STEP, 0);
  };

  const upPress = useContinuousPress({ onAction: handleUp, initialDelayMs: 200, intervalMs: 40 });
  const downPress = useContinuousPress({ onAction: handleDown, initialDelayMs: 200, intervalMs: 40 });
  const leftPress = useContinuousPress({ onAction: handleLeft, initialDelayMs: 200, intervalMs: 40 });
  const rightPress = useContinuousPress({ onAction: handleRight, initialDelayMs: 200, intervalMs: 40 });

  const zoomInPress = useContinuousPress({
    onAction: () => onZoomCamera(ZOOM_STEP),
    initialDelayMs: 200,
    intervalMs: 50
  });

  const zoomOutPress = useContinuousPress({
    onAction: () => onZoomCamera(-ZOOM_STEP),
    initialDelayMs: 200,
    intervalMs: 50
  });

  const joystick = useVirtualJoystick({
    onMove: (dx, dy) => {
      if (navMode === 'orbit') {
        onRotateCamera(dx * 0.0018, dy * 0.0018);
      } else {
        onPanCamera(dx * 0.015, -dy * 0.015);
      }
    },
    maxDistance: 44,
    speedMultiplier: 1.0,
    intervalMs: 28
  });

  const handleSelectPreset = (preset: ViewPreset) => {
    setActivePreset(preset);
    onSetViewPreset(preset);
  };

  return (
    <div
      className="absolute top-3 right-3 z-20 flex flex-col items-end gap-2 select-none pointer-events-auto"
      onPointerDown={e => e.stopPropagation()}
    >
      {isExpanded ? (
        <div className="bg-slate-900 border border-slate-700/80 rounded-3xl p-3.5 shadow-2xl flex flex-col gap-3 w-[264px] max-w-[calc(100vw-24px)] animate-scale-fade">
          {/* Header & Close */}
          <div className="flex items-center justify-between pb-2 border-b border-slate-800">
            <div className="flex items-center gap-2 text-xs font-semibold text-white">
              <Compass className="w-4 h-4 text-sky-400" />
              <span>Camera & Views</span>
            </div>
            <button
              onClick={() => setIsExpanded(false)}
              title="Minimize Camera Controls"
              aria-label="Minimize Camera Controls"
              className="w-9 h-9 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800 flex items-center justify-center transition-colors"
            >
              <X className="w-4 h-4" />
            </button>
          </div>

          {/* Quick 6-Angle Presets */}
          <div className="grid grid-cols-3 gap-1.5">
            {VIEW_PRESETS.map(preset => (
              <button
                key={preset.id}
                onClick={() => handleSelectPreset(preset.id)}
                className={`min-h-[36px] rounded-xl border text-xs font-medium transition-all active:scale-95 ${
                  activePreset === preset.id
                    ? 'bg-sky-500 text-white border-sky-400 font-semibold shadow-xs'
                    : 'bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white border-slate-700/60'
                }`}
              >
                {preset.label}
              </button>
            ))}
          </div>

          {/* Mode Selector: Orbit vs Pan */}
          <div className="grid grid-cols-2 gap-1 bg-slate-950 p-1 rounded-xl border border-slate-800">
            <button
              onClick={() => setNavMode('orbit')}
              className={`min-h-[36px] flex items-center justify-center gap-1.5 rounded-lg text-xs font-semibold transition-all ${
                navMode === 'orbit'
                  ? 'bg-sky-500 text-white'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              <Rotate3d className="w-3.5 h-3.5" />
              <span>Orbit</span>
            </button>

            <button
              onClick={() => setNavMode('pan')}
              className={`min-h-[36px] flex items-center justify-center gap-1.5 rounded-lg text-xs font-semibold transition-all ${
                navMode === 'pan'
                  ? 'bg-sky-500 text-white'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              <Move className="w-3.5 h-3.5" />
              <span>Pan</span>
            </button>
          </div>

          {/* Joystick vs D-Pad */}
          <div className="grid grid-cols-2 gap-1 bg-slate-950/60 p-0.5 rounded-xl border border-slate-800/80 text-[11px]">
            <button
              onClick={() => setPadControlMode('joystick')}
              className={`min-h-[32px] flex items-center justify-center gap-1.5 rounded-lg font-medium transition-all ${
                padControlMode === 'joystick'
                  ? 'bg-slate-800 text-sky-300 font-semibold border border-slate-700'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              <Gamepad2 className="w-3.5 h-3.5" />
              <span>Joystick</span>
            </button>

            <button
              onClick={() => setPadControlMode('dpad')}
              className={`min-h-[32px] flex items-center justify-center gap-1.5 rounded-lg font-medium transition-all ${
                padControlMode === 'dpad'
                  ? 'bg-slate-800 text-sky-300 font-semibold border border-slate-700'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              <SlidersHorizontal className="w-3.5 h-3.5" />
              <span>D-Pad</span>
            </button>
          </div>

          {/* Navigation Pad */}
          {padControlMode === 'joystick' ? (
            <div className="flex flex-col items-center justify-center">
              <div
                {...joystick.pointerProps}
                className="relative w-32 h-32 bg-slate-950 border-2 border-slate-800 rounded-full flex items-center justify-center shadow-inner cursor-grab active:cursor-grabbing touch-none select-none group"
              >
                <div className="absolute inset-0 flex items-center justify-center pointer-events-none">
                  <div className="w-full h-px bg-slate-800/70" />
                  <div className="h-full w-px bg-slate-800/70 absolute" />
                  <div className="w-16 h-16 rounded-full border border-slate-800/70" />
                </div>

                <div
                  className={`w-12 h-12 rounded-full border shadow-xl flex items-center justify-center transition-transform duration-75 pointer-events-none ${
                    joystick.isActive
                      ? 'bg-sky-500 text-white border-sky-300 scale-105'
                      : 'bg-slate-800 text-slate-300 border-slate-600'
                  }`}
                  style={{
                    transform: `translate(${joystick.knobOffset.x}px, ${joystick.knobOffset.y}px)`
                  }}
                >
                  {navMode === 'orbit' ? (
                    <Rotate3d className={`w-5 h-5 ${joystick.isActive ? 'text-white' : 'text-sky-400'}`} />
                  ) : (
                    <Move className={`w-5 h-5 ${joystick.isActive ? 'text-white' : 'text-sky-400'}`} />
                  )}
                </div>
              </div>
            </div>
          ) : (
            <div className="flex flex-col items-center justify-center">
              <div className="relative w-32 h-32 bg-slate-950 border border-slate-800 rounded-2xl p-1 flex items-center justify-center shadow-inner">
                <button
                  {...upPress}
                  aria-label="Camera Up"
                  className="absolute top-1 left-1/2 -translate-x-1/2 w-10 h-9 rounded-xl bg-slate-800 hover:bg-slate-700 active:bg-sky-500 border border-slate-700 text-slate-300 flex items-center justify-center touch-none select-none"
                >
                  <ChevronUp className="w-5 h-5 pointer-events-none" />
                </button>
                <button
                  {...leftPress}
                  aria-label="Camera Left"
                  className="absolute left-1 top-1/2 -translate-y-1/2 w-9 h-10 rounded-xl bg-slate-800 hover:bg-slate-700 active:bg-sky-500 border border-slate-700 text-slate-300 flex items-center justify-center touch-none select-none"
                >
                  <ChevronLeft className="w-5 h-5 pointer-events-none" />
                </button>
                <button
                  onClick={() => {
                    setActivePreset('iso');
                    onResetCamera();
                  }}
                  title="Reset Framing"
                  aria-label="Reset Framing"
                  className="w-9 h-9 rounded-xl bg-sky-500/15 hover:bg-sky-500/30 text-sky-400 border border-sky-500/30 flex items-center justify-center z-10 touch-none"
                >
                  <Maximize2 className="w-4 h-4 pointer-events-none" />
                </button>
                <button
                  {...rightPress}
                  aria-label="Camera Right"
                  className="absolute right-1 top-1/2 -translate-y-1/2 w-9 h-10 rounded-xl bg-slate-800 hover:bg-slate-700 active:bg-sky-500 border border-slate-700 text-slate-300 flex items-center justify-center touch-none select-none"
                >
                  <ChevronRight className="w-5 h-5 pointer-events-none" />
                </button>
                <button
                  {...downPress}
                  aria-label="Camera Down"
                  className="absolute bottom-1 left-1/2 -translate-x-1/2 w-10 h-9 rounded-xl bg-slate-800 hover:bg-slate-700 active:bg-sky-500 border border-slate-700 text-slate-300 flex items-center justify-center touch-none select-none"
                >
                  <ChevronDown className="w-5 h-5 pointer-events-none" />
                </button>
              </div>
            </div>
          )}

          {/* Zoom & Turntable */}
          <div className="grid grid-cols-2 gap-2 pt-2 border-t border-slate-800">
            <button
              {...zoomOutPress}
              className="min-h-[42px] flex items-center justify-center gap-1.5 rounded-xl bg-slate-800 hover:bg-slate-700 active:bg-sky-500 text-slate-200 border border-slate-700 font-medium text-xs active:scale-95 transition-all touch-none select-none"
            >
              <Minus className="w-4 h-4 pointer-events-none" />
              <span className="pointer-events-none">Zoom Out</span>
            </button>

            <button
              {...zoomInPress}
              className="min-h-[42px] flex items-center justify-center gap-1.5 rounded-xl bg-slate-800 hover:bg-slate-700 active:bg-sky-500 text-slate-200 border border-slate-700 font-medium text-xs active:scale-95 transition-all touch-none select-none"
            >
              <Plus className="w-4 h-4 pointer-events-none" />
              <span className="pointer-events-none">Zoom In</span>
            </button>
          </div>

          <div className="grid grid-cols-2 gap-2">
            <button
              onClick={onToggleInspectMode}
              className={`min-h-[42px] flex items-center justify-center gap-1.5 rounded-xl border text-xs font-semibold transition-all active:scale-95 ${
                isInspectMode
                  ? 'bg-indigo-500 text-white border-indigo-400'
                  : 'bg-slate-800 hover:bg-slate-700 text-slate-200 border-slate-700'
              }`}
            >
              <Camera className="w-4 h-4" />
              <span>{isInspectMode ? 'Orbit Lock' : 'Orbit Mode'}</span>
            </button>

            {onToggleAutoRotate && (
              <button
                onClick={onToggleAutoRotate}
                className={`min-h-[42px] flex items-center justify-center gap-1.5 rounded-xl border text-xs font-semibold transition-all active:scale-95 ${
                  autoRotate
                    ? 'bg-sky-500/20 text-sky-300 border-sky-500/50'
                    : 'bg-slate-800 hover:bg-slate-700 text-slate-200 border-slate-700'
                }`}
              >
                <RotateCw className="w-4 h-4" />
                <span>Turntable</span>
              </button>
            )}
          </div>

          {onToggleDepthPreview && (
            <button
              onClick={onToggleDepthPreview}
              aria-pressed={depthPreview}
              className={`min-h-[40px] w-full flex items-center justify-center gap-2 rounded-xl border text-xs font-semibold transition-all active:scale-95 ${
                depthPreview
                  ? 'bg-white text-slate-950 border-slate-200 shadow-sm'
                  : 'bg-slate-800 hover:bg-slate-700 text-slate-200 border-slate-700'
              }`}
            >
              <Contrast className="w-4 h-4" />
              <span>Depth Preview {depthPreview ? 'ON' : 'OFF'}</span>
            </button>
          )}
        </div>
      ) : (
        /* Ultra-Clean Corner Camera Capsule (Solid surface over WebGL, 44px touch targets) */
        <div className="flex items-center gap-1 bg-slate-900/95 border border-slate-800 rounded-2xl p-1 shadow-xl">
          {/* Quick View Presets on Tablet/Desktop */}
          <div className="hidden md:flex items-center gap-1 pr-1 border-r border-slate-800">
            {(['iso', 'front', 'top'] as ViewPreset[]).map(preset => (
              <button
                key={preset}
                onClick={() => handleSelectPreset(preset)}
                className={`h-9 px-2.5 rounded-xl text-xs font-medium capitalize transition-colors ${
                  activePreset === preset
                    ? 'bg-sky-500 text-white font-semibold'
                    : 'text-slate-300 hover:text-white hover:bg-slate-800'
                }`}
              >
                {preset}
              </button>
            ))}
          </div>

          {onToggleMaterialPanel && (
            <button
              onClick={onToggleMaterialPanel}
              aria-pressed={showMaterialPanel}
              title="Open Material Settings (Per-Color Metallic & Roughness)"
              aria-label="Toggle Material Settings"
              className={`h-11 md:h-9 px-2.5 flex items-center gap-1.5 rounded-xl text-xs font-semibold border transition-all active:scale-95 whitespace-nowrap shrink-0 ${
                showMaterialPanel
                  ? 'bg-sky-500 text-white border-sky-400 shadow-sm'
                  : 'bg-slate-800/80 text-slate-300 hover:text-white border-slate-700/70'
              }`}
            >
              <Sliders className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">Materials</span>
            </button>
          )}

          {onToggleDepthPreview && (
            <button
              onClick={onToggleDepthPreview}
              aria-pressed={depthPreview}
              title="Toggle Depth Preview (Grayscale Camera Distance Heatmap)"
              aria-label="Toggle Depth Preview"
              className={`h-11 md:h-9 px-2.5 flex items-center gap-1.5 rounded-xl text-xs font-semibold border transition-all active:scale-95 whitespace-nowrap shrink-0 ${
                depthPreview
                  ? 'bg-slate-100 text-slate-950 border-white shadow-sm'
                  : 'bg-slate-800/80 text-slate-300 hover:text-white border-slate-700/70'
              }`}
            >
              <Contrast className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">Depth Preview</span>
            </button>
          )}

          <button
            onClick={() => {
              setActivePreset('iso');
              onResetCamera();
            }}
            title="Reset Camera Framing"
            aria-label="Reset Camera"
            className="w-11 h-11 md:w-9 md:h-9 flex items-center justify-center rounded-xl text-slate-300 hover:text-white hover:bg-slate-800 active:scale-95 transition-all"
          >
            <Maximize2 className="w-4 h-4" />
          </button>

          <button
            onClick={() => setIsExpanded(true)}
            title="Open 3D Camera & Views Pad"
            aria-label="Open 3D Camera Controls"
            className="w-11 h-11 md:w-9 md:h-9 flex items-center justify-center rounded-xl bg-sky-500/15 hover:bg-sky-500/25 text-sky-400 border border-sky-500/30 active:scale-95 transition-all"
          >
            <Compass className="w-4 h-4" />
          </button>
        </div>
      )}
    </div>
  );
};
