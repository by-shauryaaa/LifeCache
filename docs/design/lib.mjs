// Shared building blocks for the LifeCache screen designs.
// Everything renders to static HTML/SVG so it can be imported into Figma.

let uid = 0;
const n1 = (v) => Math.round(v * 10) / 10;

// ---------- icons (24px grid, stroke) ----------
const ICONS = {
  grid: 'M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z',
  calendar: 'M4 6h16v14H4zM4 10h16M8 3v4M16 3v4',
  sliders: 'M4 7h9M17 7h3M4 17h3M11 17h9M15 5v4M9 15v4',
  mic: 'M12 3a3 3 0 0 1 3 3v6a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM6 11a6 6 0 0 0 12 0M12 17v4',
  search: 'M11 4a7 7 0 1 1 0 14 7 7 0 0 1 0-14zM20 20l-4-4',
  back: 'M15 5l-7 7 7 7',
  share: 'M12 4v11M8 8l4-4 4 4M5 13v6h14v-6',
  more: 'M5 12h.01M12 12h.01M19 12h.01',
  pin: 'M12 21s-6-6.2-6-11a6 6 0 0 1 12 0c0 4.8-6 11-6 11zM12 8a2 2 0 1 1 0 4 2 2 0 0 1 0-4z',
  image: 'M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4M15 9h.01',
  app: 'M7 3h10v18H7zM11 18h2',
  spark: 'M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z',
  check: 'M5 12l5 5 9-10',
  alert: 'M12 4l9 16H3zM12 10v4M12 17h.01',
  chev: 'M9 6l6 6-6 6',
  chevdown: 'M6 9l6 6 6-6',
  plus: 'M12 5v14M5 12h14',
  sync: 'M20 11a8 8 0 0 0-14-5L4 8M4 13a8 8 0 0 0 14 5l2-2M4 4v4h4M20 20v-4h-4',
  shield: 'M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z',
  route: 'M6 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM18 9a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM8 17h7a3 3 0 0 0 0-6H9a3 3 0 0 1 0-6h7',
  clock: 'M12 3a9 9 0 1 1 0 18 9 9 0 0 1 0-18zM12 7v5l3 2',
  x: 'M6 6l12 12M18 6L6 18',
  wave: 'M3 12h2M7 8v8M11 5v14M15 9v6M19 11v2',
  layers: 'M12 3l9 5-9 5-9-5zM3 13l9 5 9-5',
  chat: 'M4 5h16v11H9l-5 4z',
  doc: 'M7 3h7l4 4v14H7zM14 3v4h4',
  phone: 'M8 3h8v18H8z',
  home: 'M4 11l8-7 8 7v9H4zM10 20v-6h4v6',
  cpu: 'M7 7h10v10H7zM10 3v4M14 3v4M10 17v4M14 17v4M3 10h4M3 14h4M17 10h4M17 14h4',
  bell: 'M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4',
  flask: 'M9 3h6M10 3v6L5 19h14L14 9V3',
  eye: 'M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12zM12 9a3 3 0 1 1 0 6 3 3 0 0 1 0-6z',
  arrowr: 'M5 12h14M13 6l6 6-6 6',
  moon: 'M20 14A8 8 0 0 1 10 4a8 8 0 1 0 10 10z',
  link: 'M10 14a4 4 0 0 0 6 0l3-3a4 4 0 0 0-6-6l-1 1M14 10a4 4 0 0 0-6 0l-3 3a4 4 0 0 0 6 6l1-1',
};
export function ic(name, size = 18, sw = 1.8, extra = '') {
  const dotty = name === 'more' ? 3.2 : sw;
  return `<svg class="ic" data-i="${name}" aria-hidden="true" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${dotty}" stroke-linecap="round" stroke-linejoin="round" ${extra}><path d="${ICONS[name]}"/></svg>`;
}

