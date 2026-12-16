import { useState } from 'react';

export const worlds = [
  { name: 'Shared corners', category: 'PUBLIC_SPACES', color: '#d5cbee', ink: '#41366d', caption: 'A little care. A lot more life.', label: 'PUBLIC SPACES' },
  { name: 'Brighter nights', category: 'LIGHTING', color: '#edc8ad', ink: '#694638', caption: 'Every street deserves a little light.', label: 'STREET LIGHTING' },
  { name: 'Better journeys', category: 'ROADS', color: '#c9d5ed', ink: '#384b73', caption: 'Good days start on better streets.', label: 'ROADS & PATHWAYS' },
];

export function Icon({ name = 'arrow', size = 20, ...props }) {
  const paths = {
    arrow: <path d="M5 19 19 5M5 5h14v14"/>, plus: <path d="M12 4v16M4 12h16"/>,
    pin: <><path d="M19 10c0 5-7 11-7 11S5 15 5 10a7 7 0 1 1 14 0Z"/><circle cx="12" cy="10" r="2"/></>,
    leaf: <><path d="M20 4C8 2 2 8 6 16c8 5 14-1 14-12ZM5 20 16 9"/></>,
    check: <path d="m5 12 4 4L19 6"/>, sun: <><circle cx="12" cy="12" r="4"/><path d="M12 1v3m0 16v3M1 12h3m16 0h3M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2"/></>,
    grid: <><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/></>,
    people: <><circle cx="9" cy="7" r="3"/><path d="M3 21v-3a6 6 0 0 1 12 0v3M16 4a3 3 0 0 1 0 6m2 4a5 5 0 0 1 3 4v3"/></>,
    road: <><path d="M7 2 3 22M17 2l4 20M12 3v4m0 3v4m0 3v4"/></>,
    water: <path d="M12 2S5 10 5 15a7 7 0 0 0 14 0c0-5-7-13-7-13Z"/>,
    bin: <><path d="M3 6h18M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7m4-7v7"/></>,
    refresh: <><path d="M20 7a9 9 0 1 0 1 8M20 2v6h-6"/></>,
    clock: <><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></>,
    heart: <path d="M12 21 3 12C-3 4 7-1 12 6c5-7 15-2 9 6Z"/>,
  };
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" {...props}>{paths[name] || paths.arrow}</svg>;
}

function Tree({ x, y, scale = 1, tone = '#605889' }) {
  return <g transform={`translate(${x} ${y}) scale(${scale})`}><ellipse cy="8" rx="26" ry="10" fill="#2a263c" opacity=".13"/><path d="M0 0v-62" stroke="#715d42" strokeWidth="8"/><path d="m0-25-18-17m18 5 17-18" stroke="#715d42" strokeWidth="4"/><path d="M-30-55c-20-32 4-64 30-67 31 3 48 38 31 67-12 23-49 25-61 0Z" fill={tone}/><path d="M-30-55c-20-32 4-64 30-67-15 34-12 65 7 85-16 4-31-2-37-18Z" fill="#fff" opacity=".13"/></g>;
}
function Building({ x, y, color = '#e8c9a2', height = 105 }) {
  return <g transform={`translate(${x} ${y})`}><path d={`M0 0v-${height}l62-30 58 30V0l-58 30Z`} fill={color}/><path d={`M62 30v-${height}l58-${30}V0Z`} fill="#1f1a3a" opacity=".13"/><path d={`M0-${height}l62-30 58 30-58 30Z`} fill="#f6e9d6"/><path d={`M11-${height+2}l50-24 46 24-46 22Z`} fill="#7b7986"/><path d={`M0-${height}l62 30 58-30v10l-58 30-62-30Z`} fill="#fbedd9"/>{[0,1,2].map(n=><g key={n}><path d={`M${12+n*15} -${height-43-n*7}v22l9 4v-22Z`} fill="#565267"/><path d={`M${73+n*14} -${height-27+n*7}v23l8-4v-23Z`} fill="#39354e"/></g>)}<path d="M23 10v-35l20 10v35Z" fill="#534f68"/><path d="M22-25 44-14v7L22-18Z" fill="#eaa477"/><path d="M0 0 62 30 120 0" fill="none" stroke="#8e8aa5" strokeWidth="3"/></g>;
}

