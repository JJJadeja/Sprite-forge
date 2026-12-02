import React, { useState } from 'react';
import { ArrowLeft, Check, Download, Smartphone } from 'lucide-react';

export interface IconConcept {
  id: string;
  number: string;
  name: string;
  tagline: string;
  rationale: string;
  isCurrent?: boolean;
  renderSvg: (className?: string) => React.ReactNode;
}

const ICON_CONCEPTS: IconConcept[] = [
  {
    id: 'morph-s-prism',
    number: '01',
    name: 'Morphing "S" Prism',
    tagline: '2D Pixel Grid · 3D Voxel Extrude',
    rationale:
      'A bold geometric "S" monogram where the left edge is flat colorful 2D pixel tiles and the right edge extrudes forward into crisp isometric 3D voxel cubes with floating pixel sparks.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <defs>
          <linearGradient id="bg-s" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#091022" />
            <stop offset="100%" stopColor="#111C33" />
          </linearGradient>
        </defs>
        <rect width="108" height="108" fill="url(#bg-s)" />
        {/* Subtle left-side 2D drafting grid */}
        <path
          d="M16 24h38M16 36h38M16 48h38M16 60h38M16 72h38M16 84h38M22 18v72M34 18v72M46 18v72"
          stroke="#1E293B"
          strokeWidth="1"
          fill="none"
        />

        {/* LEFT HALF: Flat 2D Pixel Squares forming upper & lower left of "S" */}
        {/* Top bar pixels */}
        <rect x="23" y="25" width="10" height="10" rx="1.5" fill="#34D399" />
        <rect x="35" y="25" width="10" height="10" rx="1.5" fill="#22D3EE" />
        {/* Left vertical pixels */}
        <rect x="23" y="37" width="10" height="10" rx="1.5" fill="#10B981" />
        <rect x="23" y="49" width="10" height="10" rx="1.5" fill="#38BDF8" />
        {/* Mid bridge pixel */}
        <rect x="35" y="49" width="10" height="10" rx="1.5" fill="#7DD3FC" />
        {/* Bottom-left tail pixels */}
        <rect x="23" y="73" width="10" height="10" rx="1.5" fill="#FBBF24" />
        <rect x="35" y="73" width="10" height="10" rx="1.5" fill="#F59E0B" />

        {/* RIGHT HALF: Extruded 3D Isometric Voxel Blocks completing the "S" */}
        {/* Top-right voxel cap */}
        <path d="M58 21 L73 29 L58 37 L43 29 Z" fill="#7DD3FC" />
        <path d="M43 29 L58 37 L58 50 L43 42 Z" fill="#0EA5E9" />
        <path d="M58 37 L73 29 L73 42 L58 50 Z" fill="#0369A1" />

        {/* Center-right bridge voxel */}
        <path d="M62 43 L77 51 L62 59 L47 51 Z" fill="#FDE047" />
        <path d="M47 51 L62 59 L62 72 L47 64 Z" fill="#F59E0B" />
        <path d="M62 59 L77 51 L77 64 L62 72 Z" fill="#B45309" />

        {/* Bottom-right voxel turn */}
        <path d="M71 57 L86 65 L71 73 L56 65 Z" fill="#38BDF8" />
        <path d="M56 65 L71 73 L71 86 L56 78 Z" fill="#0284C7" />
        <path d="M71 73 L86 65 L86 78 L71 86 Z" fill="#075985" />

        {/* Bottom-center connecting voxel */}
        <path d="M56 67 L70 75 L56 83 L42 75 Z" fill="#67E8F9" />
        <path d="M42 75 L56 83 L56 92 L42 84 Z" fill="#0891B2" />
        <path d="M56 83 L70 75 L70 84 L56 92 Z" fill="#155E75" />

        {/* Sculpted pixel sparks */}
        <rect x="78" y="23" width="7" height="7" rx="1.2" fill="#FACC15" />
        <rect x="82" y="34" width="5" height="5" rx="1" fill="#34D399" />
      </svg>
    ),
  },
  {
    id: 'morph-pixel-bot',
    number: '02',
    name: '2D-to-3D Pixel Hero',
    tagline: 'Sprite Character · Isometric Sculpt',
    rationale:
      'An iconic studio mascot head split down the center: flat 2D pixel tiles with a glowing amber visor on the left, seamlessly stepping out into shaded 3D voxel blocks on the right.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <defs>
          <linearGradient id="bg-bot" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#090E1C" />
            <stop offset="100%" stopColor="#162038" />
          </linearGradient>
        </defs>
        <rect width="108" height="108" fill="url(#bg-bot)" />

        {/* Left 2D Pixel Grid Half */}
        <rect x="20" y="26" width="9" height="9" rx="1" fill="#FBBF24" />
        {/* Helmet & face 2D pixels */}
        <rect x="20" y="37" width="9" height="9" rx="1" fill="#38BDF8" />
        <rect x="31" y="37" width="9" height="9" rx="1" fill="#7DD3FC" />
        <rect x="42" y="37" width="9" height="9" rx="1" fill="#38BDF8" />

        <rect x="20" y="48" width="9" height="9" rx="1" fill="#0284C7" />
        {/* Glowing 2D Visor Eye */}
        <rect x="31" y="48" width="9" height="9" rx="1" fill="#FACC15" />
        <rect x="42" y="48" width="9" height="9" rx="1" fill="#FDE047" />

        <rect x="20" y="59" width="9" height="9" rx="1" fill="#0369A1" />
        <rect x="31" y="59" width="9" height="9" rx="1" fill="#38BDF8" />
        <rect x="42" y="59" width="9" height="9" rx="1" fill="#0EA5E9" />

        <rect x="31" y="70" width="9" height="9" rx="1" fill="#34D399" />
        <rect x="42" y="70" width="9" height="9" rx="1" fill="#10B981" />

        {/* Right Half Extruded 3D Isometric Voxel Head */}
        {/* Right top crown */}
        <path d="M54 31 L78 43 L66 49 L54 43 Z" fill="#BAE6FD" />
        {/* 3D Gold Antenna Block */}
        <path d="M72 22 L82 27 L72 32 L62 27 Z" fill="#FEF08A" />
        <path d="M62 27 L72 32 L72 41 L62 36 Z" fill="#F59E0B" />
        <path d="M72 32 L82 27 L82 36 L72 41 Z" fill="#B45309" />

        {/* Main 3D Voxel Head Side/Front */}
        <path d="M54 41 L82 41 L82 72 L54 83 Z" fill="#0284C7" />
        <path d="M82 41 L92 35 L92 66 L82 72 Z" fill="#075985" />
        <path d="M54 41 L64 35 L92 35 L82 41 Z" fill="#7DD3FC" />

        {/* 3D Extruded Visor Eye */}
        <path d="M54 48 L75 48 L75 59 L54 59 Z" fill="#FACC15" />
        <path d="M75 48 L80 45 L80 56 L75 59 Z" fill="#D97706" />
        <path d="M54 48 L59 45 L80 45 L75 48 Z" fill="#FEF08A" />

        {/* Center morph divider spark */}
        <line x1="53" y1="24" x2="53" y2="85" stroke="#E0F2FE" strokeWidth="1.5" strokeDasharray="3 3" opacity="0.65" />

        {/* Detached floating voxel chip */}
        <path d="M84 74 L91 78 L84 82 L77 78 Z" fill="#34D399" />
        <path d="M77 78 L84 82 L84 89 L77 85 Z" fill="#10B981" />
        <path d="M84 82 L91 78 L91 85 L84 89 Z" fill="#047857" />
      </svg>
    ),
  },
  {
    id: 'voxel-crystal-forge',
    number: '03',
    name: 'Crystal Pixel Forge',
    tagline: '3D Voxel Gem · Chisel + Pixels',
    rationale:
      'A high-contrast sculpted isometric gem whose lower corner breaks into square 2D pixels, paired with a bold gold craftsman stylus striking a bright spark at the apex.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <defs>
          <linearGradient id="bg-gem" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#070D19" />
            <stop offset="100%" stopColor="#131C31" />
          </linearGradient>
        </defs>
        <rect width="108" height="108" fill="url(#bg-gem)" />

        {/* Large Voxel Crystal */}
        <path d="M52 24 L80 40 L52 56 L24 40 Z" fill="#67E8F9" />
        <path d="M24 40 L52 56 L52 86 L24 70 Z" fill="#0284C7" />
        <path d="M52 56 L80 40 L80 70 L52 86 Z" fill="#0369A1" />

        {/* Inner stepped voxel facet */}
        <path d="M52 34 L68 43 L52 52 L36 43 Z" fill="#E0F2FE" opacity="0.7" />

        {/* Bottom-left dissolving into flat 2D Pixels */}
        <rect x="20" y="64" width="9" height="9" rx="1.5" fill="#34D399" />
        <rect x="31" y="70" width="9" height="9" rx="1.5" fill="#38BDF8" />
        <rect x="20" y="76" width="8" height="8" rx="1.5" fill="#7DD3FC" />
        <rect x="42" y="76" width="9" height="9" rx="1.5" fill="#22D3EE" />

        {/* Bold Craftsman Stylus / Chisel */}
        <path d="M77 15 L88 26 L67 47 L56 36 Z" fill="#F59E0B" />
        <path d="M77 15 L82.5 20.5 L61.5 41.5 L56 36 Z" fill="#FDE68A" />
        <path d="M56 36 L67 47 L63 51 L52 40 Z" fill="#CBD5E1" />
        <path d="M52 40 L63 51 L48 55 Z" fill="#F8FAFC" />

        {/* Carve Spark Star */}
        <path d="M47 46 L50 51 L55 54 L50 57 L47 62 L44 57 L39 54 L44 51 Z" fill="#FACC15" />
      </svg>
    ),
  },
  {
    id: 'canvas-to-towers',
    number: '04',
    name: 'Canvas to 3D Towers',
    tagline: '2D Palette Grid · Stepped Voxels',
    rationale:
      'Directly visualizes how the app works: flat colorful 2D sprite pixels on the left literally rising into stepped 3D isometric voxel pillars on the right.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <rect width="108" height="108" fill="#0A101F" />

        {/* Left 2D Pixel Grid Canvas */}
        <rect x="17" y="42" width="11" height="11" rx="1.5" fill="#FB7185" />
        <rect x="30" y="42" width="11" height="11" rx="1.5" fill="#FBBF24" />
        <rect x="17" y="55" width="11" height="11" rx="1.5" fill="#34D399" />
        <rect x="30" y="55" width="11" height="11" rx="1.5" fill="#38BDF8" />
        <rect x="17" y="68" width="11" height="11" rx="1.5" fill="#0EA5E9" />
        <rect x="30" y="68" width="11" height="11" rx="1.5" fill="#818CF8" />

        {/* Stepped 3D Isometric Voxel Towers emerging from the canvas */}
        {/* Medium amber tower */}
        <path d="M55 34 L69 42 L55 50 L41 42 Z" fill="#FDE047" />
        <path d="M41 42 L55 50 L55 78 L41 70 Z" fill="#F59E0B" />
        <path d="M55 50 L69 42 L69 70 L55 78 Z" fill="#B45309" />

        {/* Tall cyan tower */}
        <path d="M72 22 L88 31 L72 40 L56 31 Z" fill="#7DD3FC" />
        <path d="M56 31 L72 40 L72 82 L56 73 Z" fill="#0EA5E9" />
        <path d="M72 40 L88 31 L88 73 L72 82 Z" fill="#0369A1" />

        {/* Front emerald voxel step */}
        <path d="M62 58 L76 66 L62 74 L48 66 Z" fill="#6EE7B7" />
        <path d="M48 66 L62 74 L62 88 L48 80 Z" fill="#10B981" />
        <path d="M62 74 L76 66 L76 80 L62 88 Z" fill="#047857" />

        {/* Floating pixel accent */}
        <rect x="44" y="25" width="7" height="7" rx="1.2" fill="#FB7185" />
      </svg>
    ),
  },
  {
    id: 'pixel-voxel-sword',
    number: '05',
    name: 'Pixel Blade · Voxel Hilt',
    tagline: 'Game Asset Craft · Sprite + 3D',
    rationale:
      'Instant game-creator recognition: a hero sword built from crisp 2D pixel blocks on the blade and a sculpted 3D isometric voxel guard & gem pommel.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <rect width="108" height="108" fill="#090F1D" />
        {/* Subtle isometric diamond backing */}
        <path
          d="M54 16 L90 54 L54 92 L18 54 Z"
          fill="#0F172A"
          stroke="#1E293B"
          strokeWidth="2"
        />

        {/* 2D Pixel Blade Steps (diagonal top-right) */}
        <rect x="69" y="24" width="11" height="11" rx="1.5" fill="#F8FAFC" />
        <rect x="61" y="32" width="11" height="11" rx="1.5" fill="#BAE6FD" />
        <rect x="53" y="40" width="11" height="11" rx="1.5" fill="#38BDF8" />
        <rect x="45" y="48" width="11" height="11" rx="1.5" fill="#0EA5E9" />
        {/* Pixel edge highlights */}
        <rect x="73" y="36" width="6" height="6" rx="1" fill="#34D399" />
        <rect x="57" y="26" width="6" height="6" rx="1" fill="#FACC15" />

        {/* 3D Isometric Gold Crossguard Cube Cluster */}
        <path d="M44 48 L56 54 L44 60 L32 54 Z" fill="#FEF08A" />
        <path d="M32 54 L44 60 L44 71 L32 65 Z" fill="#F59E0B" />
        <path d="M44 60 L56 54 L56 65 L44 71 Z" fill="#B45309" />

        <path d="M56 56 L67 62 L56 68 L45 62 Z" fill="#FDE047" />
        <path d="M45 62 L56 68 L56 77 L45 71 Z" fill="#D97706" />
        <path d="M56 68 L67 62 L67 71 L56 77 Z" fill="#92400E" />

        {/* Sculpted Emerald Pommel Cube */}
        <path d="M29 66 L39 71 L29 76 L19 71 Z" fill="#6EE7B7" />
        <path d="M19 71 L29 76 L29 86 L19 81 Z" fill="#10B981" />
        <path d="M29 76 L39 71 L39 81 L29 86 Z" fill="#047857" />
      </svg>
    ),
  },
  {
    id: 'pixel-shield-crest',
    number: '06',
    name: 'Pixel Shield · Voxel Crest',
    tagline: 'Game Studio Crest · Sword + Shield',
    rationale:
      'A bold retro game-forge shield built from glowing 2D pixel squares on the left, crossed by an extruded 3D isometric gold & cyan sword blade.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <rect width="108" height="108" fill="#090F1E" />

        {/* Left Half: 2D Pixel Grid Shield Wing */}
        <rect x="26" y="28" width="9" height="9" rx="1.2" fill="#38BDF8" />
        <rect x="37" y="28" width="9" height="9" rx="1.2" fill="#7DD3FC" />
        <rect x="26" y="39" width="9" height="9" rx="1.2" fill="#0EA5E9" />
        <rect x="37" y="39" width="9" height="9" rx="1.2" fill="#34D399" />
        <rect x="26" y="50" width="9" height="9" rx="1.2" fill="#0284C7" />
        <rect x="37" y="50" width="9" height="9" rx="1.2" fill="#10B981" />
        <rect x="31" y="61" width="9" height="9" rx="1.2" fill="#0369A1" />
        <rect x="42" y="69" width="9" height="9" rx="1.2" fill="#38BDF8" />

        {/* Right Half: 3D Isometric Shield Armor */}
        <path d="M54 28 L80 28 L80 56 L54 78 Z" fill="#0369A1" />
        <path d="M54 28 L80 28 L74 23 L48 23 Z" fill="#7DD3FC" />
        <path d="M80 28 L85 23 L85 51 L80 56 Z" fill="#075985" />
        {/* Inner Shield Gold Trim */}
        <path d="M56 36 L72 36 L72 53 L56 67 Z" fill="#F59E0B" />
        <path d="M56 36 L72 36 L68 32 L52 32 Z" fill="#FEF08A" />

        {/* Crossing 3D Sword Blade + Pixel Spark */}
        <path d="M74 19 L84 25 L43 69 L33 63 Z" fill="#E0F2FE" />
        <path d="M43 69 L84 25 L87 31 L46 75 Z" fill="#38BDF8" />
        {/* Gold Voxel Guard */}
        <path d="M29 56 L47 67 L43 73 L25 62 Z" fill="#FACC15" />
        {/* Pommel Gem */}
        <rect x="22" y="71" width="9" height="9" rx="1.5" fill="#34D399" />
        {/* Pixel Spark */}
        <rect x="78" y="69" width="7" height="7" rx="1.2" fill="#FACC15" />
      </svg>
    ),
  },
  {
    id: 'brush-voxel-morph',
    number: '07',
    name: 'Pixel Brush · Voxel Cube',
    tagline: 'Paint & Sculpt · 2D → 3D',
    rationale:
      'An unmistakable studio creation icon: a sleek artist brush sweeping colorful 2D pixel tiles straight into a sculpted 3D isometric voxel block.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <rect width="108" height="108" fill="#0A1020" />

        {/* Left 2D Color Swatch Pixels */}
        <rect x="21" y="54" width="9" height="9" rx="1.5" fill="#FB7185" />
        <rect x="21" y="65" width="9" height="9" rx="1.5" fill="#FBBF24" />
        <rect x="32" y="65" width="9" height="9" rx="1.5" fill="#34D399" />
        <rect x="32" y="76" width="9" height="9" rx="1.5" fill="#38BDF8" />

        {/* Center 3D Voxel Cube */}
        <path d="M56 44 L78 56 L56 68 L34 56 Z" fill="#7DD3FC" />
        <path d="M34 56 L56 68 L56 90 L34 78 Z" fill="#0EA5E9" />
        <path d="M56 68 L78 56 L78 78 L56 90 Z" fill="#0369A1" />
        {/* Voxel painted corner */}
        <path d="M56 44 L67 50 L56 56 L45 50 Z" fill="#34D399" />

        {/* Diagonal Artist Paintbrush */}
        <path d="M77 18 L86 27 L63 50 L54 41 Z" fill="#F59E0B" />
        <path d="M77 18 L81.5 22.5 L58.5 45.5 L54 41 Z" fill="#FDE68A" />
        {/* Brush Ferrule */}
        <path d="M54 41 L63 50 L59 54 L50 45 Z" fill="#E2E8F0" />
        {/* Brush Tip */}
        <path d="M50 45 L59 54 L47 58 C45 54 46 49 50 45 Z" fill="#FB7185" />
        {/* Paint Spark */}
        <rect x="74" y="42" width="6" height="6" rx="1" fill="#FACC15" />
      </svg>
    ),
  },
  {
    id: 'treasure-asset-chest',
    number: '08',
    name: 'Sprite Treasure Chest',
    tagline: 'Voxel Chest · Bursting Pixels',
    rationale:
      'A classic 3D voxel treasure chest cracked open, releasing glowing 2D pixel sprites and sparks—playful, memorable, and immediately game-dev themed.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <rect width="108" height="108" fill="#0B1122" />

        {/* Floating Pixel Assets bursting out the top */}
        <rect x="49" y="19" width="9" height="9" rx="1.5" fill="#38BDF8" />
        <rect x="35" y="25" width="8" height="8" rx="1.5" fill="#34D399" />
        <rect x="64" y="24" width="8" height="8" rx="1.5" fill="#FACC15" />
        <rect x="43" y="33" width="7" height="7" rx="1.2" fill="#FB7185" />
        <rect x="59" y="34" width="7" height="7" rx="1.2" fill="#7DD3FC" />

        {/* Open Chest Lid (tilted back) */}
        <path d="M26 42 L78 36 L82 46 L30 52 Z" fill="#D97706" />
        <path d="M26 42 L78 36 L74 31 L22 37 Z" fill="#FBBF24" />

        {/* 3D Isometric Chest Base */}
        <path d="M28 52 L54 64 L80 52 L54 42 Z" fill="#FEF08A" opacity="0.28" />
        <path d="M28 52 L54 64 L54 88 L28 76 Z" fill="#B45309" />
        <path d="M54 64 L80 52 L80 76 L54 88 Z" fill="#78350F" />

        {/* Steel / Cyan Corner Trim + Gold Lock */}
        <path d="M28 52 L54 64 L54 69 L28 57 Z" fill="#38BDF8" />
        <path d="M54 64 L80 52 L80 57 L54 69 Z" fill="#0284C7" />
        <rect x="50" y="61" width="8" height="11" rx="1.5" fill="#FACC15" />
      </svg>
    ),
  },
  {
    id: 'pixel-anvil-forge',
    number: '09',
    name: 'Shilpy Pixel Anvil',
    tagline: 'Asset Forge · Voxel Anvil + Spark',
    rationale:
      'Honors the "Shilpy" craft heritage: a stylized 3D voxel anvil forging a glowing 2D pixel gem/blade on top with golden sparks flying off the edge.',
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <rect width="108" height="108" fill="#090E1A" />

        {/* Glowing Pixel Being Forged Above Anvil */}
        <rect x="46" y="21" width="11" height="11" rx="1.5" fill="#38BDF8" />
        <rect x="37" y="29" width="9" height="9" rx="1.2" fill="#34D399" />
        <rect x="57" y="28" width="9" height="9" rx="1.2" fill="#FACC15" />
        {/* Golden Forge Sparks */}
        <rect x="27" y="23" width="6" height="6" rx="1" fill="#FDE047" />
        <rect x="70" y="20" width="6" height="6" rx="1" fill="#FB7185" />
        <rect x="75" y="34" width="5" height="5" rx="1" fill="#38BDF8" />

        {/* 3D Isometric Voxel Anvil Horn + Top */}
        <path d="M19 49 L35 42 L74 42 L86 48 L72 56 L32 56 Z" fill="#94A3B8" />
        <path d="M19 49 L32 56 L32 63 L21 55 Z" fill="#475569" />
        <path d="M32 56 L72 56 L72 64 L32 64 Z" fill="#64748B" />
        <path d="M72 56 L86 48 L86 55 L72 64 Z" fill="#334155" />

        {/* Anvil Waist & Base */}
        <path d="M39 64 L65 64 L65 76 L39 76 Z" fill="#475569" />
        <path d="M65 64 L74 59 L74 71 L65 76 Z" fill="#1E293B" />
        <path d="M29 76 L73 76 L73 86 L29 86 Z" fill="#0284C7" />
        <path d="M73 76 L83 70 L83 80 L73 86 Z" fill="#0369A1" />
        <path d="M29 76 L39 70 L83 70 L73 76 Z" fill="#38BDF8" />
      </svg>
    ),
  },
  {
    id: 'current-icon',
    number: '00',
    name: 'Current Icon',
    tagline: 'Existing Launcher · Reference',
    rationale:
      'Your current Android & Web icon for side-by-side comparison so you can see how the new concepts pop at small launcher sizes.',
    isCurrent: true,
    renderSvg: (className = 'w-full h-full') => (
      <svg viewBox="0 0 108 108" className={className} xmlns="http://www.w3.org/2000/svg">
        <rect width="108" height="108" fill="#090D1A" />
        <path
          d="M18 36h72M18 54h72M18 72h72M36 18v72M54 18v72M72 18v72"
          stroke="#1E293B"
          strokeWidth="1.2"
          fill="none"
        />
        <path
          d="M54 12 L94 35 L94 73 L54 96 L14 73 L14 35 Z"
          fill="#0F172A"
          fillOpacity="0.85"
          stroke="#1E293B"
          strokeWidth="1.5"
        />
        <path d="M50 42 L68 52 L50 62 L32 52 Z" fill="#38BDF8" />
        <path d="M32 52 L50 62 L50 82 L32 72 Z" fill="#0284C7" />
        <path d="M50 62 L68 52 L68 72 L50 82 Z" fill="#0369A1" />
        <path d="M50 42 L59 47 L50 52 L41 47 Z" fill="#0F172A" stroke="#7DD3FC" strokeWidth="1" />
        <path d="M36 60 L42 63 L42 69 L36 66 Z" fill="#E0F2FE" />
        <path d="M58 63 L64 60 L64 66 L58 69 Z" fill="#7DD3FC" />
        <path d="M74 23 L81 30 L64 47 L57 40 Z" fill="#F59E0B" />
        <path d="M57 40 L64 47 L61 50 L54 43 Z" fill="#94A3B8" />
        <path d="M54 43 L61 50 L50 52 Z" fill="#F8FAFC" />
        <path d="M50 46 L54 50 L50 54 L46 50 Z" fill="#FACC15" />
        <rect x="35" y="34" width="5" height="5" rx="1" fill="#FBBF24" />
        <rect x="72" y="45" width="5" height="5" rx="1" fill="#38BDF8" />
      </svg>
    ),
  },
];

