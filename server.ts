import 'dotenv/config';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import express, { type Request, type Response, type NextFunction } from 'express';

interface GitHubUser {
  login: string;
  name: string | null;
  avatarUrl: string;
  htmlUrl: string;
}

interface OAuthStateEntry {
  createdAt: number;
  callbackUrl: string;
}

interface SessionEntry {
  token: string;
  user: GitHubUser;
  scopes: string[];
  createdAt: number;
}

interface RepoSummary {
  name: string;
  fullName: string;
  owner: string;
  defaultBranch: string;
  private: boolean;
  htmlUrl: string;
}

interface WorkspaceFile {
  path: string;
  size: number;
  gitBlobSha: string;
  textContent: string | null;
  contentBase64: string | null;
}

interface PushJobResult {
  ok: true;
  repoUrl: string;
  commitUrl: string;
  branch: string;
  fullName: string;
  filesCount: number;
  uploadedCount: number;
  removedCount?: number;
}

interface PushJobEntry {
  id: string;
  sessionId: string;
  status: 'running' | 'completed' | 'failed';
  message: string;
  progress: number;
  total: number;
  createdAt: number;
  updatedAt: number;
  result?: PushJobResult;
  error?: string;
  statusCode?: number;
  needsWorkflowScope?: boolean;
}

const PORT = Number(process.env.PORT) || 3000;
const ROOT_DIR = path.resolve(process.cwd());
const STATE_TTL_MS = 10 * 60 * 1000;
const SESSION_TTL_MS = 12 * 60 * 60 * 1000;
const PUSH_JOB_TTL_MS = 30 * 60 * 1000;
const SESSION_COOKIE_NAME = 'sf_gh_session';
const FIXED_GITHUB_REPO = (process.env.GITHUB_FIXED_REPO || 'Sprite-forge').trim() || 'Sprite-forge';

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

const oauthStates = new Map<string, OAuthStateEntry>();
const sessions = new Map<string, SessionEntry>();
const pushJobs = new Map<string, PushJobEntry>();

function pruneExpiredMaps(): void {
  const now = Date.now();
  for (const [key, entry] of oauthStates.entries()) {
    if (now - entry.createdAt > STATE_TTL_MS) {
      oauthStates.delete(key);
    }
  }
  for (const [key, entry] of sessions.entries()) {
    if (now - entry.createdAt > SESSION_TTL_MS) {
      sessions.delete(key);
    }
  }
  for (const [key, entry] of pushJobs.entries()) {
    if (now - entry.updatedAt > PUSH_JOB_TTL_MS) {
      pushJobs.delete(key);
    }
  }
}

function getGitHubCredentials(): { clientId: string; clientSecret: string } | null {
  const clientId = (process.env.GITHUB_CLIENT_ID || '').trim();
  const clientSecret = (process.env.GITHUB_CLIENT_SECRET || '').trim();
  if (!clientId || !clientSecret) return null;
  return { clientId, clientSecret };
}

function resolveAppOrigin(req: Request): string {
  const envUrl = (process.env.APP_URL || '').trim();
  if (
    envUrl &&
    envUrl !== 'MY_APP_URL' &&
    (envUrl.startsWith('https://') || envUrl.startsWith('http://'))
  ) {
    return envUrl.replace(/\/+$/, '');
  }

  const forwardedProto = String(req.headers['x-forwarded-proto'] || '').split(',')[0].trim();
  const forwardedHost = String(req.headers['x-forwarded-host'] || '').split(',')[0].trim();
  const host = forwardedHost || req.get('host') || `localhost:${PORT}`;
  const proto = forwardedProto || (host.startsWith('localhost') || host.startsWith('127.0.0.1') ? 'http' : 'https');
  return `${proto}://${host}`.replace(/\/+$/, '');
}

function parseCookies(cookieHeader: string | undefined): Record<string, string> {
  const result: Record<string, string> = {};
  if (!cookieHeader) return result;
  for (const part of cookieHeader.split(';')) {
    const eqIndex = part.indexOf('=');
    if (eqIndex <= 0) continue;
    const key = part.slice(0, eqIndex).trim();
    const val = part.slice(eqIndex + 1).trim();
    try {
      result[key] = decodeURIComponent(val);
    } catch {
      result[key] = val;
    }
  }
  return result;
}

function getSessionFromRequest(req: Request): { sessionId: string; entry: SessionEntry } | null {
  pruneExpiredMaps();

  const authHeader = String(req.headers.authorization || '');
  if (authHeader.startsWith('Bearer ')) {
    const bearerId = authHeader.slice('Bearer '.length).trim();
    const entry = sessions.get(bearerId);
    if (entry) return { sessionId: bearerId, entry };
  }

  const cookies = parseCookies(req.headers.cookie);
  const cookieId = cookies[SESSION_COOKIE_NAME];
  if (cookieId) {
    const entry = sessions.get(cookieId);
    if (entry) return { sessionId: cookieId, entry };
  }

  return null;
}

function isSecureRequest(req: Request): boolean {
  const forwardedProto = String(req.headers['x-forwarded-proto'] || '').toLowerCase();
  const origin = resolveAppOrigin(req);
  return req.secure || forwardedProto === 'https' || origin.startsWith('https://');
}

