// API client for the TeXleaf backend.
// Every backend response uses the common envelope:
//   { success, code, message, data, pagination, metadata, error: { code, message, details } }

export const API_BASE =
  process.env.NEXT_PUBLIC_API_BASE || 'http://localhost:8095';

export const WS_URL = API_BASE.replace(/^http/, 'ws') + '/ws';

const TOKEN_KEY = 'texleaf_token';

export function getToken() {
  if (typeof window === 'undefined') return null;
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token);
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY);
}

export class ApiError extends Error {
  constructor(message, code, status, details) {
    super(message);
    this.code = code;
    this.status = status;
    this.details = details;
  }
}

/**
 * Calls the backend and unwraps the ApiResponse envelope.
 * Returns `data` on success; throws ApiError on failure.
 */
export async function api(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  const token = getToken();
  if (token) headers['Authorization'] = `Bearer ${token}`;

  let body = options.body;
  if (body && typeof body !== 'string' && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(body);
  }

  const res = await fetch(`${API_BASE}${path}`, { ...options, headers, body });

  if (res.status === 401) {
    clearToken();
    if (typeof window !== 'undefined' && window.location.pathname !== '/') {
      window.location.href = '/';
    }
    throw new ApiError('Authentication required', 'UNAUTHORIZED', 401);
  }

  const envelope = await res.json().catch(() => null);
  if (!envelope) {
    if (!res.ok) throw new ApiError(`HTTP ${res.status}`, 'HTTP_ERROR', res.status);
    return null;
  }
  if (!res.ok || envelope.success === false) {
    const err = envelope.error || {};
    throw new ApiError(err.message || envelope.message || `HTTP ${res.status}`,
      err.code, res.status, err.details);
  }
  return envelope.data;
}

/** Fetches a binary resource (PDF, images, ZIP) as a Blob with auth. */
export async function apiBlob(path) {
  const token = getToken();
  const res = await fetch(`${API_BASE}${path}`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  });
  if (!res.ok) {
    const envelope = await res.json().catch(() => null);
    const err = envelope?.error || {};
    throw new ApiError(err.message || `HTTP ${res.status}`, err.code, res.status);
  }
  return res.blob();
}

/** URL for browser-initiated downloads (ZIP) — token via query param. */
export function downloadUrl(path) {
  const token = getToken();
  const sep = path.includes('?') ? '&' : '?';
  return `${API_BASE}${path}${sep}access_token=${encodeURIComponent(token || '')}`;
}
