import React, { useState, useEffect, useRef, useMemo } from 'react';
import { Frame } from '../types/sprite';
import {
  generateMorphFrames,
  interpolateLayerPixels,
  getFrameCompositePixels
} from '../utils/morphUtils';
import {
  SHATTER_STYLES,
  FACTION_GENES,
  GEAR_HEADS,
  GEAR_WEAPONS,
  FactionGeneId,
  GearHeadId,
  GearWeaponId,
  ShatterStyleId,
  choreographFingerPath,
  generateShatterFrames,
  generateSwapGearVariant,
  generateSwapGearSquad
} from '../utils/creativeEngines';
import {
  GitFork,
  X,
  Play,
  Pause,
  ArrowRight,
  Sparkles,
  Copy,
  ArrowLeftRight,
  Wand2,
  Flame,
  Shield,
  Users,
  Trash2
} from 'lucide-react';

interface KeyframeMorphModalProps {
  isOpen: boolean;
  onClose: () => void;
  frames: Frame[];
  currentFrameIndex: number;
  width: number;
  height: number;
  onAddMorphFrames: (newFrames: Frame[], insertAfterIndex?: number) => void;
  onDuplicateFrame?: (index: number) => void;
}

type StudioTab = 'morph' | 'puppet' | 'shatter' | 'gear';