function buildSessionCookieHeader(sessionId: string, secure: boolean, maxAgeSeconds: number): string {
  const attrs = [
    `${SESSION_COOKIE_NAME}=${encodeURIComponent(sessionId)}`,
    'Path=/',
    'HttpOnly',
    `Max-Age=${maxAgeSeconds}`,
  ];
  if (secure) {
    attrs.push('SameSite=None', 'Secure', 'Partitioned');
  } else {
    attrs.push('SameSite=Lax');
  }
  return attrs.join('; ');
}

function requireCsrfHeader(req: Request, res: Response, next: NextFunction): void {
  const requestedWith = String(req.headers['x-requested-with'] || '');
  const customHeader = String(req.headers['x-shilpypix-request'] || '');
  const authHeader = String(req.headers.authorization || '');
  const contentType = String(req.headers['content-type'] || '').toLowerCase();

  if (customHeader === '1' || requestedWith === 'SpriteForge') {
    next();
    return;
  }

  // Fallback for proxies/mobile browsers (e.g. Opera Mini) that strip or rewrite X-Requested-With
  if (authHeader.startsWith('Bearer ') && getSessionFromRequest(req)) {
    next();
    return;
  }

  if (contentType.includes('application/json')) {
    const origin = String(req.headers.origin || '');
    const appOrigin = resolveAppOrigin(req);
    if (!origin || origin === appOrigin || origin.endsWith('.run.app')) {
      next();
      return;
    }
  }

  res.status(403).json({ error: 'Missing required CSRF verification header. Refresh and try again.' });
}

function safeHtmlJson(payload: unknown): string {
  return JSON.stringify(payload).replace(/</g, '\\u003c');
}

function renderPopupCallbackHtml(payload: Record<string, unknown>, title: string, message: string): string {
  const serialized = safeHtmlJson(payload);
  return `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>${title}</title>
  <style>
    body {
      margin: 0;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      background: #020617;
      color: #f8fafc;
      font-family: system-ui, -apple-system, sans-serif;
      padding: 24px;
      text-align: center;
    }
    .card {
      max-width: 360px;
      background: #0f172a;
      border: 1px solid #1e293b;
      border-radius: 20px;
      padding: 24px;
      box-shadow: 0 20px 50px rgba(0, 0, 0, 0.5);
    }
    h1 { font-size: 16px; margin: 0 0 8px; }
    p { font-size: 13px; color: #94a3b8; margin: 0; line-height: 1.5; }
  </style>
</head>
<body>
  <div class="card">
    <h1>${title}</h1>
    <p id="status-msg">${message}</p>
  </div>
  <script>
    (function () {
      var payload = ${serialized};
      var sentToOpener = false;
      try {
        if (window.opener && !window.opener.closed) {
          window.opener.postMessage(payload, '*');
          sentToOpener = true;
        }
      } catch (e) {}
      if (!sentToOpener) {
        var el = document.getElementById('status-msg');
        if (el && payload && payload.type === 'GITHUB_OAUTH_SUCCESS') {
          el.textContent = 'Connected! Switch back to your ShilpyPix tab and tap Refresh.';
        }
      }
      setTimeout(function () {
        try { window.close(); } catch (e) {}
      }, sentToOpener ? 350 : 2500);
    })();
  </script>
</body>
</html>`;
}

async function githubApiRequest<T>(
  token: string,
  apiPath: string,
  options: { method?: string; body?: unknown; timeoutMs?: number; retries?: number } = {}
): Promise<{ status: number; data: T }> {
  const url = apiPath.startsWith('https://') ? apiPath : `https://api.github.com${apiPath}`;
  const headers: Record<string, string> = {
    Accept: 'application/vnd.github+json',
    Authorization: `Bearer ${token}`,
    'User-Agent': 'ShilpyPix-Studio',
    'X-GitHub-Api-Version': '2022-11-28',
  };
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  const maxAttempts = Math.max(1, (options.retries ?? 2) + 1);
  const timeoutMs = options.timeoutMs ?? 25000;
  let lastError: unknown = null;

  for (let attempt = 1; attempt <= maxAttempts; attempt++) {
    try {
      const response = await fetch(url, {
        method: options.method || 'GET',
        headers,
        body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
        signal: AbortSignal.timeout(timeoutMs),
      });

      const text = await response.text();
      let data: unknown = {};
      if (text) {
        try {
          data = JSON.parse(text);
        } catch {
          data = { message: text };
        }
      }

      if ([502, 503, 504].includes(response.status) && attempt < maxAttempts) {
        await sleep(450 * attempt);
        continue;
      }

      return { status: response.status, data: data as T };
    } catch (err) {
      lastError = err;
      if (attempt < maxAttempts) {
        await sleep(450 * attempt);
        continue;
      }
    }
  }

  throw lastError instanceof Error ? lastError : new Error('GitHub API request failed.');
}

const utf8StrictDecoder = new TextDecoder('utf-8', { fatal: true });

function computeGitBlobSha(buffer: Buffer): string {
  return crypto
    .createHash('sha1')
    .update(`blob ${buffer.length}\0`)
    .update(buffer)
    .digest('hex');
}

