// Builds the widget design boards: node docs/design/widget/build.mjs
// Three options x three sizes (4x2, 2x2, 4x4) x six states. Widget text is Roboto because Glance can't use Manrope.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
const here = path.dirname(fileURLToPath(import.meta.url));
const v2 = ['Home2', 'Main'].map(f => fs.readFileSync(path.join(here, '../v2', f + '.dc.html'), 'utf8')).join('\n');
const arts = [...new Set(v2.match(/<svg aria-hidden="true" width="100%"[\s\S]*?<\/svg>/g))];
const art = c => arts.find(a => a.includes(`width="84" height="100" fill="${c}"`)) ?? (() => { throw c; })();
const P = { campus: art('#A9D2EC'), coffee: art('#C79A6B'), shelf: art('#8A623F'), food: art('#2F5D62'), slides: art('#2B3040'), window: art('#EADFCB'), sunset: art('#F6B26B'), night: art('#1D2547') };

const ms = (n, s = 20, x = '') => `<span class="ms" aria-hidden="true" style="font-size:${s}px;${x}">${n}</span>`;
const hiddenPic = `<div style="width:100%;height:100%;background:#CFE3D6;color:#0B4F44;display:flex;align-items:center;justify-content:center">${ms('lock', 22)}</div>`;
const stamp = (pic, w, h, pos, rot = 0, pad = 5) => `<div class="stamp" style="position:absolute;${pos};width:${Math.round(w / 8) * 8}px;height:${Math.round(h / 8) * 8}px;padding:${pad}px;transform:rotate(${rot}deg)"><div style="width:100%;height:100%;overflow:hidden">${pic}</div></div>`;

const today = [['12:40', 'Lunch at the canteen', P.food], ['10:00', 'College presentation', P.slides], ['09:15', 'Coffee on campus', P.coffee], ['08:50', 'Arrived on campus', P.campus]];
const mon = [['21:05', 'Walk by the lake', P.night], ['18:20', 'Sunset on the roof', P.sunset], ['16:30', 'At the library', P.shelf], ['13:10', 'Lunch at home', P.food]];
const S = {
  now: { name: 'Now', when: 'Tracking is on and fresh', pill: 'Now', live: 1, title: 'At the library', sub: 'Since 14:05', pic: P.shelf, m: today, sky: 'day' },
  night: { name: 'Now, dark mode', when: 'Evening and night', pill: 'Now', live: 1, title: 'At home', sub: 'Since 20:10', pic: P.window, m: [['17:40', 'Sunset on the roof', P.sunset], ['14:05', 'At the library', P.shelf], today[0]], sky: 'night', dark: 1 },
  latest: { name: 'Latest', when: 'Tracking is off, or the last location is old', pill: 'Latest', title: 'Lunch at the canteen', sub: '12:40 to 13:20', pic: P.food, m: today.slice(1), sky: 'day' },
  old: { name: 'Not updated today', when: 'The phone stopped the app in the background', pill: 'Yesterday', title: 'Walk by the lake', sub: 'Tap to catch up', icon: 'sync', pic: P.night, m: mon.slice(1), sky: 'morning' },
  empty: { name: 'Nothing yet', when: 'New install, no access given', pill: 'Welcome', title: 'Start your first day', sub: 'Tap to allow access', sky: 'morning', m: [] },
  hidden: { name: 'Hidden', when: 'Privacy is on in the app', pill: 'Private', icon: 'lock', title: 'Your day is hidden', sub: 'Tap to open', pic: hiddenPic, hide: 1, m: [['', '', hiddenPic], ['', '', hiddenPic], ['', '', hiddenPic]], sky: 'day' },
};
const pill = s => `<span style="display:inline-flex;align-items:center;gap:5px;height:24px;border-radius:12px;padding:0 10px;background:${s.live ? '#A9F0D1' : '#FFFFFF'};color:#06382F;font-size:12px;font-weight:700;white-space:nowrap">${s.live ? '<span style="width:7px;height:7px;border-radius:4px;background:#06382F"></span>' : s.icon ? ms(s.icon, 14) : ''}${s.pill}</span>`;
const words = (s, size, c, sc, w) => `<div style="max-width:${w}px;color:${c}"><div style="font-size:${size}px;line-height:${Math.round(size * 1.16)}px;font-weight:700;letter-spacing:-.2px">${s.title}</div><div style="font-size:13px;line-height:18px;font-weight:500;color:${sc};margin-top:2px">${s.sub}</div></div>`;
const askBtn = pos => `<a href="#" aria-label="Ask" style="position:absolute;${pos};width:48px;height:48px;border-radius:24px;background:#2B4FD8;color:#fff;display:flex;align-items:center;justify-content:center">${ms('forum', 22)}</a>`;
const cta = (pos, txt = 'Allow access') => `<a href="#" style="position:absolute;${pos};height:48px;border-radius:24px;background:#2B4FD8;color:#fff;display:flex;align-items:center;justify-content:center;gap:8px;font-size:15px;font-weight:700">${txt}</a>`;
const bars = (c, w) => `<span style="display:block;height:10px;width:${w}px;border-radius:5px;background:${c}"></span>`;
const box = (w, h, bg, inner, r = 26) => `<div style="position:relative;flex:none;width:${w}px;height:${h}px;border-radius:${r}px;overflow:hidden;background:${bg}">${inner}</div>`;

