const ACTOR_KEY = 'civicpulse.actor';
export function getActor() { try { return JSON.parse(localStorage.getItem(ACTOR_KEY) || 'null'); } catch { return null; } }
export function setActor(actor) { if (actor) localStorage.setItem(ACTOR_KEY, JSON.stringify(actor)); else localStorage.removeItem(ACTOR_KEY); }
export async function api(path, options = {}) {
  const method = options.method || 'GET';
  const headers = new Headers(options.headers);
  const actor = getActor();
  if (actor && !headers.has('X-User-Id')) { headers.set('X-User-Id', actor.id); headers.set('X-User-Role', actor.role); }
  let body = options.body;
  if (body && !(body instanceof FormData) && !(body instanceof URLSearchParams)) { headers.set('Content-Type', 'application/json'); body = JSON.stringify(body); }
  const res = await fetch(`/api${path}`, { ...options, method, headers, body, credentials: 'same-origin', cache: 'no-store' });
  const data = res.status === 204 ? null : await res.json().catch(() => null);
  if (!res.ok) { const error = new Error(data?.message || `Request failed (${res.status}).`); error.status = res.status; throw error; }
  return data;
}
export async function upload(file) { const body = new FormData(); body.append('file', file); return (await api('/uploads', { method: 'POST', body })).url; }
export const label = value => value?.toLowerCase().replaceAll('_', ' ').replace(/\b\w/g, c => c.toUpperCase());
export const money = paise => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(paise / 100);
export function actions(issue, user) {
  const local = user && user.ward === issue.ward;
  return {
    verify: local && issue.status === 'REPORTED' && issue.reporterId !== user.id && !issue.verifications.some(v => v.userId === user.id),
    claim: local && user.role === 'FIXER' && issue.status === 'VERIFIED' && issue.reporterId !== user.id,
    proof: local && user.role === 'FIXER' && issue.status === 'IN_PROGRESS' && issue.fixerId === user.id,
    review: local && user.role === 'WARD_ADMIN' && user.adminWardIds?.includes(issue.ward) && issue.status === 'PENDING_APPROVAL' && issue.reporterId !== user.id,
    pledge: local && ['REPORTED', 'VERIFIED', 'IN_PROGRESS'].includes(issue.status)
  };
}