function collectWorkspaceFiles(
  rootDir: string,
  options: { includeWorkflows?: boolean } = {}
): WorkspaceFile[] {
  const includeWorkflows = options.includeWorkflows !== false;
  const files: WorkspaceFile[] = [];

  const walk = (currentDir: string, relBase: string) => {
    const entries = fs.readdirSync(currentDir, { withFileTypes: true });
    for (const entry of entries) {
      if (entry.isDirectory()) {
        if (IGNORED_DIRS.has(entry.name)) continue;
        const nextDir = path.resolve(currentDir, entry.name);
        if (!nextDir.startsWith(rootDir + path.sep)) continue;
        const nextRel = relBase ? `${relBase}/${entry.name}` : entry.name;
        if (nextRel === 'public/assets/aistudio' || nextRel.startsWith('public/assets/aistudio/')) continue;
        if (!includeWorkflows && nextRel === '.github/workflows') continue;
        walk(nextDir, nextRel);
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
        const fullPath = path.resolve(currentDir, entry.name);
        if (!fullPath.startsWith(rootDir + path.sep)) continue;
        const relPath = relBase ? `${relBase}/${entry.name}` : entry.name;
        if (relPath.startsWith('public/assets/aistudio/')) continue;
        if (!includeWorkflows && relPath.startsWith('.github/workflows/')) continue;

        const buffer = fs.readFileSync(fullPath);
        const gitBlobSha = computeGitBlobSha(buffer);

        let textContent: string | null = null;
        if (!buffer.includes(0) && buffer.length <= 512 * 1024) {
          try {
            const decoded = utf8StrictDecoder.decode(buffer);
            // GitHub converts CRLF or validates UTF-8 when using inline content; keep exact bytes via blob for CRLF files
            if (!decoded.includes('\r')) {
              textContent = decoded;
            }
          } catch {
            textContent = null;
          }
        }

        files.push({
          path: relPath,
          size: buffer.length,
          gitBlobSha,
          textContent,
          contentBase64: textContent === null ? buffer.toString('base64') : null,
        });
      }
    }
  };

  walk(rootDir, '');
  files.sort((a, b) => a.path.localeCompare(b.path));
  return files;
}

function isValidRepoName(name: string): boolean {
  if (!name || name === '.' || name === '..') return false;
  return /^[A-Za-z0-9._-]{1,100}$/.test(name);
}

function isValidOwner(owner: string): boolean {
  return /^[A-Za-z0-9-]{1,39}$/.test(owner);
}

function isValidBranchName(branch: string): boolean {
  if (!branch || branch.length > 80) return false;
  if (branch.startsWith('/') || branch.endsWith('/') || branch.endsWith('.lock')) return false;
  if (branch.includes('..') || branch.includes('//') || branch.includes('@{')) return false;
  return /^[A-Za-z0-9._/-]+$/.test(branch);
}

async function sleep(ms: number): Promise<void> {
  return new Promise(resolve => setTimeout(resolve, ms));
}

async function runInBatches<T, R>(
  items: T[],
  batchSize: number,
  worker: (item: T) => Promise<R>
): Promise<R[]> {
  const results: R[] = [];
  for (let i = 0; i < items.length; i += batchSize) {
    const slice = items.slice(i, i + batchSize);
    const batchResults = await Promise.all(slice.map(worker));
    results.push(...batchResults);
  }
  return results;
}

