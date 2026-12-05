// Builds docs/design/lifecache-screens.html from lib.mjs + styles.css.
// Run:  node docs/design/build-screens.mjs
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { ic, stamp, statusbar, navbar } from './lib.mjs';

const here = path.dirname(fileURLToPath(import.meta.url));
const css = fs.readFileSync(path.join(here, 'styles.css'), 'utf8');

const dock = (left = 'Ask about your days…', btn = 'grid') => `<div class="fade"></div>
  <div class="dock"><label class="ask">${ic('search', 18)}<input class="ph" placeholder="${left}" aria-label="Ask a question"><button type="button" class="mic" aria-label="Ask by voice">${ic('mic', 18)}</button></label>
  <button type="button" class="dockbtn" aria-label="${btn === 'home' ? 'Back to today' : 'Month view'}">${ic(btn, 20)}</button></div>`;

const screen = (id, theme, inner, tall = false) =>
  `<section class="screen capture ${theme}${tall ? ' tall' : ''}" id="${id}" data-name="${id}">${statusbar()}${inner}${navbar}</section>`;

const wrap = (label, note, html) => `<div class="wrap"><div class="wrap-label">${label}<small>${note}</small></div>${html}</div>`;

// ============ 1. Onboarding ============
function onboarding(theme) {
  const perm = (icon, color, name, why, state) => `<div class="lr"><div class="srcicon" style="background:var(--${color});color:var(--${color}-ink)">${ic(icon, 16)}</div>
    <div class="lt"><b>${name}</b><span>${why}</span></div>${state}</div>`;
  const ok = `<span class="chip green">${ic('check', 12, 2.4)}Allowed</span>`;
  return screen('Onboarding · Permissions', theme, `
  <div style="height:196px;position:relative;margin-top:0">
    <div class="abs" style="left:50px;top:26px">${stamp({ w: 92, h: 112, scene: 'campus', rot: -9, mark: '09:58' })}</div>
    <div class="abs" style="left:132px;top:6px">${stamp({ w: 100, h: 122, scene: 'mountains', rot: 3, mark: '17:20' })}</div>
    <div class="abs" style="left:222px;top:36px">${stamp({ w: 86, h: 104, scene: 'coffee', rot: 10 })}</div>
    <div class="abs" style="left:150px;top:116px">${stamp({ w: 54, h: 64, variant: 'ghost', rot: -4 })}</div>
    <span class="pchip row gap4" style="left:208px;top:140px;color:var(--lilac-ink)">${ic('spark', 11)}inferred</span>
  </div>
  <div class="pad">
    <div class="eyebrow">Step 2 of 3 · Signals</div>
    <div class="serif" style="font-size:32px;line-height:1.02;margin-top:8px">Your days, rebuilt from what's already on your phone.</div>
    <div class="t2" style="font-size:13px;line-height:1.5;margin-top:8px">Each permission adds one kind of evidence. You can turn any of them off later.</div>
  </div>
  <div class="group" style="margin-top:14px">
    ${perm('image', 'blue', 'Photos & screenshots', 'When and where you took them', `<span class="chip amber">${ic('alert', 12, 2.2)}Some only</span>`)}
    ${perm('pin', 'green', 'Location', 'Places you stay while tracking', ok)}
    ${perm('calendar', 'yellow', 'Calendar', 'What you planned to do', ok)}
    ${perm('app', 'teal', 'Usage access', 'Apps you used · in Settings', `<button type="button" class="btn sm">Open</button>`)}
  </div>
  <div class="row gap8" style="margin:12px 18px 0;font-size:11.5px;color:var(--ink2)">${ic('shield', 16)}<span><b style="color:var(--ink)">Nothing leaves this phone.</b> No internet permission.</span></div>
  <div style="position:absolute;left:16px;right:16px;bottom:26px" class="row gap10"><button type="button" class="btn sec2" style="flex:none;width:96px">Back</button><button type="button" class="btn" style="flex:1">Continue</button></div>`);
}

// ============ 2. Home · Today ============
function homeToday(theme) {
  return screen(theme === 'dark' ? 'Home · Today (dark)' : 'Home · Today', theme, `
  <div class="top"><span class="toplabel">December 2026</span><div class="row gap8"><button type="button" class="btn-ic" aria-label="Sources">${ic('layers', 18)}</button></div></div>
  <div class="pad" style="margin-top:4px"><div class="display">Today</div><div class="h-sub">Thursday, 3 December</div></div>
  <div class="now"><div class="sheet s2"></div><div class="sheet s1"></div>
    <div class="nowcard">
      <div class="row between"><span class="live"><i></i>Tracking now</span></div>
      <div class="now-place serif">Seminar Hall B</div>
      <div class="now-meta">Campus · since 10:04 · 38 min</div>
      <div class="now-stamp">${stamp({ w: 82, h: 100, scene: 'slides', rot: 6, mark: '10:31' })}</div>
      <div class="inferline">${ic('spark', 14)}<span>Probably <b>College presentation</b></span><span class="pct">74%</span></div>
      <div class="signals"><span class="chip green">${ic('pin', 12)}14 fixes</span><span class="chip rose">${ic('mic', 12)}Recording</span><span class="chip teal">${ic('app', 12)}PowerPoint 31m</span></div>
    </div></div>
  <div class="sec"><span class="serif">Earlier today</span><span class="mono t3" style="font-size:10.5px">3 MOMENTS</span></div>
  <div class="tl">
    <div class="ti"><div class="tm">09:38<span>10:02</span></div><div class="rail dashed"><i class="dot"></i></div>
      <div class="body"><div class="card infer">
        <div class="row between"><div class="ct">Home → Campus</div><span class="mono" style="font-size:10.5px;color:var(--lilac-ink)">INFERRED</span></div>
        <div class="cm">6.4 km · 24 min · between two stays</div>
        <svg width="220" height="26" viewBox="0 0 220 26" style="margin-top:6px;display:block"><path d="M6 18 C40 2 70 24 110 12 S180 4 214 14" fill="none" stroke="var(--lilac-ink)" stroke-width="2" stroke-dasharray="4 4"/><circle cx="6" cy="18" r="4" fill="var(--lilac-ink)"/><circle cx="214" cy="14" r="4" fill="var(--surface)" stroke="var(--lilac-ink)" stroke-width="2"/></svg>
      </div></div></div>
    <div class="ti"><div class="tm">09:05</div><div class="rail"><i class="dot fill"></i></div>
      <div class="body" style="padding-top:8px"><div class="row gap12">
        <div class="row" style="padding-left:2px">${stamp({ w: 62, h: 74, scene: 'breakfast', rot: -5, mark: '09:05' })}${stamp({ w: 54, h: 64, scene: 'coffee', rot: 7, style: 'margin-left:-14px;margin-top:10px' })}</div>
        <div><div style="font:600 14px Inter">Breakfast</div><div class="t2" style="font-size:12px;margin-top:2px">2 photos · Home</div></div>
      </div></div></div>
    <div class="ti"><div class="tm">07:10<span>09:35</span></div><div class="rail"><i class="dot"></i></div>
      <div class="body"><div class="card blue"><div class="row between"><div class="ct">Home</div><span class="chip line" style="height:20px">${ic('pin', 11)}Known place</span></div>
        <div class="cm">2 h 25 min · 48 location fixes</div></div></div></div>
  </div>
  ${dock()}`);
}

