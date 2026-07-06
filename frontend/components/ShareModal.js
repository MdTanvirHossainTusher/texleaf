'use client';

import { useCallback, useEffect, useState } from 'react';
import { api } from '@/lib/api';

export default function ShareModal({ projectId, myRole, onClose }) {
  const [members, setMembers] = useState([]);
  const [user, setUser] = useState('');
  const [role, setRole] = useState('EDITOR');
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try { setMembers(await api(`/api/projects/${projectId}/members`)); }
    catch (e) { setError(e.message); }
  }, [projectId]);

  useEffect(() => { load(); }, [load]);

  async function addMember(e) {
    e.preventDefault();
    setError('');
    try {
      await api(`/api/projects/${projectId}/members`, { method: 'POST', body: { user, role } });
      setUser('');
      load();
    } catch (err) { setError(err.message); }
  }

  async function removeMember(userId) {
    setError('');
    try {
      await api(`/api/projects/${projectId}/members/${userId}`, { method: 'DELETE' });
      load();
    } catch (err) { setError(err.message); }
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <h3>Share project</h3>
        <div className="member-list">
          {members.map((m) => (
            <div className="member-row" key={m.userId}>
              <span>{m.username} <span className="muted">({m.email})</span></span>
              <span>
                <span className="badge">{m.role}</span>{' '}
                {m.role !== 'OWNER' && myRole === 'OWNER' && (
                  <button className="btn small danger" onClick={() => removeMember(m.userId)}>✕</button>
                )}
              </span>
            </div>
          ))}
        </div>
        <form onSubmit={addMember}>
          <label>Add collaborator (username or email)</label>
          <div className="row">
            <input required placeholder="username or email" value={user}
                   onChange={(e) => setUser(e.target.value)} />
            <select value={role} onChange={(e) => setRole(e.target.value)} style={{ width: 110 }}>
              <option value="EDITOR">Editor</option>
              <option value="VIEWER">Viewer</option>
            </select>
            <button className="btn primary" type="submit">Add</button>
          </div>
        </form>
        {error && <div className="error">{error}</div>}
        <div className="modal-actions">
          <button className="btn" onClick={onClose}>Close</button>
        </div>
      </div>
    </div>
  );
}
