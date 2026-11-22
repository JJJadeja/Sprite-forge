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
  contentBase64: string;
}

const PORT = Number(process.env.PORT) || 3000;
const ROOT_DIR = path.resolve(process.cwd());
const STATE_TTL_MS = 10 * 60 * 1000;
const SESSION_TTL_MS = 12 * 60 * 60 * 1000;
const SESSION_COOKIE_NAME = 'sf_gh_session';

const IGNORED_DIRS = new Set([
  'node_modules',
  'dist',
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
  if (requestedWith !== 'SpriteForge') {
    res.status(403).json({ error: 'Missing required X-Requested-With header.' });
    return;
  }
  next();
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
          el.textContent = 'Connected! Switch back to your SpriteForge tab and tap Refresh.';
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
  options: { method?: string; body?: unknown } = {}
): Promise<{ status: number; data: T }> {
  const url = apiPath.startsWith('https://') ? apiPath : `https://api.github.com${apiPath}`;
  const headers: Record<string, string> = {
    Accept: 'application/vnd.github+json',
    Authorization: `Bearer ${token}`,
    'User-Agent': 'SpriteForge-Studio',
    'X-GitHub-Api-Version': '2022-11-28',
  };
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  const response = await fetch(url, {
    method: options.method || 'GET',
    headers,
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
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

  return { status: response.status, data: data as T };
}

function collectWorkspaceFiles(rootDir: string): WorkspaceFile[] {
  const files: WorkspaceFile[] = [];

  const walk = (currentDir: string, relBase: string) => {
    const entries = fs.readdirSync(currentDir, { withFileTypes: true });
    for (const entry of entries) {
      if (entry.isDirectory()) {
        if (IGNORED_DIRS.has(entry.name)) continue;
        const nextDir = path.resolve(currentDir, entry.name);
        if (!nextDir.startsWith(rootDir + path.sep)) continue;
        const nextRel = relBase ? `${relBase}/${entry.name}` : entry.name;
        walk(nextDir, nextRel);
      } else if (entry.isFile()) {
        if (IGNORED_FILES.has(entry.name) || entry.name.endsWith('.zip')) continue;
        const fullPath = path.resolve(currentDir, entry.name);
        if (!fullPath.startsWith(rootDir + path.sep)) continue;
        const relPath = relBase ? `${relBase}/${entry.name}` : entry.name;
        const buffer = fs.readFileSync(fullPath);
        files.push({
          path: relPath,
          contentBase64: buffer.toString('base64'),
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
      callbackUrl,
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
      scope: 'repo',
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
          'User-Agent': 'SpriteForge-Studio',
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
        createdAt: Date.now(),
      });

      res.setHeader(
        'Set-Cookie',
        buildSessionCookieHeader(sessionId, isSecureRequest(req), Math.floor(SESSION_TTL_MS / 1000))
      );
      res.setHeader('Cache-Control', 'no-store');
      res.send(
        renderPopupCallbackHtml(
          { type: 'GITHUB_OAUTH_SUCCESS', sessionId, user },
          'Connected to GitHub',
          `Signed in as @${user.login}. Returning to SpriteForge...`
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

  // Push entire workspace to GitHub via Git Data API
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
    };

    const mode = body.mode === 'existing' ? 'existing' : 'new';
    const repoName = typeof body.repoName === 'string' ? body.repoName.trim() : '';
    const owner =
      typeof body.owner === 'string' && body.owner.trim()
        ? body.owner.trim()
        : active.entry.user.login;
    const branch =
      typeof body.branch === 'string' && body.branch.trim() ? body.branch.trim() : 'main';
    const isPrivate = Boolean(body.isPrivate);
    const rawMsg = typeof body.commitMessage === 'string' ? body.commitMessage.trim() : '';
    const commitMessage = rawMsg.slice(0, 200) || 'Push SpriteForge Studio app source';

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

    const token = active.entry.token;

    try {
      let targetOwner = active.entry.user.login;
      let repoHtmlUrl = `https://github.com/${targetOwner}/${repoName}`;
      let defaultBranch = branch;

      if (mode === 'new') {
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
            description: 'SpriteForge Studio - 2D Sprite & 3D Voxel Editor',
          },
        });

        if (createRes.status >= 400) {
          const msg =
            createRes.status === 422
              ? `Repository "${repoName}" already exists. Switch to "Existing Repo" to push into it.`
              : createRes.data.message || 'Could not create GitHub repository.';
          res.status(createRes.status).json({ error: msg });
          return;
        }

        targetOwner = createRes.data.owner?.login || active.entry.user.login;
        repoHtmlUrl = createRes.data.html_url || `https://github.com/${targetOwner}/${repoName}`;
        defaultBranch = createRes.data.default_branch || 'main';
      } else {
        targetOwner = owner;
        const repoInfo = await githubApiRequest<{
          html_url?: string;
          default_branch?: string;
          message?: string;
        }>(token, `/repos/${encodeURIComponent(targetOwner)}/${encodeURIComponent(repoName)}`);

        if (repoInfo.status >= 400) {
          res.status(repoInfo.status).json({
            error: repoInfo.data.message || `Repository ${targetOwner}/${repoName} was not found.`,
          });
          return;
        }
        repoHtmlUrl = repoInfo.data.html_url || repoHtmlUrl;
        defaultBranch = repoInfo.data.default_branch || branch;
      }

      const repoBasePath = `/repos/${encodeURIComponent(targetOwner)}/${encodeURIComponent(repoName)}`;

      // Locate or initialize branch ref
      let parentCommitSha: string | null = null;
      let branchExists = false;

      const lookupBranchSha = async (branchName: string): Promise<{ sha: string | null; empty: boolean }> => {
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

      // Give GitHub auto_init a short window if newly created
      if (mode === 'new') {
        for (let attempt = 0; attempt < 4; attempt++) {
          const check = await lookupBranchSha(defaultBranch);
          if (check.sha) {
            parentCommitSha = check.sha;
            if (defaultBranch === branch) branchExists = true;
            break;
          }
          await sleep(600);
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

      // If repo is still empty (0 commits), seed initial commit via Contents API so Git Data API works
      if (!parentCommitSha) {
        const seedRes = await githubApiRequest<{
          commit?: { sha: string };
          message?: string;
        }>(token, `${repoBasePath}/contents/README.md`, {
          method: 'PUT',
          body: {
            message: 'Initialize repository',
            content: Buffer.from(
              `# ${repoName}\n\nSpriteForge 2D Sprite & 3D Voxel Studio\n`,
              'utf8'
            ).toString('base64'),
            branch,
          },
        });

        if (seedRes.status >= 400 || !seedRes.data.commit?.sha) {
          res.status(seedRes.status >= 400 ? seedRes.status : 500).json({
            error: seedRes.data.message || 'Failed to initialize empty GitHub repository.',
          });
          return;
        }
        parentCommitSha = seedRes.data.commit.sha;
        branchExists = true;
      }

      // Read parent commit's tree SHA
      const commitInfo = await githubApiRequest<{
        tree?: { sha: string };
        message?: string;
      }>(token, `${repoBasePath}/git/commits/${parentCommitSha}`);

      if (commitInfo.status >= 400 || !commitInfo.data.tree?.sha) {
        res.status(502).json({
          error: commitInfo.data.message || 'Failed to read base commit tree on GitHub.',
        });
        return;
      }
      const baseTreeSha = commitInfo.data.tree.sha;

      // Collect all workspace files and upload blobs in batches
      const workspaceFiles = collectWorkspaceFiles(ROOT_DIR);
      if (workspaceFiles.length === 0) {
        res.status(500).json({ error: 'No workspace source files were found to push.' });
        return;
      }

      const blobEntries = await runInBatches(workspaceFiles, 6, async file => {
        const blobRes = await githubApiRequest<{ sha?: string; message?: string }>(
          token,
          `${repoBasePath}/git/blobs`,
          {
            method: 'POST',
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

      // Create Git Tree
      const treeRes = await githubApiRequest<{ sha?: string; message?: string }>(
        token,
        `${repoBasePath}/git/trees`,
        {
          method: 'POST',
          body: {
            base_tree: baseTreeSha,
            tree: blobEntries,
          },
        }
      );

      if (treeRes.status >= 400 || !treeRes.data.sha) {
        res.status(502).json({
          error: treeRes.data.message || 'Failed to create GitHub commit tree.',
        });
        return;
      }

      // Create Commit
      const newCommitRes = await githubApiRequest<{
        sha?: string;
        html_url?: string;
        message?: string;
      }>(token, `${repoBasePath}/git/commits`, {
        method: 'POST',
        body: {
          message: commitMessage,
          tree: treeRes.data.sha,
          parents: [parentCommitSha],
        },
      });

      if (newCommitRes.status >= 400 || !newCommitRes.data.sha) {
        res.status(502).json({
          error: newCommitRes.data.message || 'Failed to create GitHub commit.',
        });
        return;
      }

      // Update or create target branch ref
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
          res.status(updateRefRes.status).json({
            error: updateRefRes.data.message || `Failed to update branch "${branch}".`,
          });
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
          res.status(createRefRes.status).json({
            error: createRefRes.data.message || `Failed to create branch "${branch}".`,
          });
          return;
        }
      }

      res.json({
        ok: true,
        repoUrl: repoHtmlUrl,
        commitUrl:
          newCommitRes.data.html_url || `${repoHtmlUrl}/commit/${newCommitRes.data.sha}`,
        branch,
        fullName: `${targetOwner}/${repoName}`,
        filesCount: workspaceFiles.length,
      });
    } catch (err) {
      console.error('GitHub push failed:', err);
      const message = err instanceof Error ? err.message : 'Unexpected error while pushing to GitHub.';
      res.status(500).json({ error: message });
    }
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