export const KeyframeMorphModal: React.FC<KeyframeMorphModalProps> = ({
  isOpen,
  onClose,
  frames,
  currentFrameIndex,
  width,
  height,
  onAddMorphFrames,
  onDuplicateFrame
}) => {
  const [activeTab, setActiveTab] = useState<StudioTab>('morph');

  // Morph states
  const [frameAIndex, setFrameAIndex] = useState<number>(() =>
    Math.min(Math.max(0, currentFrameIndex), Math.max(0, frames.length - 1))
  );
  const [frameBIndex, setFrameBIndex] = useState<number>(() =>
    frames.length > 1 ? (currentFrameIndex + 1) % frames.length : 0
  );
  const [steps, setSteps] = useState<number>(3);
  const [style, setStyle] = useState<'blend' | 'dither'>('blend');
  const [insertPosition, setInsertPosition] = useState<'between' | 'end'>('between');
  const [previewStep, setPreviewStep] = useState<number>(0);
  const [isPlaying, setIsPlaying] = useState<boolean>(true);
  const previewCanvasRef = useRef<HTMLCanvasElement>(null);

  // Engine #1: Finger Puppet states
  const [puppetPath, setPuppetPath] = useState<{ x: number; y: number }[]>([]);
  const [isDrawingPath, setIsDrawingPath] = useState<boolean>(false);
  const [puppetFramesCount, setPuppetFramesCount] = useState<number>(6);
  const [puppetSquash, setPuppetSquash] = useState<boolean>(true);
  const [puppetSmear, setPuppetSmear] = useState<boolean>(true);
  const [puppetAutoSfx, setPuppetAutoSfx] = useState<boolean>(true);
  const puppetCanvasRef = useRef<HTMLCanvasElement>(null);

  // Engine #3: Swap-Gear Genetics states
  const [geneId, setGeneId] = useState<FactionGeneId>('royal_gold');
  const [headId, setHeadId] = useState<GearHeadId>('crown');
  const [weaponId, setWeaponId] = useState<GearWeaponId>('sword');
  const gearPreviewCanvasRef = useRef<HTMLCanvasElement>(null);

  const activeFrame = useMemo(
    () => frames[Math.min(Math.max(0, currentFrameIndex), Math.max(0, frames.length - 1))] || frames[0],
    [frames, currentFrameIndex]
  );

  // Sync frame indices when modal opens
  useEffect(() => {
    if (isOpen) {
      const idxA = Math.min(Math.max(0, currentFrameIndex), Math.max(0, frames.length - 1));
      setFrameAIndex(idxA);
      setFrameBIndex(frames.length > 1 ? (idxA + 1) % frames.length : 0);
      setPreviewStep(0);
      setIsPlaying(true);
    }
  }, [isOpen, currentFrameIndex, frames.length]);

  // Morph preview animation loop
  useEffect(() => {
    if (!isOpen || activeTab !== 'morph' || !isPlaying || frames.length < 2) return;
    const totalSteps = steps + 2;
    const interval = setInterval(() => {
      setPreviewStep(prev => (prev + 1) % totalSteps);
    }, 200);
    return () => clearInterval(interval);
  }, [isOpen, activeTab, isPlaying, steps, frames.length]);

  // Render live Morph preview canvas
  useEffect(() => {
    if (!isOpen || activeTab !== 'morph' || frames.length < 2) return;
    const canvas = previewCanvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.imageSmoothingEnabled = false;

    const frameA = frames[frameAIndex] || frames[0];
    const frameB = frames[frameBIndex] || frames[1] || frames[0];

    let pixelsToRender: string[];
    if (previewStep === 0) {
      pixelsToRender = getFrameCompositePixels(frameA, width, height);
    } else if (previewStep === steps + 1) {
      pixelsToRender = getFrameCompositePixels(frameB, width, height);
    } else {
      const t = previewStep / (steps + 1);
      const compositeA = getFrameCompositePixels(frameA, width, height);
      const compositeB = getFrameCompositePixels(frameB, width, height);
      pixelsToRender = interpolateLayerPixels(compositeA, compositeB, t, width, height, style);
    }

    const scaleX = canvas.width / width;
    const scaleY = canvas.height / height;
    for (let y = 0; y < height; y++) {
      for (let x = 0; x < width; x++) {
        const color = pixelsToRender[y * width + x];
        if (color) {
          ctx.fillStyle = color;
          ctx.fillRect(x * scaleX, y * scaleY, scaleX, scaleY);
        }
      }
    }
  }, [isOpen, activeTab, frames, frameAIndex, frameBIndex, previewStep, steps, style, width, height]);

  // Render Finger Puppet Motion Pad canvas
  useEffect(() => {
    if (!isOpen || activeTab !== 'puppet' || !activeFrame) return;
    const canvas = puppetCanvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.imageSmoothingEnabled = false;

    // Ghosted source frame in center
    const pixels = getFrameCompositePixels(activeFrame, width, height);
    const sx = (canvas.width * 0.6) / width;
    const sy = (canvas.height * 0.6) / height;
    const ox = canvas.width * 0.2;
    const oy = canvas.height * 0.2;

    ctx.save();
    ctx.globalAlpha = 0.35;
    for (let y = 0; y < height; y++) {
      for (let x = 0; x < width; x++) {
        const col = pixels[y * width + x];
        if (col) {
          ctx.fillStyle = col;
          ctx.fillRect(ox + x * sx, oy + y * sy, Math.ceil(sx), Math.ceil(sy));
        }
      }
    }
    ctx.restore();

    // Subtle crosshair guides
    ctx.strokeStyle = 'rgba(148, 163, 184, 0.2)';
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(canvas.width / 2, 0);
    ctx.lineTo(canvas.width / 2, canvas.height);
    ctx.moveTo(0, canvas.height / 2);
    ctx.lineTo(canvas.width, canvas.height / 2);
    ctx.stroke();

    // Drawn finger path
    if (puppetPath.length >= 2) {
      ctx.strokeStyle = '#38bdf8';
      ctx.lineWidth = 3;
      ctx.lineCap = 'round';
      ctx.lineJoin = 'round';
      ctx.beginPath();
      puppetPath.forEach((pt, idx) => {
        const px = pt.x * canvas.width;
        const py = pt.y * canvas.height;
        if (idx === 0) ctx.moveTo(px, py);
        else ctx.lineTo(px, py);
      });
      ctx.stroke();

      const startPt = puppetPath[0];
      const endPt = puppetPath[puppetPath.length - 1];
      ctx.fillStyle = '#34d399';
      ctx.beginPath();
      ctx.arc(startPt.x * canvas.width, startPt.y * canvas.height, 5, 0, Math.PI * 2);
      ctx.fill();

      ctx.fillStyle = '#facc15';
      ctx.beginPath();
      ctx.arc(endPt.x * canvas.width, endPt.y * canvas.height, 5, 0, Math.PI * 2);
      ctx.fill();
    }
  }, [isOpen, activeTab, activeFrame, puppetPath, width, height]);

  // Render Swap-Gear preview canvas
  useEffect(() => {
    if (!isOpen || activeTab !== 'gear' || !activeFrame) return;
    const canvas = gearPreviewCanvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.imageSmoothingEnabled = false;

    const previewFrame = generateSwapGearVariant(activeFrame, width, height, geneId, headId, weaponId);
    const pixels = getFrameCompositePixels(previewFrame, width, height);
    const sx = canvas.width / width;
    const sy = canvas.height / height;
    for (let y = 0; y < height; y++) {
      for (let x = 0; x < width; x++) {
        const col = pixels[y * width + x];
        if (col) {
          ctx.fillStyle = col;
          ctx.fillRect(x * sx, y * sy, Math.ceil(sx), Math.ceil(sy));
        }
      }
    }
  }, [isOpen, activeTab, activeFrame, geneId, headId, weaponId, width, height]);

  if (!isOpen) return null;

  const handleSwapKeyframes = () => {
    const temp = frameAIndex;
    setFrameAIndex(frameBIndex);
    setFrameBIndex(temp);
  };

  const handleGenerateMorph = () => {
    if (frames.length < 2) return;
    const frameA = frames[frameAIndex];
    const frameB = frames[frameBIndex];
    if (!frameA || !frameB) return;

    const newFrames = generateMorphFrames(
      frameA,
      frameB,
      steps,
      style,
      width,
      height,
      frameAIndex,
      frameBIndex
    );

    const insertIdx = insertPosition === 'between' ? frameAIndex : undefined;
    onAddMorphFrames(newFrames, insertIdx);
    onClose();
  };

  const recordPointer = (e: React.PointerEvent<HTMLCanvasElement>, start: boolean) => {
    const canvas = puppetCanvasRef.current;
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    const nx = Math.max(0.05, Math.min(0.95, (e.clientX - rect.left) / Math.max(1, rect.width)));
    const ny = Math.max(0.05, Math.min(0.95, (e.clientY - rect.top) / Math.max(1, rect.height)));
    if (start) {
      setIsDrawingPath(true);
      setPuppetPath([{ x: nx, y: ny }]);
    } else if (isDrawingPath) {
      setPuppetPath(prev => {
        const last = prev[prev.length - 1];
        if (!last || Math.hypot(nx - last.x, ny - last.y) > 0.018) {
          return [...prev, { x: nx, y: ny }];
        }
        return prev;
      });
    }
  };

  const handleChoreograph = () => {
    if (!activeFrame || puppetPath.length < 2) return;
    const generated = choreographFingerPath(activeFrame, width, height, puppetPath, {
      frameCount: puppetFramesCount,
      squashStretch: puppetSquash,
      addSmearTrail: puppetSmear,
      autoAttachSfx: puppetAutoSfx
    });
    if (generated.length > 0) {
      onAddMorphFrames(generated, currentFrameIndex);
      onClose();
    }
  };

  const handleShatter = (styleId: ShatterStyleId) => {
    if (!activeFrame) return;
    const generated = generateShatterFrames(activeFrame, width, height, styleId, 6);
    if (generated.length > 0) {
      onAddMorphFrames(generated, currentFrameIndex);
      onClose();
    }
  };

  const handleSpawnGearVariant = () => {
    if (!activeFrame) return;
    const variant = generateSwapGearVariant(activeFrame, width, height, geneId, headId, weaponId);
    onAddMorphFrames([variant], currentFrameIndex);
    onClose();
  };

  const handleSpawnSquad = () => {
    if (!activeFrame) return;
    const squad = generateSwapGearSquad(activeFrame, width, height);
    if (squad.length > 0) {
      onAddMorphFrames(squad, currentFrameIndex);
      onClose();
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-3 sm:p-4 select-none animate-fade-in"
      onPointerDown={e => e.stopPropagation()}
    >
      <div
        className="bg-slate-900 border border-slate-700/80 rounded-2xl w-full max-w-lg shadow-2xl flex flex-col max-h-[92vh] overflow-hidden"
        onClick={e => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-center justify-between px-4 py-3 border-b border-slate-800 bg-slate-950/60">
          <div className="flex items-center gap-2">
            <div className="p-1.5 rounded-xl bg-purple-500/20 text-purple-400 border border-purple-500/30">
              <Sparkles className="w-4 h-4" />
            </div>
            <div>
              <h3 className="font-bold text-sm text-white">ShilpyPix Motion & FX Lab</h3>
              <p className="text-[11px] text-slate-400">
                Morph tweening, Finger Puppet curves, Shatter physics & Swap-Gear genetics
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800 transition-colors"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Engine Mode Tabs */}
        <div className="grid grid-cols-4 gap-1 px-4 pt-3 pb-1 bg-slate-950/30 border-b border-slate-800/80">
          {(
            [
              { id: 'morph', label: 'Morph', icon: GitFork },
              { id: 'puppet', label: 'Puppet', icon: Wand2 },
              { id: 'shatter', label: 'Shatter', icon: Flame },
              { id: 'gear', label: 'Swap-Gear', icon: Shield }
            ] as const
          ).map(tab => {
            const Icon = tab.icon;
            const active = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id)}
                className={`flex items-center justify-center gap-1 py-2 px-2 rounded-t-xl text-[11px] font-bold transition-colors border-b-2 ${
                  active
                    ? 'bg-slate-800/90 text-sky-300 border-sky-400'
                    : 'text-slate-400 hover:text-white border-transparent hover:bg-slate-800/40'
                }`}
              >
                <Icon className="w-3.5 h-3.5 shrink-0" />
                <span className="truncate">{tab.label}</span>
              </button>
            );
          })}
        </div>

        {/* Modal Body */}
        <div className="p-4 overflow-y-auto space-y-4 text-xs">
          {activeTab === 'morph' && (
            <>
              {frames.length < 2 ? (
                <div className="p-4 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-200 text-center space-y-3">
                  <p className="font-medium text-xs">
                    Keyframe morphing requires at least 2 keyframes to interpolate between. Or switch tabs above to try Finger Puppet, Shatter Lab, or Swap-Gear on a single frame!
                  </p>
                  {onDuplicateFrame && (
                    <button
                      onClick={() => {
                        onDuplicateFrame(0);
                        setFrameAIndex(0);
                        setFrameBIndex(1);
                      }}
                      className="px-3 py-1.5 rounded-xl bg-amber-500 hover:bg-amber-400 text-slate-950 font-bold text-xs inline-flex items-center gap-1.5 transition-all shadow-md active:scale-95"
                    >
                      <Copy className="w-3.5 h-3.5" />
                      <span>Duplicate Current Frame as Keyframe 2</span>
                    </button>
                  )}
                </div>
              ) : (
                <>
                  {/* Keyframe Selection Row */}
                  <div className="grid grid-cols-1 sm:grid-cols-5 gap-2 items-center">
                    <div className="sm:col-span-2 space-y-1">
                      <label className="text-[11px] font-semibold text-slate-400 flex items-center justify-between">
                        <span>Start Frame (A)</span>
                        <span className="text-[10px] text-sky-400 font-mono">0%</span>
                      </label>
                      <select
                        value={frameAIndex}
                        onChange={e => setFrameAIndex(Number(e.target.value))}
                        className="w-full bg-slate-800 border border-slate-700 rounded-xl px-2.5 py-1.5 text-xs text-white font-medium focus:border-purple-500 outline-none"
                      >
                        {frames.map((f, i) => (
                          <option key={f.id} value={i}>
                            {i + 1}. {f.name}
                          </option>
                        ))}
                      </select>
                    </div>

                    <div className="sm:col-span-1 flex items-center justify-center pt-2 sm:pt-4">
                      <button
                        onClick={handleSwapKeyframes}
                        title="Swap Start and End Keyframes"
                        className="p-2 rounded-xl bg-slate-800/80 hover:bg-slate-700 text-slate-300 hover:text-white border border-slate-700/60 transition-all active:scale-95"
                      >
                        <ArrowLeftRight className="w-4 h-4 text-purple-400" />
                      </button>
                    </div>

                    <div className="sm:col-span-2 space-y-1">
                      <label className="text-[11px] font-semibold text-slate-400 flex items-center justify-between">
                        <span>Target Frame (B)</span>
                        <span className="text-[10px] text-purple-400 font-mono">100%</span>
                      </label>
                      <select
                        value={frameBIndex}
                        onChange={e => setFrameBIndex(Number(e.target.value))}
                        className="w-full bg-slate-800 border border-slate-700 rounded-xl px-2.5 py-1.5 text-xs text-white font-medium focus:border-purple-500 outline-none"
                      >
                        {frames.map((f, i) => (
                          <option key={f.id} value={i}>
                            {i + 1}. {f.name}
                          </option>
                        ))}
                      </select>
                    </div>
                  </div>

                  {/* Live Morph Preview Box */}
                  <div className="bg-slate-950/80 border border-slate-800 rounded-xl p-3 flex flex-col sm:flex-row items-center gap-3">
                    <div className="relative w-28 h-28 bg-slate-900 border border-slate-700 rounded-lg overflow-hidden flex items-center justify-center checker-bg shrink-0 shadow-inner">
                      <canvas
                        ref={previewCanvasRef}
                        width={96}
                        height={96}
                        className="w-full h-full pixel-canvas"
                        style={{ imageRendering: 'pixelated' }}
                      />
                      <div className="absolute top-1 left-1 bg-black/75 px-1.5 py-0.5 rounded text-[9px] font-mono text-purple-300 font-bold backdrop-blur-xs">
                        {previewStep === 0
                          ? 'Keyframe A'
                          : previewStep === steps + 1
                          ? 'Keyframe B'
                          : `Step ${previewStep}/${steps}`}
                      </div>
                    </div>

                    <div className="flex-1 space-y-2 w-full">
                      <div className="flex items-center justify-between text-[11px]">
                        <span className="text-slate-400 font-semibold">Preview Sequence</span>
                        <button
                          onClick={() => setIsPlaying(!isPlaying)}
                          className="px-2 py-0.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 flex items-center gap-1 text-[10px] font-medium transition-colors"
                        >
                          {isPlaying ? (
                            <Pause className="w-3 h-3 text-amber-400" />
                          ) : (
                            <Play className="w-3 h-3 text-emerald-400" />
                          )}
                          <span>{isPlaying ? 'Pause' : 'Play'}</span>
                        </button>
                      </div>

                      <input
                        type="range"
                        min={0}
                        max={steps + 1}
                        value={previewStep}
                        onChange={e => {
                          setIsPlaying(false);
                          setPreviewStep(Number(e.target.value));
                        }}
                        className="w-full accent-purple-500 h-1.5 bg-slate-800 rounded-lg cursor-pointer"
                      />

                      <div className="flex items-center justify-between text-[10px] font-mono text-slate-500">
                        <span className={previewStep === 0 ? 'text-sky-400 font-bold' : ''}>A (0%)</span>
                        <span
                          className={
                            previewStep > 0 && previewStep < steps + 1 ? 'text-purple-300 font-bold' : ''
                          }
                        >
                          {previewStep > 0 && previewStep < steps + 1
                            ? `Morph ${Math.round((previewStep / (steps + 1)) * 100)}%`
                            : 'In-Betweens'}
                        </span>
                        <span className={previewStep === steps + 1 ? 'text-purple-400 font-bold' : ''}>
                          B (100%)
                        </span>
                      </div>
                    </div>
                  </div>

                  {/* In-Between Frames Count (Steps) */}
                  <div className="space-y-1.5">
                    <div className="flex items-center justify-between">
                      <span className="font-semibold text-slate-300 text-xs">Number of In-Between Frames</span>
                      <span className="font-mono text-purple-400 font-bold bg-purple-500/10 px-2 py-0.5 rounded border border-purple-500/20">
                        {steps} {steps === 1 ? 'frame' : 'frames'}
                      </span>
                    </div>
                    <div className="flex items-center gap-3">
                      <input
                        type="range"
                        min="1"
                        max="8"
                        step="1"
                        value={steps}
                        onChange={e => {
                          setSteps(Number(e.target.value));
                          setPreviewStep(0);
                        }}
                        className="flex-1 accent-purple-500 h-1.5 bg-slate-800 rounded-lg cursor-pointer"
                      />
                      <div className="flex items-center gap-1">
                        {[1, 2, 3, 5].map(st => (
                          <button
                            key={st}
                            onClick={() => {
                              setSteps(st);
                              setPreviewStep(0);
                            }}
                            className={`w-6 h-6 rounded-lg text-[10px] font-mono font-bold transition-all ${
                              steps === st
                                ? 'bg-purple-500 text-white shadow-sm'
                                : 'bg-slate-800 text-slate-400 hover:text-white'
                            }`}
                          >
                            {st}
                          </button>
                        ))}
                      </div>
                    </div>
                  </div>

                  {/* Morph Algorithm Style */}
                  <div className="space-y-1.5">
                    <span className="font-semibold text-slate-300 text-xs block">Interpolation Algorithm</span>
                    <div className="grid grid-cols-2 gap-2">
                      <button
                        onClick={() => setStyle('blend')}
                        className={`p-2.5 rounded-xl border text-left transition-all ${
                          style === 'blend'
                            ? 'bg-purple-500/15 border-purple-500/50 text-white shadow-sm'
                            : 'bg-slate-800/50 border-slate-700/60 text-slate-400 hover:text-white hover:bg-slate-800'
                        }`}
                      >
                        <div className="font-bold text-xs flex items-center justify-between mb-0.5">
                          <span>Smooth Blend</span>
                          {style === 'blend' && <Sparkles className="w-3.5 h-3.5 text-purple-400" />}
                        </div>
                        <p className="text-[10px] text-slate-400 leading-tight">
                          Linear color cross-fade for smooth shape transitions.
                        </p>
                      </button>

                      <button
                        onClick={() => setStyle('dither')}
                        className={`p-2.5 rounded-xl border text-left transition-all ${
                          style === 'dither'
                            ? 'bg-purple-500/15 border-purple-500/50 text-white shadow-sm'
                            : 'bg-slate-800/50 border-slate-700/60 text-slate-400 hover:text-white hover:bg-slate-800'
                        }`}
                      >
                        <div className="font-bold text-xs flex items-center justify-between mb-0.5">
                          <span>Dither Dissolve</span>
                          {style === 'dither' && <Sparkles className="w-3.5 h-3.5 text-purple-400" />}
                        </div>
                        <p className="text-[10px] text-slate-400 leading-tight">
                          Retro 4×4 Bayer ordered matrix dissolution for pixel art.
                        </p>
                      </button>
                    </div>
                  </div>

                  {/* Insertion Placement */}
                  <div className="space-y-1.5">
                    <span className="font-semibold text-slate-300 text-xs block">Insert Location</span>
                    <div className="flex items-center gap-2">
                      <button
                        onClick={() => setInsertPosition('between')}
                        className={`flex-1 py-1.5 px-2.5 rounded-xl border text-xs font-medium transition-all ${
                          insertPosition === 'between'
                            ? 'bg-sky-500/15 border-sky-500/50 text-sky-300 font-bold'
                            : 'bg-slate-800 border-slate-700 text-slate-400 hover:text-white'
                        }`}
                      >
                        After Frame {frameAIndex + 1}
                      </button>

                      <button
                        onClick={() => setInsertPosition('end')}
                        className={`flex-1 py-1.5 px-2.5 rounded-xl border text-xs font-medium transition-all ${
                          insertPosition === 'end'
                            ? 'bg-sky-500/15 border-sky-500/50 text-sky-300 font-bold'
                            : 'bg-slate-800 border-slate-700 text-slate-400 hover:text-white'
                        }`}
                      >
                        Append to End
                      </button>
                    </div>
                  </div>
                </>
              )}
            </>
          )}

          {activeTab === 'puppet' && (
            <div className="space-y-3">
              <div className="p-3 rounded-xl bg-sky-500/10 border border-sky-500/25 text-sky-200 text-[11px]">
                Draw a motion arc (dash, hop arc, or dodge swoop) on the pad below. Your sprite is automatically animated along the stroke with velocity squash-stretch, motion smear trails, and chiptune SFX!
              </div>

              <div className="flex flex-col sm:flex-row gap-3 items-center">
                <div className="relative w-48 h-48 rounded-xl border-2 border-slate-700 bg-slate-950 overflow-hidden shrink-0">
                  <canvas
                    ref={puppetCanvasRef}
                    width={192}
                    height={192}
                    className="w-full h-full cursor-crosshair touch-none"
                    onPointerDown={e => {
                      e.currentTarget.setPointerCapture(e.pointerId);
                      recordPointer(e, true);
                    }}
                    onPointerMove={e => recordPointer(e, false)}
                    onPointerUp={() => setIsDrawingPath(false)}
                    onPointerCancel={() => setIsDrawingPath(false)}
                  />
                  {puppetPath.length < 2 && (
                    <div className="pointer-events-none absolute inset-x-0 bottom-2 text-center text-[10px] font-mono text-sky-300/80">
                      Drag finger or mouse here
                    </div>
                  )}
                </div>

                <div className="flex-1 w-full space-y-2.5">
                  <div>
                    <div className="text-[11px] font-semibold text-slate-300 mb-1">Generated Frames</div>
                    <div className="grid grid-cols-3 gap-1.5">
                      {[4, 6, 8].map(n => (
                        <button
                          key={n}
                          onClick={() => setPuppetFramesCount(n)}
                          className={`py-1.5 rounded-lg font-mono text-xs font-bold border ${
                            puppetFramesCount === n
                              ? 'bg-sky-500 text-slate-950 border-sky-400'
                              : 'bg-slate-800 text-slate-300 border-slate-700'
                          }`}
                        >
                          {n}f
                        </button>
                      ))}
                    </div>
                  </div>

                  <div className="space-y-1.5">
                    <label className="flex items-center justify-between p-2 rounded-lg bg-slate-800/70 border border-slate-700/70 cursor-pointer">
                      <span className="text-[11px] text-slate-200 font-medium">Squash & Stretch</span>
                      <input
                        type="checkbox"
                        checked={puppetSquash}
                        onChange={e => setPuppetSquash(e.target.checked)}
                        className="accent-sky-500"
                      />
                    </label>
                    <label className="flex items-center justify-between p-2 rounded-lg bg-slate-800/70 border border-slate-700/70 cursor-pointer">
                      <span className="text-[11px] text-slate-200 font-medium">Velocity Smear Trail</span>
                      <input
                        type="checkbox"
                        checked={puppetSmear}
                        onChange={e => setPuppetSmear(e.target.checked)}
                        className="accent-sky-500"
                      />
                    </label>
                    <label className="flex items-center justify-between p-2 rounded-lg bg-slate-800/70 border border-slate-700/70 cursor-pointer">
                      <span className="text-[11px] text-slate-200 font-medium">Auto-Attach Chiptune SFX</span>
                      <input
                        type="checkbox"
                        checked={puppetAutoSfx}
                        onChange={e => setPuppetAutoSfx(e.target.checked)}
                        className="accent-sky-500"
                      />
                    </label>
                  </div>

                  {puppetPath.length > 0 && (
                    <button
                      onClick={() => setPuppetPath([])}
                      className="w-full py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 text-[11px] font-semibold flex items-center justify-center gap-1"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                      <span>Clear Motion Curve</span>
                    </button>
                  )}
                </div>
              </div>
            </div>
          )}

          {activeTab === 'shatter' && (
            <div className="space-y-3">
              <div className="p-3 rounded-xl bg-amber-500/10 border border-amber-500/25 text-amber-200 text-[11px]">
                Pick a fracture mode to explode the active frame into 6 ballistic pixel-physics keyframes with gravity bounce & matched hit SFX.
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                {SHATTER_STYLES.map(s => (
                  <button
                    key={s.id}
                    onClick={() => handleShatter(s.id)}
                    className="p-3 rounded-xl bg-slate-800/80 hover:bg-slate-800 border border-slate-700 hover:border-amber-400/60 text-left transition-all active:scale-95 group"
                  >
                    <div className="flex items-center justify-between mb-1">
                      <span className="font-bold text-xs text-white group-hover:text-amber-300">
                        {s.label}
                      </span>
                      <Flame className="w-4 h-4 text-amber-400" />
                    </div>
                    <p className="text-[10px] text-slate-400 leading-snug">
                      {s.id === 'crumble' && 'Heavy brick gravity bursts with floor bounce & crunch SFX.'}
                      {s.id === 'bisect' && 'Clean diagonal katana slash flash & two-half drift + slash SFX.'}
                      {s.id === 'frost' && 'High-velocity icy sapphire crystal shard explosion.'}
                      {s.id === 'coin' && 'Gold fountain pop eruption with coin chime SFX.'}
                    </p>
                  </button>
                ))}
              </div>
            </div>
          )}

          {activeTab === 'gear' && (
            <div className="space-y-3">
              <div className="flex flex-col sm:flex-row items-center gap-3 p-3 rounded-xl bg-slate-950/80 border border-slate-800">
                <div className="w-24 h-24 rounded-xl border border-slate-700 bg-slate-900 checker-bg shrink-0 overflow-hidden">
                  <canvas
                    ref={gearPreviewCanvasRef}
                    width={96}
                    height={96}
                    className="w-full h-full pixel-canvas"
                    style={{ imageRendering: 'pixelated' }}
                  />
                </div>
                <div className="flex-1 text-[11px] text-slate-300 space-y-1">
                  <div className="font-bold text-white text-xs">Swap-Gear Genetics Forge</div>
                  <p className="text-slate-400 leading-snug">
                    Recolors armor hues by faction gene, snaps pixel headgear & weapon sprites onto your hero, or generates a full 5-Hero Squad in one tap.
                  </p>
                </div>
              </div>

              <div className="space-y-1.5">
                <span className="text-[11px] font-semibold text-slate-300 block">Faction Color Gene</span>
                <div className="flex flex-wrap gap-1.5">
                  {FACTION_GENES.map(g => (
                    <button
                      key={g.id}
                      onClick={() => setGeneId(g.id)}
                      className={`px-2.5 py-1.5 rounded-lg border text-[11px] font-semibold flex items-center gap-1.5 transition-all ${
                        geneId === g.id
                          ? 'bg-sky-500/20 border-sky-400 text-white'
                          : 'bg-slate-800 border-slate-700 text-slate-400 hover:text-white'
                      }`}
                    >
                      <span
                        className="w-2.5 h-2.5 rounded-full shrink-0"
                        style={{ backgroundColor: g.primary }}
                      />
                      <span>{g.label}</span>
                    </button>
                  ))}
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <span className="text-[11px] font-semibold text-slate-300 block">Headgear</span>
                  <div className="flex flex-wrap gap-1">
                    {GEAR_HEADS.map(h => (
                      <button
                        key={h.id}
                        onClick={() => setHeadId(h.id)}
                        className={`px-2 py-1 rounded-lg border text-[11px] font-medium ${
                          headId === h.id
                            ? 'bg-purple-500/25 border-purple-400 text-white'
                            : 'bg-slate-800 border-slate-700 text-slate-400 hover:text-white'
                        }`}
                      >
                        {h.label}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="space-y-1">
                  <span className="text-[11px] font-semibold text-slate-300 block">Weapon</span>
                  <div className="flex flex-wrap gap-1">
                    {GEAR_WEAPONS.map(w => (
                      <button
                        key={w.id}
                        onClick={() => setWeaponId(w.id)}
                        className={`px-2 py-1 rounded-lg border text-[11px] font-medium ${
                          weaponId === w.id
                            ? 'bg-emerald-500/25 border-emerald-400 text-white'
                            : 'bg-slate-800 border-slate-700 text-slate-400 hover:text-white'
                        }`}
                      >
                        {w.label}
                      </button>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>

        {/* Modal Footer */}
        <div className="flex items-center justify-between gap-2 px-4 py-3 border-t border-slate-800 bg-slate-950/80">
          <button
            onClick={onClose}
            className="px-3 py-1.5 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800 text-xs font-medium transition-colors"
          >
            Cancel
          </button>

          {activeTab === 'morph' && frames.length >= 2 && (
            <button
              onClick={handleGenerateMorph}
              className="px-4 py-2 rounded-xl bg-gradient-to-r from-purple-600 to-sky-600 hover:from-purple-500 hover:to-sky-500 text-white font-bold text-xs flex items-center gap-1.5 shadow-lg shadow-purple-950/50 transition-all active:scale-95"
            >
              <Sparkles className="w-3.5 h-3.5" />
              <span>Generate & Add {steps} {steps === 1 ? 'Frame' : 'Frames'}</span>
              <ArrowRight className="w-3.5 h-3.5" />
            </button>
          )}

          {activeTab === 'puppet' && (
            <button
              disabled={puppetPath.length < 2}
              onClick={handleChoreograph}
              className="px-4 py-2 rounded-xl bg-sky-500 hover:bg-sky-400 disabled:opacity-40 text-slate-950 font-bold text-xs flex items-center gap-1.5 shadow-lg transition-all active:scale-95"
            >
              <Wand2 className="w-3.5 h-3.5" />
              <span>Choreograph {puppetFramesCount} Frames</span>
            </button>
          )}

          {activeTab === 'gear' && (
            <div className="flex items-center gap-2">
              <button
                onClick={handleSpawnGearVariant}
                className="px-3 py-2 rounded-xl bg-purple-600 hover:bg-purple-500 text-white font-bold text-xs flex items-center gap-1 transition-all active:scale-95"
              >
                <Shield className="w-3.5 h-3.5" />
                <span>Add Variant</span>
              </button>
              <button
                onClick={handleSpawnSquad}
                className="px-3 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-bold text-xs flex items-center gap-1 transition-all active:scale-95"
              >
                <Users className="w-3.5 h-3.5" />
                <span>1-Tap 5-Hero Squad</span>
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
