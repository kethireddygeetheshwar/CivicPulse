import { useEffect, useRef, useState } from 'react';
import { api, label, money, getActor, setActor } from './api';
import { Dialog, AccountForm, ReportForm, IssueDetail, Status } from './Workflow';
import Hero, { Icon } from './Neighborhood';
import Heatmap from './Heatmap';

const categoryIcons = { ROADS: 'road', SANITATION: 'bin', LIGHTING: 'sun', WATER: 'water', PUBLIC_SPACES: 'leaf', OTHER: 'pin' };
const steps = [
  { number: '01', title: 'Notice something.', copy: 'A broken light. An overflowing bin. If it matters to your street, it belongs here.', icon: 'pin', tag: 'REPORT IT', className: 'notice' },
  { number: '02', title: 'Find your people.', copy: 'Three neighbors confirm the issue. A shared concern becomes a clear call for action.', icon: 'people', tag: 'BACK IT', className: 'people' },
  { number: '03', title: 'Make it better.', copy: 'A local fixer steps in. Photo proof and a ward review make the progress visible.', icon: 'leaf', tag: 'RESOLVE IT', className: 'better' },
];

function WardImpact({ ward, refresh }) {
  const [data, setData] = useState(null); const [error, setError] = useState(''); const [busy, setBusy] = useState(false);
  useEffect(() => {
    let active = true; setData(null); setError(''); setBusy(false); if (!ward) return;
    setBusy(true); api(`/wards/${encodeURIComponent(ward)}/metrics`).then(d => active && setData(d)).catch(e => active && setError(e.message)).finally(() => active && setBusy(false));
    return () => { active = false; };
  }, [ward, refresh]);
  const metrics = [
    { value: data?.openCount, title: 'Things we can improve', icon: 'pin' },
    { value: data?.resolvedCount, title: 'A little better, already', icon: 'check' },
    { value: data ? money(data.totalMicroBountiesPaise) : null, title: 'Community pledges', icon: 'heart' },
    { value: data?.averageSlaTurnaroundHours == null ? null : `${data.averageSlaTurnaroundHours.toFixed(1)}h`, title: 'Average time to resolution', icon: 'clock' },
  ];
  return <section className="impact-section" id="impact"><div className="impact-heading"><div><span className="eyebrow">SMALL ACTIONS. REAL IMPACT.</span><h2>It all adds up.</h2></div><p>{ward ? <>A live look at <strong>{ward}</strong>.<br/>Every number begins with someone who cared.</> : <>Choose a ward on the board below<br/>to see its real community progress.</>}</p></div>{error && <div className="alert alert-warning" role="alert">{error}</div>}<div className="impact-grid" aria-busy={busy}>{metrics.map(m => <div key={m.title}><Icon name={m.icon}/><strong>{busy ? '…' : m.value ?? '—'}</strong><span>{m.title}</span></div>)}</div><div className="impact-note"><span><i className="live-dot"/> {data ? 'LIVE WARD DATA' : 'YOUR WARD, YOUR IMPACT'}</span><span>Pledges are a show of support. No payments are collected.</span></div></section>;
}

function IssueCard({ issue, onOpen }) {
  return <button className={`issue-card category-${issue.category}`} onClick={() => onOpen(issue)}>
    <div className={`issue-card-visual ${issue.beforePhotoUrl ? 'has-photo' : ''}`}>{issue.beforePhotoUrl ? <img src={issue.beforePhotoUrl} loading="lazy" alt="Reported neighborhood issue"/> : <><span className="card-grid"/><Icon name={categoryIcons[issue.category]} size={68}/><span className="visual-label">A BETTER BLOCK STARTS HERE.</span></>}<Status status={issue.status}/><span className="card-open"><Icon name="arrow"/></span></div>
    <div className="issue-card-body"><div className="category-label">{label(issue.category)}<span><Icon name="pin" size={12}/>{issue.ward}</span></div><h3>{issue.title}</h3><p className="issue-description">{issue.description}</p><div className="verification-meta"><span>{issue.verifications.length}/{issue.verificationThreshold} neighbors verified</span><Icon name="people" size={16}/></div><div className="verification-track"><span style={{width: `${Math.min(100, issue.verifications.length / issue.verificationThreshold * 100)}%`}}/></div><div className="card-bottom"><span><strong>{money(issue.bountyTotalPaise)}</strong> pledged</span><time dateTime={issue.createdAt}>{new Date(issue.createdAt).toLocaleDateString('en-IN', {day:'numeric',month:'short'})}</time></div></div>
  </button>;
}

