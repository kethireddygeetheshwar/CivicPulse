import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { actions, money, api, setActor } from './api.js';
const issue = { ward: 'Ward 01', reporterId: 'reporter', status: 'REPORTED', verifications: [], fixerId: 'fixer' };
const citizen = { id: 'citizen', ward: 'Ward 01', role: 'CITIZEN' };
describe('workflow action availability', () => {
  it('requires a distinct local verifier', () => {
    assert.equal(actions(issue, citizen).verify, true);
    assert.equal(actions(issue, { ...citizen, id: 'reporter' }).verify, false);
    assert.equal(actions({ ...issue, verifications: [{ userId: 'citizen' }] }, citizen).verify, false);
    assert.equal(actions(issue, { ...citizen, ward: 'Ward 02' }).verify, false);
  });
  it('only offers claims and evidence to eligible fixers', () => {
    const fixer = { ...citizen, id: 'fixer', role: 'FIXER' };
    assert.equal(actions({ ...issue, status: 'VERIFIED' }, fixer).claim, true);
    assert.equal(actions({ ...issue, status: 'VERIFIED' }, citizen).claim, false);
    assert.equal(actions({ ...issue, status: 'IN_PROGRESS' }, fixer).proof, true);
    assert.equal(actions({ ...issue, status: 'IN_PROGRESS' }, { ...fixer, id: 'other' }).proof, false);
  });
  it('only offers reviews to the local admin at pending approval', () => {
    const admin = { ...citizen, role: 'WARD_ADMIN', adminWardIds: ['Ward 01'] };
    assert.equal(actions({ ...issue, status: 'PENDING_APPROVAL' }, admin).review, true);
    assert.equal(actions({ ...issue, status: 'PENDING_APPROVAL' }, citizen).review, false);
    assert.equal(actions({ ...issue, status: 'RESOLVED' }, admin).review, false);
  });
  it('closes pledges at proof submission and disables all terminal actions', () => {
    for (const status of ['PENDING_APPROVAL', 'RESOLVED', 'REJECTED']) assert.equal(actions({ ...issue, status }, citizen).pledge, false);
    for (const status of ['RESOLVED', 'REJECTED']) assert.ok(Object.values(actions({ ...issue, status }, citizen)).every(v => !v));
    assert.ok(money(1050).includes('10.50'));
  });
});
describe('header actor API contract', () => {
  it('sends actor headers directly and allows an explicit actor switch', async () => {
    const originalFetch = globalThis.fetch; const originalStorage = globalThis.localStorage;
    const storage = new Map(); const calls = [];
    globalThis.localStorage = { getItem: key => storage.get(key) ?? null, setItem: (key, value) => storage.set(key, value), removeItem: key => storage.delete(key) };
    globalThis.fetch = async (url, options) => { calls.push({ url, options }); return new Response(JSON.stringify({ id: 'issue-1' }), { status: 200 }); };
    try {
      setActor({ id: 'citizen-1', role: 'CITIZEN' });
      await api('/issues/issue-1/verify', { method: 'POST' });
      assert.equal(calls.length, 1);
      assert.equal(calls[0].url, '/api/issues/issue-1/verify');
      assert.equal(calls[0].options.headers.get('X-User-Id'), 'citizen-1');
      assert.equal(calls[0].options.headers.get('X-User-Role'), 'CITIZEN');
      await api('/users/me', { headers: { 'X-User-Id': 'admin-1', 'X-User-Role': 'WARD_ADMIN' } });
      assert.equal(calls[1].options.headers.get('X-User-Id'), 'admin-1');
      setActor(null); await api('/issues');
      assert.equal(calls[2].options.headers.has('X-User-Id'), false);
    } finally { globalThis.fetch = originalFetch; if (originalStorage === undefined) delete globalThis.localStorage; else globalThis.localStorage = originalStorage; }
  });
});