// ============ 3. Home · scrolled into yesterday ============
function homeYesterday(theme) {
  return screen('Home · Scrolled to yesterday', theme, `
  <div class="top" style="padding-bottom:6px"><span class="toplabel">Thursday, 3 Dec</span><button type="button" class="btn-ic" aria-label="Sources">${ic('layers', 18)}</button></div>
  <div class="tl" style="padding-top:0">
    <div class="ti"><div class="tm">07:10<span>09:35</span></div><div class="rail"><i class="dot"></i></div>
      <div class="body"><div class="card blue"><div class="ct">Home</div>
        <div class="usage"><i style="width:40%;background:var(--rose-ink)"></i><i style="width:26%;background:var(--green-ink)"></i><i style="width:16%;background:var(--blue-ink)"></i><i style="width:18%;background:var(--ink3);opacity:.5"></i></div>
        <div class="legend"><span><b style="background:var(--rose-ink)"></b>YouTube 22m</span><span><b style="background:var(--green-ink)"></b>WhatsApp 14m</span><span><b style="background:var(--blue-ink)"></b>Chrome 9m</span></div></div></div></div>
  </div>
  <div class="daydiv"><div><div class="serif">Yesterday</div><div class="h-sub">Wednesday, 2 December</div></div><div class="r">5 MOMENTS<br>2 PLACES</div></div>
  <div class="tl">
    <div class="ti"><div class="tm">18:30<span>21:10</span></div><div class="rail"><i class="dot fill" style="background:var(--live);border-color:var(--live)"></i></div>
      <div class="body"><div class="special">
        <div class="collage">
          <div class="abs" style="left:14px;top:22px">${stamp({ w: 70, h: 86, scene: 'mela', rot: -8, mark: '19:02' })}</div>
          <div class="abs" style="left:76px;top:12px">${stamp({ w: 76, h: 92, scene: 'friends', rot: 4 })}</div>
          <div class="abs" style="left:146px;top:30px">${stamp({ w: 66, h: 80, scene: 'thali', rot: 9, mark: '20:15' })}</div>
          <div class="abs" style="left:200px;top:8px">${stamp({ w: 40, h: 48, scene: 'diya', rot: -6 })}</div>
          <span class="pchip" style="left:186px;top:118px">+20 photos</span>
        </div>
        <div class="sbody">
          <div class="row gap6"><span class="chip ink" style="height:22px">${ic('spark', 11)}Special</span><span class="chip line" style="height:22px">Photo burst · 8× usual</span></div>
          <div class="st">Winter Fest at Tech Park</div>
          <div class="row between" style="margin-top:6px"><span class="t2" style="font-size:12px">2 h 40 min · 24 photos · 1 voice note</span>${ic('chev', 16)}</div>
        </div></div></div></div>
    <div class="ti"><div class="tm">17:00<span>18:00</span></div><div class="rail"><i class="dot" style="border-color:var(--amber-ink)"></i></div>
      <div class="body"><div class="card warn"><div class="row gap6" style="color:var(--amber-ink);font:600 11px Inter">${ic('alert', 13, 2)}DOESN'T ADD UP</div>
        <div class="ct" style="margin-top:4px">Club meeting</div><div class="cm">In your calendar, but your phone was at Tech Park.</div></div></div></div>
  </div>
  ${dock()}`);
}

// ============ 4. Month · stamp calendar ============
function month(theme) {
  // November 2026 starts on a Sunday.
  const photo = { 1: 'street', 4: 'coffee', 8: 'diya', 12: 'campus', 15: 'flowers', 19: 'slides', 21: 'mountains', 22: 'ghat', 26: 'breakfast', 28: 'friends' };
  const quiet = [3, 10, 17, 24];
  const inferred = [14];
  const dotsFor = (d) => {
    const sets = [['blue-ink', 'green-ink'], ['teal-ink', 'blue-ink', 'yellow-ink'], ['green-ink'], ['blue-ink', 'teal-ink']];
    return sets[d % sets.length].map((c) => `<i style="background:var(--${c})"></i>`).join('');
  };
  let cells = '';
  for (let i = 0; i < 6; i++) cells += `<div class="mc empty"></div>`;
  for (let d = 1; d <= 30; d++) {
    let cls = 'mc', inner = `<span class="dn">${d}</span>`;
    if (quiet.includes(d)) cls += ' quiet';
    else if (inferred.includes(d)) { cls += ' inferday'; inner += `<span class="abs" style="right:6px;bottom:6px;color:var(--lilac-ink)">${ic('spark', 13)}</span>`; }
    else if (photo[d]) inner += `<div class="mst">${stamp({ w: 24, h: 29, scene: photo[d], rot: (d % 3) * 3 - 3 })}</div>`;
    else inner += `<div class="dots">${dotsFor(d)}</div>`;
    if (d === 8) inner += `<span class="abs" style="left:5px;bottom:5px;width:14px;height:14px;border-radius:7px;background:var(--ink);color:var(--bg);display:flex;align-items:center;justify-content:center">${ic('spark', 9, 2.4)}</span>`;
    cells += `<div class="${cls}">${inner}</div>`;
  }
  for (let i = 0; i < 6; i++) cells += `<div class="mc empty"></div>`;
  return screen(theme === 'dark' ? 'Month · Stamp calendar (dark)' : 'Month · Stamp calendar', theme, `
  <div class="top"><button type="button" class="btn-ic" aria-label="Back">${ic('back', 18)}</button><span class="toplabel">‹ Oct · Dec ›</span><button type="button" class="btn-ic" aria-label="Sources">${ic('layers', 18)}</button></div>
  <div style="position:relative;height:176px">
    <div class="abs" style="left:18px;bottom:12px"><div class="mono t3" style="font-size:12px">2026</div><div class="display" style="font-size:60px">November</div></div>
    <div class="abs" style="left:150px;top:0px">${stamp({ w: 64, h: 78, scene: 'diya', rot: -14, mark: '20:40' })}</div>
    <div class="abs" style="left:196px;top:-8px">${stamp({ w: 70, h: 86, scene: 'mountains', rot: -4 })}</div>
    <div class="abs" style="left:252px;top:4px">${stamp({ w: 74, h: 90, scene: 'river', rot: 8, mark: '11:05' })}</div>
    <span class="pchip" style="left:224px;top:92px">2 special events</span>
  </div>
  <div class="mhead"><span>M</span><span>T</span><span>W</span><span>T</span><span>F</span><span>S</span><span>S</span></div>
  <div class="mgrid" style="position:relative">${cells}
    <div class="tripbox" style="left:${12 + 5 * ((336 - 24) / 7 + 4) - 3}px;top:${58 * 3 - 3}px;width:${((336 - 24) / 7) * 2 + 4 + 6}px;height:60px"></div>
  </div>
  <div class="row gap12" style="padding:12px 18px 0;font-size:10.5px;color:var(--ink2)">
    <span class="row gap4"><span style="width:10px;height:12px;background:var(--ink3);border-radius:2px;opacity:.6"></span>Photos</span>
    <span class="row gap4"><span style="width:10px;height:10px;border:1.3px dashed var(--lilac-ink);border-radius:3px"></span>Inferred only</span>
    <span class="row gap4"><span style="width:10px;height:10px;border:2px solid var(--ink);border-radius:3px"></span>Trip</span><span class="row gap4"><span style="width:10px;height:10px;border:1px solid var(--line);border-radius:3px"></span>No signals</span>
  </div>
  ${dock('Ask about November…', 'home')}`);
}