export function Neighborhood({ world = 0, angle = 0, className = '' }) {
  const colors = worlds[world];
  return <svg className={`neighborhood-art ${className}`} viewBox="0 0 640 560" role="img" aria-label={`Illustrated neighborhood: ${colors.name}`} style={{ transform: `rotate(${angle}deg)` }}>
    <defs><linearGradient id="platform" x2="0" y2="1"><stop stopColor="#d4d3b9"/><stop offset="1" stopColor="#938eaf"/></linearGradient><radialGradient id="light"><stop stopColor="#fff2bd" stopOpacity=".8"/><stop offset="1" stopColor="#fff2bd" stopOpacity="0"/></radialGradient></defs>
    <ellipse cx="330" cy="449" rx="241" ry="69" fill="#1f1a39" opacity=".1"/>
    <path d="m59 322 257-138 267 138v42L326 503 59 364Z" fill="url(#platform)"/>
    <path d="m59 322 257-138 267 138-257 141Z" fill="#c6c1de" stroke="#f4f3e4" strokeWidth="4"/>
    <path d="m59 322 257 141v40L59 364Z" fill="#9e98ba"/>
    <path d="m267 211 65-35 249 141-64 36Z" fill="#a09db0"/>
    <path d="m103 346 64 36 343-184-66-36Z" fill="#a09db0" transform="translate(0 65)"/>
    <path d="m122 421 330-179M298 204l245 133" stroke="#f6f4d9" strokeWidth="3" strokeDasharray="12 13"/>
    <path d="m90 315 84-45 83 45-84 46Z" fill="#968ebe"/>
    <Building x={174} y={280} height={140} color={world === 1 ? '#cbab91' : '#e5c39b'}/>
    <Building x={332} y={255} height={103} color={world === 2 ? '#b8c3df' : '#bbb7ce'}/>
    <Tree x={119} y={314} scale={.85}/><Tree x={444} y={315} scale={.75} tone="#756da0"/><Tree x={350} y={419} scale={.9}/>
    <g transform="translate(229 363)"><path d="m0 0 45 23 24-13-45-23Z" fill="#947153"/><path d="M3 2v16m41 5v16m20-27v16" stroke="#49455d" strokeWidth="5"/><path d="M0-19 46 4v17L0-2Z" fill="#b68a60"/><path d="m4-11 38 20" stroke="#765840" strokeWidth="2"/></g>
    <g transform="translate(483 365)"><path d="M0 0v-104q0-13-13-13h-20" stroke="#403c54" strokeWidth="7" fill="none"/><path d="m-47-118 27-1-3 12h-21Z" fill="#e9c77c"/><ellipse cy="1" rx="12" ry="5" fill="#706c82"/>{world===1&&<><ellipse cx="-35" cy="-104" rx="65" ry="65" fill="url(#light)"/><path d="m-43-108-41 104h108l-48-104" fill="#ffefb0" opacity=".18"/></>}</g>
    <g transform="translate(175 411)"><circle cy="-28" r="8" fill="#c9906c"/><path d="M-9-18h18l4 26h-26Z" fill={colors.ink}/><path d="M-5 8v18m10-18v18" stroke="#393646" strokeWidth="5"/><path d="m-10-13-8 15m28-15 9 8" stroke="#c9906c" strokeWidth="5"/></g>
    <g transform="translate(397 361)"><path d="m-15 0 16-9 16 9-16 9Z" fill="#d58b66"/><path d="m-15 0 3 19 13 7 12-7 4-19-16 9Z" fill="#bd7954"/><path d="M1 2v-27m0 11q-20-1-17-15Q0-32 1-14m0-4q17-3 16-20Q1-38 1-18" fill="#5a527e" stroke="#5a527e" strokeWidth="3"/></g>
    <g transform="translate(332 132)" className="scene-pin"><path d="M0 0c-38-37-26-69 0-69S38-37 0 0Z" fill={colors.ink}/><circle cy="-43" r="13" fill={colors.color}/><path d="m-6-43 4 5 8-10" stroke={colors.ink} strokeWidth="3" fill="none"/></g>
    <path d="m72 362 255 139 249-135" fill="none" stroke="#f4f1df" strokeOpacity=".45"/>
  </svg>;
}

export default function Hero({ onReport }) {
  const [world, setWorld] = useState(0); const [angle, setAngle] = useState(0);
  const selected = worlds[world];
  return <section className="hero-section" style={{ '--world': selected.color, '--world-ink': selected.ink }} aria-labelledby="hero-title">
    <div className="hero-meta"><span><i className="live-dot"/> GOOD THINGS START LOCAL</span><span>PEOPLE POWERED. POSSIBILITY FILLED.</span></div>
    <div className="hero-layout"><div className="hero-copy"><div className="edition-label">THE NEIGHBORHOOD EDITION — 001</div><h1 id="hero-title">A better<br/>block starts<br/>with <span>you<svg viewBox="0 0 210 20" aria-hidden="true"><path d="M4 14Q91-5 204 7M24 19Q126 3 187 12"/></svg></span><em>.</em></h1><p>That flickering light. That forgotten corner.<br/>Turn the little things you notice into<br className="desktop-break"/> a neighborhood you love.</p><div className="hero-buttons"><button className="btn btn-brand" onClick={() => onReport(selected.category)}>Make a little change <Icon name="arrow"/></button><a href="#the-board" className="text-link">Explore the board <span>↓</span></a></div><div className="hero-footnote"><span className="tiny-avatars"><i>◡</i><i>◡</i><i>◡</i></span><span>For the people who call it home.</span></div></div>
    <div className="scene-wrap"><div className="scene-word" aria-hidden="true">LOCAL<br/>HEROES</div><div className="scene-orbit"/><div className="scene-orbit second"/><div className="scene-number">0{world+1}<span> / 03</span></div><div className="scene-sticker"><Icon name="heart" size={16}/> A little better,<br/>together.</div><Neighborhood world={world} angle={angle}/><div className="scene-caption"><span>{selected.label}</span><strong>{selected.caption}</strong></div><div className="stage-controls"><button aria-label="Rotate neighborhood left" onClick={() => setAngle(a => Math.max(-12, a - 4))}>↶</button><span>TAKE A LOOK AROUND</span><button aria-label="Rotate neighborhood right" onClick={() => setAngle(a => Math.min(12, a + 4))}>↷</button></div></div></div>
    <div className="world-selector" aria-label="Neighborhood scenes">{worlds.map((w,index) => <button key={w.name} aria-pressed={world===index} onClick={() => { setWorld(index); setAngle(0); }}><span className="world-dot" style={{background:w.color}}/><span>0{index+1}</span><strong>{w.name}</strong><Icon name="arrow" size={16}/></button>)}</div>
  </section>;
}

