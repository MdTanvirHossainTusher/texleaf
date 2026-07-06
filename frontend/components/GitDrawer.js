'use client';

import { useCallback, useEffect, useState } from 'react';
import { api } from '@/lib/api';

export default function GitDrawer({ projectId, onClose, onWorkingTreeChanged }) {
  const [tab, setTab] = useState('changes');
  const [status, setStatus] = useState(null);
  const [workingDiff, setWorkingDiff] = useState('');
  const [commitMsg, setCommitMsg] = useState('');
  const [log, setLog] = useState([]);
  const [commitDiff, setCommitDiff] = useState('');
  const [branches, setBranches] = useState([]);
  const [newBranch, setNewBranch] = useState('');
  const [remoteUrl, setRemoteUrl] = useState('');
  const [creds, setCreds] = useState({ username: '', token: '' });
  const [hasCreds, setHasCreds] = useState(false);
  const [output, setOutput] = useState('');
  const [error, setError] = useState('');

  const refreshChanges = useCallback(async () => {
    try {
      setStatus(await api(`/api/projects/${projectId}/git/status`));
      const d = await api(`/api/projects/${projectId}/git/diff`);
      setWorkingDiff(d.diff || '(no diff vs HEAD)');
    } catch (e) { setError(e.message); }
  }, [projectId]);

  const loadHistory = useCallback(async () => {
    try { setLog(await api(`/api/projects/${projectId}/git/log`)); }
    catch (e) { setError(e.message); }
  }, [projectId]);

  const loadBranches = useCallback(async () => {
    try { setBranches(await api(`/api/projects/${projectId}/git/branches`)); }
    catch (e) { setError(e.message); }
  }, [projectId]);

  const loadRemote = useCallback(async () => {
    try {
      const r = await api(`/api/projects/${projectId}/git/remote`);
      setRemoteUrl(r.url || '');
      setHasCreds(!!r.hasCredentials);
      setCreds((c) => ({ username: r.username || '', token: '' }));
    } catch (e) { setError(e.message); }
  }, [projectId]);

  useEffect(() => {
    setError('');
    if (tab === 'changes') refreshChanges();
    if (tab === 'history') loadHistory();
    if (tab === 'branches') loadBranches();
    if (tab === 'remote') loadRemote();
  }, [tab, refreshChanges, loadHistory, loadBranches, loadRemote]);

  async function doCommit() {
    setError('');
    try {
      const c = await api(`/api/projects/${projectId}/git/commit`, {
        method: 'POST', body: { message: commitMsg }
      });
      setCommitMsg('');
      setOutput(`Committed ${c.shortSha}: ${c.message}`);
      refreshChanges();
    } catch (e) { setError(e.message); }
  }

  async function showDiff(sha) {
    setError('');
    try {
      const d = await api(`/api/projects/${projectId}/git/commits/${sha}/diff`);
      setCommitDiff(d.diff || '(empty diff)');
    } catch (e) { setError(e.message); }
  }

  async function revertTo(c) {
    if (!confirm(`Hard-reset the project to commit ${c.shortSha}? Uncommitted changes will be lost.`)) return;
    setError('');
    try {
      await api(`/api/projects/${projectId}/git/revert`, { method: 'POST', body: { sha: c.sha } });
      await loadHistory();
      onWorkingTreeChanged?.();
    } catch (e) { setError(e.message); }
  }

  async function createBranch() {
    if (!newBranch.trim()) return;
    setError('');
    try {
      await api(`/api/projects/${projectId}/git/branches`, {
        method: 'POST', body: { name: newBranch.trim(), checkout: true }
      });
      setNewBranch('');
      loadBranches();
      onWorkingTreeChanged?.();
    } catch (e) { setError(e.message); }
  }

  async function switchBranch(name) {
    setError('');
    try {
      await api(`/api/projects/${projectId}/git/branches/${encodeURIComponent(name)}/checkout`, { method: 'POST' });
      loadBranches();
      onWorkingTreeChanged?.();
    } catch (e) { setError(e.message); }
  }

  async function saveRemote() {
    setError('');
    try {
      await api(`/api/projects/${projectId}/git/remote`, { method: 'POST', body: { url: remoteUrl.trim() } });
      setOutput('Remote origin set to ' + remoteUrl.trim());
    } catch (e) { setError(e.message); }
  }

  async function saveCredentials() {
    if (!creds.username.trim()) { setError('Enter a username'); return; }
    if (!hasCreds && !creds.token.trim()) { setError('Enter a personal access token'); return; }
    setError('');
    try {
      const r = await api(`/api/projects/${projectId}/git/credentials`, {
        method: 'PUT',
        body: { username: creds.username.trim(), token: creds.token.trim() },
      });
      setHasCreds(!!r.hasCredentials);
      setCreds({ username: r.username || '', token: '' });
      setOutput('Credentials saved — Push and Pull will use them automatically.');
    } catch (e) { setError(e.message); }
  }

  async function clearCredentials() {
    setError('');
    try {
      await api(`/api/projects/${projectId}/git/credentials`, { method: 'DELETE' });
      setHasCreds(false);
      setCreds({ username: '', token: '' });
      setOutput('Saved credentials cleared.');
    } catch (e) { setError(e.message); }
  }

  async function remoteOp(op, { force = false } = {}) {
    if (force && !confirm('Force push overwrites the remote branch with your project history. Continue?')) return;
    setError('');
    setOutput((op === 'push' && force ? 'force push' : op) + '…');
    try {
      // credentials are read from what's saved on the server; nothing sent here
      const body = op === 'push' ? { force } : {};
      const r = await api(`/api/projects/${projectId}/git/${op}`, { method: 'POST', body });
      setOutput(r.result);
      if (op === 'pull') onWorkingTreeChanged?.();
    } catch (e) { setOutput(''); setError(e.message); }
  }

  return (
    <div className="drawer">
      <div className="drawer-head">
        <strong>⎇ Git</strong>
        <span className="muted">{status ? `⎇ ${status.branch}` : ''}</span>
        <div className="spacer" />
        <button className="icon-btn" onClick={onClose}>✕</button>
      </div>

      <div className="drawer-tabs">
        {['changes', 'history', 'branches', 'remote'].map((t) => (
          <button key={t} className={`tab-mini ${tab === t ? 'active' : ''}`} onClick={() => setTab(t)}>
            {t[0].toUpperCase() + t.slice(1)}
          </button>
        ))}
      </div>

      {error && <div className="error">{error}</div>}
      {output && <div className="muted small-text" style={{ whiteSpace: 'pre-wrap' }}>{output}</div>}

      {tab === 'changes' && (
        <div className="gtab">
          <div className="git-status">
            {status?.clean ? (
              <div className="muted">Working tree clean ✓</div>
            ) : (
              <>
                {status?.added.map((f) => <div className="chg add" key={'a' + f}>A {f}</div>)}
                {status?.modified.map((f) => <div className="chg mod" key={'m' + f}>M {f}</div>)}
                {status?.untracked.map((f) => <div className="chg new" key={'u' + f}>? {f}</div>)}
                {status?.missing.map((f) => <div className="chg del" key={'d' + f}>D {f}</div>)}
              </>
            )}
          </div>
          <textarea rows={2} placeholder="Commit message" value={commitMsg}
                    onChange={(e) => setCommitMsg(e.target.value)} />
          <button className="btn primary block" onClick={doCommit}>Commit all changes</button>
          <details>
            <summary className="muted">Working tree diff</summary>
            <pre className="diff">{workingDiff}</pre>
          </details>
        </div>
      )}

      {tab === 'history' && (
        <div className="gtab">
          {log.length === 0 && <div className="muted">No commits yet</div>}
          {log.map((c) => (
            <div className="commit-row" key={c.sha}>
              <div><span className="mono sha">{c.shortSha}</span> {c.message}</div>
              <div className="muted small-text">{c.author} · {new Date(c.when).toLocaleString()}</div>
              <div className="row">
                <button className="btn small" onClick={() => showDiff(c.sha)}>Diff</button>
                <button className="btn small danger" onClick={() => revertTo(c)}>Revert to this</button>
              </div>
            </div>
          ))}
          {commitDiff && <pre className="diff">{commitDiff}</pre>}
        </div>
      )}

      {tab === 'branches' && (
        <div className="gtab">
          {branches.map((b) => (
            <div className="commit-row" key={b.name}>
              <span>{b.current ? '● ' : ''}{b.name}</span>{' '}
              {!b.current && (
                <button className="btn small" onClick={() => switchBranch(b.name)}>Switch</button>
              )}
            </div>
          ))}
          <div className="row">
            <input placeholder="new-branch-name" value={newBranch}
                   onChange={(e) => setNewBranch(e.target.value)} />
            <button className="btn" onClick={createBranch}>Create + switch</button>
          </div>
        </div>
      )}

      {tab === 'remote' && (
        <div className="gtab">
          <label>Remote URL (origin)</label>
          <div className="row">
            <input placeholder="https://github.com/user/repo.git" value={remoteUrl}
                   onChange={(e) => setRemoteUrl(e.target.value)} />
            <button className="btn" onClick={saveRemote}>Set</button>
          </div>

          <label>Credentials {hasCreds
            ? <span className="cred-badge">✓ saved</span>
            : <span className="cred-badge off">not saved</span>}</label>
          <input placeholder="username" autoComplete="off" value={creds.username}
                 onChange={(e) => setCreds({ ...creds, username: e.target.value })} />
          <input type="password" autoComplete="off" value={creds.token}
                 placeholder={hasCreds ? 'token saved — leave blank to keep, or type to replace' : 'personal access token (PAT)'}
                 onChange={(e) => setCreds({ ...creds, token: e.target.value })} />
          <div className="row">
            <button className="btn primary" onClick={saveCredentials}>
              {hasCreds ? 'Update' : 'Save'} credentials
            </button>
            {hasCreds && <button className="btn danger" onClick={clearCredentials}>Clear</button>}
          </div>
          <div className="muted small-text">
            Stored encrypted on the server and reused for every Push/Pull, so you enter them once.
            The token is never sent back to the browser.
          </div>

          <div className="row" style={{ marginTop: 10 }}>
            <button className="btn primary" onClick={() => remoteOp('push')}>⬆ Push</button>
            <button className="btn" onClick={() => remoteOp('pull')}>⬇ Pull</button>
            <button className="btn danger" onClick={() => remoteOp('push', { force: true })}>⬆ Force push</button>
          </div>
          <div className="muted small-text">
            Pushing to a brand-new repo that has a README? Use <b>Pull</b> once to merge it, then Push —
            or <b>Force push</b> to make your project the source of truth.
          </div>
        </div>
      )}
    </div>
  );
}