// ============ 5. Event reconstruction ============
function eventScreen(theme) {
  const ev = (iconName, color, title, meta, rel, cite) => `<div class="card" style="display:flex;gap:11px;align-items:flex-start;margin-top:8px">
    <div class="srcicon" style="background:var(--${color});color:var(--${color}-ink)">${ic(iconName, 15)}</div>
    <div style="flex:1;min-width:0"><div class="row between"><b style="font:600 13.5px Inter">${title}</b><span class="cite">${cite}</span></div>
    <div class="t2" style="font-size:11.5px;margin-top:2px">${meta}</div>
    <div class="row gap8" style="margin-top:7px"><div class="rel"><i style="width:${rel * 100}%"></i></div><span class="mono t3" style="font-size:10px">${rel.toFixed(2)}</span></div></div></div>`;
  const inf = (title, meta, pct, n, cite) => `<div class="card infer" style="margin-top:8px">
    <div class="row between"><div class="row gap6" style="color:var(--lilac-ink)">${ic('spark', 14)}<b style="font:600 13.5px Inter;color:var(--ink)">${title}</b></div><span class="cite inf">${cite}</span></div>
    <div class="t2" style="font-size:11.5px;margin-top:4px;line-height:1.45">${meta}</div>
    <div class="row gap6" style="margin-top:8px"><span class="chip dash" style="height:22px">Derived from ${n} signals</span><span class="chip lilac" style="height:22px">${pct}%</span><span class="row gap4 t2" style="margin-left:auto;font:600 11px Inter">Why? ${ic('chev', 12)}</span></div></div>`;
  return screen(theme === 'dark' ? 'Event · College presentation (dark)' : 'Event · College presentation', theme, `
  <div class="top"><button type="button" class="btn-ic" aria-label="Back">${ic('back', 18)}</button><span class="toplabel">Thursday, 3 Dec</span><button type="button" class="btn-ic" aria-label="More options">${ic('more', 18)}</button></div>
  <div class="ev-head">
    <div class="eyebrow">10:00 – 11:02 · 62 min</div>
    <div class="ev-title">College presentation</div>
    <div class="row gap6" style="margin-top:10px"><span class="row gap4 t2" style="font-size:13px">${ic('pin', 14)}Seminar Hall B, Campus</span></div>
  </div>
  <div style="position:relative;height:142px;margin-top:10px">
    <div class="abs" style="left:18px;top:10px">${stamp({ w: 86, h: 104, scene: 'slides', rot: -5, mark: '10:31', chip: '10:31 · photo', chipPos: 'bottom' })}</div>
    <div class="abs" style="left:96px;top:22px">${stamp({ w: 72, h: 88, scene: 'campus', rot: 6, mark: '09:58' })}</div>
    <div class="abs card rose" style="left:186px;top:14px;width:156px;padding:10px 12px;transform:rotate(-2deg)"><div class="row gap6" style="color:var(--rose-ink);font:600 11px Inter">${ic('mic', 13)}Voice note</div>
      <svg width="130" height="26" viewBox="0 0 130 26" style="display:block;margin-top:6px">${Array.from({ length: 32 }, (_, i) => { const hh = 4 + Math.abs(Math.sin(i * 1.7) * 18) + (i % 5); return `<rect x="${i * 4}" y="${13 - hh / 2}" width="2.2" height="${hh}" rx="1.1" fill="var(--rose-ink)" opacity="${i < 20 ? 1 : 0.4}"/>`; }).join('')}</svg>
      <div class="mono t2" style="font-size:10px;margin-top:4px">10:08 · 12 min 48 s</div></div>
    <div class="abs card teal" style="left:190px;top:92px;width:152px;padding:9px 12px;transform:rotate(2deg)"><div class="row gap6" style="color:var(--teal-ink);font:600 11px Inter">${ic('app', 13)}PowerPoint</div><div class="mono t2" style="font-size:10px;margin-top:3px;white-space:nowrap">10:05–10:46 · 41 min</div></div>
  </div>
  <div class="conf">
    <div class="row between" style="align-items:flex-end"><div class="row gap8" style="align-items:baseline"><span class="big">86%</span><span class="t2" style="font-size:13px">confident this happened</span></div></div>
    <div class="segbar"><i style="flex:.8;background:var(--green-ink)"></i><i style="flex:.85;background:var(--blue-ink)"></i><i style="flex:.75;background:var(--rose-ink)"></i><i style="flex:.7;background:var(--teal-ink)"></i><i style="flex:.5;background:var(--yellow-ink)"></i></div>
    <div class="row gap10" style="margin-top:9px;font-size:10.5px;color:var(--ink2);flex-wrap:wrap"><span>14 signals</span><span>·</span><span style="color:var(--lilac-ink)">3 inferred</span><span>·</span><span style="color:var(--amber-ink)">1 conflict</span></div>
  </div>
  <div class="card warn" style="margin:12px 16px 0">
    <div class="row gap6" style="color:var(--amber-ink);font:600 11px Inter">${ic('alert', 13, 2)}TWO SOURCES DISAGREE</div>
    <div class="ct" style="margin-top:4px">Where was it?</div>
    <div class="vs"><div>${ic('calendar', 13)}<b>Room 204, Block A</b>Calendar says</div><div>${ic('pin', 13)}<b>Seminar Hall B</b>Phone was here · 80 m away</div></div>
    <div class="row gap8" style="margin-top:10px"><button type="button" class="btn sm sec2" style="flex:1">Trust calendar</button><button type="button" class="btn sm" style="flex:1">Trust location</button></div>
  </div>
  <div class="glabel"><span class="serif">What happened</span><span class="eyebrow">Template · instant</span></div>
  <div class="pad" style="margin-top:8px"><p class="para">You reached campus at 09:58 <span class="cite">1</span> and were in Seminar Hall B from 10:04 <span class="cite">2</span>. PowerPoint was open for 41 minutes <span class="cite">3</span> while a voice note recorded <span class="cite">4</span>, so you were <span style="color:var(--lilac-ink);border-bottom:1.3px dashed var(--lilac-ink)">likely presenting</span> <span class="cite inf">A</span>. Right after, you sent the deck on WhatsApp <span class="cite inf">B</span>.</p>
    <div class="row gap8" style="margin-top:10px"><button type="button" class="btn sm sec2">${ic('cpu', 14)}AI summary</button><span class="t3" style="font-size:11px">Gemma · on-device</span></div></div>
  <div class="glabel"><span class="serif">Evidence</span><span class="eyebrow">11 items</span></div>
  <div class="pad">${ev('pin', 'green', 'Stay at Seminar Hall B', '10:04–11:02 · 31 fixes · ±40 m', 0.8, '2')}${ev('image', 'blue', 'Photo of the slides', '10:31 · has location · Camera', 0.85, '1')}${ev('app', 'teal', 'PowerPoint open', '10:05–10:46 · 41 min', 0.7, '3')}
    <div class="row gap4 t2" style="justify-content:center;font:600 12px Inter;margin-top:10px">Show 8 more ${ic('chevdown', 14)}</div></div>
  <div class="glabel"><span class="serif">Inferred</span><span class="eyebrow">3 items</span></div>
  <div class="pad">${inf('Likely presenting', 'Slides app active while audio was recording, during the calendar slot.', 81, 3, 'A')}${inf('Likely shared the deck', 'WhatsApp opened 2 min after PowerPoint closed.', 58, 2, 'B')}</div>
  <div class="glabel"><span class="serif">How it connects</span><span class="eyebrow">Experience graph</span></div>
  <div class="graph" style="margin-top:10px">
    <svg width="328" height="230" viewBox="0 0 328 230" style="position:absolute;left:0;top:0">
      ${[[60, 50], [52, 140], [110, 196], [262, 48], [262, 150], [214, 200]].map(([x, y], i) => `<line x1="164" y1="115" x2="${x}" y2="${y}" stroke="var(--ink3)" stroke-width="1.4" ${i >= 4 ? 'stroke-dasharray="4 4"' : ''}/>`).join('')}
      <line x1="262" y1="150" x2="214" y2="200" stroke="var(--lilac-ink)" stroke-width="1.4" stroke-dasharray="4 4"/>
    </svg>
    ${[['Calendar', 'yellow', 60, 50], ['Stay', 'green', 52, 140], ['Photo', 'blue', 110, 196], ['Voice', 'rose', 262, 48]].map(([t, c, x, y]) => `<span class="chip ${c}" style="position:absolute;left:${x - 30}px;top:${y - 12}px">${t}</span>`).join('')}
    <span class="chip dash" style="position:absolute;left:214px;top:138px;background:var(--lilac)">${ic('spark', 11)}Presenting</span>
    <span class="chip dash" style="position:absolute;left:168px;top:188px;background:var(--lilac)">${ic('spark', 11)}Shared</span>
    <div style="position:absolute;left:104px;top:96px;width:120px;height:38px;border-radius:19px;background:var(--ink);color:var(--bg);display:flex;align-items:center;justify-content:center;font:600 12px Inter">Presentation</div>
  </div>
  <div style="height:40px"></div>`, true);
}

