'use client';

import { useEffect, useState } from 'react';
import { useRouter } from 'next/navigation';
import { api, getToken, setToken } from '@/lib/api';

export default function AuthPage() {
  const router = useRouter();
  const [tab, setTab] = useState('login');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const [login, setLogin] = useState({ username: '', password: '' });
  const [reg, setReg] = useState({ username: '', email: '', password: '' });

  useEffect(() => {
    if (getToken()) {
      api('/api/auth/me')
        .then(() => router.replace('/projects'))
        .catch(() => {});
    }
  }, [router]);

  async function submit(e, path, body) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const data = await api(path, { method: 'POST', body });
      setToken(data.accessToken);
      router.push('/projects');
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-wrap">
        <div className="auth-brand">
          <h1>🍃 TeXleaf</h1>
          <p>
            Collaborative LaTeX editing with built-in Git — write, compile, and
            version your documents together.
          </p>
          <ul className="brand-points">
            <li>📄 Live PDF preview with one-click compile</li>
            <li>🔀 Full Git history, branches, diffs &amp; remotes</li>
            <li>👥 Real-time collaboration and chat</li>
            <li>📦 Templates: article, report, beamer</li>
          </ul>
        </div>

        <div className="auth-card">
          <div className="tabs">
            <button className={`tab ${tab === 'login' ? 'active' : ''}`}
                    onClick={() => { setTab('login'); setError(''); }}>
              Sign in
            </button>
            <button className={`tab ${tab === 'register' ? 'active' : ''}`}
                    onClick={() => { setTab('register'); setError(''); }}>
              Register
            </button>
          </div>

          {tab === 'login' ? (
            <form onSubmit={(e) => submit(e, '/api/auth/login', login)}>
              <label>Username or email</label>
              <input required autoComplete="username" value={login.username}
                     onChange={(e) => setLogin({ ...login, username: e.target.value })} />
              <label>Password</label>
              <input type="password" required autoComplete="current-password" value={login.password}
                     onChange={(e) => setLogin({ ...login, password: e.target.value })} />
              <button className="btn primary block" type="submit" disabled={busy}>
                {busy ? 'Signing in…' : 'Sign in'}
              </button>
            </form>
          ) : (
            <form onSubmit={(e) => submit(e, '/api/auth/register', reg)}>
              <label>Username</label>
              <input required minLength={3} maxLength={30} pattern="[a-zA-Z0-9_.\-]+" value={reg.username}
                     onChange={(e) => setReg({ ...reg, username: e.target.value })} />
              <label>Email</label>
              <input type="email" required value={reg.email}
                     onChange={(e) => setReg({ ...reg, email: e.target.value })} />
              <label>Password (min 6 chars)</label>
              <input type="password" required minLength={6} value={reg.password}
                     onChange={(e) => setReg({ ...reg, password: e.target.value })} />
              <button className="btn primary block" type="submit" disabled={busy}>
                {busy ? 'Creating…' : 'Create account'}
              </button>
            </form>
          )}

          {error && <div className="error">{error}</div>}
        </div>
      </div>
    </div>
  );
}
