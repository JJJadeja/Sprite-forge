import React, { useState, useRef, useEffect } from 'react';
import {
  Undo2,
  Redo2,
  Download,
  ChevronLeft,
  Smartphone,
  Package,
  Cloud,
  Grid3X3,
  Maximize2,
  MoreVertical,
  Box,
  Paintbrush,
  Magnet,
  FolderArchive,
  Github,
  Shapes
} from 'lucide-react';
import { Project, ToolSettings } from '../types/sprite';
import { downloadAppSourceZip } from '../utils/appSourceDownload';

interface HeaderProps {
  project: Project;
  onUpdateProjectName: (name: string) => void;
  mode: '2d' | '3d';
  onChangeMode: (mode: '2d' | '3d') => void;
  canUndo: boolean;
  canRedo: boolean;
  onUndo: () => void;
  onRedo: () => void;
  onOpenExport: () => void;
  onOpenApkBundle: () => void;
  onOpenGitHubPush?: () => void;
  onOpenGesturesGuide: () => void;
  onBackToDashboard: () => void;
  onOpenBackups?: () => void;
  isBackingUp?: boolean;
  isZenMode: boolean;
  onToggleZenMode: () => void;
  onOpenGridMenu: () => void;
  onOpenIconGallery?: () => void;
  toolSettings: ToolSettings;
}