// ============ 6. Why drawer ============
function whyDrawer(theme) {
  const src = (iconName, color, name, time, rel) => `<div class="lr" style="padding:10px 0;border-top:1px solid var(--line)">
    <div class="srcicon" style="background:var(--${color});color:var(--${color}-ink)">${ic(iconName, 15)}</div>
    <div class="lt"><b>${name}</b><span class="mono">${time}</span></div>
    <div style="text-align:right"><div class="rel"><i style="width:${rel * 100}%"></i></div><div class="mono t3" style="font-size:10px;margin-top:4px">${rel.toFixed(2)}</div></div></div>`;
  return screen('Why? · Drawer', theme, `
  <div class="top"><button type="button" class="btn-ic" aria-label="Back">${ic('back', 18)}</button><span class="toplabel">Thursday, 3 Dec</span><button type="button" class="btn-ic" aria-label="More options">${ic('more', 18)}</button></div>
  <div class="ev-head"><div class="eyebrow">10:00 – 11:02 · 62 min</div><div class="ev-title">College presentation</div></div>
  <div class="scrim"></div>
  <div class="bsheet" style="top:150px">
    <div class="handle"></div>
    <div class="row between"><span class="eyebrow">Why we think this</span><button type="button" class="btn-ic flat" style="width:28px;height:28px" aria-label="Close">${ic('x', 18)}</button></div>
    <div class="serif" style="font-size:34px;line-height:1;margin-top:4px">Likely presenting</div>
    <div class="row gap6" style="margin-top:10px"><span class="chip dash">${ic('spark', 11)}Inference · 81%</span><span class="chip line mono" style="font-family:'JetBrains Mono';font-size:10px">RULE R3 · PRESENTING</span></div>
    <p class="t2" style="font-size:13px;line-height:1.5;margin-top:12px">A slides app was in front while a voice recording was running, inside a calendar slot, at a place you were staying.</p>
    <div class="eyebrow" style="margin-top:16px">Built from</div>
    <div style="margin-top:4px">${src('app', 'teal', 'PowerPoint session', '10:05 – 10:46', 0.7)}${src('mic', 'rose', 'Voice recording', '10:08 – 10:21', 0.75)}${src('calendar', 'yellow', 'Calendar slot', '10:00 – 11:00 · plan only', 0.5)}</div>
    <div class="eyebrow" style="margin-top:14px">Time certainty</div>
    <div style="margin-top:10px;position:relative;height:30px">
      <div style="position:absolute;left:0;right:0;top:12px;height:2px;background:var(--line)"></div>
      <div style="position:absolute;left:22%;width:56%;top:8px;height:10px;border-radius:5px;background:linear-gradient(90deg,var(--bg0),var(--lilac-ink) 18%,var(--lilac-ink) 82%,var(--bg0))"></div>
      <div class="mono t3" style="position:absolute;left:0;top:20px;font-size:9.5px">10:00</div><div class="mono" style="position:absolute;left:38%;top:20px;font-size:9.5px;color:var(--lilac-ink)">10:05 ± 1 min</div><div class="mono t3" style="position:absolute;right:0;top:20px;font-size:9.5px">11:00</div>
    </div>
    <div class="eyebrow" style="margin-top:22px">Provenance</div><div class="row gap4" style="margin-top:8px;flex-wrap:nowrap"><span class="chip teal" style="padding:0 7px">${ic('app', 11)}</span><span class="chip rose" style="padding:0 7px">${ic('mic', 11)}</span><span class="chip yellow" style="padding:0 7px">${ic('calendar', 11)}</span><span class="t3">${ic('arrowr', 14)}</span><span class="chip line mono" style="font-family:'JetBrains Mono';font-size:10px">R3</span><span class="t3">${ic('arrowr', 14)}</span><span class="chip dash">${ic('spark', 11)}Likely presenting</span></div>
    <div class="row gap10" style="position:absolute;left:18px;right:18px;bottom:26px"><button type="button" class="btn sec2" style="flex:1">That's wrong</button><button type="button" class="btn" style="flex:1">${ic('check', 15, 2.2)}Looks right</button></div>
  </div>`);
}

