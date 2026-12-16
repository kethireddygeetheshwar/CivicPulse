import { useEffect, useRef, useState } from 'react';
import Modal from 'bootstrap/js/dist/modal';
import { api, upload, label, money, actions, getActor, setActor } from './api';


export function Dialog({ title, children, close }) {
  const ref = useRef(null);
  useEffect(() => {
    const element = ref.current; const modal = new Modal(element, { backdrop: 'static' });
    element.addEventListener('hidden.bs.modal', close); modal.show();
    return () => { element.removeEventListener('hidden.bs.modal', close); modal.hide(); modal.dispose(); };
  }, [close]);
  return <div ref={ref} className="modal" tabIndex="-1" aria-labelledby="dialog-title"><div className="modal-dialog modal-dialog-centered modal-lg"><div className="modal-content"><div className="modal-header"><h2 className="modal-title fs-4" id="dialog-title">{title}</h2><button type="button" className="btn-close" aria-label="Close" data-bs-dismiss="modal"/></div><div className="modal-body p-4">{children}</div></div></div></div>;
}
function Field({ title, children }) { return <label className="form-label d-block mb-3">{title}{children}</label>; }
export function Status({ status }) { return <span className={`status status-${status}`}>{label(status)}</span>; }
export function AccountForm({ onDone }) {
  const [busy, setBusy] = useState(false); const [error, setError] = useState(''); const [wards, setWards] = useState([]);
  const [role, setRole] = useState('CITIZEN');
  useEffect(() => { api('/wards').then(setWards).catch(e => setError(e.message)); }, []);
  async function submit(e) {
    e.preventDefault(); setBusy(true); setError(''); const values = Object.fromEntries(new FormData(e.currentTarget));
    const headers = { 'X-User-Id': values.id, 'X-User-Role': role };
    try {
      const actor = await api('/users/me', { headers });
      let available = await api('/wards');
      const wardId = values.ward.trim();
      if (!available.some(w => w.id === wardId)) {
        if (role !== 'WARD_ADMIN' || !values.createWard) throw new Error('Choose an existing ward. An administrator must create a new ward first.');
        const created = await api('/wards', { method: 'POST', headers, body: { id: wardId, name: values.wardName?.trim() || wardId } });
        available = [...available, created];
      }
      const selected = { ...actor, displayName: actor.id, ward: wardId, adminWardIds: available.filter(w => w.adminIds.includes(actor.id)).map(w => w.id) };
      setActor(selected); onDone(selected);
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <form onSubmit={submit}>
    <p className="text-secondary">Every neighborhood needs a few good people. Choose your actor ID, role, and ward to get started. No password is needed in this local demo; keep the same role when returning to an existing ID.</p>
    {error && <div className="alert alert-danger" role="alert">{error}</div>}
    <Field title="Actor ID"><input className="form-control" name="id" required pattern="[A-Za-z0-9._\-]{1,80}" placeholder="citizen-1 or admin-1"/></Field>
    <Field title="Role"><select className="form-select" value={role} onChange={e => setRole(e.target.value)}><option value="CITIZEN">Citizen</option><option value="FIXER">Fixer</option><option value="WARD_ADMIN">Ward administrator</option></select></Field>
    <Field title="Ward ID"><input className="form-control" name="ward" list="ward-options" required maxLength="80" defaultValue="ward-01"/><datalist id="ward-options">{wards.map(w => <option key={w.id} value={w.id}>{w.name}</option>)}</datalist></Field>
    {role === 'WARD_ADMIN' && <><label className="form-check mb-3"><input className="form-check-input" type="checkbox" name="createWard"/><span className="form-check-label">Create this ward if it does not exist and assign me as its administrator</span></label><Field title="New ward display name (optional)"><input className="form-control" name="wardName" maxLength="120" placeholder="Central Ward"/></Field></>}
    {!wards.length && <div className="alert alert-info">First run: use admin-1, choose Ward administrator, and check Create this ward.</div>}
    <button className="btn btn-brand w-100" disabled={busy}>{busy ? 'Please wait…' : 'Continue as this actor'}</button>
  </form>;
}
export function ReportForm({ meta, user, onDone, initialCategory }) {
  const [busy, setBusy] = useState(false); const [error, setError] = useState(''); const [nearby, setNearby] = useState([]); const [coords, setCoords] = useState({ longitude: '', latitude: '' });
  function locate() { navigator.geolocation ? navigator.geolocation.getCurrentPosition(p => setCoords({ longitude: p.coords.longitude, latitude: p.coords.latitude }), () => setError('Location unavailable. Enter coordinates below.')) : setError('Enter coordinates below.'); }
  async function submit(e) {
    e.preventDefault(); setBusy(true); setError(''); setNearby([]); const f = new FormData(e.currentTarget);
    try {
      const body = { title: f.get('title'), description: f.get('description'), category: f.get('category'), ward: user.ward, longitude: Number(coords.longitude), latitude: Number(coords.latitude) };
      const duplicates = await api(`/issues/nearby?${new URLSearchParams({ longitude: body.longitude, latitude: body.latitude, ward: body.ward, category: body.category })}`);
      if (duplicates.length) { setNearby(duplicates); return; }
      const file = f.get('photo'); if (file.size) body.beforePhotoUrl = await upload(file);
      onDone(await api('/issues', { method: 'POST', body }));
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <form onSubmit={submit}>
    <p className="text-secondary">Reporting in <strong>{user.ward}</strong>. We check for similar open reports within 50 meters.</p>
    {error && <div className="alert alert-danger" role="alert">{error}</div>}
    {nearby.length > 0 && <div className="alert alert-warning">A similar issue is already nearby. Open it to add your verification:{nearby.map(i => <button className="btn btn-link d-block" type="button" key={i.id} onClick={() => onDone(i)}>{i.title}</button>)}</div>}
    <Field title="What needs attention?"><input className="form-control" name="title" minLength="5" maxLength="140" required placeholder="Broken streetlight near the community park"/></Field>
    <Field title="Category"><select className="form-select" name="category" defaultValue={initialCategory || meta.categories[0]}>{meta.categories.map(c => <option key={c} value={c}>{label(c)}</option>)}</select></Field>
    <Field title="Tell your neighbors more"><textarea className="form-control" name="description" rows="3" minLength="10" maxLength="3000" required placeholder="Describe the problem and add a nearby landmark."/></Field>
    <button className="btn btn-outline-secondary mb-3" type="button" onClick={locate}>◎ Use my current location</button>
    <div className="row"><div className="col-sm-6"><Field title="Longitude"><input className="form-control" type="number" min="-180" max="180" step="any" value={coords.longitude} onChange={e => setCoords({ ...coords, longitude: e.target.value })} required/></Field></div><div className="col-sm-6"><Field title="Latitude"><input className="form-control" type="number" min="-90" max="90" step="any" value={coords.latitude} onChange={e => setCoords({ ...coords, latitude: e.target.value })} required/></Field></div></div>
    <Field title="Before photo (optional)"><input className="form-control" name="photo" type="file" accept="image/jpeg,image/png"/><small className="text-secondary">PNG or JPEG · Up to 5 MB and 16 megapixels. Photos are public.</small></Field>
    <button className="btn btn-brand w-100" disabled={busy}>{busy ? 'Checking and submitting…' : 'Submit neighborhood report'}</button>
  </form>;
}
export function IssueDetail({ issue, user, onChange }) {
  const [busy, setBusy] = useState(false); const [error, setError] = useState(''); const allowed = actions(issue, user); const pledgeKey = useRef(crypto.randomUUID());
  async function act(action, body) { setBusy(true); setError(''); try { const next = await api(`/issues/${issue.id}/${action}`, { method: 'POST', body }); onChange(next); if (action === 'contributions') pledgeKey.current = crypto.randomUUID(); } catch (e) { setError(e.message); } finally { setBusy(false); } }
  async function proof(e) { e.preventDefault(); setBusy(true); setError(''); const f = new FormData(e.currentTarget); try { const photoUrl = await upload(f.get('photo')); await act('proof', { photoUrl, note: f.get('note') }); } catch (e) { setError(e.message); setBusy(false); } }
  return <div>
    <div className="d-flex justify-content-between align-items-center mb-3"><Status status={issue.status}/><span className="small text-secondary">{issue.ward} · {label(issue.category)}</span></div>
    {error && <div className="alert alert-danger" role="alert">{error}</div>}
    <p className="tw-whitespace-pre-wrap">{issue.description}</p>
    {issue.beforePhotoUrl && <figure><img className="evidence" src={issue.beforePhotoUrl} alt="Reported neighborhood issue"/><figcaption>Before</figcaption></figure>}
    <p className="small text-secondary">Location: {issue.location.coordinates[1].toFixed(5)}, {issue.location.coordinates[0].toFixed(5)} · Reported {new Date(issue.createdAt).toLocaleDateString()}</p>
    <div className="detail-stats"><div><strong>{issue.verifications.length}/{issue.verificationThreshold}</strong><span>neighbor verifications</span></div><div><strong>{money(issue.bountyTotalPaise)}</strong><span>community pledges</span></div></div>
    <p className="small text-secondary mt-2">Pledges express support. No money is collected or paid out through CivicPulse.</p>
    <div className="d-flex gap-2 my-3">{allowed.verify && <button className="btn btn-brand" disabled={busy} onClick={() => act('verify')}>I’ve seen this too</button>}{allowed.claim && <button className="btn btn-brand" disabled={busy} onClick={() => act('claim')}>Claim this repair</button>}</div>
    {allowed.pledge && <form className="d-flex gap-2 mb-4" onSubmit={e => { e.preventDefault(); const amount = new FormData(e.currentTarget).get('amount'); act('contributions', { amountPaise: Math.round(Number(amount) * 100), requestId: pledgeKey.current }); }}><label className="flex-grow-1">Pledge amount (₹)<input className="form-control" name="amount" type="number" min="1" max="100000" step=".01" required placeholder="100"/></label><button className="btn btn-outline-brand align-self-end" disabled={busy}>Add pledge</button></form>}
    {allowed.proof && <form className="action-panel" onSubmit={proof}><h3 className="fs-5">Show the difference you made</h3><Field title="After photo"><input type="file" className="form-control" name="photo" accept="image/png,image/jpeg" required/></Field><Field title="What did you fix?"><textarea className="form-control" name="note" minLength="10" maxLength="2000" required/></Field><button className="btn btn-brand" disabled={busy}>Submit for ward approval</button></form>}
    {issue.resolutionProofs.map((p, n) => <figure className="mt-4" key={n}><img className="evidence" src={p.photoUrl} alt="Fixer’s completed repair"/><figcaption>After · {p.note}</figcaption></figure>)}
    {allowed.review && <form className="action-panel" onSubmit={e => { e.preventDefault(); const f = new FormData(e.currentTarget); act('review', { approved: f.get('decision') === 'approve', note: f.get('note') }); }}><h3 className="fs-5">Ward review</h3><Field title="Decision"><select className="form-select" name="decision"><option value="approve">Approve — mark resolved</option><option value="reject">Reject — close as rejected</option></select></Field><Field title="Review notes"><textarea className="form-control" name="note" minLength="5" maxLength="2000" required/></Field><button className="btn btn-brand" disabled={busy}>Confirm review</button></form>}
    {issue.review && <div className={`alert mt-3 ${issue.review.approved ? 'alert-success' : 'alert-warning'}`}><strong>Ward decision: {issue.review.approved ? 'Approved' : 'Rejected'}</strong><p className="mb-0">{issue.review.note}</p></div>}
    {!user && <p className="text-secondary">Choose an actor to verify, pledge, or help resolve this issue.</p>}
  </div>;
}

