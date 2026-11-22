import React, { useState, useEffect, useCallback } from 'react';
import {
  X,
  Github,
  Check,
  Copy,
  ExternalLink,
  RefreshCw,
  LogOut,
  Lock,
  Globe,
  FolderGit2,
  GitBranch,
  UploadCloud,
  AlertCircle,
  Loader2,
  KeyRound,
} from 'lucide-react';

interface GitHubUser {
  login: string;
  name: string | null;
  avatarUrl: string;
  htmlUrl: string;
}

interface RepoSummary {
  name: string;
  fullName: string;
  owner: string;
  defaultBranch: string;
  private: boolean;
  htmlUrl: string;
}

interface PushResult {
  ok: boolean;
  repoUrl: string;
  commitUrl: string;
  branch: string;
  fullName: string;
  filesCount: number;
}

interface GitHubPushModalProps {
  onClose: () => void;
  sessionId: string | null;
  onSessionChange: (sessionId: string | null) => void;
}

export const GitHubPushModal: React.FC<GitHubPushModalProps> = ({
  onClose,
  sessionId,
  onSessionChange,
}) => {
  const [loadingStatus, setLoadingStatus] = useState(true);
  const [configured, setConfigured] = useState(false);
  const [connected, setConnected] = useState(false);
  const [callbackUrl, setCallbackUrl] = useState('');
  const [user, setUser] = useState<GitHubUser | null>(null);

  const [authLoading, setAuthLoading] = useState(false);
  const [blockedAuthUrl, setBlockedAuthUrl] = useState<string | null>(null);
  const [copiedCallback, setCopiedCallback] = useState(false);

  const [repos, setRepos] = useState<RepoSummary[]>([]);
  const [loadingRepos, setLoadingRepos] = useState(false);

  const [repoMode, setRepoMode] = useState<'new' | 'existing'>('new');
  const [repoName, setRepoName] = useState('spriteforge-studio');
  const [selectedExistingKey, setSelectedExistingKey] = useState('');
  const [branch, setBranch] = useState('main');
  const [isPrivate, setIsPrivate] = useState(false);
  const [commitMessage, setCommitMessage] = useState('Push SpriteForge Studio app source');

  const [isPushing, setIsPushing] = useState(false);
  const [pushResult, setPushResult] = useState<PushResult | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const authHeaders = useCallback(
    (sid: string | null): Record<string, string> => {
      const headers: Record<string, string> = {
        'X-Requested-With': 'SpriteForge',
      };
      if (sid) {
        headers.Authorization = `Bearer ${sid}`;
      }
      return headers;
    },
    []
  );

  const fetchRepos = useCallback(
    async (sid: string | null) => {
      setLoadingRepos(true);
      try {
        const res = await fetch('/api/github/repos', {
          headers: authHeaders(sid),
        });
        if (!res.ok) return;
        const data = (await res.json()) as { repos?: RepoSummary[] };
        const list = Array.isArray(data.repos) ? data.repos : [];
        setRepos(list);
        if (list.length > 0) {
          setSelectedExistingKey(prev => prev || list[0].fullName);
        }
      } catch {
        // Non-blocking
      } finally {
        setLoadingRepos(false);
      }
    },
    [authHeaders]
  );

  const loadStatus = useCallback(
    async (sidOverride?: string | null) => {
      const activeSid = sidOverride !== undefined ? sidOverride : sessionId;
      setLoadingStatus(true);
      setErrorMsg(null);
      try {
        const res = await fetch('/api/github/status', {
          headers: authHeaders(activeSid),
        });
        const data = (await res.json()) as {
          configured: boolean;
          connected: boolean;
          callbackUrl: string;
          user: GitHubUser | null;
        };
        setConfigured(Boolean(data.configured));
        setConnected(Boolean(data.connected));
        setCallbackUrl(data.callbackUrl || `${window.location.origin}/auth/callback`);
        setUser(data.user || null);
        if (data.connected) {
          fetchRepos(activeSid);
        }
      } catch {
        setErrorMsg('Could not reach the SpriteForge server. Try refreshing the page.');
      } finally {
        setLoadingStatus(false);
      }
    },
    [sessionId, authHeaders, fetchRepos]
  );

  useEffect(() => {
    loadStatus();
  }, [loadStatus]);

  // Listen for OAuth popup completion
  useEffect(() => {
    const handleMessage = (event: MessageEvent) => {
      const payload = event.data as
        | { type?: string; sessionId?: string; user?: GitHubUser; error?: string }
        | undefined;
      if (!payload || typeof payload !== 'object') return;

      if (payload.type === 'GITHUB_OAUTH_SUCCESS' && payload.sessionId) {
        setAuthLoading(false);
        setBlockedAuthUrl(null);
        setErrorMsg(null);
        onSessionChange(payload.sessionId);
        if (payload.user) {
          setUser(payload.user);
          setConnected(true);
          fetchRepos(payload.sessionId);
        } else {
          loadStatus(payload.sessionId);
        }
      } else if (payload.type === 'GITHUB_OAUTH_ERROR') {
        setAuthLoading(false);
        setErrorMsg(payload.error || 'GitHub authorization did not complete.');
      }
    };

    window.addEventListener('message', handleMessage);
    return () => window.removeEventListener('message', handleMessage);
  }, [onSessionChange, fetchRepos, loadStatus]);

  const handleConnectGitHub = async () => {
    setErrorMsg(null);
    setBlockedAuthUrl(null);
    setAuthLoading(true);
    try {
      const res = await fetch('/api/github/auth/url');
      const data = (await res.json()) as { url?: string; error?: string };
      if (!res.ok || !data.url) {
        setAuthLoading(false);
        setErrorMsg(data.error || 'Unable to start GitHub authorization.');
        return;
      }

      const width = 520;
      const height = 680;
      const left = Math.max(0, Math.round(window.screenX + (window.outerWidth - width) / 2));
      const top = Math.max(0, Math.round(window.screenY + (window.outerHeight - height) / 2));
      const popup = window.open(
        data.url,
        'spriteforge_github_oauth',
        `width=${width},height=${height},left=${left},top=${top},noopener=no`
      );

      if (!popup || popup.closed) {
        setAuthLoading(false);
        setBlockedAuthUrl(data.url);
      }
    } catch {
      setAuthLoading(false);
      setErrorMsg('Failed to contact server for GitHub OAuth URL.');
    }
  };

  const handleDisconnect = async () => {
    try {
      await fetch('/api/github/disconnect', {
        method: 'POST',
        headers: authHeaders(sessionId),
      });
    } catch {
      // Ignore network errors during sign-out cleanup
    }
    onSessionChange(null);
    setConnected(false);
    setUser(null);
    setRepos([]);
    setPushResult(null);
  };

  const handleSelectExistingRepo = (fullName: string) => {
    setSelectedExistingKey(fullName);
    const match = repos.find(r => r.fullName === fullName);
    if (match) {
      setBranch(match.defaultBranch || 'main');
    }
  };

  const handlePush = async () => {
    setErrorMsg(null);
    setPushResult(null);

    let targetRepoName = repoName.trim();
    let targetOwner = user?.login || '';

    if (repoMode === 'existing') {
      const selected = repos.find(r => r.fullName === selectedExistingKey);
      if (!selected) {
        setErrorMsg('Please select a destination repository.');
        return;
      }
      targetRepoName = selected.name;
      targetOwner = selected.owner;
    } else if (!targetRepoName) {
      setErrorMsg('Please enter a repository name.');
      return;
    }

    setIsPushing(true);
    try {
      const res = await fetch('/api/github/push', {
        method: 'POST',
        headers: {
          ...authHeaders(sessionId),
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          mode: repoMode,
          repoName: targetRepoName,
          owner: targetOwner,
          branch: branch.trim() || 'main',
          isPrivate,
          commitMessage: commitMessage.trim() || 'Push SpriteForge Studio app source',
        }),
      });

      const data = (await res.json()) as PushResult & { error?: string };
      if (!res.ok || !data.ok) {
        if (res.status === 401) {
          onSessionChange(null);
          setConnected(false);
          setUser(null);
        }
        setErrorMsg(data.error || 'Failed to push files to GitHub.');
        return;
      }

      setPushResult(data);
      fetchRepos(sessionId);
    } catch {
      setErrorMsg('Network error while pushing to GitHub.');
    } finally {
      setIsPushing(false);
    }
  };

  const handleCopyCallback = () => {
    if (!callbackUrl || !navigator.clipboard) return;
    navigator.clipboard.writeText(callbackUrl);
    setCopiedCallback(true);
    setTimeout(() => setCopiedCallback(false), 2000);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-0 sm:p-4 bg-black/80 backdrop-blur-sm select-none">
      <div className="bg-slate-900 border border-slate-800 rounded-t-3xl sm:rounded-3xl w-full max-w-lg overflow-hidden shadow-2xl flex flex-col max-h-[92vh]">
        {/* Header */}
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-800 bg-slate-950/70">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-xl bg-slate-800 text-white border border-slate-700">
              <Github className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-base font-bold text-white">Connect & Push to GitHub</h2>
              <p className="text-xs text-slate-400">Push full SpriteForge app codebase directly</p>
            </div>
          </div>

          <button
            onClick={onClose}
            aria-label="Close GitHub modal"
            className="p-2 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-5 space-y-4 overflow-y-auto">
          {errorMsg && (
            <div className="p-3 rounded-2xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-xs flex items-start gap-2.5">
              <AlertCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
              <span className="leading-relaxed">{errorMsg}</span>
            </div>
          )}

          {loadingStatus ? (
            <div className="py-10 flex flex-col items-center justify-center gap-3 text-slate-400 text-xs">
              <Loader2 className="w-6 h-6 animate-spin text-sky-400" />
              <span>Checking GitHub connection...</span>
            </div>
          ) : !configured ? (
            /* Step 1: OAuth App Secrets Setup Guide */
            <div className="space-y-4">
              <div className="p-4 rounded-2xl bg-amber-500/10 border border-amber-500/30 space-y-2">
                <div className="flex items-center gap-2 text-xs font-bold text-amber-300">
                  <KeyRound className="w-4 h-4" />
                  <span>Add GitHub OAuth Secrets</span>
                </div>
                <p className="text-xs text-slate-300 leading-relaxed">
                  To authorize GitHub login from SpriteForge, add your OAuth App credentials in AI Studio{' '}
                  <strong className="text-white">Settings → Secrets</strong>:
                </p>
                <div className="grid grid-cols-1 gap-1.5 pt-1 text-[11px] font-mono">
                  <div className="px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-sky-300">
                    GITHUB_CLIENT_ID
                  </div>
                  <div className="px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-sky-300">
                    GITHUB_CLIENT_SECRET
                  </div>
                </div>
              </div>

              <div className="p-4 rounded-2xl bg-slate-950 border border-slate-800 space-y-2">
                <span className="block text-xs font-semibold text-slate-300">
                  Authorization Callback URL (for your GitHub OAuth App)
                </span>
                <div className="flex items-center gap-2">
                  <input
                    type="text"
                    readOnly
                    value={callbackUrl}
                    className="flex-1 bg-slate-900 border border-slate-800 rounded-xl px-3 py-2 text-[11px] font-mono text-slate-300 truncate select-all"
                  />
                  <button
                    onClick={handleCopyCallback}
                    className={`min-h-[36px] px-3 rounded-xl text-xs font-semibold flex items-center gap-1.5 transition-all ${
                      copiedCallback
                        ? 'bg-emerald-500 text-white'
                        : 'bg-slate-800 hover:bg-slate-700 text-slate-200'
                    }`}
                  >
                    {copiedCallback ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
                    <span>{copiedCallback ? 'Copied' : 'Copy'}</span>
                  </button>
                </div>
              </div>

              <button
                onClick={() => loadStatus()}
                className="w-full min-h-[44px] rounded-2xl bg-sky-500 hover:bg-sky-400 text-white font-semibold text-xs flex items-center justify-center gap-2 active:scale-95 transition-all"
              >
                <RefreshCw className="w-4 h-4" />
                <span>Refresh Connection Status</span>
              </button>
            </div>
          ) : !connected ? (
            /* Step 2: Connect GitHub Account */
            <div className="space-y-4">
              <div className="p-4 rounded-2xl bg-slate-950 border border-slate-800 space-y-2.5">
                <h3 className="text-sm font-bold text-white">Authorize SpriteForge on GitHub</h3>
                <p className="text-xs text-slate-400 leading-relaxed">
                  Connect your GitHub account to create a repository or push all SpriteForge source files, assets, and Android APK CI workflows in one tap.
                </p>
              </div>

              <button
                onClick={handleConnectGitHub}
                disabled={authLoading}
                className="w-full min-h-[46px] rounded-2xl bg-white hover:bg-slate-100 disabled:opacity-60 text-slate-950 font-bold text-xs flex items-center justify-center gap-2 shadow-lg active:scale-95 transition-all"
              >
                {authLoading ? (
                  <>
                    <Loader2 className="w-4 h-4 animate-spin" />
                    <span>Waiting for GitHub sign-in...</span>
                  </>
                ) : (
                  <>
                    <Github className="w-4 h-4" />
                    <span>Connect GitHub Account</span>
                  </>
                )}
              </button>

              {blockedAuthUrl && (
                <div className="p-3.5 rounded-2xl bg-sky-500/10 border border-sky-500/30 space-y-2">
                  <p className="text-xs text-sky-200">
                    Your browser blocked the popup window. Tap below to open GitHub authorization directly:
                  </p>
                  <a
                    href={blockedAuthUrl}
                    target="_blank"
                    className="w-full min-h-[40px] rounded-xl bg-sky-500 hover:bg-sky-400 text-white font-semibold text-xs flex items-center justify-center gap-2"
                  >
                    <ExternalLink className="w-3.5 h-3.5" />
                    <span>Continue to GitHub Login</span>
                  </a>
                </div>
              )}

              {/* Always show exact Authorization Callback URL sent to GitHub */}
              <div className="p-3.5 rounded-2xl bg-slate-950 border border-slate-800 space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[11px] font-semibold text-slate-300">
                    Required GitHub OAuth Callback URL
                  </span>
                  <button
                    onClick={() => loadStatus()}
                    className="text-[11px] text-sky-400 hover:text-sky-300 flex items-center gap-1"
                  >
                    <RefreshCw className="w-3 h-3" />
                    <span>Refresh</span>
                  </button>
                </div>
                <div className="flex items-center gap-2">
                  <input
                    type="text"
                    readOnly
                    value={callbackUrl}
                    className="flex-1 bg-slate-900 border border-slate-800 rounded-xl px-2.5 py-2 text-[11px] font-mono text-slate-300 truncate select-all"
                  />
                  <button
                    onClick={handleCopyCallback}
                    className={`min-h-[34px] px-2.5 rounded-xl text-xs font-semibold flex items-center gap-1 transition-all shrink-0 ${
                      copiedCallback
                        ? 'bg-emerald-500 text-white'
                        : 'bg-slate-800 hover:bg-slate-700 text-slate-200'
                    }`}
                  >
                    {copiedCallback ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
                    <span>{copiedCallback ? 'Copied' : 'Copy'}</span>
                  </button>
                </div>
                <p className="text-[11px] text-slate-500 leading-relaxed">
                  Paste this exact URL into your GitHub OAuth App&apos;s <strong className="text-slate-300">Authorization callback URL</strong> field (GitHub allows only 1 callback URL per OAuth App).
                </p>
              </div>
            </div>
          ) : (
            /* Step 3: Push Form */
            <div className="space-y-4">
              {/* Connected Account Card */}
              <div className="p-3 rounded-2xl bg-slate-950 border border-slate-800 flex items-center justify-between gap-3">
                <div className="flex items-center gap-2.5 min-w-0">
                  {user?.avatarUrl ? (
                    <img
                      src={user.avatarUrl}
                      alt={user.login}
                      className="w-9 h-9 rounded-full border border-slate-700 shrink-0"
                    />
                  ) : (
                    <div className="w-9 h-9 rounded-full bg-slate-800 flex items-center justify-center shrink-0">
                      <Github className="w-4 h-4 text-white" />
                    </div>
                  )}
                  <div className="min-w-0">
                    <div className="text-xs font-bold text-white truncate">
                      {user?.name || `@${user?.login}`}
                    </div>
                    <div className="text-[11px] font-mono text-emerald-400 truncate">
                      Connected as @{user?.login}
                    </div>
                  </div>
                </div>

                <button
                  onClick={handleDisconnect}
                  title="Disconnect GitHub account"
                  className="min-h-[34px] px-2.5 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white text-xs font-medium flex items-center gap-1.5 shrink-0"
                >
                  <LogOut className="w-3.5 h-3.5" />
                  <span>Disconnect</span>
                </button>
              </div>

              {/* Success Result Card */}
              {pushResult && (
                <div className="p-4 rounded-2xl bg-emerald-500/10 border border-emerald-500/30 space-y-3">
                  <div className="flex items-center gap-2 text-emerald-300 font-bold text-xs">
                    <Check className="w-4 h-4" />
                    <span>
                      Pushed {pushResult.filesCount} files to {pushResult.fullName} ({pushResult.branch})
                    </span>
                  </div>
                  <div className="grid grid-cols-2 gap-2">
                    <a
                      href={pushResult.repoUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="min-h-[38px] rounded-xl bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-bold text-xs flex items-center justify-center gap-1.5"
                    >
                      <ExternalLink className="w-3.5 h-3.5" />
                      <span>Open Repo</span>
                    </a>
                    <a
                      href={pushResult.commitUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="min-h-[38px] rounded-xl bg-slate-800 hover:bg-slate-700 text-white font-semibold text-xs flex items-center justify-center gap-1.5 border border-slate-700"
                    >
                      <GitBranch className="w-3.5 h-3.5" />
                      <span>View Commit</span>
                    </a>
                  </div>
                </div>
              )}

              {/* New vs Existing Repo Switch */}
              <div className="grid grid-cols-2 gap-1.5 p-1 rounded-2xl bg-slate-950 border border-slate-800">
                <button
                  onClick={() => setRepoMode('new')}
                  className={`min-h-[38px] rounded-xl text-xs font-semibold flex items-center justify-center gap-1.5 transition-all ${
                    repoMode === 'new'
                      ? 'bg-sky-500 text-white shadow-sm'
                      : 'text-slate-400 hover:text-white'
                  }`}
                >
                  <FolderGit2 className="w-3.5 h-3.5" />
                  <span>New Repository</span>
                </button>
                <button
                  onClick={() => setRepoMode('existing')}
                  className={`min-h-[38px] rounded-xl text-xs font-semibold flex items-center justify-center gap-1.5 transition-all ${
                    repoMode === 'existing'
                      ? 'bg-sky-500 text-white shadow-sm'
                      : 'text-slate-400 hover:text-white'
                  }`}
                >
                  <Github className="w-3.5 h-3.5" />
                  <span>Existing Repo</span>
                </button>
              </div>

              {repoMode === 'new' ? (
                <div className="space-y-3">
                  <div>
                    <label className="block text-xs font-semibold text-slate-300 mb-1.5">
                      Repository Name
                    </label>
                    <input
                      type="text"
                      value={repoName}
                      onChange={e => setRepoName(e.target.value)}
                      placeholder="spriteforge-studio"
                      className="w-full px-3.5 py-2.5 rounded-2xl bg-slate-950 border border-slate-800 text-xs text-white font-mono focus:outline-none focus:border-sky-500"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-slate-300 mb-1.5">
                      Visibility
                    </label>
                    <div className="grid grid-cols-2 gap-2">
                      <button
                        onClick={() => setIsPrivate(false)}
                        className={`min-h-[40px] rounded-2xl border text-xs font-semibold flex items-center justify-center gap-1.5 transition-all ${
                          !isPrivate
                            ? 'bg-sky-500/15 border-sky-500 text-white'
                            : 'bg-slate-950 border-slate-800 text-slate-400'
                        }`}
                      >
                        <Globe className="w-3.5 h-3.5" />
                        <span>Public</span>
                      </button>
                      <button
                        onClick={() => setIsPrivate(true)}
                        className={`min-h-[40px] rounded-2xl border text-xs font-semibold flex items-center justify-center gap-1.5 transition-all ${
                          isPrivate
                            ? 'bg-sky-500/15 border-sky-500 text-white'
                            : 'bg-slate-950 border-slate-800 text-slate-400'
                        }`}
                      >
                        <Lock className="w-3.5 h-3.5" />
                        <span>Private</span>
                      </button>
                    </div>
                  </div>
                </div>
              ) : (
                <div>
                  <div className="flex items-center justify-between mb-1.5">
                    <label className="text-xs font-semibold text-slate-300">
                      Choose Repository
                    </label>
                    <button
                      onClick={() => fetchRepos(sessionId)}
                      disabled={loadingRepos}
                      className="text-[11px] text-sky-400 hover:text-sky-300 flex items-center gap-1"
                    >
                      <RefreshCw className={`w-3 h-3 ${loadingRepos ? 'animate-spin' : ''}`} />
                      <span>Refresh</span>
                    </button>
                  </div>

                  {repos.length > 0 ? (
                    <select
                      value={selectedExistingKey}
                      onChange={e => handleSelectExistingRepo(e.target.value)}
                      className="w-full px-3.5 py-2.5 rounded-2xl bg-slate-950 border border-slate-800 text-xs text-white font-mono focus:outline-none focus:border-sky-500"
                    >
                      {repos.map(r => (
                        <option key={r.fullName} value={r.fullName}>
                          {r.fullName} {r.private ? '(Private)' : '(Public)'}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <div className="p-3 rounded-2xl bg-slate-950 border border-slate-800 text-xs text-slate-400">
                      {loadingRepos
                        ? 'Loading your repositories...'
                        : 'No repositories found yet. Switch to New Repository to create one.'}
                    </div>
                  )}
                </div>
              )}

              {/* Branch & Commit Message */}
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                <div>
                  <label className="block text-xs font-semibold text-slate-300 mb-1.5">
                    Branch
                  </label>
                  <input
                    type="text"
                    value={branch}
                    onChange={e => setBranch(e.target.value)}
                    placeholder="main"
                    className="w-full px-3 py-2.5 rounded-2xl bg-slate-950 border border-slate-800 text-xs text-white font-mono focus:outline-none focus:border-sky-500"
                  />
                </div>
                <div className="sm:col-span-2">
                  <label className="block text-xs font-semibold text-slate-300 mb-1.5">
                    Commit Message
                  </label>
                  <input
                    type="text"
                    value={commitMessage}
                    onChange={e => setCommitMessage(e.target.value)}
                    placeholder="Push SpriteForge Studio app source"
                    className="w-full px-3 py-2.5 rounded-2xl bg-slate-950 border border-slate-800 text-xs text-white focus:outline-none focus:border-sky-500"
                  />
                </div>
              </div>

              <button
                onClick={handlePush}
                disabled={isPushing || (repoMode === 'existing' && repos.length === 0)}
                className="w-full min-h-[46px] rounded-2xl bg-gradient-to-r from-sky-500 to-indigo-600 hover:from-sky-400 hover:to-indigo-500 disabled:opacity-50 text-white font-bold text-xs flex items-center justify-center gap-2 shadow-lg shadow-sky-500/20 active:scale-95 transition-all"
              >
                {isPushing ? (
                  <>
                    <Loader2 className="w-4 h-4 animate-spin" />
                    <span>Pushing All Files to GitHub...</span>
                  </>
                ) : (
                  <>
                    <UploadCloud className="w-4 h-4" />
                    <span>Push All Files to GitHub</span>
                  </>
                )}
              </button>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="px-5 py-3 border-t border-slate-800 bg-slate-950/80 flex items-center justify-end">
          <button
            onClick={onClose}
            className="min-h-[36px] px-4 py-1.5 rounded-xl text-xs font-semibold bg-slate-800 hover:bg-slate-700 text-slate-200 transition-colors"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};
