'use client';

import { useEffect, useRef, useState } from 'react';

/**
 * A single-field input modal, matching the app's modal styling.
 * onSubmit(value) may be async and may throw — the error is shown inline
 * and the modal stays open so the user can correct their input.
 */
export default function PromptModal({
  title,
  label,
  placeholder,
  initialValue = '',
  hint,
  confirmLabel = 'Create',
  onSubmit,
  onClose,
}) {
  const [value, setValue] = useState(initialValue);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const inputRef = useRef(null);

  useEffect(() => {
    inputRef.current?.focus();
    inputRef.current?.select();
  }, []);

  useEffect(() => {
    const onKey = (e) => { if (e.key === 'Escape') onClose(); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  async function submit(e) {
    e.preventDefault();
    const v = value.trim();
    if (!v) { setError('Please enter a value'); return; }
    setBusy(true);
    setError('');
    try {
      await onSubmit(v);
      onClose();
    } catch (err) {
      setError(err.message);
      setBusy(false);
    }
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <form className="modal" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <h3>{title}</h3>
        <label>{label}</label>
        <input ref={inputRef} value={value} placeholder={placeholder}
               onChange={(e) => setValue(e.target.value)} />
        {hint && <div className="muted small-text" style={{ marginTop: -4 }}>{hint}</div>}
        {error && <div className="error">{error}</div>}
        <div className="modal-actions">
          <button type="button" className="btn" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn primary" disabled={busy}>
            {busy ? 'Working…' : confirmLabel}
          </button>
        </div>
      </form>
    </div>
  );
}