// ---------- A: Sky ----------
const SKY = {
  morning: { g: ['#FFC9A3', '#FFE6C4', '#DCEBDD'], far: '#B9D3AE', near: '#6FAA8C', hill: '#0B4F44', sun: '#FF9F5A' },
  day: { g: ['#8CCBEA', '#CBE7EF', '#FCEBC9'], far: '#A5D0B4', near: '#4E9A82', hill: '#0B4F44', sun: '#FFDC7A' },
  night: { g: ['#0E1633', '#1D2850', '#34417A'], far: '#2F3B70', near: '#202B56', hill: '#0A302D', sun: '#F5E9BD' },
};
let uid = 0;
function scene(k, w, h, hy) { // hy: y of the front hill
  const c = SKY[k], id = 'g' + uid++, x = w / 352, sx = w < 200 ? 106 : 138;
  const hill = (y, a, b, f) => `<path d="M0 ${y} Q${w * .25} ${y - a} ${w * .5} ${y - 4} T${w} ${y - b} V${h} H0Z" fill="${f}"></path>`;
  return `<svg aria-hidden="true" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}" style="position:absolute;left:0;top:0;display:block"><defs><linearGradient id="${id}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${c.g[0]}"></stop><stop offset=".45" stop-color="${c.g[1]}"></stop><stop offset=".7" stop-color="${c.g[2]}"></stop></linearGradient></defs><rect width="${w}" height="${h}" fill="url(#${id})"></rect>`
    + (k === 'night' ? [[30, 60], [112, 22], [180, 44], [210, 14], [290, 30], [330, 12]].map(([a, b]) => `<circle cx="${a * x}" cy="${b}" r="1.3" fill="#fff"></circle>`).join('') : `<g transform="translate(${w < 200 ? 20 : 160} 46) scale(.55)" fill="#fff" fill-opacity=".85"><rect y="16" width="84" height="22" rx="11"></rect><circle cx="30" cy="18" r="16"></circle><circle cx="52" cy="20" r="12"></circle></g>`)
    + `<circle cx="${sx}" cy="${hy - 38}" r="${k === 'night' ? 13 : 18}" fill="${c.sun}"></circle>` + hill(hy - 20, 18, 4, c.far) + hill(hy - 8, 12, 18, c.near) + hill(hy + 4, -8, 6, c.hill) + `</svg>`;
}
const sunk = '#B9DDD4';
const A = {
  M: s => box(352, 168, '#0B4F44', scene(s.sky, 352, 168, 84) + `<div style="position:absolute;left:16px;top:14px">${pill(s)}</div>`
    + (s.pic ? (s.m[0] ? stamp(s.m[0][2], 60, 72, 'right:88px;top:24px', -9) : '') + stamp(s.pic, 68, 82, 'right:30px;top:14px', 6) : '')
    + `<div style="position:absolute;left:18px;bottom:16px">${words(s, 22, '#fff', sunk, 250)}</div>` + (s.pic ? askBtn('right:14px;bottom:12px') : `<span style="position:absolute;right:14px;bottom:12px;width:48px;height:48px;border-radius:24px;background:#A9F0D1;color:#06382F;display:flex;align-items:center;justify-content:center">${ms('arrow_forward', 22)}</span>`)),
  S: s => box(168, 168, '#0B4F44', scene(s.sky, 168, 168, 76) + `<div style="position:absolute;left:12px;top:12px">${pill(s)}</div>` + (s.pic ? stamp(s.pic, 52, 62, 'right:12px;top:30px', 7) : '') + `<div style="position:absolute;left:14px;bottom:12px">${words(s, 18, '#fff', sunk, 142)}</div>`),
  L: s => {
    const d = s.dark, bg = d ? '#17191E' : '#fff', t = d ? '#ECEDEF' : '#16181D', mu = d ? '#A0A5B0' : '#5E636E', g = d ? '#45C7B1' : '#0A7564';
    const rows = s.m.slice(0, 3).map(([a, b, p], i, l) => `<div style="position:relative;display:flex;align-items:center;gap:12px;height:40px;padding:0 18px">${i < l.length - 1 ? `<span style="position:absolute;left:72px;top:20px;height:40px;width:2px;background:${d ? '#2A4A45' : '#BFD9D3'}"></span>` : ''}<span class="tnum" style="width:38px;font-size:13px;font-weight:500;color:${mu}">${s.hide ? bars(d ? '#2A2D35' : '#E4E4DF', 30) : a}</span><span style="position:relative;width:10px;height:10px;border-radius:5px;background:${g}"></span><span style="flex:1;font-size:15px;font-weight:500;color:${t};white-space:nowrap">${s.hide ? bars(d ? '#2A2D35' : '#E4E4DF', [150, 120, 170][i]) : b}</span></div>`).join('');
    return box(352, 352, bg, `<div style="position:absolute;left:0;top:0;width:352px;height:168px;overflow:hidden">${scene(s.sky, 352, 168, 66)}<div style="position:absolute;left:16px;top:14px">${pill(s)}</div>${s.pic ? (s.m[0] ? stamp(s.m[0][2], 64, 76, 'right:92px;top:40px', -9) : '') + stamp(s.pic, 80, 96, 'right:24px;top:40px', 6) : ''}<div style="position:absolute;left:18px;bottom:16px">${words(s, 22, '#fff', sunk, s.pic ? 168 : 310)}</div></div>`
      + (s.m.length ? `<div style="position:absolute;left:0;right:0;top:174px">${rows}</div><a href="#" style="position:absolute;left:14px;right:14px;bottom:10px;height:44px;border-radius:22px;background:${d ? '#22252C' : '#F0F0EC'};color:${mu};display:flex;align-items:center;gap:10px;padding:0 16px;font-size:15px;font-weight:500;box-sizing:border-box">${ms('forum', 20, `color:${d ? '#8AA2FF' : '#2B4FD8'}`)}Ask about your days</a>`
        : `<div style="position:absolute;left:20px;right:20px;top:192px;font-size:16px;line-height:23px;color:${mu}">Places, photos and plans appear here as your day happens. Nothing leaves your phone.</div>` + cta('left:14px;right:14px;bottom:14px')));
  },
};