export default function App() {
  const [meta, setMeta] = useState(null); const [user, setUser] = useState(null); const [wards, setWards] = useState([]);
  const [items, setItems] = useState([]); const [cells, setCells] = useState([]); const [ward, setWard] = useState('');
  const [status, setStatus] = useState(''); const [page, setPage] = useState(0); const [hasNext, setHasNext] = useState(false);
  const [view, setView] = useState('feed'); const [dialog, setDialog] = useState(null); const [selected, setSelected] = useState(null);
  const [error, setError] = useState(''); const [setupError, setSetupError] = useState(''); const [loading, setLoading] = useState(true);
  const [refresh, setRefresh] = useState(0); const [category, setCategory] = useState('PUBLIC_SPACES'); const [menuOpen, setMenuOpen] = useState(false);
  const pendingReport = useRef(false); const closeRef = useRef(() => setDialog(null));
  useEffect(() => {
    let active = true;
    Promise.all([api('/meta'),api('/wards')]).then(([m,w]) => { if(active) {setMeta(m);setWards(w);setSetupError('');} }).catch(e => active && setSetupError(e.message));
    const saved = getActor();
    if(saved) api('/users/me').then(async actor => { const list = await api('/wards'); if(!active) return; const next={...saved,...actor,adminWardIds:list.filter(w=>w.adminIds.includes(actor.id)).map(w=>w.id)};setActor(next);setUser(next);setWard(saved.ward); }).catch(e => active && setSetupError(e.message));
    return () => {active=false;};
  }, []);
  useEffect(() => {
    let active=true;setLoading(true);setError('');
    const query=new URLSearchParams({page,size:9});if(ward)query.set('ward',ward);if(status)query.set('status',status);
    const request=view==='feed'?api(`/issues?${query}`):api(`/heatmap?${new URLSearchParams(ward?{ward}:{})}`);
    request.then(d=>{if(!active)return;if(view==='feed'){setItems(d.items);setHasNext(d.hasNext);}else setCells(d);}).catch(e=>active&&setError(e.message)).finally(()=>active&&setLoading(false));
    return()=>{active=false;};
  },[ward,status,page,view,refresh]);
  useEffect(() => {
    const observer=new IntersectionObserver(entries=>entries.forEach(entry=>{if(entry.isIntersecting){entry.target.classList.add('is-visible');observer.unobserve(entry.target);}}),{threshold:.08});
    document.querySelectorAll('[data-reveal]').forEach(el=>observer.observe(el));return()=>observer.disconnect();
  },[]);
  async function reload() {
    setRefresh(n=>n+1);
    try {const [m,w]=await Promise.all([api('/meta'),api('/wards')]);setMeta(m);setWards(w);setSetupError('');} catch(e){setSetupError(e.message);}
  }
  function report(nextCategory='PUBLIC_SPACES') {setCategory(nextCategory);pendingReport.current=!user;setDialog(user?'report':'auth');}
  function selectActor() {pendingReport.current=false;setMenuOpen(false);setDialog('auth');}
  async function onActor(u) {setUser(u);setWard(u.ward);setPage(0);setSetupError('');setDialog(pendingReport.current&&meta?'report':null);pendingReport.current=false;try{setWards(await api('/wards'));}catch(e){setSetupError(e.message);}}
  async function openIssue(i) {try {setSelected(await api(`/issues/${i.id}`));setDialog('detail');}catch(e){setError(e.message);}}
  function updated(i) {setSelected(i);setRefresh(n=>n+1);}
  function changeWard(value) {setWard(value);setPage(0);}
  return <>
    <a className="skip-link" href="#the-board">Skip to issue board</a>
    <header className="site-header"><a className="brand" href="#home" aria-label="CivicPulse home"><span className="brand-symbol"><svg viewBox="0 0 30 30" fill="none" aria-hidden="true"><path d="M3 16h6l4-10 5 18 4-8h5" stroke="currentColor" strokeWidth="3" strokeLinejoin="round"/></svg></span>civic<span>pulse</span><sup>®</sup></a><nav className={menuOpen?'main-nav open':'main-nav'} aria-label="Main navigation"><a href="#the-board" onClick={()=>setMenuOpen(false)}>The board</a><a href="#how-it-works" onClick={()=>setMenuOpen(false)}>How it works</a><a href="#impact" onClick={()=>setMenuOpen(false)}>Our impact</a></nav><div className="header-actions">{user&&<span className="actor-chip"><i/>{user.displayName}<small>{label(user.role)}</small></span>}<button className="btn btn-header" onClick={selectActor}>{user?'Switch actor':'Choose actor'}<Icon name="arrow" size={15}/></button>{user&&<button className="leave-actor" onClick={()=>{setActor(null);setUser(null);}} aria-label="Leave actor" title="Leave actor">×</button>}<button className="menu-toggle" aria-label="Toggle navigation" aria-expanded={menuOpen} onClick={()=>setMenuOpen(!menuOpen)}>{menuOpen?'×':'☰'}</button></div></header>
    <main id="home">
      <Hero onReport={report}/>
      <div className="community-ribbon" aria-label="Notice it. Back it. Fix it. Love where you live."><div aria-hidden="true">{[0,1,2,3].map(n=><span key={n}>NOTICE IT <i>✳</i> BACK IT <i>✳</i> FIX IT <i>✳</i> LOVE WHERE YOU LIVE <i>✳</i></span>)}</div></div>
      <section className="intro-section page-width" id="how-it-works" data-reveal><div className="section-kicker"><span>01 / THE IDEA</span><span>BUILT AROUND YOU</span></div><div className="intro-heading"><h2>Big change.<br/><span>Small radius.</span></h2><div><p>You don’t need to change the whole world.<br/>Start with the bit outside your door.</p><p className="muted">CivicPulse brings neighbors, local fixers, and ward administrators together to turn everyday problems into shared progress.</p><a className="text-link" href="#the-board">Find your place in the picture <Icon name="arrow" size={17}/></a></div></div><div className="steps-grid">{steps.map(s=><article className={`step-card ${s.className}`} key={s.number}><div className="step-top"><span>STEP {s.number}</span><Icon name="arrow" size={18}/></div><div className="step-art"><Icon name={s.icon} size={65}/><span>{s.number}</span></div><div className="step-tag">{s.tag}</div><h3>{s.title}</h3><p>{s.copy}</p></article>)}</div></section>
      <div className="page-width" data-reveal><WardImpact ward={ward||user?.ward} refresh={refresh}/></div>
      <section className="board-section page-width" id="the-board" aria-labelledby="board-title"><div className="section-kicker"><span>02 / THE NEIGHBORHOOD BOARD</span><span><i className="live-dot"/> OPEN TO EVERYONE</span></div><div className="board-heading"><h2 id="board-title">Good things<br/><span>in the making.</span></h2><div><p>Real issues. Real neighbors.<br/>Your next little act of good is right here.</p><button className="btn btn-brand" onClick={()=>report()}><Icon name="plus" size={18}/> Report an issue</button></div></div>
      <div className="board-controls"><div className="ward-picker"><Icon name="pin" size={18}/><select aria-label="Choose ward for the board" value={ward} onChange={e=>changeWard(e.target.value)}><option value="">Every neighborhood</option>{wards.map(w=><option value={w.id} key={w.id}>{w.name} · {w.id}</option>)}{ward&&!wards.some(w=>w.id===ward)&&<option value={ward}>{ward}</option>}</select></div><div className="view-switch"><button aria-pressed={view==='feed'} onClick={()=>setView('feed')}><Icon name="grid" size={16}/> Issue board</button><button aria-pressed={view==='map'} onClick={()=>setView('map')}><Icon name="pin" size={16}/> Ward map</button></div><button className="refresh-button" onClick={reload} aria-label="Refresh board"><Icon name="refresh" size={18}/></button></div>
      {view==='feed'&&<div className="status-tabs" aria-label="Filter issue status"><button aria-pressed={!status} onClick={()=>{setStatus('');setPage(0);}}>All stories</button>{meta?.statuses.map(s=><button key={s} aria-pressed={status===s} onClick={()=>{setStatus(s);setPage(0);}}>{label(s)}</button>)}</div>}
      {(error||setupError)&&<div className="alert alert-danger board-error" role="alert"><strong>We couldn’t reach your neighborhood.</strong><p>{error||setupError}</p><p className="small">Check that the Spring Boot backend and MongoDB are running.</p><button className="btn btn-outline-brand" onClick={reload}>Try again <Icon name="refresh" size={15}/></button></div>}
      {loading?<div className="board-loading" role="status"><span className="loading-orbit"/><p>Finding the good around you…</p></div>:error?null:view==='map'?<div className="map-panel"><Heatmap cells={cells}/>{!cells.length&&<p className="empty-map">A quiet corner, for now. No open reports in this ward.</p>}</div>:items.length?<><div className="board-count">{items.length} stories on this page <span>Make one of them a little better. ↘</span></div><div className="issue-grid">{items.map(i=><IssueCard key={i.id} issue={i} onOpen={openIssue}/>)}</div><div className="pagination-controls"><button className="btn btn-outline-brand" disabled={page===0} onClick={()=>setPage(p=>p-1)}>← Previous</button><span>PAGE {String(page+1).padStart(2,'0')}</span><button className="btn btn-outline-brand" disabled={!hasNext} onClick={()=>setPage(p=>p+1)}>Next →</button></div></>:<div className="empty-board"><div className="empty-board-art"><Icon name="leaf" size={64}/><span>✳</span></div><div><span className="eyebrow">A BLANK PAGE. A FRESH START.</span><h3>Every better block<br/>starts with one report.</h3><p>{status?'Nothing matches this status yet. Try another filter or start a new story.':'Spotted something that could use a little care? Give it a place on the board.'}</p><button className="btn btn-brand" onClick={()=>report()}>Be the first to make a change <Icon name="arrow" size={18}/></button></div></div>}
      </section>
      <section className="closing-section" data-reveal><div className="page-width closing-inner"><div className="closing-asterisk" aria-hidden="true">✳</div><span className="eyebrow">THIS IS YOUR CORNER OF THE WORLD.</span><h2>Leave it a little<br/><em>better.</em></h2><p>Not someday. Not someone else.<br/>You, your neighbors, and one small start.</p><button className="btn btn-accent" onClick={()=>report()}>Let’s make it happen <Icon name="arrow"/></button><span className="closing-note">NO GRAND GESTURES REQUIRED.</span></div></section>
      <section className="faq-section page-width" data-reveal><div><span className="eyebrow">A FEW THINGS TO KNOW</span><h2>Good questions.</h2></div><div className="faq-list"><details><summary>How do I get started?<span>+</span></summary><p>Select Choose actor and enter your ID, role, and ward. On a fresh installation, a Ward administrator creates the first ward. Then choose a Citizen actor to start reporting.</p></details><details><summary>What happens after I report something?<span>+</span></summary><p>Three different neighbors verify your report. A fixer can then claim it, submit an after-photo, and request approval from your ward administrator. You can follow the status on the board.</p></details><details><summary>Do community pledges involve real payments?<span>+</span></summary><p>No. Pledges record support in rupees, but this version does not collect or pay out money. You can add a pledge before repair proof is submitted.</p></details><details><summary>Who can approve a repair?<span>+</span></summary><p>Only an administrator assigned to the report’s ward can approve or reject a pending repair. They review the photo and notes before making a decision.</p></details></div></section>
    </main>
    <footer className="site-footer"><div className="page-width"><div className="footer-top"><span><i className="live-dot"/> A LITTLE LOCAL GOOD.</span><a href="#home">Back to the top ↑</a></div><div className="footer-wordmark">civicpulse<span>✳</span></div><div className="footer-bottom"><span>Made for the places we call home.</span><div><a href="#the-board">The board</a><a href="#how-it-works">How it works</a><button onClick={selectActor}>Choose actor ↗</button></div><span>© {new Date().getFullYear()} CivicPulse</span></div></div></footer>
    {dialog&&<Dialog title={dialog==='auth'?'Find your place.':dialog==='report'?'A little change starts here.':selected.title} close={closeRef.current}>{dialog==='auth'?<AccountForm onDone={onActor}/>:dialog==='report'?meta?<ReportForm meta={meta} user={user} initialCategory={category} onDone={i=>{updated(i);setDialog('detail');}}/>:<div className="alert alert-warning">Connect the backend to load reporting categories.<button className="btn btn-link" onClick={reload}>Retry</button></div>:<IssueDetail key={selected.id} issue={selected} user={user} onChange={updated}/>}</Dialog>}
  </>;
}
