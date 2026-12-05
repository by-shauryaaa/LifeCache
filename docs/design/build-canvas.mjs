// Turns the same screens into artboards for a Claude Design canvas.
// Run:  node docs/design/build-canvas.mjs <outRoot> [heights.json]
// Writes <outRoot>/project/<Name>.dc.html and <outRoot>/project/canvas.json.
// Pass 1 (no heights.json) also writes <outRoot>/measure.html, used to measure tall frames.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { FRAMES } from './build-screens.mjs';

const here = path.dirname(fileURLToPath(import.meta.url));
const outRoot = process.argv[2];
const heights = process.argv[3] ? JSON.parse(fs.readFileSync(process.argv[3], 'utf8')) : null;
if (!outRoot) throw new Error('usage: build-canvas.mjs <outRoot> [heights.json]');

const css = fs
  .readFileSync(path.join(here, 'styles.css'), 'utf8')
  .split('\n')
  .filter((l) => !/^(body|\.wrap)/.test(l))
  .join('\n');
const FONT = 'https://fonts.googleapis.com/css2?family=Instrument+Serif:ital@0;1&amp;family=Inter:wght@400;500;600;700&amp;family=JetBrains+Mono:wght@400;500;600&amp;display=swap';
const TALL = new Set(['Event', 'EventDark', 'Sources', 'Tokens']);

function convert(name, raw, theme, h) {
  const isBoard = name === 'Tokens';
  if (raw.includes('{{')) throw new Error(name + ' contains {{');
  let s = raw
    .replace(/<div class="sb">[\s\S]*?<\/span><\/div>/, '<div style="height:20px"></div>')
    .replace('<div class="navpill"></div>', '')
    .replace(/<(\w[\w:-]*)((?:\s[^<>]*?)?)\s*\/>/g, '<$1$2></$1>');
  const w = isBoard ? 1180 : 360;
  const size = `width:${w}px;${h ? `height:${h}px;` : `height:auto;`}border-radius:0;box-shadow:none`;
  s = s.replace(/^<section class="(screen|board) capture[^"]*"[^>]*>/, (_, kind) => `<div class="${kind} ${theme}" style="${size}">`);
  s = s.replace(/<\/section>$/, '</div>');
  return s;
}

const frames = FRAMES.map(([name, title, fn]) => {
  const raw = fn().trim();
  const dark = /class="screen capture dark/.test(raw);
  return { name, title, raw, dark };
});

if (!heights) {
  const blocks = frames
    .filter((f) => TALL.has(f.name))
    .map((f) => convert(f.name, f.raw, f.dark ? 'dark' : 'light', 0).replace('<div class="', `<div data-f="${f.name}" class="`))
    .join('\n');
  const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><link href="${FONT}" rel="stylesheet"><style>body{margin:0}${css}</style></head><body>${blocks}
<script>document.fonts.ready.then(()=>{setTimeout(()=>{const o={};document.querySelectorAll('[data-f]').forEach(e=>o[e.dataset.f]=Math.ceil(e.getBoundingClientRect().height));document.title='H='+JSON.stringify(o);const p=document.createElement('pre');p.id='heights';p.textContent=JSON.stringify(o);document.body.prepend(p)},300)})</script></body></html>`;
  fs.mkdirSync(outRoot, { recursive: true });
  fs.writeFileSync(path.join(outRoot, 'measure.html'), html);
  console.log('wrote measure.html');
  process.exit(0);
}

const proj = path.join(outRoot, 'project');
fs.mkdirSync(proj, { recursive: true });
const sizes = {};
for (const f of frames) {
  const w = f.name === 'Tokens' ? 1180 : 360;
  const h = TALL.has(f.name) ? heights[f.name] : 800;
  sizes[f.name] = { w, h };
  const root = convert(f.name, f.raw, '{{theme}}', h);
  const props = JSON.stringify({ dark: { editor: 'boolean', default: f.dark }, $preview: { width: w, height: h } });
  const file = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>LifeCache · ${f.title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link href="${FONT}" rel="stylesheet">
<style>
body{margin:0}
${css}
</style>
</helmet>
${root}
</x-dc>
<script type="text/x-dc" data-dc-script data-props='${props}'>
class Component extends DCLogic {
  renderVals() {
    return { theme: (this.props.dark ?? ${f.dark}) ? 'dark' : 'light' };
  }
}
</script>
</body>
</html>
`;
  fs.writeFileSync(path.join(proj, `${f.name}.dc.html`), file);
}

// Layout: four rows, 80 px between frames, 120 px + room for a title note between rows.
const rows = [
  { id: 'core', text: 'Daily flow · home, month, ask', names: ['Main', 'HomeScrolled', 'Month', 'Ask', 'Onboarding'] },
  { id: 'events', text: 'Events · evidence, inference, special events', names: ['Event', 'Why', 'SpecialEvent', 'SpecialRoute', 'Sources'] },
  { id: 'dark', text: 'Dark mode · follows the system', names: ['HomeDark', 'MonthDark', 'EventDark'] },
  { id: 'system', text: 'Tokens & components', names: ['Tokens'] },
];
const boards = {}, order = [], notes = {};
let y = 0;
for (const r of rows) {
  let x = 0, rowH = 0;
  for (const n of r.names) {
    const t = frames.find((f) => f.name === n).title;
    boards[`${n}.dc.html`] = { x, y, w: sizes[n].w, h: sizes[n].h, title: t, radius: n === 'Tokens' ? 24 : 28 };
    order.push(`${n}.dc.html`);
    x += sizes[n].w + 80;
    rowH = Math.max(rowH, sizes[n].h);
  }
  notes[r.id] = { x: 0, y: y - 300, text: r.text, kind: 'title1', maxW: x - 80 };
  y += rowH + 120 + 300;
}
order.sort((a, b) => (a === 'Main.dc.html' ? -1 : b === 'Main.dc.html' ? 1 : 0));
notes.direction = {
  x: -460, y: 0, w: 380, size: 'm', fill: 'orange',
  text: 'Design rules\n• Every photo is a stamp. Postmark = capture time. Faded + FORWARDED = received image, grey = screenshot, dashed ghost = inferred moment.\n• Solid = evidence. Dashed lilac = inferred. Amber = sources disagree.\n• Home is today, live card on top, scrolling back in time. Grid button opens the month.\n• Theme follows the system. Each frame has a Dark tweak.',
};
const canvas = {
  v: 3,
  createdOnFiles: { v: 1, at: new Date().toISOString().replace(/\.\d+Z$/, 'Z') },
  title: 'LifeCache Screens',
  launch: { view: 'canvas' },
  pages: [],
  boards,
  order,
  notes,
  designSystems: [],
};
fs.writeFileSync(path.join(proj, 'canvas.json'), JSON.stringify(canvas, null, 1));
console.log('wrote', order.length, 'artboards to', proj, JSON.stringify(sizes));