// ---------- B: Stamp sheet (the widget has no card: it is a sheet of stamps on the wallpaper) ----------
const cell = (w, h, inner) => `<div class="stamp" style="width:${w}px;height:${h}px;padding:5px;flex:none"><div style="position:relative;width:100%;height:100%;overflow:hidden">${inner}</div></div>`;
const heroB = (s, w, h, size) => cell(w, h, (s.pic && !s.hide ? `<div style="position:absolute;inset:0">${s.pic}</div><div style="position:absolute;inset:0;background:linear-gradient(rgba(6,20,18,0) 25%,rgba(6,20,18,.85) 72%)"></div>` : `<div style="position:absolute;inset:0;background:#0B4F44"></div><div style="position:absolute;right:-14px;top:-10px;color:#1C6A5D">${ms(s.hide ? 'lock' : 'photo_camera', w > 200 ? 130 : 84)}</div>`)
  + `<div style="position:absolute;left:9px;top:9px">${pill(s)}</div><div style="position:absolute;left:11px;bottom:9px">${words(s, size, '#fff', '#E3EDEA', w - 38)}</div>`);
const PAPER = ['#F2C777', '#BFDCCB', '#F0B9A2'], PAPERD = ['#4A3A1C', '#1C433B', '#4F2E25'];
const small = (s, i, w, h) => {
  const m = s.m[i];
  if (!m) return cell(w, h, `<div style="width:100%;height:100%;box-sizing:border-box;padding:0 14px;background:${PAPER[1]};color:#16181D;display:flex;align-items:center;font-size:14px;line-height:19px;font-weight:500">${w > 200 ? 'Places, photos and plans become stamps here. Nothing leaves your phone.' : 'Nothing leaves your phone'}</div>`);
  if (s.hide) return cell(w, h, `<div style="width:100%;height:100%;background:${PAPER[i]};color:#16181D;display:flex;align-items:center;justify-content:center">${ms('lock', 22)}</div>`);
  return cell(w, h, `<div style="width:100%;height:100%;background:${(s.dark ? PAPERD : PAPER)[i]};color:${s.dark ? '#fff' : '#16181D'};display:flex"><div style="width:50px;flex:none;overflow:hidden">${m[2]}</div><div style="flex:1;min-width:0;padding:0 4px 0 9px;display:flex;flex-direction:column;justify-content:center"><div class="tnum" style="font-size:12px;line-height:16px;font-weight:500">${m[0]}</div><div style="font-size:14px;line-height:17px;font-weight:700">${m[1]}</div></div></div>`);
};
const ask = (s, w, h) => cell(w, h, `<a href="#" style="width:100%;height:100%;background:#2B4FD8;color:#fff;display:flex;align-items:center;justify-content:center;gap:8px;font-size:15px;font-weight:700">${s.m.length ? ms('forum', 20) + 'Ask' : 'Allow access'}</a>`);
const sheet = (w, h, inner) => `<div style="flex:none;width:${w}px;height:${h}px;display:flex;flex-wrap:wrap;align-content:flex-start">${inner}</div>`;
const B = {
  M: s => sheet(352, 168, heroB(s, 176, 168, 18) + `<div style="width:176px">${small(s, 0, 176, 88)}${ask(s, 176, 80)}</div>`),
  S: s => sheet(168, 168, heroB(s, 168, 168, 18)),
  L: s => sheet(352, 352, heroB(s, 352, 184, 24) + (!s.m.length ? small(s, 0, 352, 88) + ask(s, 352, 80) : small(s, 0, 176, 88) + small(s, 1, 176, 88) + small(s, 2, 176, 80) + ask(s, 176, 80))),
};

