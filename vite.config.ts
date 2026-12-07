import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import fs from 'fs';
import JSZip from 'jszip';
import path from 'path';
import { defineConfig, type Plugin } from 'vite';

const IGNORED_DIRS = new Set([
  'node_modules',
  'dist',
  'build',
  '.gradle',
  '.kotlin',
  '.cxx',
  '.git',
  '.aistudio',
  '.cache',
  '.vite',
]);

const IGNORED_FILES = new Set([
  '.env',
  '.env.local',
  '.env.production',
  '.env.development',
  'firebase-applet-config.json',
  'server.js',
  '.DS_Store',
]);

async function buildProjectZipBuffer(rootDir: string): Promise<Buffer> {
  const zip = new JSZip();

  const walk = (currentDir: string, relBase: string) => {
    const entries = fs.readdirSync(currentDir, { withFileTypes: true });
    for (const entry of entries) {
      if (entry.isDirectory()) {
        if (IGNORED_DIRS.has(entry.name)) continue;
        const nextRel = relBase ? `${relBase}/${entry.name}` : entry.name;
        if (nextRel === 'public/assets/aistudio' || nextRel.startsWith('public/assets/aistudio/')) continue;
        walk(path.join(currentDir, entry.name), nextRel);
      } else if (entry.isFile()) {
        if (
          IGNORED_FILES.has(entry.name) ||
          entry.name.endsWith('.zip') ||
          entry.name.endsWith('.apk') ||
          entry.name.endsWith('.aab') ||
          entry.name.endsWith('.mp4') ||
          entry.name.endsWith('.mov') ||
          entry.name.endsWith('.webm')
        ) {
          continue;
        }
        const fullPath = path.join(currentDir, entry.name);
        const relPath = relBase ? `${relBase}/${entry.name}` : entry.name;
        if (relPath.startsWith('public/assets/aistudio/')) continue;
        zip.file(relPath, fs.readFileSync(fullPath));
      }
    }
  };

  walk(rootDir, '');
  return zip.generateAsync({
    type: 'nodebuffer',
    compression: 'DEFLATE',
    compressionOptions: { level: 6 },
  });
}

async function buildNativeAndroidZipBuffer(rootDir: string): Promise<Buffer> {
  const zip = new JSZip();
  const androidRoot = path.join(rootDir, 'android-native');

  const walkDir = (currentDir: string, relBase: string) => {
    if (!fs.existsSync(currentDir)) return;
    const entries = fs.readdirSync(currentDir, { withFileTypes: true });
    for (const entry of entries) {
      if (entry.isDirectory()) {
        if (entry.name === '.gradle' || entry.name === 'build') continue;
        const nextRel = relBase ? `${relBase}/${entry.name}` : entry.name;
        walkDir(path.join(currentDir, entry.name), nextRel);
      } else if (entry.isFile()) {
        const relPath = relBase ? `${relBase}/${entry.name}` : entry.name;
        zip.file(relPath, fs.readFileSync(path.join(currentDir, entry.name)));
      }
    }
  };

  walkDir(androidRoot, '');
  return zip.generateAsync({
    type: 'nodebuffer',
    compression: 'DEFLATE',
    compressionOptions: { level: 6 },
  });
}

function spriteforgeSourceZipPlugin(): Plugin {
  const rootDir = __dirname;
  return {
    name: 'spriteforge-source-zip',
    configureServer(server) {
      server.middlewares.use('/spriteforge-project.zip', async (_req, res, next) => {
        try {
          const buffer = await buildProjectZipBuffer(rootDir);
          res.statusCode = 200;
          res.setHeader('Content-Type', 'application/zip');
          res.setHeader('Content-Disposition', 'attachment; filename="spriteforge-project.zip"');
          res.setHeader('Content-Length', String(buffer.length));
          res.setHeader('Cache-Control', 'no-store');
          res.end(buffer);
        } catch (err) {
          next(err);
        }
      });

      server.middlewares.use('/spriteforge-android-native.zip', async (_req, res, next) => {
        try {
          const buffer = await buildNativeAndroidZipBuffer(rootDir);
          res.statusCode = 200;
          res.setHeader('Content-Type', 'application/zip');
          res.setHeader('Content-Disposition', 'attachment; filename="spriteforge-android-native.zip"');
          res.setHeader('Content-Length', String(buffer.length));
          res.setHeader('Cache-Control', 'no-store');
          res.end(buffer);
        } catch (err) {
          next(err);
        }
      });
    },
    async generateBundle() {
      const fullBuffer = await buildProjectZipBuffer(rootDir);
      this.emitFile({
        type: 'asset',
        fileName: 'spriteforge-project.zip',
        source: fullBuffer,
      });

      const nativeBuffer = await buildNativeAndroidZipBuffer(rootDir);
      this.emitFile({
        type: 'asset',
        fileName: 'spriteforge-android-native.zip',
        source: nativeBuffer,
      });
    },
  };
}

export default defineConfig(() => {
  return {
    plugins: [react(), tailwindcss(), spriteforgeSourceZipPlugin()],
    resolve: {
      alias: {
        '@': path.resolve(__dirname, '.'),
      },
    },
    server: {
      // HMR is disabled in AI Studio via DISABLE_HMR env var.
      // Do not modify—file watching is disabled to prevent flickering during agent edits.
      hmr: process.env.DISABLE_HMR !== 'true',
      // Disable file watching when DISABLE_HMR is true to save CPU during agent edits.
      watch: process.env.DISABLE_HMR === 'true' ? null : {},
    },
  };
});