// ============ 7. Special event · Trip ============
function special(theme) {
  return screen('Special event · Trip', theme, `
  <div style="position:relative;height:410px;background-image:radial-gradient(var(--dot) 1px,transparent 1.2px);background-size:14px 14px;margin-top:-32px;padding-top:32px">
    <div class="top" style="position:relative;z-index:5"><button type="button" class="btn-ic" aria-label="Back">${ic('back', 18)}</button><div class="row gap8"><button type="button" class="btn-ic" aria-label="Share">${ic('share', 18)}</button><button type="button" class="btn-ic" aria-label="More options">${ic('more', 18)}</button></div></div>
    <div class="abs" style="left:20px;top:92px">${stamp({ w: 118, h: 142, scene: 'mountains', rot: -6, mark: '07:12', chip: '07:12 · Haridwar', chipPos: 'bottom' })}</div>
    <div class="abs" style="left:150px;top:74px">${stamp({ w: 104, h: 126, scene: 'river', rot: 5, chip: 'Laxman Jhula', chipPos: 'right' })}</div>
    <div class="abs" style="left:262px;top:110px">${stamp({ w: 72, h: 88, scene: 'coffee', rot: 11 })}</div>
    <div class="abs" style="left:52px;top:268px">${stamp({ w: 84, h: 100, scene: 'thali', rot: 7 })}</div>
    <div class="abs" style="left:142px;top:228px">${stamp({ w: 116, h: 140, scene: 'ghat', rot: -3, mark: '18:40', chip: 'Ganga Aarti · 18:40', chipPos: 'bottom' })}</div>
    <div class="abs" style="left:272px;top:232px">${stamp({ w: 62, h: 76, scene: 'shot', variant: 'shot', rot: -8 })}</div>
    <div class="abs" style="left:266px;top:322px">${stamp({ w: 58, h: 70, scene: 'friends', rot: 6 })}</div>
    <div class="abs" style="left:10px;top:226px">${stamp({ w: 46, h: 56, variant: 'ghost', rot: -10 })}</div>
  </div>
  <div class="pad" style="margin-top:6px">
    <div class="row gap6"><span class="chip ink" style="height:22px">${ic('spark', 11)}Special event</span><span class="chip line" style="height:22px">Trip · 2 days</span></div>
    <div class="ev-title" style="font-size:46px">Weekend in Rishikesh</div>
    <div class="t2" style="font-size:13px;margin-top:6px">Sat 21 – Sun 22 November</div>
  </div>
  <div class="stats"><div class="stat"><b>63</b><span>photos</span></div><div class="stat"><b>4</b><span>places</span></div><div class="stat"><b>2</b><span>voice notes</span></div><div class="stat"><b>1</b><span>night away</span></div></div>
  <div class="card infer" style="margin:12px 16px 0">
    <div class="row between"><div class="row gap6" style="color:var(--lilac-ink)">${ic('spark', 14)}<b style="font:600 13.5px Inter;color:var(--ink)">Why this is special</b></div><span class="chip lilac" style="height:22px">91%</span></div>
    <div class="row gap6" style="margin-top:9px;flex-wrap:wrap"><span class="chip line">First visit here</span><span class="chip line">Night away from home</span><span class="chip line">9× your usual photos</span></div>
  </div>
  <div class="row between" style="margin:10px 16px 0;padding:10px 12px;border-radius:14px;background:var(--surface2);font-size:11.5px;color:var(--ink2)"><span class="row gap6">${ic('calendar', 13)}Named from your calendar</span><b style="color:var(--ink);font-weight:600">Rename</b></div>
  `);
}

// ============ 7b. Special event · scrolled (route + days) ============
function specialDays(theme) {
  const mini = (time, title, meta, color, stamps = '') => `<div class="ti"><div class="tm">${time}</div><div class="rail"><i class="dot"></i></div><div class="body">
    <div class="card ${color}"><div class="ct">${title}</div><div class="cm">${meta}</div>${stamps ? `<div class="row" style="margin-top:10px;gap:6px">${stamps}</div>` : ''}</div></div></div>`;
  return screen('Special event · Route & days', theme, `
  <div class="top"><button type="button" class="btn-ic" aria-label="Back">${ic('back', 18)}</button><span class="toplabel">Weekend in Rishikesh</span><button type="button" class="btn-ic" aria-label="Share">${ic('share', 18)}</button></div>
  <div class="glabel" style="margin-top:12px"><span class="serif">The route</span><span class="eyebrow">From stay points</span></div>
  <div class="graph" style="margin-top:10px;height:186px">
    <svg width="328" height="186" viewBox="0 0 328 186" style="position:absolute;left:0;top:0">
      <path d="M30 160 C70 150 80 110 120 104 S190 96 206 70 S260 40 292 34" fill="none" stroke="var(--ink)" stroke-width="2.2"/>
      <path d="M292 34 C300 60 270 80 240 74" fill="none" stroke="var(--lilac-ink)" stroke-width="2" stroke-dasharray="4 4"/>
      <circle cx="30" cy="160" r="6" fill="var(--ink)"/><circle cx="120" cy="104" r="5" fill="var(--surface)" stroke="var(--ink)" stroke-width="2"/>
      <circle cx="206" cy="70" r="5" fill="var(--surface)" stroke="var(--ink)" stroke-width="2"/><circle cx="292" cy="34" r="7" fill="var(--live)"/>
      <circle cx="240" cy="74" r="5" fill="var(--lilac)" stroke="var(--lilac-ink)" stroke-width="2" stroke-dasharray="2 2"/>
    </svg>
    <span class="pchip" style="left:16px;top:126px">Home</span><span class="pchip" style="left:92px;top:114px">Haridwar</span>
    <span class="pchip" style="left:118px;top:38px">Laxman Jhula</span><span class="pchip" style="left:186px;top:4px">Tapovan · stayed</span>
    <span class="pchip" style="left:212px;top:88px;color:var(--lilac-ink);display:flex;gap:4px;align-items:center">${ic('spark', 11)}Shivpuri?</span>
    <span class="mono t3 abs" style="right:12px;bottom:10px;font-size:10px">238 km</span>
  </div>
  <div class="daydiv" style="padding-top:20px"><div><div class="serif" style="font-size:36px">Day 1</div><div class="h-sub">Saturday, 21 November</div></div><div class="r">28 PHOTOS</div></div>
  <div class="tl">
    ${mini('05:40', 'Left home', '238 km drive · 4 h 50 min', 'infer')}
    ${mini('11:05', 'Laxman Jhula', '1 h 20 min · 14 photos', 'blue', stamp({ w: 44, h: 52, scene: 'river', rot: -4 }) + stamp({ w: 44, h: 52, scene: 'coffee', rot: 5 }) + stamp({ w: 44, h: 52, scene: 'friends', rot: -2 }))}
    ${mini('18:10', 'Ganga Aarti, Triveni Ghat', '1 h 05 min · 9 photos · voice note', 'blue', stamp({ w: 44, h: 52, scene: 'ghat', rot: 3, mark: '' }) + stamp({ w: 44, h: 52, scene: 'thali', rot: -5 }))}
  </div>
  <div class="fade"></div><div class="row gap10" style="position:absolute;left:16px;right:16px;bottom:26px"><button type="button" class="btn sec2" style="flex:1">Not special</button><button type="button" class="btn" style="flex:1">${ic('check', 15, 2.2)}Keep it</button></div>`);
}