// ---------- C: Trail ----------
const pal = s => s.dark ? { bg: '#14201F', blob: '#1C302C', river: '#1D3440', line: '#45C7B1', t: '#ECEDEF', mu: '#A9B8B4', card: '#0B4F44' } : { bg: '#F4F0E3', blob: '#E4ECD3', river: '#CDE2EA', line: '#0A7564', t: '#16181D', mu: '#544E3C', card: '#0B4F44' };
const map = (s, w, h, d, extra = '') => { const p = pal(s); return `<svg aria-hidden="true" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}" fill="none" stroke-linecap="round" style="position:absolute;left:0;top:0"><circle cx="${w * .12}" cy="${h * .9}" r="62" fill="${p.blob}"></circle><circle cx="${w * .85}" cy="${h * .12}" r="70" fill="${p.blob}"></circle><path d="M${w * .45} -20 C${w * .3} ${h * .4} ${w * .8} ${h * .5} ${w * .6} ${h + 20}" stroke="${p.river}" stroke-width="22"></path><path d="${d}" stroke="${p.bg}" stroke-width="12"></path><path d="${d}" stroke="${p.line}" stroke-width="4.5" ${s.m.length ? '' : 'stroke-dasharray="1 11"'}></path>${extra}</svg>`; };
const pin = (x, y, s) => `<circle cx="${x}" cy="${y}" r="13" fill="${pal(s).line}" fill-opacity=".25"></circle><circle cx="${x}" cy="${y}" r="7" fill="${pal(s).line}"></circle>`;
const tpill = s => `<span style="display:inline-flex;align-items:center;gap:5px;font-size:13px;line-height:18px;font-weight:700;color:${pal(s).line}">${s.live ? `<span style="width:8px;height:8px;border-radius:4px;background:${pal(s).line}"></span>` : s.icon ? ms(s.icon, 15) : ''}${s.pill}</span>`;
const C = {
  M: s => { const p = pal(s); return box(352, 168, p.bg, map(s, 352, 168, 'M-10 62 C30 10 60 30 88 52 S150 84 184 52 S246 24 300 54', s.pic ? '' : pin(300, 54, s))
    + (s.m[1] ? stamp(s.m[1][2], 50, 60, 'left:52px;top:18px', -6) : '') + (s.m[0] ? stamp(s.m[0][2], 50, 60, 'left:154px;top:24px', 5) : '') + (s.pic ? stamp(s.pic, 70, 84, 'left:262px;top:12px', -4) : '')
    + `<div style="position:absolute;left:18px;bottom:14px">${tpill(s)}${words(s, 20, p.t, p.mu, 250)}</div>` + (s.pic ? askBtn('right:14px;bottom:12px') : `<span style="position:absolute;right:14px;bottom:12px;width:48px;height:48px;border-radius:24px;background:#0B4F44;color:#fff;display:flex;align-items:center;justify-content:center">${ms('arrow_forward', 22)}</span>`)); },
  S: s => { const p = pal(s); return box(168, 168, p.bg, map(s, 168, 168, 'M-10 30 C40 10 40 80 76 70 S110 40 122 44', s.pic ? '' : pin(122, 44, s)) + (s.pic ? stamp(s.pic, 60, 72, 'right:16px;top:12px', 5) : '')
    + `<div style="position:absolute;left:14px;bottom:12px">${tpill(s)}${words(s, 17, p.t, p.mu, 144)}</div>`); },
  L: s => { const p = pal(s); const n = s.m.slice(0, 3).reverse();
    const ys = [12, 88, 164];
    const items = n.map(([a, b, pic], i) => { const left = i % 2 === 0; return stamp(pic, 56, 68, `${left ? 'left:40px' : 'right:40px'};top:${ys[i]}px`, left ? -6 : 6) + `<div style="position:absolute;${left ? 'left:116px;text-align:left' : 'right:116px;text-align:right'};top:${ys[i] + 15}px;width:180px">${s.hide ? `<span style="display:flex;flex-direction:column;gap:6px;align-items:${left ? 'flex-start' : 'flex-end'};padding-top:6px">${bars('#D9D2BC', 40)}${bars('#D9D2BC', 120)}</span>` : `<div class="tnum" style="font-size:13px;line-height:18px;font-weight:500;color:${p.mu}">${a}</div><div style="font-size:15px;line-height:20px;font-weight:700;color:${p.t}">${b}</div>`}</div>`; }).join('');
    const d = !n.length ? 'M30 -10 C40 10 60 20 68 46 C84 100 272 70 284 122' : 'M30 -10 C40 10 60 20 68 46 C84 100 272 70 284 122 C290 170 70 150 68 198 C68 240 120 240 150 262';
    return box(352, 352, p.bg, map(s, 352, 352, d, n.length ? '' : pin(284, 122, s)) + (n.length ? items : `<div style="position:absolute;left:24px;top:172px;width:300px;font-size:16px;line-height:23px;color:${p.mu}">Your trail grows as the day happens. Nothing leaves your phone.</div>`)
      + `<div style="position:absolute;left:10px;right:10px;bottom:10px;height:96px;border-radius:20px;background:${p.card}"><div style="position:absolute;left:16px;top:0;bottom:0;display:flex;flex-direction:column;justify-content:center"><span style="font-size:13px;line-height:18px;font-weight:700;color:#A9F0D1">${s.pill}</span>${words(s, 20, '#fff', sunk, s.pic ? 165 : 250)}</div>${s.pic ? stamp(s.pic, 58, 70, 'right:78px;top:12px', 6) + askBtn('right:14px;top:24px') : `<span style="position:absolute;right:14px;top:24px;width:48px;height:48px;border-radius:24px;background:#A9F0D1;color:#06382F;display:flex;align-items:center;justify-content:center">${ms('arrow_forward', 22)}</span>`}</div>`); },
};