export const Header: React.FC<HeaderProps> = ({
  project,
  onUpdateProjectName,
  mode,
  onChangeMode,
  canUndo,
  canRedo,
  onUndo,
  onRedo,
  onOpenExport,
  onOpenApkBundle,
  onOpenGitHubPush,
  onOpenGesturesGuide,
  onBackToDashboard,
  onOpenBackups,
  isBackingUp,
  isZenMode,
  onToggleZenMode,
  onOpenGridMenu,
  onOpenIconGallery,
  toolSettings
}) => {
  const [showOverflowMenu, setShowOverflowMenu] = useState(false);
  const [isDownloadingZip, setIsDownloadingZip] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!showOverflowMenu) return;
    const handleOutside = (e: MouseEvent | TouchEvent) => {
      if (menuRef.current && !menuRef.current.contains(e.target as Node)) {
        setShowOverflowMenu(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    document.addEventListener('touchstart', handleOutside);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      document.removeEventListener('touchstart', handleOutside);
    };
  }, [showOverflowMenu]);

  return (
    <header className="h-12 px-2 sm:px-4 flex items-center justify-between gap-2 bg-slate-900/95 border-b border-slate-800 backdrop-blur-md select-none z-40 shrink-0">
      {/* Left: Back, Project Name & 2D/3D Switch */}
      <div className="flex items-center gap-1.5 sm:gap-2.5 min-w-0">
        <button
          onClick={onBackToDashboard}
          title="Projects & Assets"
          aria-label="Back to Projects"
          className="w-9 h-9 rounded-xl bg-slate-800/80 hover:bg-slate-700 text-slate-300 hover:text-white border border-slate-700/60 flex items-center justify-center active:scale-95 transition-all shrink-0"
        >
          <ChevronLeft className="w-4 h-4" />
        </button>

        <input
          type="text"
          value={project.name}
          onChange={e => onUpdateProjectName(e.target.value)}
          aria-label="Project Name"
          className="bg-transparent hover:bg-slate-800/60 focus:bg-slate-800 border border-transparent focus:border-sky-500/70 rounded-lg px-2 py-1 text-xs sm:text-sm font-semibold text-white outline-none transition-all truncate max-w-[96px] sm:max-w-[170px]"
        />

        {/* Clean 2D / 3D Mode Switcher */}
        <div className="flex items-center p-0.5 rounded-xl bg-slate-950/80 border border-slate-800 shrink-0">
          <button
            onClick={() => onChangeMode('2d')}
            title="2D Sprite Editor"
            className={`px-2 sm:px-2.5 py-1 rounded-lg text-[11px] font-semibold flex items-center gap-1 transition-all whitespace-nowrap ${
              mode === '2d'
                ? 'bg-sky-500 text-white shadow-sm'
                : 'text-slate-400 hover:text-white'
            }`}
          >
            <Paintbrush className="w-3 h-3" />
            <span>2D</span>
          </button>
          <button
            onClick={() => onChangeMode('3d')}
            title="3D Voxel Editor"
            className={`px-2 sm:px-2.5 py-1 rounded-lg text-[11px] font-semibold flex items-center gap-1 transition-all whitespace-nowrap ${
              mode === '3d'
                ? 'bg-indigo-500 text-white shadow-sm'
                : 'text-slate-400 hover:text-white'
            }`}
          >
            <Box className="w-3 h-3" />
            <span>3D</span>
          </button>
        </div>
      </div>

      {/* Right: Undo/Redo, Grid Menu, Maximize Canvas, Overflow Menu & Export */}
      <div className="flex items-center gap-1 sm:gap-1.5 shrink-0">
        {/* Undo / Redo */}
        <div className="flex items-center bg-slate-950/70 rounded-xl p-0.5 border border-slate-800">
          <button
            onClick={onUndo}
            disabled={!canUndo}
            title="Undo (Ctrl+Z)"
            aria-label="Undo"
            className="w-8 h-8 rounded-lg text-slate-300 hover:text-white hover:bg-slate-800 disabled:opacity-30 disabled:pointer-events-none flex items-center justify-center transition-colors"
          >
            <Undo2 className="w-4 h-4" />
          </button>
          <button
            onClick={onRedo}
            disabled={!canRedo}
            title="Redo (Ctrl+Y)"
            aria-label="Redo"
            className="w-8 h-8 rounded-lg text-slate-300 hover:text-white hover:bg-slate-800 disabled:opacity-30 disabled:pointer-events-none flex items-center justify-center transition-colors"
          >
            <Redo2 className="w-4 h-4" />
          </button>
        </div>

        {/* Unified Grid / Stage Settings Button (2D & 3D Modes) */}
        <button
          onClick={onOpenGridMenu}
          title={mode === '3d' ? '3D Stage, Grid, Floor Elevation & 2D Extrude' : 'Grid, Snap & View Settings'}
          aria-label={mode === '3d' ? '3D Stage Settings' : 'Grid Settings'}
          className={`h-9 px-2 sm:px-2.5 rounded-xl border flex items-center gap-1.5 text-xs font-medium transition-all active:scale-95 ${
            mode === '3d'
              ? (toolSettings.voxelSliceY ?? 0) > 0 || toolSettings.voxelSymmetryX || toolSettings.voxelSymmetryY || toolSettings.voxelSymmetryZ
                ? 'bg-indigo-500/15 border-indigo-500/40 text-indigo-300'
                : 'bg-slate-800/80 border-slate-700/70 text-slate-300 hover:text-white'
              : toolSettings.snapToGrid
              ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300'
              : toolSettings.gridVisible
              ? 'bg-sky-500/15 border-sky-500/40 text-sky-300'
              : 'bg-slate-800/80 border-slate-700/70 text-slate-300 hover:text-white'
          }`}
        >
          {mode === '2d' && toolSettings.snapToGrid ? (
            <Magnet className="w-3.5 h-3.5" />
          ) : (
            <Grid3X3 className="w-3.5 h-3.5" />
          )}
          <span className="hidden md:inline font-mono tabular-nums text-[11px]">
            {mode === '3d'
              ? (toolSettings.voxelSliceY ?? 0) > 0
                ? `Y:${toolSettings.voxelSliceY}`
                : 'Stage'
              : toolSettings.gridVisible
              ? `${toolSettings.gridSpacing || 1}px`
              : 'Grid'}
          </span>
        </button>

        {/* Fullscreen / Maximize Canvas Mode */}
        <button
          onClick={onToggleZenMode}
          title={isZenMode ? 'Show Studio Panels' : 'Maximize Canvas Space'}
          aria-label="Maximize Canvas"
          className="w-9 h-9 rounded-xl bg-slate-800/80 hover:bg-slate-700 border border-slate-700/70 text-slate-300 hover:text-white flex items-center justify-center active:scale-95 transition-all"
        >
          <Maximize2 className="w-4 h-4" />
        </button>

        {/* Clean Studio Overflow Menu */}
        <div className="relative" ref={menuRef}>
          <button
            onClick={() => setShowOverflowMenu(!showOverflowMenu)}
            title="Studio Options"
            aria-label="More Options"
            className="w-9 h-9 rounded-xl bg-slate-800/80 hover:bg-slate-700 border border-slate-700/70 text-slate-300 hover:text-white flex items-center justify-center active:scale-95 transition-all"
          >
            <MoreVertical className="w-4 h-4" />
          </button>

          {showOverflowMenu && (
            <div className="absolute right-0 top-11 w-56 bg-slate-900 border border-slate-800 rounded-2xl p-1.5 shadow-2xl backdrop-blur-xl z-50 text-xs space-y-0.5 animate-scale-fade">
              {onOpenBackups && (
                <button
                  onClick={() => {
                    setShowOverflowMenu(false);
                    onOpenBackups();
                  }}
                  className="w-full min-h-[40px] px-3 py-2 rounded-xl hover:bg-slate-800 text-slate-200 flex items-center justify-between transition-colors"
                >
                  <span className="flex items-center gap-2.5">
                    <Cloud className={`w-4 h-4 ${isBackingUp ? 'text-sky-400' : 'text-emerald-400'}`} />
                    <span>Auto-Backups</span>
                  </span>
                  <span className="text-[10px] font-mono text-emerald-400">
                    {isBackingUp ? 'Saving' : 'Synced'}
                  </span>
                </button>
              )}

              <button
                onClick={() => {
                  setShowOverflowMenu(false);
                  onOpenGesturesGuide();
                }}
                className="w-full min-h-[40px] px-3 py-2 rounded-xl hover:bg-slate-800 text-slate-200 flex items-center gap-2.5 transition-colors"
              >
                <Smartphone className="w-4 h-4 text-sky-400" />
                <span>Touch Gestures Guide</span>
              </button>

              <button
                onClick={async () => {
                  if (isDownloadingZip) return;
                  setIsDownloadingZip(true);
                  try {
                    await downloadAppSourceZip();
                  } finally {
                    setIsDownloadingZip(false);
                    setShowOverflowMenu(false);
                  }
                }}
                disabled={isDownloadingZip}
                className="w-full min-h-[40px] px-3 py-2 rounded-xl hover:bg-slate-800 disabled:opacity-60 text-slate-200 flex items-center justify-between transition-colors"
              >
                <span className="flex items-center gap-2.5">
                  <FolderArchive className="w-4 h-4 text-sky-400" />
                  <span>{isDownloadingZip ? 'Preparing ZIP...' : 'Download App ZIP'}</span>
                </span>
                <span className="text-[10px] font-mono text-sky-400">.zip</span>
              </button>

              {onOpenGitHubPush && (
                <button
                  onClick={() => {
                    setShowOverflowMenu(false);
                    onOpenGitHubPush();
                  }}
                  className="w-full min-h-[40px] px-3 py-2 rounded-xl hover:bg-slate-800 text-slate-200 flex items-center gap-2.5 transition-colors"
                >
                  <Github className="w-4 h-4 text-white" />
                  <span>Connect & Push to GitHub</span>
                </button>
              )}

              {onOpenIconGallery && (
                <button
                  onClick={() => {
                    setShowOverflowMenu(false);
                    onOpenIconGallery();
                  }}
                  className="w-full min-h-[40px] px-3 py-2 rounded-xl hover:bg-slate-800 text-slate-200 flex items-center gap-2.5 transition-colors"
                >
                  <Shapes className="w-4 h-4 text-amber-400" />
                  <span>App Icon Concepts</span>
                </button>
              )}

              <button
                onClick={() => {
                  setShowOverflowMenu(false);
                  onOpenApkBundle();
                }}
                className="w-full min-h-[40px] px-3 py-2 rounded-xl hover:bg-slate-800 text-slate-200 flex items-center gap-2.5 transition-colors"
              >
                <Package className="w-4 h-4 text-emerald-400" />
                <span>Android APK Bundle</span>
              </button>
            </div>
          )}
        </div>

        {/* Primary Export CTA */}
        <button
          onClick={onOpenExport}
          title="Export PNG / OBJ / FBX"
          className="h-9 px-2.5 sm:px-3.5 rounded-xl bg-sky-500 hover:bg-sky-400 text-white font-semibold text-xs flex items-center gap-1.5 shadow-md shadow-sky-500/20 active:scale-95 transition-all whitespace-nowrap shrink-0"
        >
          <Download className="w-4 h-4" />
          <span className="hidden sm:inline">Export</span>
        </button>
      </div>
    </header>
  );
};