// ============ 8. Ask · Answer ============
function ask(theme) {
  return screen('Ask · Answer', theme, `
  <div class="top"><button type="button" class="btn-ic" aria-label="Back">${ic('back', 18)}</button><span class="toplabel">Ask</span><div style="width:40px"></div></div>
  <div class="pad" style="margin-top:12px"><div class="serif" style="font-size:30px;line-height:1.08">What did I do at the college presentation last Thursday?</div>
    <div class="row gap6" style="margin-top:12px;flex-wrap:wrap"><span class="chip line"><span class="t3">last Thursday</span> → <b style="color:var(--ink)">Thu 3 Dec</b></span><span class="chip line"><span class="t3">college presentation</span> → <b style="color:var(--ink)">1 event</b></span></div></div>
  <div class="card" style="margin:16px 16px 0;padding:14px">
    <div class="row gap12">${stamp({ w: 56, h: 68, scene: 'slides', rot: -4, mark: '10:31' })}
      <div style="flex:1"><div class="eyebrow">10:00 – 11:02</div><div class="serif" style="font-size:22px;line-height:1.05;margin-top:3px">College presentation</div><div class="row gap6" style="margin-top:6px"><span class="chip green" style="height:22px">86%</span><span class="t2" style="font-size:11.5px">Seminar Hall B</span></div></div>${ic('chev', 16)}</div>
  </div>
  <div class="pad" style="margin-top:16px"><div class="eyebrow">Answer</div>
    <p class="para" style="margin-top:8px">You presented in Seminar Hall B from about 10:04 <span class="cite">2</span>. PowerPoint was open for 41 min <span class="cite">3</span> and you recorded 12 min of audio <span class="cite">4</span>. You <span style="color:var(--lilac-ink);border-bottom:1.3px dashed var(--lilac-ink)">likely shared the deck</span> on WhatsApp at 10:48 <span class="cite inf">B</span>.</p></div>
  <div class="card" style="margin:14px 16px 0;padding:12px 14px;background:var(--surface2);box-shadow:none">
    <div class="row between"><span class="row gap6" style="font:600 12px Inter">${ic('cpu', 14)}AI summary</span><span class="chip green" style="height:20px">${ic('check', 11, 2.4)}5 of 5 claims cited</span></div>
    <p class="t2" style="font-size:12.5px;line-height:1.5;margin-top:6px">A focused morning: you arrived early, gave the talk with slides, and passed the deck to classmates straight after.</p>
    <div class="mono t3" style="font-size:9.5px;margin-top:6px">GEMMA · ON-DEVICE · 6.2 s</div>
  </div>
  <div class="row gap6" style="padding:14px 16px 0;flex-wrap:wrap"><span class="chip line">What did I do after?</span><span class="chip line">Who did I message?</span></div>
  ${dock('Ask a follow-up…', 'grid')}`);
}

// ============ 9. Sources ============
function sources(theme) {
  const row = (iconName, color, name, meta, tog = true) => `<div class="lr"><div class="srcicon" style="background:var(--${color});color:var(--${color}-ink)">${ic(iconName, 15)}</div><div class="lt"><b>${name}</b><span>${meta}</span></div><button type="button" class="tog ${tog ? '' : 'off'}" aria-label="${name}" aria-pressed="${tog}"></button></div>`;
  return screen('Sources', theme, `
  <div class="top"><button type="button" class="btn-ic" aria-label="Back">${ic('back', 18)}</button><div style="width:40px"></div></div>
  <div class="pad" style="margin-top:4px"><div class="display" style="font-size:56px">Sources</div></div>
  <div class="card" style="margin:14px 16px 0;background:var(--ink);color:var(--bg);box-shadow:var(--shadow-lg);padding:14px">
    <div class="row between"><div><div style="font:600 14px Inter">Last synced 10:42</div><div style="font-size:11.5px;opacity:.65;margin-top:3px">1,804 signals · 14 days back</div></div><button type="button" class="btn sm" style="background:var(--bg);color:var(--ink)">${ic('sync', 14)}Sync now</button></div>
    <div class="row between" style="margin-top:12px;padding-top:12px;border-top:1px solid rgba(127,127,127,.3)"><span class="row gap8" style="font:600 13px Inter"><span class="live" style="padding:3px 8px 3px 7px"><i></i>Live</span>Location tracking</span><button type="button" class="tog inv" aria-label="Location tracking" aria-pressed="true"></button></div>
  </div>
  <div class="glabel"><span class="serif">Signals</span><span class="eyebrow">On / off</span></div>
  <div class="group">${row('image', 'blue', 'Photos', '175 · 6 with location · 148 received')}${row('phone', 'blue', 'Screenshots', '37')}${row('mic', 'rose', 'Voice notes', '2 recordings')}${row('calendar', 'yellow', 'Calendar', '85 events')}${row('app', 'teal', 'App usage', '1,476 sessions')}${row('pin', 'green', 'Location', '1 stay point · 412 fixes')}</div>
  <div class="glabel"><span class="serif">Places</span><span class="eyebrow">2 known</span></div>
  <div class="group">
    <div class="lr"><div class="srcicon" style="background:var(--surface2)">${ic('home', 15)}</div><div class="lt"><b>Home</b><span>150 m · 41 visits</span></div>${ic('chev', 16)}</div>
    <div class="lr"><div class="srcicon" style="background:var(--surface2)">${ic('pin', 15)}</div><div class="lt"><b>Campus</b><span>150 m · 12 visits</span></div>${ic('chev', 16)}</div>
    <div class="lr" style="background:var(--amber)"><div class="srcicon" style="border:1.3px dashed var(--amber-ink);color:var(--amber-ink)">${ic('pin', 15)}</div><div class="lt"><b>Unnamed place</b><span>Today 09:20–09:34 · 15 fixes</span></div><button type="button" class="btn sm">Name it</button></div>
  </div>
  <div class="glabel"><span class="serif">More</span></div>
  <div class="group">
    <div class="lr"><div class="srcicon" style="background:var(--surface2)">${ic('cpu', 15)}</div><div class="lt"><b>AI model</b><span>Gemma 3 1B · loaded · 529 MB</span></div><span class="chip green">${ic('check', 11, 2.4)}Ready</span></div>
    <div class="lr"><div class="srcicon" style="background:var(--surface2)">${ic('flask', 15)}</div><div class="lt"><b>Demo mode</b><span>Show the seeded sample days</span></div><button type="button" class="tog off" aria-label="Demo mode" aria-pressed="false"></button></div>
  </div>
  <div class="row gap8" style="margin:18px 18px 0;font-size:11.5px;color:var(--ink2)">${ic('shield', 16)}<span><b style="color:var(--ink)">No internet permission.</b> Check it in App info → All permissions.</span></div>
  <div style="height:36px"></div>`, true);
}

