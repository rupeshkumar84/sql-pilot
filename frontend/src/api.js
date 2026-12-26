// Thin client for the Spring Boot REST API. Every call goes to the real backend.
const BASE = '/api';
let authHeader = sessionStorage.getItem('nl2sql-auth');

export class ApiError extends Error {
  constructor(message, { status = 0, details = [], code = '' } = {}) {
    super(message);
    this.status = status;
    this.details = details;
    this.code = code;
  }
}

export const hasAuth = () => !!authHeader;
export function setCredentials(user, pass) {
  authHeader = 'Basic ' + btoa(unescape(encodeURIComponent(`${user}:${pass}`)));
  sessionStorage.setItem('nl2sql-auth', authHeader);
}
export function clearCredentials() {
  authHeader = null;
  sessionStorage.removeItem('nl2sql-auth');
}

async function raw(path, options = {}) {
  let res;
  try {
    res = await fetch(BASE + path, {
      ...options,
      headers: {
        ...(options.body ? { 'Content-Type': 'application/json' } : {}),
        ...(authHeader ? { Authorization: authHeader } : {}),
      },
    });
  } catch {
    throw new ApiError('Cannot reach the backend. Is Spring Boot running on port 8080?', { code: 'NETWORK' });
  }
  if (!res.ok) {
    let body = {};
    try { body = await res.json(); } catch { /* not json */ }
    throw new ApiError(body.message || `Request failed (HTTP ${res.status})`, {
      status: res.status,
      details: body.details || [],
      code: body.error || '',
    });
  }
  return res;
}

const json = async (path, options) => (await raw(path, options)).json();
const post = (path, body) => json(path, { method: 'POST', body: JSON.stringify(body) });

export const api = {
  health: () => json('/health'),
  me: () => json('/auth/me'),
  register: (username, password) => post('/auth/register', { username, password }),
  schema: () => json('/schema'),
  generate: (question) => post('/query/generate', { question }),
  execute: (payload) => post('/query/execute', payload),
  history: () => json('/history'),
  deleteHistory: (id) => raw(`/history/${id}`, { method: 'DELETE' }),
  clearHistory: () => raw('/history', { method: 'DELETE' }),
  async exportFile(format, question, sql) {
    const res = await raw(`/export/${format}`, { method: 'POST', body: JSON.stringify({ question, sql }) });
    const blob = await res.blob();
    const cd = res.headers.get('Content-Disposition') || '';
    const name = (cd.match(/filename="?([^";]+)"?/) || [])[1] || `report.${format}`;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = name;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  },
};