// ---------- boards ----------
const W = 824, ROW = 352, GAP = 56, PAD = 48, H = PAD * 2 + 6 * ROW + 5 * GAP;
const wall = { A: '#C9CEDA', B: '#A9B7B0', C: '#BFC9CF' };
function board(title, k, set) {
  const rows = Object.values(S).map(s => `<section style="display:flex;gap:24px;height:${ROW}px"><div style="width:352px;flex:none;display:flex;flex-direction:column;gap:16px">${set.M(s)}<div style="display:flex;gap:16px">${set.S(s)}<div style="width:168px;display:flex;flex-direction:column;justify-content:flex-end;gap:4px;color:#16181D"><h2 style="margin:0;font-size:20px;line-height:25px;font-weight:700">${s.name}</h2><p style="margin:0;font-size:14px;line-height:20px;color:#2B2F38">${s.when}</p></div></div></div>${set.L(s)}</section>`).join('\n');
  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>${title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link href="https://fonts.googleapis.com/css2?family=Roboto:wght@400;500;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@20..48,300..600,0..1,0&amp;display=block" rel="stylesheet">
<style>
body{margin:0}
.ms{font-family:'Material Symbols Rounded';font-weight:400;font-style:normal;line-height:1;display:inline-block;white-space:nowrap;font-feature-settings:'liga'}
.stamp{background:radial-gradient(circle,transparent 2.2px,#EBD9A9 2.7px) -4px -4px/8px 8px;box-sizing:border-box;filter:drop-shadow(0 1px 1px rgba(20,22,28,.2)) drop-shadow(0 3px 5px rgba(20,22,28,.14))}
.tnum{font-variant-numeric:tabular-nums}
a{color:inherit;text-decoration:none}
</style>
</helmet>
<div style="width:${W}px;height:${H}px;box-sizing:border-box;padding:${PAD}px;background:${wall[k]};font-family:Roboto,system-ui,sans-serif;display:flex;flex-direction:column;gap:${GAP}px">
${rows}
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{"$preview":{"width":${W},"height":${H}}}'>
class Component extends DCLogic {
  renderVals() { return {}; }
}
</script>
</body>
</html>
`;
}
const defs = [['Main', 'A: Sky', 'A', A], ['StampSheet', 'B: Stamp sheet', 'B', B], ['Trail', 'C: Trail', 'C', C]];
const boards = {};
defs.forEach(([f, t, k, set], i) => { fs.writeFileSync(path.join(here, 'project', f + '.dc.html'), board('Widget ' + t, k, set)); boards[f + '.dc.html'] = { x: i * (W + 80), y: 0, w: W, h: H, title: t }; });
fs.writeFileSync(path.join(here, 'project/canvas.json'), JSON.stringify({ v: 3, createdOnFiles: { v: 1, at: '2026-12-08T13:30:00Z' }, title: 'LifeCache Widgets', launch: { view: 'canvas' }, pages: [], boards, order: Object.keys(boards), notes: { t1: { kind: 'title1', x: 0, y: -260, text: 'LifeCache widget: three options, every size and state', maxW: 3 * W + 160 } }, designSystems: [] }, null, 1));
console.log(W, H);