// ============ 10. Components & tokens ============
function board() {
  const sw = (name, hex, sub) => `<div class="sw"><i style="background:${hex}"></i><b>${name}</b><span>${hex}${sub ? ' · ' + sub : ''}</span></div>`;
  return `<section class="board capture light" data-name="Tokens & components">
  <div class="row between"><h2>LifeCache · tokens & components</h2><span class="mono" style="font-size:11px;color:#9B958A">v0.1 · 3 DEC 2026</span></div>
  <h3>Colour · light</h3>
  <div class="row gap12" style="flex-wrap:wrap">${sw('bg', '#F5F1EA')}${sw('surface', '#FFFFFF')}${sw('surface2', '#EEE8DE')}${sw('ink', '#1B1915')}${sw('ink2', '#5F5A51')}${sw('ink3', '#9B958A')}${sw('line', '#E4DDD1')}${sw('live', '#E5484D', 'tracking')}</div>
  <h3>Colour · dark</h3>
  <div class="row gap12" style="flex-wrap:wrap">${sw('bg', '#0F0E0C')}${sw('surface', '#1B1A17')}${sw('surface2', '#262420')}${sw('ink', '#F3EEE6')}${sw('ink2', '#B6AFA3')}${sw('ink3', '#7D776C')}${sw('line', '#302D28')}${sw('live', '#FF5F63')}</div>
  <h3>Signal tints (fill / ink)</h3>
  <div class="row gap12" style="flex-wrap:wrap">${sw('Location', '#DEF1E1', 'ink #2E8A4A')}${sw('Photo', '#DFE9FB', 'ink #3D6FD1')}${sw('App usage', '#D6F0EC', 'ink #1E8C83')}${sw('Calendar', '#FAEFC8', 'ink #A87C05')}${sw('Voice', '#F9E2DF', 'ink #C4473D')}${sw('Inference', '#EEE8FB', 'ink #6E52D6')}${sw('Conflict', '#FFF0D2', 'ink #A86400')}</div>
  <h3>Type</h3>
  <div class="row gap12" style="align-items:flex-end;flex-wrap:wrap">
    <div class="tile" style="flex:1.3"><div class="display">Today</div><div class="note">Display · Instrument Serif 64/61 · −2%</div></div>
    <div class="tile" style="flex:1"><div class="serif" style="font-size:34px;line-height:1">Seminar Hall B</div><div class="note">Title · Instrument Serif 34–46</div></div>
    <div class="tile" style="flex:1"><div style="font:600 14.5px Inter">Card title</div><div style="font-size:12px;color:#5F5A51;margin-top:3px">Body small · Inter 12</div><div class="note">Inter 600 14.5 / 400 12–14</div></div>
    <div class="tile" style="flex:1"><div class="mono" style="font-size:12px">10:05 – 10:46</div><div class="eyebrow" style="margin-top:6px">Eyebrow label</div><div class="note">JetBrains Mono 500 · times, rules, counts</div></div>
  </div>
  <h3>Stamps · every photo in the app</h3>
  <div class="row" style="gap:44px;align-items:flex-end;flex-wrap:wrap">
    <div>${stamp({ w: 100, h: 122, scene: 'campus', mark: '09:58' })}<div class="note"><b>Own photo</b><br>Postmark = capture time</div></div>
    <div>${stamp({ w: 100, h: 122, scene: 'flowers', variant: 'fwd' })}<div class="note"><b>Received (chat)</b><br>Faded · not proof of presence</div></div>
    <div>${stamp({ w: 100, h: 122, scene: 'shot', variant: 'shot' })}<div class="note"><b>Screenshot</b><br>Grey paper · no location</div></div>
    <div>${stamp({ w: 100, h: 122, variant: 'ghost' })}<div class="note"><b>Inferred moment</b><br>Dashed · no photo exists</div></div>
    <div class="row" style="gap:10px;align-items:flex-end">${stamp({ w: 30, h: 36, scene: 'mountains' })}${stamp({ w: 44, h: 52, scene: 'river' })}${stamp({ w: 62, h: 74, scene: 'thali' })}<div class="note" style="margin-left:6px">Sizes: 30 · 44 · 62 · 86 · 118<br>Rotate −10° to +10°</div></div>
  </div>
  <h3>Chips</h3>
  <div class="row gap8" style="flex-wrap:wrap"><span class="live"><i></i>Tracking now</span><span class="chip green">${ic('pin', 12)}14 fixes</span><span class="chip blue">${ic('image', 12)}Photo</span><span class="chip teal">${ic('app', 12)}PowerPoint</span><span class="chip yellow">${ic('calendar', 12)}Calendar</span><span class="chip rose">${ic('mic', 12)}Voice</span><span class="chip dash">${ic('spark', 11)}Derived from 3 signals</span><span class="chip amber">${ic('alert', 12)}Conflict</span><span class="chip ink">${ic('spark', 11)}Special</span><span class="chip line">Known place</span><span class="cite">2</span><span class="cite inf">A</span></div>
  <h3>Cards · visual grammar</h3>
  <div class="row gap12" style="align-items:flex-start">
    <div style="flex:1"><div class="card" style="display:flex;gap:11px"><div class="srcicon" style="background:var(--blue);color:var(--blue-ink)">${ic('image', 15)}</div><div style="flex:1"><b style="font:600 13.5px Inter">Photo of the slides</b><div class="t2" style="font-size:11.5px;margin-top:2px">10:31 · has location</div><div class="row gap8" style="margin-top:7px"><div class="rel"><i style="width:85%"></i></div><span class="mono t3" style="font-size:10px">0.85</span></div></div></div><div class="note"><b>EvidenceCard</b> · solid, white, reliability bar</div></div>
    <div style="flex:1"><div class="card infer"><div class="row gap6" style="color:var(--lilac-ink)">${ic('spark', 14)}<b style="font:600 13.5px Inter;color:var(--ink)">Likely presenting</b></div><div class="t2" style="font-size:11.5px;margin-top:4px">Slides open while audio recorded.</div><div class="row gap6" style="margin-top:8px"><span class="chip dash" style="height:22px">Derived from 3 signals</span><span class="chip lilac" style="height:22px">81%</span></div></div><div class="note"><b>InferenceCard</b> · dashed lilac border, dashed rail</div></div>
    <div style="flex:1"><div class="card warn"><div class="row gap6" style="color:var(--amber-ink);font:600 11px Inter">${ic('alert', 13, 2)}TWO SOURCES DISAGREE</div><div class="vs"><div><b>Room 204</b>Calendar</div><div><b>Seminar Hall B</b>Location</div></div></div><div class="note"><b>ContradictionBanner</b> · both sides, user picks</div></div>
    <div style="flex:1"><div class="ask" style="flex:none">${ic('search', 18)}<span class="ph">Ask about your days…</span><span class="mic">${ic('mic', 18)}</span></div><div style="margin-top:12px" class="row gap8"><button type="button" class="btn">Primary</button><button type="button" class="btn sec2">Secondary</button><button type="button" class="btn ghostb">Ghost</button></div><div class="note"><b>AskBar</b> · inverted ink pill, always bottom</div></div>
  </div>
  <h3>Depth without blur</h3>
  <div class="note" style="max-width:820px;font-size:12.5px">1 · Stacked paper sheets behind the "now" card. 2 · Stamps carry a two-layer drop shadow and a small rotation, and overlap each other. 3 · Dotted paper grid behind collages and graphs. 4 · Inverted ink surfaces (Ask bar, sync card) sit "above" the page. 5 · Bottom fade under the dock, solid colours only.</div>
  </section>`;
}

