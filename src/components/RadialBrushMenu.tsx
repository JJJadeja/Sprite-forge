import React, { useEffect, useRef, useState } from 'react';
import { CircleDot, X, Check, Sparkles } from 'lucide-react';
import { ToolType, BrushShape } from '../types/sprite';
import { BrushShapeIcon } from './BrushShapeIcon';

interface RadialBrushMenuProps {
  isOpen: boolean;
  onClose: () => void;
  screenPos: { x: number; y: number };
  activeTool: ToolType;
  currentSize: number;
  onSelectSize: (size: number) => void;
  currentShape?: BrushShape;
  onSelectShape?: (shape: BrushShape) => void;
  hapticsEnabled?: boolean;
}

const BRUSH_SIZES = [1, 2, 3, 4, 6, 8, 12, 16];
const QUICK_SHAPES: BrushShape[] = ['square', 'circle', 'diamond', 'cross'];

export const RadialBrushMenu: React.FC<RadialBrushMenuProps> = ({
  isOpen,
  onClose,
  screenPos,
  activeTool,
  currentSize,
  onSelectSize,
  currentShape = 'square',
  onSelectShape,
  hapticsEnabled = true
}) => {
  const [hoveredSize, setHoveredSize] = useState<number | null>(null);
  const [hoveredShape, setHoveredShape] = useState<BrushShape | null>(null);
  const menuRef = useRef<HTMLDivElement>(null);

  // Position clamping so the menu doesn't overflow container/screen boundaries
  const [clampedPos, setClampedPos] = useState<{ x: number; y: number }>({ x: 0, y: 0 });

  useEffect(() => {
    if (!isOpen) return;

    const radius = 105;
    const padding = 16;
    const windowW = typeof window !== 'undefined' ? window.innerWidth : 800;
    const windowH = typeof window !== 'undefined' ? window.innerHeight : 600;

    const safeX = Math.max(radius + padding, Math.min(windowW - radius - padding, screenPos.x));
    const safeY = Math.max(radius + padding, Math.min(windowH - radius - padding, screenPos.y));

    setClampedPos({ x: safeX, y: safeY });
    setHoveredSize(currentSize);
    setHoveredShape(currentShape);

    if (hapticsEnabled && typeof navigator !== 'undefined' && navigator.vibrate) {
      navigator.vibrate(30);
    }
  }, [isOpen, screenPos.x, screenPos.y, currentSize, currentShape, hapticsEnabled]);

  // Close on Escape key
  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const isEraser = activeTool === 'eraser';
  const radius = 88;
  const shapeRadius = 46;

  const handlePickSize = (size: number) => {
    onSelectSize(size);
    if (hapticsEnabled && typeof navigator !== 'undefined' && navigator.vibrate) {
      navigator.vibrate(15);
    }
    onClose();
  };

  const handlePickShape = (shape: BrushShape) => {
    if (onSelectShape) {
      onSelectShape(shape);
      if (hapticsEnabled && typeof navigator !== 'undefined' && navigator.vibrate) {
        navigator.vibrate(15);
      }
    }
  };

  const activeDisplaySize = hoveredSize ?? currentSize;

  return (
    <div
      className="fixed inset-0 z-50 overflow-hidden select-none touch-none"
      onPointerDown={(e) => {
        // If clicking outside the radial segments, close the radial menu
        if (e.target === e.currentTarget) {
          e.stopPropagation();
          onClose();
        }
      }}
      onContextMenu={(e) => {
        e.preventDefault();
        onClose();
      }}
    >
      {/* Translucent Backdrop */}
      <div 
        className="absolute inset-0 bg-black/40 backdrop-blur-[2px] transition-opacity animate-fade-in"
        onClick={onClose}
      />

      {/* Radial Menu Hub */}
      <div
        ref={menuRef}
        className="absolute transition-transform duration-150 ease-out will-change-transform"
        style={{
          left: `${clampedPos.x}px`,
          top: `${clampedPos.y}px`,
          transform: 'translate(-50%, -50%)'
        }}
        onPointerDown={(e) => e.stopPropagation()}
      >
        {/* Decorative Circular Halo Guide */}
        <div 
          className="absolute -inset-24 rounded-full pointer-events-none border border-slate-700/40 shadow-2xl animate-scale-fade"
          style={{
            background: isEraser
              ? 'radial-gradient(circle, rgba(239,68,68,0.12) 0%, rgba(15,23,42,0) 70%)'
              : 'radial-gradient(circle, rgba(56,189,248,0.14) 0%, rgba(15,23,42,0) 70%)'
          }}
        />

        {/* Outer Ring Arc Guides */}
        <svg 
          className="absolute -top-[115px] -left-[115px] w-[230px] h-[230px] pointer-events-none"
          viewBox="0 0 230 230"
        >
          <circle
            cx="115"
            cy="115"
            r={radius}
            fill="none"
            stroke={isEraser ? 'rgba(239, 68, 68, 0.25)' : 'rgba(56, 189, 248, 0.25)'}
            strokeWidth="1.5"
            strokeDasharray="4 6"
          />
          <circle
            cx="115"
            cy="115"
            r={shapeRadius}
            fill="none"
            stroke="rgba(148, 163, 184, 0.18)"
            strokeWidth="1"
          />
        </svg>

        {/* Outer Size Orbit Nodes (8 Sizes) */}
        {BRUSH_SIZES.map((sz, index) => {
          // Angle distribution around 360° (starting top -90deg)
          const angle = (index * (360 / BRUSH_SIZES.length) - 90) * (Math.PI / 180);
          const x = Math.round(Math.cos(angle) * radius);
          const y = Math.round(Math.sin(angle) * radius);
          const isSelected = currentSize === sz;
          const isHovered = hoveredSize === sz;

          return (
            <button
              key={sz}
              onClick={() => handlePickSize(sz)}
              onPointerEnter={() => {
                setHoveredSize(sz);
                if (hapticsEnabled && typeof navigator !== 'undefined' && navigator.vibrate) {
                  navigator.vibrate(8);
                }
              }}
              onPointerLeave={() => setHoveredSize(null)}
              title={`Set ${isEraser ? 'eraser' : 'brush'} size to ${sz}px`}
              style={{
                transform: `translate(${x}px, ${y}px) translate(-50%, -50%)`
              }}
              className={`absolute w-10 h-10 rounded-2xl flex flex-col items-center justify-center font-mono font-bold transition-all duration-150 shadow-xl group ${
                isSelected
                  ? isEraser
                    ? 'bg-rose-500 text-white scale-110 ring-2 ring-rose-300 shadow-rose-500/40'
                    : 'bg-sky-500 text-white scale-110 ring-2 ring-sky-300 shadow-sky-500/40'
                  : isHovered
                  ? 'bg-slate-800 text-white scale-110 border border-slate-600 shadow-lg'
                  : 'bg-slate-900/95 text-slate-300 border border-slate-800 hover:text-white hover:border-slate-700'
              }`}
            >
              <div 
                className={`rounded-full transition-all ${
                  isSelected ? 'bg-white' : 'bg-slate-400 group-hover:bg-white'
                }`}
                style={{
                  width: `${Math.max(3, Math.min(14, sz * 1.5))}px`,
                  height: `${Math.max(3, Math.min(14, sz * 1.5))}px`
                }}
              />
              <span className="text-[10px] leading-none mt-0.5">{sz}px</span>
            </button>
          );
        })}

        {/* Inner Shape Orbit Nodes (4 Shapes: Square, Circle, Diamond, Cross) */}
        {onSelectShape && QUICK_SHAPES.map((shp, index) => {
          // Angle offset between the main size nodes
          const angle = (index * 90 - 45) * (Math.PI / 180);
          const x = Math.round(Math.cos(angle) * shapeRadius);
          const y = Math.round(Math.sin(angle) * shapeRadius);
          const isSelected = currentShape === shp;
          const isHovered = hoveredShape === shp;

          return (
            <button
              key={shp}
              onClick={() => handlePickShape(shp)}
              onPointerEnter={() => {
                setHoveredShape(shp);
                if (hapticsEnabled && typeof navigator !== 'undefined' && navigator.vibrate) {
                  navigator.vibrate(8);
                }
              }}
              onPointerLeave={() => setHoveredShape(null)}
              title={`Switch shape to ${shp}`}
              style={{
                transform: `translate(${x}px, ${y}px) translate(-50%, -50%)`
              }}
              className={`absolute w-7 h-7 rounded-xl flex items-center justify-center transition-all duration-150 shadow-md ${
                isSelected
                  ? 'bg-purple-600 text-white scale-110 ring-1 ring-purple-300 shadow-purple-500/30 font-bold'
                  : isHovered
                  ? 'bg-slate-800 text-purple-300 scale-105 border border-purple-500/40'
                  : 'bg-slate-900/90 text-slate-400 border border-slate-800 hover:text-white'
              }`}
            >
              <BrushShapeIcon shape={shp} className="w-3.5 h-3.5" />
            </button>
          );
        })}

        {/* Center Target & Live Preview Hub */}
        <div
          onClick={onClose}
          title="Click to close radial menu"
          className={`w-14 h-14 rounded-full flex flex-col items-center justify-center cursor-pointer transition-all duration-150 shadow-2xl relative border-2 ${
            isEraser
              ? 'bg-slate-950/95 border-rose-500/60 hover:border-rose-400'
              : 'bg-slate-950/95 border-sky-500/60 hover:border-sky-400'
          }`}
        >
          {/* Live Brush Size Dot Preview */}
          <div
            className={`rounded-full transition-all duration-150 ${
              isEraser ? 'bg-rose-400' : 'bg-sky-400'
            }`}
            style={{
              width: `${Math.max(4, Math.min(22, activeDisplaySize * 2))}px`,
              height: `${Math.max(4, Math.min(22, activeDisplaySize * 2))}px`
            }}
          />

          <span className="font-mono text-[10px] font-bold text-white mt-1 leading-tight">
            {activeDisplaySize}px
          </span>

          <span className="text-[8px] font-medium text-slate-400 uppercase tracking-wider leading-none">
            {isEraser ? 'Eraser' : 'Brush'}
          </span>

          {/* Close indicator */}
          <button
            onClick={(e) => {
              e.stopPropagation();
              onClose();
            }}
            className="absolute -top-1 -right-1 w-4 h-4 rounded-full bg-slate-800 hover:bg-slate-700 text-slate-400 hover:text-white flex items-center justify-center border border-slate-700 shadow"
          >
            <X className="w-2.5 h-2.5" />
          </button>
        </div>

        {/* Bottom Tooltip Guidance */}
        <div className="absolute top-24 left-1/2 -translate-x-1/2 whitespace-nowrap px-2.5 py-1 rounded-full bg-slate-900/95 border border-slate-800/90 shadow-lg text-[10px] text-slate-300 font-medium flex items-center gap-1.5 pointer-events-none">
          <CircleDot className="w-3 h-3 text-sky-400 shrink-0" />
          <span>Tap size node to apply</span>
        </div>
      </div>
    </div>
  );
};