async function startServer(): Promise<void> {
  const app = express();
  app.set('trust proxy', true);
  app.use(express.json({ limit: '1mb' }));

  // GitHub OAuth & Push status
  app.get('/api/github/status', (req: Request, res: Response) => {
    const creds = getGitHubCredentials();
    const callbackUrl = `${resolveAppOrigin(req)}/auth/callback`;
    const active = getSessionFromRequest(req);

    res.setHeader('Cache-Control', 'no-store');
    res.json({
      configured: Boolean(creds),
      connected: Boolean(active),
      hasWorkflowScope: active ? active.entry.scopes.includes('workflow') : false,
      callbackUrl,
      fixedRepoName: FIXED_GITHUB_REPO,
      user: active ? active.entry.user : null,
    });
  });

  // Start GitHub OAuth popup flow
  app.get('/api/github/auth/url', (req: Request, res: Response) => {
    const creds = getGitHubCredentials();
    const callbackUrl = `${resolveAppOrigin(req)}/auth/callback`;

    if (!creds) {
      res.status(400).json({
        error: 'GitHub OAuth credentials are not configured yet.',
        callbackUrl,
      });
      return;
    }

    pruneExpiredMaps();
    const state = crypto.randomBytes(24).toString('hex');
    oauthStates.set(state, {
      createdAt: Date.now(),
      callbackUrl,
    });

    const params = new URLSearchParams({
      client_id: creds.clientId,
      redirect_uri: callbackUrl,
      scope: 'repo workflow',
      state,
    });

    res.setHeader('Cache-Control', 'no-store');
    res.json({
      url: `https://github.com/login/oauth/authorize?${params.toString()}`,
      callbackUrl,
    });
  });

  // GitHub OAuth callback (supports both /auth/callback and /auth/callback/)
  app.get(['/auth/callback', '/auth/callback/'], async (req: Request, res: Response) => {
    pruneExpiredMaps();
    const creds = getGitHubCredentials();
    if (!creds) {
      res.status(500).send(
        renderPopupCallbackHtml(
          { type: 'GITHUB_OAUTH_ERROR', error: 'GitHub OAuth credentials are not configured.' },
          'Configuration Required',
          'GitHub OAuth credentials are missing on the server.'
        )
      );
      return;
    }

    const oauthError = typeof req.query.error === 'string' ? req.query.error : '';
    if (oauthError) {
      res.status(400).send(
        renderPopupCallbackHtml(
          { type: 'GITHUB_OAUTH_ERROR', error: 'GitHub authorization was cancelled or denied.' },
          'GitHub Sign-In Cancelled',
          'Authorization was cancelled. You can close this window and try again.'
        )
      );
      return;
    }

    const code = typeof req.query.code === 'string' ? req.query.code : '';
    const state = typeof req.query.state === 'string' ? req.query.state : '';

    const storedState = state ? oauthStates.get(state) : undefined;
    if (state) oauthStates.delete(state);

    if (!code || !storedState || Date.now() - storedState.createdAt > STATE_TTL_MS) {
      res.status(400).send(
        renderPopupCallbackHtml(
          { type: 'GITHUB_OAUTH_ERROR', error: 'Invalid or expired OAuth state. Please try again.' },
          'Session Expired',
          'The authorization request expired. Close this window and click Connect GitHub again.'
        )
      );
      return;
    }

    try {
      const tokenRes = await fetch('https://github.com/login/oauth/access_token', {
        method: 'POST',
        headers: {
          Accept: 'application/json',
          'Content-Type': 'application/json',
          'User-Agent': 'ShilpyPix-Studio',
        },
        body: JSON.stringify({
          client_id: creds.clientId,
          client_secret: creds.clientSecret,
          code,
          redirect_uri: storedState.callbackUrl,
        }),
      });

      const tokenJson = (await tokenRes.json()) as {
        access_token?: string;
        scope?: string;
        error?: string;
        error_description?: string;
      };

      if (!tokenRes.ok || !tokenJson.access_token) {
        res.status(400).send(
          renderPopupCallbackHtml(
            {
              type: 'GITHUB_OAUTH_ERROR',
              error: tokenJson.error_description || 'Could not complete GitHub token exchange.',
            },
            'GitHub Authorization Failed',
            'Could not verify GitHub login. Please check your OAuth App settings and try again.'
          )
        );
        return;
      }

      const accessToken = tokenJson.access_token;
      const scopes = (tokenJson.scope || '').split(/[\s,]+/).filter(Boolean);
      const userRes = await githubApiRequest<{
        login: string;
        name: string | null;
        avatar_url: string;
        html_url: string;
      }>(accessToken, '/user');

      if (userRes.status >= 400 || !userRes.data.login) {
        res.status(502).send(
          renderPopupCallbackHtml(
            { type: 'GITHUB_OAUTH_ERROR', error: 'Failed to load GitHub profile.' },
            'GitHub Profile Error',
            'Connected to GitHub, but failed to load your account profile.'
          )
        );
        return;
      }

      const user: GitHubUser = {
        login: userRes.data.login,
        name: userRes.data.name,
        avatarUrl: userRes.data.avatar_url,
        htmlUrl: userRes.data.html_url,
      };

      const sessionId = crypto.randomBytes(24).toString('hex');
      sessions.set(sessionId, {
        token: accessToken,
        user,
        scopes,
        createdAt: Date.now(),
      });

      res.setHeader(
        'Set-Cookie',
        buildSessionCookieHeader(sessionId, isSecureRequest(req), Math.floor(SESSION_TTL_MS / 1000))
      );
      res.setHeader('Cache-Control', 'no-store');
      res.send(
        renderPopupCallbackHtml(
          {
            type: 'GITHUB_OAUTH_SUCCESS',
            sessionId,
            user,
            hasWorkflowScope: scopes.includes('workflow'),
          },
          'Connected to GitHub',
          `Signed in as @${user.login}. Returning to ShilpyPix...`
        )
      );
    } catch (err) {
      console.error('GitHub OAuth callback error:', err);
      res.status(500).send(
        renderPopupCallbackHtml(
          { type: 'GITHUB_OAUTH_ERROR', error: 'Unexpected server error during GitHub sign-in.' },
          'Connection Error',
          'Could not connect to GitHub right now. Please close this window and try again.'
        )
      );
    }
  });

  // Disconnect active GitHub session
  app.post('/api/github/disconnect', requireCsrfHeader, (req: Request, res: Response) => {
    const active = getSessionFromRequest(req);
    if (active) {
      sessions.delete(active.sessionId);
    }
    res.setHeader('Set-Cookie', buildSessionCookieHeader('', isSecureRequest(req), 0));
    res.json({ ok: true });
  });

  // List authenticated user's repositories
  app.get('/api/github/repos', async (req: Request, res: Response) => {
    const active = getSessionFromRequest(req);
    if (!active) {
      res.status(401).json({ error: 'Not connected to GitHub.' });
      return;
    }

    try {
      const result = await githubApiRequest<
        Array<{
          name: string;
          full_name: string;
          owner: { login: string };
          default_branch: string;
          private: boolean;
          html_url: string;
        }>
      >(active.entry.token, '/user/repos?sort=updated&per_page=50&affiliation=owner');

      if (result.status >= 400) {
        if (result.status === 401) {
          sessions.delete(active.sessionId);
        }
        res.status(result.status).json({ error: 'Failed to load repositories from GitHub.' });
        return;
      }

      const repos: RepoSummary[] = result.data.map(r => ({
        name: r.name,
        fullName: r.full_name,
        owner: r.owner.login,
        defaultBranch: r.default_branch || 'main',
        private: Boolean(r.private),
        htmlUrl: r.html_url,
      }));

      res.setHeader('Cache-Control', 'no-store');
      res.json({ repos });
    } catch (err) {
      console.error('Failed to list GitHub repos:', err);
      res.status(500).json({ error: 'Failed to load repositories from GitHub.' });
    }
  });

  // Poll async GitHub push job status
  app.get('/api/github/push/:jobId', (req: Request, res: Response) => {
    const active = getSessionFromRequest(req);
    if (!active) {
      res.status(401).json({ error: 'Please connect your GitHub account first.' });
      return;
    }

    const jobId = String(req.params.jobId || '').trim();
    const job = pushJobs.get(jobId);
    if (!job || job.sessionId !== active.sessionId) {
      res.status(404).json({ error: 'Push job not found or expired.' });
      return;
    }

    res.setHeader('Cache-Control', 'no-store');
    res.json({
      ok: true,
      job: {
        id: job.id,
        status: job.status,
        message: job.message,
        progress: job.progress,
        total: job.total,
        result: job.result,
        error: job.error,
        statusCode: job.statusCode,
        needsWorkflowScope: job.needsWorkflowScope,
      },
    });
  });

  // Push entire workspace to GitHub via async job + fast inline Git Trees API
  app.post('/api/github/push', requireCsrfHeader, async (req: Request, res: Response) => {
    const active = getSessionFromRequest(req);
    if (!active) {
      res.status(401).json({ error: 'Please connect your GitHub account first.' });
      return;
    }

    const body = (req.body || {}) as {
      mode?: unknown;
      repoName?: unknown;
      owner?: unknown;
      branch?: unknown;
      isPrivate?: unknown;
      commitMessage?: unknown;
      includeWorkflows?: unknown;
      cleanSync?: unknown;
    };

    const repoName = FIXED_GITHUB_REPO;
    const owner = active.entry.user.login;
    const branch =
      typeof body.branch === 'string' && body.branch.trim() ? body.branch.trim() : 'main';
    const isPrivate = Boolean(body.isPrivate);
    const includeWorkflows = body.includeWorkflows !== false;
    const cleanSync = body.cleanSync !== false;
    const rawMsg = typeof body.commitMessage === 'string' ? body.commitMessage.trim() : '';
    const commitMessage = rawMsg.slice(0, 200) || 'Push ShilpyPix Studio app source';

    if (!isValidRepoName(repoName)) {
      res.status(400).json({
        error: 'Invalid repository name. Use letters, numbers, dots, underscores, or hyphens.',
      });
      return;
    }

    if (!isValidOwner(owner)) {
      res.status(400).json({ error: 'Invalid GitHub owner username.' });
      return;
    }

    if (!isValidBranchName(branch)) {
      res.status(400).json({ error: 'Invalid branch name.' });
      return;
    }

    pruneExpiredMaps();
    const jobId = crypto.randomBytes(24).toString('hex');
    const now = Date.now();
    const job: PushJobEntry = {
      id: jobId,
      sessionId: active.sessionId,
      status: 'running',
      message: 'Preparing repository...',
      progress: 0,
      total: 100,
      createdAt: now,
      updatedAt: now,
    };
    pushJobs.set(jobId, job);

    const updateJob = (patch: Partial<PushJobEntry>) => {
      Object.assign(job, patch, { updatedAt: Date.now() });
    };

    const failJob = (error: string, statusCode = 500, needsWorkflowScope = false) => {
      updateJob({
        status: 'failed',
        error,
        statusCode,
        needsWorkflowScope,
      });
    };

    const token = active.entry.token;
    const currentUserLogin = active.entry.user.login;

    void (async () => {
      try {
        let targetOwner = currentUserLogin;
        let repoHtmlUrl = `https://github.com/${targetOwner}/${repoName}`;
        let defaultBranch = branch;
        let repoAlreadyExisted = false;

        updateJob({ message: `Checking repository ${targetOwner}/${repoName}...`, progress: 5 });
        const repoInfo = await githubApiRequest<{
          html_url?: string;
          default_branch?: string;
          message?: string;
        }>(token, `/repos/${encodeURIComponent(targetOwner)}/${encodeURIComponent(repoName)}`);

        if (repoInfo.status === 200) {
          repoAlreadyExisted = true;
          repoHtmlUrl = repoInfo.data.html_url || repoHtmlUrl;
          defaultBranch = repoInfo.data.default_branch || branch;
        } else if (repoInfo.status === 404) {
          updateJob({ message: `Creating repository ${repoName}...`, progress: 7 });
          const createRes = await githubApiRequest<{
            name?: string;
            full_name?: string;
            html_url?: string;
            default_branch?: string;
            owner?: { login: string };
            message?: string;
          }>(token, '/user/repos', {
            method: 'POST',
            body: {
              name: repoName,
              private: isPrivate,
              auto_init: true,
              description: 'ShilpyPix Studio - 2D Sprite & 3D Voxel Editor',
            },
          });

          if (createRes.status >= 400) {
            failJob(createRes.data.message || 'Could not create GitHub repository.', createRes.status);
            return;
          }

          targetOwner = createRes.data.owner?.login || currentUserLogin;
          repoHtmlUrl = createRes.data.html_url || `https://github.com/${targetOwner}/${repoName}`;
          defaultBranch = createRes.data.default_branch || 'main';
        } else {
          failJob(
            repoInfo.data.message || `Failed to access repository ${targetOwner}/${repoName}.`,
            repoInfo.status
          );
          return;
        }

        const repoBasePath = `/repos/${encodeURIComponent(targetOwner)}/${encodeURIComponent(repoName)}`;

        // Locate or initialize branch ref
        updateJob({ message: `Resolving branch "${branch}"...`, progress: 12 });
        let parentCommitSha: string | null = null;
        let branchExists = false;

        const lookupBranchSha = async (
          branchName: string
        ): Promise<{ sha: string | null; empty: boolean }> => {
          const refRes = await githubApiRequest<{
            object?: { sha: string };
            message?: string;
          }>(token, `${repoBasePath}/git/ref/heads/${encodeURIComponent(branchName)}`);

          if (refRes.status === 200 && refRes.data.object?.sha) {
            return { sha: refRes.data.object.sha, empty: false };
          }
          if (refRes.status === 409) {
            return { sha: null, empty: true };
          }
          return { sha: null, empty: false };
        };

        if (!repoAlreadyExisted) {
          for (let attempt = 0; attempt < 5; attempt++) {
            const check = await lookupBranchSha(defaultBranch);
            if (check.sha) {
              parentCommitSha = check.sha;
              if (defaultBranch === branch) branchExists = true;
              break;
            }
            await sleep(500);
          }
        } else {
          const targetCheck = await lookupBranchSha(branch);
          if (targetCheck.sha) {
            parentCommitSha = targetCheck.sha;
            branchExists = true;
          } else if (!targetCheck.empty && defaultBranch !== branch) {
            const defaultCheck = await lookupBranchSha(defaultBranch);
            if (defaultCheck.sha) {
              parentCommitSha = defaultCheck.sha;
            }
          }
        }

        if (!parentCommitSha) {
          updateJob({ message: 'Initializing empty repository...', progress: 18 });
          const seedRes = await githubApiRequest<{
            commit?: { sha: string };
            message?: string;
          }>(token, `${repoBasePath}/contents/README.md`, {
            method: 'PUT',
            body: {
              message: 'Initialize repository',
              content: Buffer.from(
                `# ${repoName}\n\nShilpyPix 2D Sprite & 3D Voxel Studio\n`,
                'utf8'
              ).toString('base64'),
              branch,
            },
          });

          if (seedRes.status >= 400 || !seedRes.data.commit?.sha) {
            failJob(
              seedRes.data.message || 'Failed to initialize empty GitHub repository.',
              seedRes.status >= 400 ? seedRes.status : 500
            );
            return;
          }
          parentCommitSha = seedRes.data.commit.sha;
          branchExists = true;
        }

        const commitInfo = await githubApiRequest<{
          tree?: { sha: string };
          message?: string;
        }>(token, `${repoBasePath}/git/commits/${parentCommitSha}`);

        if (commitInfo.status >= 400 || !commitInfo.data.tree?.sha) {
          failJob(
            commitInfo.data.message || 'Failed to read base commit tree on GitHub.',
            commitInfo.status >= 400 ? commitInfo.status : 502
          );
          return;
        }
        let currentTreeSha = commitInfo.data.tree.sha;

        // Collect workspace files
        updateJob({ message: 'Scanning workspace source files...', progress: 24 });
        const workspaceFiles = collectWorkspaceFiles(ROOT_DIR, { includeWorkflows });
        if (workspaceFiles.length === 0) {
          failJob('No workspace source files were found to push.', 500);
          return;
        }

        // Check existing recursive tree so unchanged files are skipped automatically
        const existingShas = new Map<string, string>();
        if (repoAlreadyExisted) {
          const existingTreeRes = await githubApiRequest<{
            tree?: Array<{ path?: string; type?: string; sha?: string }>;
            truncated?: boolean;
          }>(token, `${repoBasePath}/git/trees/${currentTreeSha}?recursive=1`);
          if (existingTreeRes.status === 200 && Array.isArray(existingTreeRes.data.tree)) {
            for (const item of existingTreeRes.data.tree) {
              if (item.type === 'blob' && item.path && item.sha) {
                existingShas.set(item.path, item.sha);
              }
            }
          }
        }

        const filesToPush = workspaceFiles.filter(
          file => existingShas.get(file.path) !== file.gitBlobSha
        );
        const workspacePathSet = new Set(workspaceFiles.map(file => file.path));
        const deletedStalePaths = Array.from(existingShas.keys()).filter(existingPath => {
          if (workspacePathSet.has(existingPath)) return false;
          if (!includeWorkflows && existingPath.startsWith('.github/workflows/')) {
            return false;
          }
          if (cleanSync) {
            return true;
          }
          // When cleanSync is disabled, still remove stale extra workflow files so CI never conflicts
          return includeWorkflows && existingPath.startsWith('.github/workflows/');
        });

        if (filesToPush.length === 0 && deletedStalePaths.length === 0) {
          updateJob({
            status: 'completed',
            message: 'Repository is already up to date.',
            progress: 100,
            result: {
              ok: true,
              repoUrl: repoHtmlUrl,
              commitUrl: `${repoHtmlUrl}/commit/${parentCommitSha}`,
              branch,
              fullName: `${targetOwner}/${repoName}`,
              filesCount: workspaceFiles.length,
              uploadedCount: 0,
              removedCount: 0,
            },
          });
          return;
        }

        // Upload only binary/CRLF files via /git/blobs; UTF-8 text files go directly inside /git/trees
        const binaryFiles = filesToPush.filter(file => file.textContent === null);
        const textFiles = filesToPush.filter(file => file.textContent !== null);

        type TreeInputEntry =
          | { path: string; mode: '100644'; type: 'blob'; sha: string | null }
          | { path: string; mode: '100644'; type: 'blob'; content: string };

        const treeEntries: TreeInputEntry[] = [];

        for (const deletedPath of deletedStalePaths) {
          treeEntries.push({
            path: deletedPath,
            mode: '100644',
            type: 'blob',
            sha: null,
          });
        }

        if (binaryFiles.length > 0) {
          updateJob({
            message: `Uploading ${binaryFiles.length} binary asset${binaryFiles.length === 1 ? '' : 's'}...`,
            progress: 35,
          });
          const uploadedBinaries = await runInBatches(binaryFiles, 3, async file => {
            const blobRes = await githubApiRequest<{ sha?: string; message?: string }>(
              token,
              `${repoBasePath}/git/blobs`,
              {
                method: 'POST',
                timeoutMs: 60000,
                body: {
                  content: file.contentBase64,
                  encoding: 'base64',
                },
              }
            );
            if (blobRes.status >= 400 || !blobRes.data.sha) {
              throw new Error(blobRes.data.message || `Failed to upload ${file.path}`);
            }
            return {
              path: file.path,
              mode: '100644' as const,
              type: 'blob' as const,
              sha: blobRes.data.sha,
            };
          });
          treeEntries.push(...uploadedBinaries);
        }

        for (const file of textFiles) {
          treeEntries.push({
            path: file.path,
            mode: '100644',
            type: 'blob',
            content: file.textContent!,
          });
        }

        // Chunk Git Trees calls (~1.2 MB payload cap per request) to stay well under GitHub API limits
        const MAX_TREE_CHUNK_BYTES = 1_200_000;
        const chunks: TreeInputEntry[][] = [];
        let currentChunk: TreeInputEntry[] = [];
        let currentBytes = 0;

        for (const entry of treeEntries) {
          const entryBytes = 'content' in entry ? Buffer.byteLength(entry.content, 'utf8') + entry.path.length + 64 : 160;
          if (currentChunk.length > 0 && (currentBytes + entryBytes > MAX_TREE_CHUNK_BYTES || currentChunk.length >= 250)) {
            chunks.push(currentChunk);
            currentChunk = [];
            currentBytes = 0;
          }
          currentChunk.push(entry);
          currentBytes += entryBytes;
        }
        if (currentChunk.length > 0) {
          chunks.push(currentChunk);
        }

        for (let i = 0; i < chunks.length; i++) {
          const pct = 50 + Math.round(((i + 1) / chunks.length) * 32);
          const cleanNote =
            deletedStalePaths.length > 0 ? `, removing ${deletedStalePaths.length} extra files` : '';
          updateJob({
            message:
              chunks.length === 1
                ? `Syncing ${filesToPush.length} files${cleanNote}...`
                : `Syncing batch ${i + 1} of ${chunks.length} (${filesToPush.length} files${cleanNote})...`,
            progress: pct,
          });

          const treeRes = await githubApiRequest<{ sha?: string; message?: string }>(
            token,
            `${repoBasePath}/git/trees`,
            {
              method: 'POST',
              timeoutMs: 35000,
              body: {
                base_tree: currentTreeSha,
                tree: chunks[i],
              },
            }
          );

          if (treeRes.status >= 400 || !treeRes.data.sha) {
            const rawMsg = treeRes.data.message || 'Failed to create GitHub commit tree.';
            const workflowScopeIssue =
              /workflow/i.test(rawMsg) && includeWorkflows;
            failJob(
              workflowScopeIssue
                ? 'GitHub blocked pushing .github/workflows/* because your current GitHub sign-in needs workflow permission. Click "Reconnect GitHub (Allow Workflows)" or push without workflows.'
                : rawMsg,
              treeRes.status >= 400 ? treeRes.status : 502,
              workflowScopeIssue
            );
            return;
          }
          currentTreeSha = treeRes.data.sha;
        }

        updateJob({ message: 'Creating commit...', progress: 88 });
        const newCommitRes = await githubApiRequest<{
          sha?: string;
          html_url?: string;
          message?: string;
        }>(token, `${repoBasePath}/git/commits`, {
          method: 'POST',
          body: {
            message: commitMessage,
            tree: currentTreeSha,
            parents: [parentCommitSha],
          },
        });

        if (newCommitRes.status >= 400 || !newCommitRes.data.sha) {
          const rawMsg = newCommitRes.data.message || 'Failed to create GitHub commit.';
          const workflowScopeIssue = /workflow/i.test(rawMsg) && includeWorkflows;
          failJob(rawMsg, newCommitRes.status >= 400 ? newCommitRes.status : 502, workflowScopeIssue);
          return;
        }

        if (includeWorkflows) {
          updateJob({ message: 'Cleaning old workflow runs on GitHub...', progress: 91 });
          try {
            const artifactsRes = await githubApiRequest<{
              artifacts?: Array<{ id?: number }>;
            }>(token, `${repoBasePath}/actions/artifacts?per_page=100`, { timeoutMs: 15000, retries: 0 });
            const artifactIds = (artifactsRes.data.artifacts || [])
              .map(a => a.id)
              .filter((id): id is number => typeof id === 'number');
            if (artifactIds.length > 0) {
              await runInBatches(artifactIds.slice(0, 60), 5, async artifactId => {
                await githubApiRequest(token, `${repoBasePath}/actions/artifacts/${artifactId}`, {
                  method: 'DELETE',
                  timeoutMs: 10000,
                  retries: 0,
                }).catch(() => undefined);
              });
            }

            const runsRes = await githubApiRequest<{
              workflow_runs?: Array<{ id?: number; status?: string }>;
            }>(token, `${repoBasePath}/actions/runs?per_page=100`, { timeoutMs: 15000, retries: 0 });
            const oldRunIds = (runsRes.data.workflow_runs || [])
              .filter(r => r.status === 'completed' && typeof r.id === 'number')
              .map(r => r.id as number);
            if (oldRunIds.length > 0) {
              await runInBatches(oldRunIds.slice(0, 60), 5, async runId => {
                await githubApiRequest(token, `${repoBasePath}/actions/runs/${runId}`, {
                  method: 'DELETE',
                  timeoutMs: 10000,
                  retries: 0,
                }).catch(() => undefined);
              });
            }
          } catch {
            // Best-effort cleanup; never block the code push
          }
        }

        updateJob({ message: `Updating branch "${branch}"...`, progress: 95 });
        if (branchExists) {
          const updateRefRes = await githubApiRequest<{ message?: string }>(
            token,
            `${repoBasePath}/git/refs/heads/${encodeURIComponent(branch)}`,
            {
              method: 'PATCH',
              body: {
                sha: newCommitRes.data.sha,
                force: false,
              },
            }
          );
          if (updateRefRes.status >= 400) {
            const rawMsg = updateRefRes.data.message || `Failed to update branch "${branch}".`;
            const workflowScopeIssue = /workflow/i.test(rawMsg) && includeWorkflows;
            failJob(
              workflowScopeIssue
                ? 'GitHub rejected updating .github/workflows/* without workflow permission. Reconnect GitHub to grant workflow access, or uncheck workflow files.'
                : rawMsg,
              updateRefRes.status,
              workflowScopeIssue
            );
            return;
          }
        } else {
          const createRefRes = await githubApiRequest<{ message?: string }>(
            token,
            `${repoBasePath}/git/refs`,
            {
              method: 'POST',
              body: {
                ref: `refs/heads/${branch}`,
                sha: newCommitRes.data.sha,
              },
            }
          );
          if (createRefRes.status >= 400) {
            const rawMsg = createRefRes.data.message || `Failed to create branch "${branch}".`;
            const workflowScopeIssue = /workflow/i.test(rawMsg) && includeWorkflows;
            failJob(
              workflowScopeIssue
                ? 'GitHub rejected creating .github/workflows/* without workflow permission. Reconnect GitHub to grant workflow access, or uncheck workflow files.'
                : rawMsg,
              createRefRes.status,
              workflowScopeIssue
            );
            return;
          }
        }

        // If pushed to a branch other than main/master, explicitly dispatch the Android APK workflow
        if (includeWorkflows && branch !== 'main' && branch !== 'master') {
          await githubApiRequest(token, `${repoBasePath}/actions/workflows/build-apk.yml/dispatches`, {
            method: 'POST',
            body: { ref: branch },
            retries: 0,
          }).catch(() => undefined);
        }

        updateJob({
          status: 'completed',
          message:
            deletedStalePaths.length > 0
              ? `Pushed ${filesToPush.length} files & removed ${deletedStalePaths.length} extra files in ${targetOwner}/${repoName}`
              : `Pushed ${filesToPush.length} files to ${targetOwner}/${repoName}`,
          progress: 100,
          result: {
            ok: true,
            repoUrl: repoHtmlUrl,
            commitUrl:
              newCommitRes.data.html_url || `${repoHtmlUrl}/commit/${newCommitRes.data.sha}`,
            branch,
            fullName: `${targetOwner}/${repoName}`,
            filesCount: workspaceFiles.length,
            uploadedCount: filesToPush.length,
            removedCount: deletedStalePaths.length,
          },
        });
      } catch (err) {
        console.error('GitHub push failed:', err);
        const message =
          err instanceof Error ? err.message : 'Unexpected error while pushing to GitHub.';
        failJob(message, 500);
      }
    })();

    res.status(202).json({ ok: true, jobId });
  });

  // Mount Vite dev middleware or production static assets
  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(ROOT_DIR, 'dist');
    app.use(express.static(distPath));
    app.get('*', (req: Request, res: Response, next: NextFunction) => {
      if (req.path.startsWith('/api/') || req.path.startsWith('/auth/')) {
        next();
        return;
      }
      res.sendFile(path.join(distPath, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`SpriteForge server listening on http://0.0.0.0:${PORT}`);
  });
}

startServer().catch(err => {
  console.error('Failed to start SpriteForge server:', err);
  process.exit(1);
});