// ---------- perforated stamp ----------
function perfPath(w, h, r, gap) {
  const seg = (len) => {
    const n = Math.max(2, Math.round(len / gap));
    const step = len / n;
    return Array.from({ length: n - 1 }, (_, i) => step * (i + 1));
  };
  let d = 'M0 0';
  for (const x of seg(w)) d += ` L${n1(x - r)} 0 A${r} ${r} 0 0 0 ${n1(x + r)} 0`;
  d += ` L${w} 0`;
  for (const y of seg(h)) d += ` L${w} ${n1(y - r)} A${r} ${r} 0 0 0 ${w} ${n1(y + r)}`;
  d += ` L${w} ${h}`;
  for (const x of seg(w).reverse()) d += ` L${n1(x + r)} ${h} A${r} ${r} 0 0 0 ${n1(x - r)} ${h}`;
  d += ` L0 ${h}`;
  for (const y of seg(h).reverse()) d += ` L0 ${n1(y + r)} A${r} ${r} 0 0 0 0 ${n1(y - r)}`;
  return d + ' Z';
}

// Scenes are drawn in a 100x100 box and cropped to the stamp window.
function scene(name, u) {
  const lg = (id, a, b, vertical = true) =>
    `<linearGradient id="${id}${u}" x1="0" y1="0" x2="${vertical ? 0 : 1}" y2="${vertical ? 1 : 0}"><stop offset="0" stop-color="${a}"/><stop offset="1" stop-color="${b}"/></linearGradient>`;
  switch (name) {
    case 'campus':
      return `<defs>${lg('s', '#A9CBEB', '#F3E5CF')}</defs><rect width="100" height="100" fill="url(#s${u})"/>
      <circle cx="80" cy="20" r="8" fill="#FFF4D6"/>
      <polygon points="12,44 50,24 88,44" fill="#A8714E"/><rect x="16" y="44" width="68" height="42" fill="#CFA27A"/>
      ${[24, 36, 48, 60, 72].map((x) => `<rect x="${x}" y="50" width="5" height="30" fill="#F4E4CC"/>`).join('')}
      <rect x="44" y="68" width="12" height="18" fill="#7E5236"/>
      <rect x="0" y="84" width="100" height="16" fill="#8FB07A"/>
      <circle cx="6" cy="76" r="11" fill="#6E9A5E"/><circle cx="95" cy="74" r="12" fill="#5E8C50"/>`;
    case 'slides':
      return `<rect width="100" height="100" fill="#24232C"/>
      <polygon points="50,100 18,58 82,58" fill="#FFFFFF" opacity=".05"/>
      <rect x="12" y="12" width="76" height="46" rx="1" fill="#F4F1EA"/>
      <rect x="18" y="18" width="36" height="5" fill="#E0614A"/><rect x="18" y="26" width="24" height="2.5" fill="#B9B3A8"/>
      <rect x="20" y="40" width="7" height="12" fill="#3D6FD1"/><rect x="30" y="34" width="7" height="18" fill="#3D6FD1"/><rect x="40" y="44" width="7" height="8" fill="#9DB7EC"/>
      <rect x="56" y="34" width="26" height="2.5" fill="#CFC9BE"/><rect x="56" y="40" width="22" height="2.5" fill="#CFC9BE"/><rect x="56" y="46" width="24" height="2.5" fill="#CFC9BE"/>
      ${[14, 34, 54, 74, 94].map((x, i) => `<circle cx="${x}" cy="${88 + (i % 2) * 3}" r="9" fill="#3A3946"/>`).join('')}`;
    case 'coffee':
      return `<rect width="100" height="100" fill="#D6BC9E"/>
      ${[18, 40, 62, 84].map((y) => `<path d="M0 ${y} C30 ${y - 3} 70 ${y + 3} 100 ${y}" stroke="#C7A985" stroke-width="1.2" fill="none"/>`).join('')}
      <circle cx="50" cy="52" r="32" fill="#FFFDF8"/><circle cx="50" cy="52" r="22" fill="#EFE7DB"/>
      <circle cx="50" cy="52" r="17" fill="#7A4A2B"/>
      <path d="M50 60 C40 52 42 44 47 45 C49 45.5 50 47 50 48 C50 47 51 45.5 53 45 C58 44 60 52 50 60Z" fill="#E8CBA8"/>
      <rect x="78" y="48" width="18" height="6" rx="3" fill="#FFFDF8"/>`;
    case 'breakfast':
      return `<rect width="100" height="100" fill="#F2D49A"/>
      <rect x="0" y="0" width="100" height="100" fill="#E9C27C" opacity=".25"/>
      <circle cx="46" cy="52" r="36" fill="#FFFDF8"/><circle cx="46" cy="52" r="30" fill="#F6F1E8"/>
      <path d="M30 46 C28 34 46 30 52 38 C62 34 66 50 58 56 C56 66 38 66 36 58 C28 58 26 50 30 46Z" fill="#FFFFFF"/>
      <circle cx="46" cy="48" r="8" fill="#F6B735"/>
      <rect x="62" y="56" width="22" height="20" rx="5" fill="#D99A55" transform="rotate(12 73 66)"/>
      <rect x="65" y="59" width="16" height="14" rx="3" fill="#EFC27F" transform="rotate(12 73 66)"/>`;
    case 'mountains':
      return `<defs>${lg('m', '#FBD7A4', '#EE987A')}</defs><rect width="100" height="100" fill="url(#m${u})"/>
      <circle cx="66" cy="34" r="11" fill="#FFF1D6"/>
      <polygon points="-5,72 22,38 40,58 58,30 84,62 105,44 105,100 -5,100" fill="#9C8DB5"/>
      <polygon points="-5,82 18,60 38,76 60,52 82,74 105,62 105,100 -5,100" fill="#5A5F8C"/>
      <path d="M30 100 C40 88 56 86 62 76 C66 70 74 70 80 66" stroke="#C9D9F0" stroke-width="5" fill="none" opacity=".75"/>
      <polygon points="-5,92 30,84 60,92 105,86 105,100 -5,100" fill="#3E4470"/>`;
    case 'river':
      return `<defs>${lg('r', '#CDE6E9', '#F4EBD8')}</defs><rect width="100" height="100" fill="url(#r${u})"/>
      <polygon points="-5,62 20,40 44,56 70,34 105,52 105,100 -5,100" fill="#7FA36B"/>
      <polygon points="-5,74 26,58 50,70 80,56 105,66 105,100 -5,100" fill="#5B8752"/>
      <path d="M-5 84 C20 76 40 90 60 80 C78 72 90 82 105 76 L105 100 L-5 100Z" fill="#6FA9C7"/>
      <rect x="22" y="46" width="3" height="30" fill="#E7E1D3"/><rect x="74" y="44" width="3" height="32" fill="#E7E1D3"/>
      <path d="M23.5 47 Q50 72 75.5 45" stroke="#E7E1D3" stroke-width="1.4" fill="none"/>
      <rect x="10" y="68" width="80" height="2.4" fill="#C9472F"/>
      ${[30, 38, 46, 54, 62, 70].map((x) => `<line x1="${x}" y1="${55 + Math.abs(50 - x) * 0.25}" x2="${x}" y2="68" stroke="#E7E1D3" stroke-width=".7"/>`).join('')}`;
    case 'ghat':
      return `<defs>${lg('g', '#2D2A4A', '#D2795A')}</defs><rect width="100" height="100" fill="url(#g${u})"/>
      <rect x="0" y="64" width="100" height="36" fill="#3A2E3A"/>
      ${[64, 72, 80, 88].map((y, i) => `<rect x="0" y="${y}" width="100" height="2" fill="#5A4652" opacity="${0.8 - i * 0.15}"/>`).join('')}
      <path d="M0 56 C30 52 70 60 100 54 L100 64 L0 64Z" fill="#4C5A86"/>
      ${[[20, 58], [34, 60], [50, 57], [64, 61], [80, 58], [42, 62], [72, 63]].map(([x, y]) => `<circle cx="${x}" cy="${y}" r="5" fill="#FFC857" opacity=".25"/><circle cx="${x}" cy="${y}" r="1.8" fill="#FFD98A"/>`).join('')}
      <rect x="44" y="28" width="12" height="36" fill="#2A2233"/><polygon points="42,28 50,16 58,28" fill="#2A2233"/>
      <circle cx="50" cy="38" r="3" fill="#FFC857"/>`;
    case 'mela':
      return `<rect width="100" height="100" fill="#1C1B3A"/>
      <circle cx="72" cy="46" r="24" fill="none" stroke="#7E7AB8" stroke-width="1.4"/>
      ${[0, 30, 60, 90, 120, 150].map((a) => `<line x1="${72 + 24 * Math.cos((a * Math.PI) / 180)}" y1="${46 + 24 * Math.sin((a * Math.PI) / 180)}" x2="${72 - 24 * Math.cos((a * Math.PI) / 180)}" y2="${46 - 24 * Math.sin((a * Math.PI) / 180)}" stroke="#56528F" stroke-width=".8"/>`).join('')}
      <path d="M0 18 Q25 32 50 18 T100 18" stroke="#3B3A5E" stroke-width="1" fill="none"/>
      ${[6, 16, 26, 36, 46, 56, 66, 76, 86, 96].map((x, i) => `<circle cx="${x}" cy="${18 + Math.sin((x / 50) * Math.PI) * 7 + 1}" r="2.2" fill="${['#FFC857', '#FF7AA2', '#7AE1FF', '#B7F27A'][i % 4]}"/>`).join('')}
      <polygon points="4,70 22,56 40,70" fill="#E0614A"/><rect x="6" y="70" width="32" height="22" fill="#F4D7A1"/>
      <polygon points="36,74 52,62 68,74" fill="#3D6FD1"/><rect x="38" y="74" width="28" height="18" fill="#F4E9D2"/>
      <rect x="0" y="92" width="100" height="8" fill="#141329"/>`;
    case 'thali':
      return `<rect width="100" height="100" fill="#8C3B2E"/>
      <circle cx="50" cy="50" r="40" fill="#D9D2C4"/><circle cx="50" cy="50" r="36" fill="#E8E2D6"/>
      <circle cx="36" cy="34" r="9" fill="#F2B134"/><circle cx="58" cy="30" r="8" fill="#7DA45C"/><circle cx="70" cy="48" r="8" fill="#C0392B"/>
      <circle cx="62" cy="68" r="9" fill="#F4E1C1"/><circle cx="36" cy="62" r="13" fill="#E2B77A"/><circle cx="36" cy="62" r="9" fill="#D9A866" opacity=".6"/>`;
    case 'friends':
      return `<rect width="100" height="100" fill="#F7C6C0"/><circle cx="82" cy="18" r="10" fill="#FBE0A6"/>
      <rect x="10" y="56" width="26" height="50" rx="12" fill="#3D5A80"/><circle cx="23" cy="44" r="10" fill="#8A5A44"/>
      <rect x="38" y="50" width="26" height="56" rx="12" fill="#EE6C4D"/><circle cx="51" cy="38" r="10" fill="#C68B62"/>
      <rect x="66" y="58" width="26" height="48" rx="12" fill="#98C1D9"/><circle cx="79" cy="46" r="10" fill="#6E4B3A"/>`;
    case 'street':
      return `<rect width="100" height="100" fill="#CFE3EA"/>
      <rect x="4" y="30" width="20" height="60" fill="#E9B872"/><rect x="26" y="18" width="18" height="72" fill="#D96C4E"/>
      <rect x="46" y="38" width="22" height="52" fill="#F1E3C8"/><rect x="70" y="24" width="26" height="66" fill="#7C9CBF"/>
      ${[34, 46, 58, 70].map((y) => `<rect x="30" y="${y}" width="10" height="5" fill="#F7D9C8"/><rect x="74" y="${y - 4}" width="18" height="5" fill="#DDE8F3"/>`).join('')}
      <rect x="0" y="86" width="100" height="14" fill="#5E6470"/><rect x="10" y="92" width="14" height="2" fill="#F4F1EA"/><rect x="44" y="92" width="14" height="2" fill="#F4F1EA"/>`;
    case 'diya':
      return `<rect width="100" height="100" fill="#2A1A2E"/>
      <circle cx="50" cy="50" r="30" fill="none" stroke="#E0614A" stroke-width="3" stroke-dasharray="4 4" opacity=".7"/>
      <circle cx="50" cy="50" r="20" fill="none" stroke="#F2B134" stroke-width="3" opacity=".7"/>
      ${[[30, 74], [50, 80], [70, 74]].map(([x, y]) => `<circle cx="${x}" cy="${y - 8}" r="9" fill="#FFC857" opacity=".2"/><path d="M${x - 9} ${y} Q${x} ${y + 9} ${x + 9} ${y}Z" fill="#D4823A"/><ellipse cx="${x}" cy="${y - 4}" rx="2.4" ry="4.5" fill="#FFD166"/>`).join('')}`;
    case 'shot':
      return `<rect width="100" height="100" fill="#F5F5F7"/><rect width="100" height="22" fill="#2D6BDF"/>
      <rect x="8" y="9" width="40" height="4" fill="#FFFFFF" opacity=".9"/>
      <rect x="8" y="30" width="84" height="26" rx="3" fill="#FFFFFF"/><rect x="13" y="35" width="30" height="4" fill="#1B1915"/>
      <rect x="13" y="43" width="50" height="3" fill="#B6B2AA"/><rect x="66" y="34" width="20" height="16" rx="2" fill="#FFE7A3"/>
      <rect x="8" y="62" width="84" height="12" rx="3" fill="#FFFFFF"/><rect x="8" y="78" width="84" height="12" rx="3" fill="#FFFFFF"/>
      <rect x="13" y="66" width="40" height="3" fill="#CFCBC3"/><rect x="13" y="82" width="34" height="3" fill="#CFCBC3"/>`;
    case 'flowers':
      return `<rect width="100" height="100" fill="#E4EEDC"/>
      ${[[30, 40], [64, 34], [46, 66], [76, 70]].map(([x, y], i) => `<g>${[0, 72, 144, 216, 288].map((a) => `<circle cx="${x + 8 * Math.cos((a * Math.PI) / 180)}" cy="${y + 8 * Math.sin((a * Math.PI) / 180)}" r="7" fill="${['#F29CB4', '#F6B7C8', '#E77A9C', '#F7C59F'][i]}"/>`).join('')}<circle cx="${x}" cy="${y}" r="4" fill="#F6D06B"/></g>`).join('')}
      <path d="M10 96 C20 80 30 80 40 96" stroke="#6E9A5E" stroke-width="3" fill="none"/>`;
    default:
      return `<rect width="100" height="100" fill="#DDD"/>`;
  }
}