export const FRAMES = [
  ['Onboarding', 'Onboarding', () => onboarding('light')],
  ['Main', 'Home · Today', () => homeToday('light')],
  ['HomeScrolled', 'Home · Scrolled to yesterday', () => homeYesterday('light')],
  ['Month', 'Month · Stamp calendar', () => month('light')],
  ['Event', 'Event · College presentation', () => eventScreen('light')],
  ['Why', 'Why? drawer', () => whyDrawer('light')],
  ['SpecialEvent', 'Special event · Trip', () => special('light')],
  ['SpecialRoute', 'Special event · Route and days', () => specialDays('light')],
  ['Ask', 'Ask · Answer', () => ask('light')],
  ['Sources', 'Sources', () => sources('light')],
  ['HomeDark', 'Home · Today (dark)', () => homeToday('dark')],
  ['MonthDark', 'Month (dark)', () => month('dark')],
  ['EventDark', 'Event (dark)', () => eventScreen('dark')],
  ['Tokens', 'Tokens and components', () => board()],
];

const parts = [
  wrap('1 · Onboarding', 'One page per group of permissions. Stamps preview what the app will make.', onboarding('light')),
  wrap('2 · Home · Today', 'Opens here. Live "now" card on top, then today in reverse time. Scroll keeps going into earlier days.', homeToday('light')),
  wrap('3 · Home · scrolled', 'Same feed, further down. Day headers break the scroll. Special moments and conflicts show inline.', homeYesterday('light')),
  wrap('4 · Month', 'Grid button in the dock. Best photo per day as a stamp, dots when there are no photos, dashed when only inferred. Tap a day to jump the feed there.', month('light')),
  wrap('5 · Event', 'Evidence vs inference, conflict banner, template narrative with citations, mini graph. Full scroll height.', eventScreen('light')),
  wrap('6 · Why? drawer', 'Opens from any inferred item or citation.', whyDrawer('light')),
  wrap('7 · Special event', 'Created after a trip or a photo burst ends. Collage of stamps with postmark chips.', special('light')),
  wrap('7b · Special event · scrolled', 'Route sketch from stay points (no map tiles, offline), then day by day.', specialDays('light')),
  wrap('8 · Ask', 'Shows how the question was understood, the event, the cited answer, then the optional AI summary.', ask('light')),
  wrap('9 · Sources', 'Sync, tracking, per-source toggles, places, AI model, demo mode, privacy proof.', sources('light')),
  wrap('Dark · Home', 'Follows the system theme. Stamps keep their cream paper.', homeToday('dark')),
  wrap('Dark · Month', '', month('dark')),
  wrap('Dark · Event', '', eventScreen('dark')),
  wrap('Tokens & components', 'Map to LcColors, LcType, LcShapes and the GUIDE §12.1 components.', board()),
];

const html = `<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>LifeCache Screens</title>
<link rel="preconnect" href="https://fonts.googleapis.com"><link href="https://fonts.googleapis.com/css2?family=Instrument+Serif:ital@0;1&family=Inter:wght@400;500;600;700&family=JetBrains+Mono:wght@400;500;600&display=swap" rel="stylesheet">
<style>${css}</style></head><body>${parts.join('\n')}</body></html>`;

if (process.argv[1] && fileURLToPath(import.meta.url) === path.resolve(process.argv[1])) {
const out = path.join(here, 'lifecache-screens.html');
fs.writeFileSync(out, html);
console.log('wrote', out, (html.length / 1024).toFixed(0) + ' KB');

// Optional preview copy: open with #3 to show only the 3rd frame (used for screenshots).
if (process.argv[2]) {
  const solo = `<script>const n=+location.hash.slice(1);if(n){document.querySelectorAll('.wrap').forEach((w,i)=>{if(i!==n-1)w.remove()});document.body.style.padding='20px';document.querySelectorAll('.wrap-label').forEach(l=>l.remove())}</script>`;
  fs.writeFileSync(process.argv[2], html.replace('</body>', solo + '</body>'));
}
}