interface IconShowcasePageProps {
  onBack: () => void;
}

export const IconShowcasePage: React.FC<IconShowcasePageProps> = ({ onBack }) => {
  const [selectedId, setSelectedId] = useState<string>('pixel-voxel-sword');
  const [maskShape, setMaskShape] = useState<'circle' | 'squircle' | 'square'>('circle');
  const [wallpaper, setWallpaper] = useState<'dark' | 'light' | 'sky'>('dark');

  const selected = ICON_CONCEPTS.find(c => c.id === selectedId) || ICON_CONCEPTS[0];

  const shapeClass =
    maskShape === 'circle'
      ? 'rounded-full'
      : maskShape === 'squircle'
      ? 'rounded-[22%]'
      : 'rounded-lg';

  const wallpaperStyle =
    wallpaper === 'dark'
      ? 'bg-slate-950 text-slate-100'
      : wallpaper === 'light'
      ? 'bg-slate-200 text-slate-900'
      : 'bg-gradient-to-br from-slate-900 via-sky-950 to-indigo-950 text-slate-100';

  const handleDownloadSvg = (concept: IconConcept) => {
    const wrapper = document.getElementById(`icon-svg-export-${concept.id}`);
    const svgEl = wrapper?.querySelector('svg');
    if (!svgEl) return;
    const xml = new XMLSerializer().serializeToString(svgEl);
    const blob = new Blob([xml], { type: 'image/svg+xml;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `shilpypix_${concept.id}.svg`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="min-h-[100dvh] w-full bg-slate-950 text-slate-100 flex flex-col overflow-y-auto">
      {/* Top Bar */}
      <header className="sticky top-0 z-30 h-14 px-4 sm:px-6 bg-slate-900/95 border-b border-slate-800 backdrop-blur-md flex items-center justify-between gap-4 shrink-0">
        <div className="flex items-center gap-3 min-w-0">
          <button
            onClick={onBack}
            className="h-9 px-3 rounded-xl bg-slate-800 hover:bg-slate-700 border border-slate-700 text-slate-200 text-xs font-semibold flex items-center gap-1.5 whitespace-nowrap shrink-0 active:scale-95 transition-all"
          >
            <ArrowLeft className="w-4 h-4" />
            <span>Studio</span>
          </button>
          <h1 className="text-sm sm:text-base font-bold text-white truncate">
            ShilpyPix Icon Concepts
          </h1>
        </div>

        <button
          onClick={() => handleDownloadSvg(selected)}
          className="h-9 px-3.5 rounded-xl bg-sky-500 hover:bg-sky-400 text-white text-xs font-semibold flex items-center gap-1.5 whitespace-nowrap shrink-0 active:scale-95 transition-all"
        >
          <Download className="w-3.5 h-3.5" />
          <span>Save SVG</span>
        </button>
      </header>

      <main className="max-w-5xl w-full mx-auto px-4 sm:px-6 py-6 space-y-6 pb-12">
        {/* Controls + Live Phone Launcher Strip */}
        <section className="rounded-2xl border border-slate-800 bg-slate-900/80 p-4 sm:p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-sm sm:text-base font-bold text-white flex items-center gap-2">
                <Smartphone className="w-4 h-4 text-sky-400" />
                <span>Real Phone Home-Screen Size Comparison</span>
              </h2>
              <p className="text-xs text-slate-400 mt-0.5">
                Tap any icon below to inspect it at full size and compare how clearly it reads at 48px.
              </p>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <div className="flex items-center p-0.5 rounded-xl bg-slate-950 border border-slate-800">
                {(['circle', 'squircle', 'square'] as const).map(shape => (
                  <button
                    key={shape}
                    onClick={() => setMaskShape(shape)}
                    className={`px-2.5 py-1.5 rounded-lg text-[11px] font-semibold capitalize whitespace-nowrap transition-colors ${
                      maskShape === shape
                        ? 'bg-sky-500 text-white'
                        : 'text-slate-400 hover:text-white'
                    }`}
                  >
                    {shape === 'circle' ? 'Android 16 Circle' : shape === 'squircle' ? 'Android 7 Square' : 'Flat Square'}
                  </button>
                ))}
              </div>

              <div className="flex items-center p-0.5 rounded-xl bg-slate-950 border border-slate-800">
                {(['dark', 'light', 'sky'] as const).map(wp => (
                  <button
                    key={wp}
                    onClick={() => setWallpaper(wp)}
                    className={`px-2.5 py-1.5 rounded-lg text-[11px] font-semibold capitalize whitespace-nowrap transition-colors ${
                      wallpaper === wp
                        ? 'bg-slate-700 text-white'
                        : 'text-slate-400 hover:text-white'
                    }`}
                  >
                    {wp}
                  </button>
                ))}
              </div>
            </div>
          </div>

          {/* Real 48px Launcher Strip */}
          <div className={`rounded-xl border border-slate-800/80 px-4 py-5 grid grid-cols-5 lg:grid-cols-10 gap-3.5 ${wallpaperStyle}`}>
            {ICON_CONCEPTS.map(concept => {
              const active = concept.id === selectedId;
              return (
                <button
                  key={concept.id}
                  onClick={() => setSelectedId(concept.id)}
                  className="flex flex-col items-center gap-1.5 group focus:outline-none"
                >
                  <div
                    className={`w-12 h-12 ${shapeClass} overflow-hidden shadow-lg transition-transform group-hover:scale-105 ${
                      active ? 'ring-2 ring-sky-400 ring-offset-2 ring-offset-slate-950' : 'ring-1 ring-white/15'
                    }`}
                  >
                    {concept.renderSvg()}
                  </div>
                  <span className="text-[11px] font-medium truncate max-w-full">
                    {concept.number === '00' ? 'Current' : `#${concept.number}`}
                  </span>
                </button>
              );
            })}
          </div>
        </section>

        {/* Selected Concept Spotlight */}
        <section className="rounded-2xl border border-slate-800 bg-slate-900 p-5 flex flex-col md:flex-row items-center gap-6">
          <div
            id={`icon-svg-export-${selected.id}`}
            className={`w-36 h-36 sm:w-44 sm:h-44 ${shapeClass} overflow-hidden shadow-2xl border border-white/15 shrink-0`}
          >
            {selected.renderSvg()}
          </div>

          <div className="flex-1 min-w-0 space-y-3 text-center md:text-left">
            <div className="text-xs font-mono text-sky-400">
              <span>Concept {selected.number}</span>
              <span className="mx-2 text-slate-600" aria-hidden="true">·</span>
              <span className="text-slate-400">{selected.tagline}</span>
            </div>
            <h2 className="text-xl sm:text-2xl font-bold text-white">{selected.name}</h2>
            <p className="text-sm text-slate-300 leading-relaxed max-w-2xl">
              {selected.rationale}
            </p>

            {/* Scale Test Strip */}
            <div className="pt-2 flex flex-wrap items-end justify-center md:justify-start gap-5">
              {[72, 48, 32, 24].map(px => (
                <div key={px} className="flex flex-col items-center gap-1">
                  <div
                    style={{ width: px, height: px }}
                    className={`${shapeClass} overflow-hidden border border-slate-700 shadow-md`}
                  >
                    {selected.renderSvg()}
                  </div>
                  <span className="text-[10px] font-mono tabular-nums text-slate-400">{px}px</span>
                </div>
              ))}
            </div>
          </div>
        </section>

        {/* All Concepts Comparison Grid */}
        <section className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {ICON_CONCEPTS.map(concept => {
            const active = concept.id === selectedId;
            return (
              <button
                key={concept.id}
                onClick={() => setSelectedId(concept.id)}
                className={`text-left rounded-2xl border p-4 transition-all flex flex-col gap-3 ${
                  active
                    ? 'bg-slate-900 border-sky-500 ring-1 ring-sky-500/40'
                    : 'bg-slate-900/70 border-slate-800 hover:border-slate-700'
                }`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div
                    id={concept.id !== selected.id ? `icon-svg-export-${concept.id}` : undefined}
                    className={`w-20 h-20 ${shapeClass} overflow-hidden border border-white/15 shadow-lg shrink-0`}
                  >
                    {concept.renderSvg()}
                  </div>

                  <div className="flex-1 min-w-0">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-xs font-mono text-sky-400">
                        {concept.isCurrent ? 'Current' : `Concept ${concept.number}`}
                      </span>
                      {active && (
                        <span className="w-5 h-5 rounded-full bg-sky-500 text-white flex items-center justify-center shrink-0">
                          <Check className="w-3 h-3" />
                        </span>
                      )}
                    </div>
                    <h3 className="text-sm font-bold text-white mt-0.5 truncate">
                      {concept.name}
                    </h3>
                    <p className="text-[11px] text-slate-400 mt-0.5 truncate">
                      {concept.tagline}
                    </p>
                  </div>
                </div>

                <p className="text-xs text-slate-300 leading-relaxed">
                  {concept.rationale}
                </p>
              </button>
            );
          })}
        </section>
      </main>
    </div>
  );
};
