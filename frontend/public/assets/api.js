import { isStaticDemoMode, demoApi } from './demo-api.js';

const configured = document.querySelector('meta[name="cadence-api-base"]')?.content?.trim();
export const API_BASE = configured || (location.hostname === 'localhost' || location.hostname === '127.0.0.1' ? 'http://localhost:8081' : '');
let csrfToken = null;
export async function csrf() {
  if (isStaticDemoMode()) { const res = await demoApi('/api/auth/csrf'); csrfToken = res.token; return csrfToken; }
  let response;
  try { response = await fetch(`${API_BASE}/api/auth/csrf`, { credentials: 'include' }); }
  catch (cause) { const error = new Error(`Cadence API is unreachable at ${API_BASE}. Start PostgreSQL and the Spring Boot backend before using account features.`); error.cause = cause; throw error; }
  if (!response.ok) throw new Error('Could not initialise a secure session.');
  const payload = await response.json(); csrfToken = payload.token; return csrfToken;
}
export async function api(path, options = {}) {
  if (isStaticDemoMode()) return demoApi(path, options);
  const method = (options.method || 'GET').toUpperCase();
  if (!['GET','HEAD','OPTIONS'].includes(method) && !csrfToken) await csrf();
  const headers = new Headers(options.headers || {});
  if (options.body && !headers.has('Content-Type')) headers.set('Content-Type','application/json');
  if (!['GET','HEAD','OPTIONS'].includes(method) && csrfToken) headers.set('X-XSRF-TOKEN', csrfToken);
  let response;
  try { response = await fetch(`${API_BASE}${path}`, { ...options, method, headers, credentials:'include' }); }
  catch (cause) { const error = new Error(`Cadence API is unreachable at ${API_BASE}. Start the local backend; the static page preview alone cannot run account or workspace features.`); error.cause = cause; throw error; }
  if (response.status === 204) return null;
  const contentType=response.headers.get('content-type')||''; const data=contentType.includes('application/json')?await response.json().catch(()=>({})):{};
  if (!response.ok) { const error = new Error(data.error || data.message || `Request failed (${response.status})`); error.status=response.status; throw error; }
  return data;
}
export function safeText(value='') { return String(value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c])); }