/**
 * A photo rendered as a postage stamp.
 * variant: own (camera photo, postmark) | fwd (received chat image, faded) | shot (screenshot) | ghost (inferred, no photo)
 */
export function stamp({ w = 64, h = 78, scene: sc = 'campus', rot = 0, mark = '', variant = 'own', chip = '', chipPos = 'bottom', style = '', cls = '' }) {
  const u = ++uid;
  const r = Math.max(1.8, Math.min(3.2, w / 26));
  const gap = r * 3.4;
  const m = Math.max(4, Math.round(Math.min(w, h) * 0.075));
  const iw = w - 2 * m, ih = h - 2 * m;
  const s = Math.max(iw, ih) / 100;
  const ox = m + (iw - 100 * s) / 2, oy = m + (ih - 100 * s) / 2;
  const d = perfPath(w, h, n1(r), gap);
  let body;
  if (variant === 'ghost') {
    body = `<path d="${d}" fill="none" stroke="var(--lilac-ink)" stroke-width="1.2" stroke-dasharray="3 3"/>
      <rect x="${m}" y="${m}" width="${iw}" height="${ih}" fill="var(--lilac)" opacity=".7"/>
      <g transform="translate(${w / 2 - 9} ${h / 2 - 9}) scale(.75)" color="var(--lilac-ink)">${`<path d="${ICONS.spark}" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>`}</g>`;
  } else {
    const paper = variant === 'shot' ? '#F1F0EC' : '#FFFDF8';
    body = `<defs><clipPath id="c${u}"><rect x="${m}" y="${m}" width="${iw}" height="${ih}"/></clipPath></defs>
      <path d="${d}" fill="${paper}"/>
      <g clip-path="url(#c${u})"><g transform="translate(${n1(ox)} ${n1(oy)}) scale(${n1(s * 100) / 100})" ${variant === 'fwd' ? 'opacity=".55"' : ''}>${scene(sc, u)}</g></g>`;
    if (variant === 'fwd') {
      body += `<rect x="${m}" y="${h - m - 11}" width="${iw}" height="11" fill="#FFFDF8" opacity=".85"/><text x="${w / 2}" y="${h - m - 3}" text-anchor="middle" font-family="JetBrains Mono" font-size="6.5" fill="#6B665C" letter-spacing=".5">FORWARDED</text>`;
    }
    if (variant === 'shot') {
      body += `<rect x="${m}" y="${h - m - 11}" width="${iw}" height="11" fill="#1B1915" opacity=".78"/><text x="${w / 2}" y="${h - m - 3}" text-anchor="middle" font-family="JetBrains Mono" font-size="6.5" fill="#F5F1EA" letter-spacing=".5">SCREENSHOT</text>`;
    }
    if (mark && variant === 'own') {
      const pr = Math.max(10, Math.min(w, h) * 0.2);
      const cx = w - m - pr * 0.55, cy = m + pr * 0.75;
      body += `<g opacity=".72"><circle cx="${n1(cx)}" cy="${n1(cy)}" r="${n1(pr)}" fill="none" stroke="#24275A" stroke-width="1"/>
        <circle cx="${n1(cx)}" cy="${n1(cy)}" r="${n1(pr - 2.6)}" fill="none" stroke="#24275A" stroke-width=".6"/>
        <text x="${n1(cx)}" y="${n1(cy + pr * 0.18)}" text-anchor="middle" font-family="JetBrains Mono" font-weight="500" font-size="${n1(pr * 0.48)}" fill="#24275A">${mark}</text>
        ${[-0.45, 0, 0.45].map((k) => `<path d="M${n1(cx - pr - 22)} ${n1(cy + k * pr)} q4 -2.4 8 0 t8 0 t8 0" fill="none" stroke="#24275A" stroke-width=".8"/>`).join('')}</g>`;
    }
  }
  const chipHtml = chip ? `<span class="pchip pchip-${chipPos}">${chip}</span>` : '';
  return `<div class="stamp ${cls}" style="width:${w}px;height:${h}px;${style}"><svg class="stamp-svg ${variant === 'ghost' ? 'ghost' : ''}" aria-hidden="true" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}" style="transform:rotate(${rot}deg)">${body}</svg>${chipHtml}</div>`;
}

export const statusbar = (t = '10:42') => `<div class="sb"><span>${t}</span><span class="sb-r">
  <svg width="16" height="12" viewBox="0 0 16 12"><rect x="0" y="8" width="3" height="4" rx=".6" fill="currentColor"/><rect x="4.3" y="5.5" width="3" height="6.5" rx=".6" fill="currentColor"/><rect x="8.6" y="3" width="3" height="9" rx=".6" fill="currentColor"/><rect x="12.9" y="0" width="3" height="12" rx=".6" fill="currentColor" opacity=".35"/></svg>
  <svg width="15" height="12" viewBox="0 0 15 12"><path d="M7.5 12 0 3.6C2 1.4 4.6 0 7.5 0S13 1.4 15 3.6z" fill="currentColor"/></svg>
  <svg width="24" height="12" viewBox="0 0 24 12"><rect x=".5" y=".5" width="20" height="11" rx="3" fill="none" stroke="currentColor" opacity=".5"/><rect x="2.5" y="2.5" width="12" height="7" rx="1.5" fill="currentColor"/><rect x="21.5" y="4" width="2" height="4" rx="1" fill="currentColor" opacity=".5"/></svg>
  </span></div>`;

export const navbar = `<div class="navpill"></div>`;
