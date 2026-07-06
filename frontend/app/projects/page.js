'use client';

import { useCallback, useEffect, useState } from 'react';
import { useRouter } from 'next/navigation';
import Link from 'next/link';
import { api, clearToken, downloadUrl } from '@/lib/api';

export default function ProjectsPage() {
  const router = useRouter();
  const [me, setMe] = useState(null);
  const [projects, setProjects] = useState([]);
  const [modal, setModal] = useState(null); // 'create' | 'clone' | null
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const [createForm, setCreateForm] = useState({ name: '', template: 'article' });
  const [cloneForm, setCloneForm] = useState({ url: '', name: '', username: '', password: '' });

  const load = useCallback(async () => {
    try {
      setMe(await api('/api/auth/me'));
      setProjects(await api('/api/projects'));
    } catch (err) {
      if (err.status !== 401) setError(err.message);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  async function createProject(e) {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      const p = await api('/api/projects', { method: 'POST', body: createForm });
      router.push(`/editor/${p.id}`);
    } catch (err) { setError(err.message); setBusy(false); }
  }

  async function cloneProject(e) {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      const p = await api('/api/projects/clone', { method: 'POST', body: cloneForm });
      router.push(`/editor/${p.id}`);
    } catch (err) { setError(err.message); setBusy(false); }
  }

  async function removeProject(p) {
    if (!confirm(`Delete project "${p.name}" permanently (files + git history)?`)) return;
    await api(`/api/projects/${p.id}`, { method: 'DELETE' });
    load();
  }

  function logout() {
    clearToken();
    router.push('/');
  }

  return (
    <div>
      <header className="topbar">
        <div className="brand">🍃 TeXleaf</div>
        <div className="spacer" />
        <span className="muted">{me?.username}</span>
        <button className="btn" onClick={logout}>Sign out</button>
      </header>

      <main className="dash">
        <div className="dash-head">
          <h2>Your Projects</h2>
          <div style={{ display: 'flex', gap: 8 }}>
            <button className="btn" onClick={() => { setModal('clone'); setError(''); }}>⬇ Clone from Git</button>
            <button className="btn primary" onClick={() => { setModal('create'); setError(''); }}>＋ New Project</button>
          </div>
        </div>

        {projects.length === 0 ? (
          <div className="empty">No projects yet — create one from a template or clone a Git repository.</div>
        ) : (
          <div className="project-grid">
            {projects.map((p) => (
              <div className="project-card" key={p.id}>
                <div className="pc-head">
                  <Link className="pc-name" href={`/editor/${p.id}`}>{p.name}</Link>
                  <span className="badge">{p.myRole}</span>
                </div>
                <div className="pc-meta">
                  owner: {p.owner} · updated {new Date(p.updatedAt).toLocaleString()}
                </div>
                <div className="pc-actions">
                  <Link className="btn small" href={`/editor/${p.id}`}>Open</Link>
                  <a className="btn small" href={downloadUrl(`/api/projects/${p.id}/zip`)}>ZIP</a>
                  {p.myRole === 'OWNER' && (
                    <button className="btn small danger" onClick={() => removeProject(p)}>Delete</button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
        {error && !modal && <div className="error">{error}</div>}
      </main>

      {modal === 'create' && (
        <div className="modal-backdrop" onClick={() => setModal(null)}>
          <form className="modal" onClick={(e) => e.stopPropagation()} onSubmit={createProject}>
            <h3>New Project</h3>
            <label>Name</label>
            <input required placeholder="My Paper" value={createForm.name}
                   onChange={(e) => setCreateForm({ ...createForm, name: e.target.value })} />
            <label>Template</label>
            <select value={createForm.template}
                    onChange={(e) => setCreateForm({ ...createForm, template: e.target.value })}>
              <option value="article">Article</option>
              <option value="report">Report</option>
              <option value="beamer">Beamer presentation</option>
              <option value="blank">Blank</option>
            </select>
            {error && <div className="error">{error}</div>}
            <div className="modal-actions">
              <button type="button" className="btn" onClick={() => setModal(null)}>Cancel</button>
              <button type="submit" className="btn primary" disabled={busy}>
                {busy ? 'Creating…' : 'Create'}
              </button>
            </div>
          </form>
        </div>
      )}

      {modal === 'clone' && (
        <div className="modal-backdrop" onClick={() => setModal(null)}>
          <form className="modal" onClick={(e) => e.stopPropagation()} onSubmit={cloneProject}>
            <h3>Clone from Git</h3>
            <label>Repository URL</label>
            <input required placeholder="https://github.com/user/repo.git" value={cloneForm.url}
                   onChange={(e) => setCloneForm({ ...cloneForm, url: e.target.value })} />
            <label>Project name (optional)</label>
            <input placeholder="defaults to repo name" value={cloneForm.name}
                   onChange={(e) => setCloneForm({ ...cloneForm, name: e.target.value })} />
            <label>Username (for private repos)</label>
            <input autoComplete="off" value={cloneForm.username}
                   onChange={(e) => setCloneForm({ ...cloneForm, username: e.target.value })} />
            <label>Password / token</label>
            <input type="password" autoComplete="off" value={cloneForm.password}
                   onChange={(e) => setCloneForm({ ...cloneForm, password: e.target.value })} />
            {error && <div className="error">{error}</div>}
            <div className="modal-actions">
              <button type="button" className="btn" onClick={() => setModal(null)}>Cancel</button>
              <button type="submit" className="btn primary" disabled={busy}>
                {busy ? 'Cloning…' : 'Clone'}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
