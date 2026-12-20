// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

// Realistic weather artwork as SVG (soft gradients, turbulence-displaced cloud edges, glows).
// render.js rasterises these into the app's wxw_* (wide 3:2 scene) and wx_* (square icon) WebP drawables.
// Every function returns SVG markup; ids are prefixed so many pictures can share one page.
let uid = 0;
const nid = (p) => `${p}${++uid}`;
function rng(seed) { let s = seed >>> 0; return () => ((s = (s * 1664525 + 1013904223) >>> 0) / 4294967296); }

function defsFilters(p) {
  return `
  <filter id="${p}fluff" x="-20%" y="-30%" width="140%" height="160%">
    <feTurbulence type="fractalNoise" baseFrequency="0.022" numOctaves="2" seed="7" result="n"/>
    <feDisplacementMap in="SourceGraphic" in2="n" scale="7" xChannelSelector="R" yChannelSelector="G" result="d"/>
    <feGaussianBlur in="d" stdDeviation="1.1"/>
  </filter>
  <filter id="${p}soft" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="2.2"/></filter>
  <filter id="${p}shadow" x="-30%" y="-30%" width="160%" height="180%">
    <feGaussianBlur in="SourceAlpha" stdDeviation="4"/><feOffset dy="5"/>
    <feComponentTransfer><feFuncA type="linear" slope="0.35"/></feComponentTransfer>
    <feMerge><feMergeNode/><feMergeNode in="SourceGraphic"/></feMerge>
  </filter>
  <filter id="${p}glow" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="6"/></filter>
  <filter id="${p}tex" x="0" y="0" width="100%" height="100%">
    <feTurbulence type="fractalNoise" baseFrequency="0.09" numOctaves="3" seed="3"/>
    <feColorMatrix type="matrix" values="0 0 0 0 0.35  0 0 0 0 0.33  0 0 0 0 0.30  0 0 0 -1.6 1.15"/>
    <feComposite in2="SourceGraphic" operator="in"/>
  </filter>`;
}

// One cumulus cloud. tone: 'white' | 'grey' | 'storm'
function cloud(p, x, y, w, tone = 'white', seed = 1) {
  const s = w / 100, id = nid(p + 'c');
  const col = {
    white: ['#ffffff', '#f3f6f9', '#c9d3dd', '#9fb0c0'],
    grey: ['#e7ebef', '#c3ccd5', '#8d9aa8', '#66737f'],
    storm: ['#aab4bf', '#7d8996', '#4d5763', '#323a44'],
  }[tone];
  const r = rng(seed);
  // puffs: [cx, cy, radius] in a 100-wide cloud (base ~ y 52)
  const puffs = [[18, 40, 15], [33, 28, 20], [52, 22, 24], [70, 30, 19], [84, 40, 14], [44, 40, 18], [62, 42, 17], [26, 46, 12], [76, 47, 11]]
    .map(([cx, cy, rr]) => [cx + (r() - 0.5) * 3, cy + (r() - 0.5) * 3, rr * (0.93 + r() * 0.12)]);
  const shape = puffs.map(([cx, cy, rr]) => `<circle cx="${x + cx * s}" cy="${y + cy * s}" r="${rr * s}"/>`).join('')
    + `<rect x="${x + 12 * s}" y="${y + 38 * s}" width="${76 * s}" height="${17 * s}" rx="${8 * s}"/>`;
  const hl = puffs.filter(([, , rr]) => rr > 13).map(([cx, cy, rr]) =>
    `<circle cx="${x + (cx - rr * 0.25) * s}" cy="${y + (cy - rr * 0.35) * s}" r="${rr * 0.7 * s}" fill="url(#${id}h)"/>`).join('');
  return `<defs>
    <linearGradient id="${id}g" x1="0" y1="${y}" x2="0" y2="${y + 56 * s}" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="${col[0]}"/><stop offset="0.45" stop-color="${col[1]}"/>
      <stop offset="0.8" stop-color="${col[2]}"/><stop offset="1" stop-color="${col[3]}"/></linearGradient>
    <radialGradient id="${id}h"><stop offset="0" stop-color="#fff" stop-opacity="${tone === 'storm' ? 0.22 : 0.6}"/>
      <stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>
    <clipPath id="${id}k">${shape}</clipPath></defs>
  <g filter="url(#${p}shadow)"><g filter="url(#${p}fluff)">
    <g fill="url(#${id}g)">${shape}</g>
    <g clip-path="url(#${id}k)">${hl}</g>
  </g></g>`;
}

function sun(p, cx, cy, r) {
  const id = nid(p + 's');
  let rays = '';
  for (let k = 0; k < 14; k++) {
    const a = (k / 14) * Math.PI * 2 + 0.2, l = r * (k % 2 ? 1.75 : 2.25), wdt = r * 0.16;
    const x1 = cx + Math.cos(a) * r * 1.05, y1 = cy + Math.sin(a) * r * 1.05;
    const x2 = cx + Math.cos(a) * l, y2 = cy + Math.sin(a) * l;
    const nx = -Math.sin(a) * wdt, ny = Math.cos(a) * wdt;
    rays += `<path d="M${x1 + nx},${y1 + ny} L${x2},${y2} L${x1 - nx},${y1 - ny} Z"/>`;
  }
  return `<defs>
    <radialGradient id="${id}glow"><stop offset="0" stop-color="#fff3c4" stop-opacity="0.9"/>
      <stop offset="0.35" stop-color="#ffd166" stop-opacity="0.45"/><stop offset="1" stop-color="#ffb300" stop-opacity="0"/></radialGradient>
    <radialGradient id="${id}core" cx="0.42" cy="0.38" r="0.65"><stop offset="0" stop-color="#ffffff"/>
      <stop offset="0.25" stop-color="#fff6c8"/><stop offset="0.6" stop-color="#ffd54f"/><stop offset="1" stop-color="#ff9e1b"/></radialGradient>
    <linearGradient id="${id}ray"><stop offset="0" stop-color="#ffe082" stop-opacity="0.9"/><stop offset="1" stop-color="#ffb300" stop-opacity="0.15"/></linearGradient></defs>
  <circle cx="${cx}" cy="${cy}" r="${r * 2.6}" fill="url(#${id}glow)"/>
  <g fill="#ffd86b" opacity="0.75" filter="url(#${p}soft)">${rays}</g>
  <circle cx="${cx}" cy="${cy}" r="${r}" fill="url(#${id}core)"/>
  <circle cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="#fff8e1" stroke-opacity="0.6" stroke-width="${r * 0.05}"/>`;
}

function moon(p, cx, cy, r, phaseShift = 0.55) {
  const id = nid(p + 'm');
  return `<defs>
    <radialGradient id="${id}halo"><stop offset="0" stop-color="#fdf6d8" stop-opacity="0.45"/><stop offset="1" stop-color="#fdf6d8" stop-opacity="0"/></radialGradient>
    <radialGradient id="${id}disc" cx="0.4" cy="0.38" r="0.7"><stop offset="0" stop-color="#fffdf2"/>
      <stop offset="0.6" stop-color="#f1e9c9"/><stop offset="1" stop-color="#c9bd93"/></radialGradient>
    <mask id="${id}lit"><rect x="${cx - r * 2}" y="${cy - r * 2}" width="${r * 4}" height="${r * 4}" fill="#fff"/>
      <circle cx="${cx + r * phaseShift * 1.15}" cy="${cy - r * 0.28}" r="${r * 0.95}" fill="#000" filter="url(#${p}soft)"/></mask></defs>
  <circle cx="${cx}" cy="${cy}" r="${r * 2.2}" fill="url(#${id}halo)"/>
  <circle cx="${cx}" cy="${cy}" r="${r}" fill="#9aa6b6" opacity="0.13"/>
  <g mask="url(#${id}lit)"><circle cx="${cx}" cy="${cy}" r="${r}" fill="url(#${id}disc)"/>
    <circle cx="${cx}" cy="${cy}" r="${r}" fill="#fff" filter="url(#${p}tex)" opacity="0.55"/></g>`;
}

function stars(p, w, h, n, seed, area = [0, 0, 1, 0.7]) {
  const r = rng(seed); let out = '';
  for (let i = 0; i < n; i++) {
    const x = (area[0] + r() * (area[2] - area[0])) * w, y = (area[1] + r() * (area[3] - area[1])) * h, s = 0.6 + r() * 1.6;
    out += `<circle cx="${x}" cy="${y}" r="${s * 2.2}" fill="#fff8d6" opacity="0.18"/><circle cx="${x}" cy="${y}" r="${s * 0.7}" fill="#fffbe8"/>`;
  }
  return out;
}

// Rain streaks that start in [y0, ..] and always end above y1; len scales the streak length.
function rain(p, x0, x1, y0, y1, n, seed, heavy = false, len = 1) {
  const r = rng(seed), id = nid(p + 'r'); let out = '';
  for (let i = 0; i < n; i++) {
    const l = ((heavy ? 22 : 15) + r() * 10) * len, x = x0 + r() * (x1 - x0), y = y0 + r() * Math.max(0, y1 - y0 - l);
    out += `<line x1="${x}" y1="${y}" x2="${x - l * 0.28}" y2="${y + l}"/>`;
  }
  return `<defs><linearGradient id="${id}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#bfe6ff" stop-opacity="0"/>
    <stop offset="1" stop-color="#8fd0ff" stop-opacity="0.95"/></linearGradient></defs>
    <g stroke="#9fd8ff" stroke-width="${heavy ? 2.6 : 2}" stroke-linecap="round" opacity="0.9">${out}</g>`;
}

function snow(p, x0, x1, y0, y1, n, seed) {
  const r = rng(seed); let out = '';
  for (let i = 0; i < n; i++) {
    const x = x0 + r() * (x1 - x0), y = y0 + r() * (y1 - y0), s = 2 + r() * 3.2;
    out += `<circle cx="${x}" cy="${y + 1}" r="${s}" fill="#7f97b0" opacity="0.35"/><circle cx="${x}" cy="${y}" r="${s}" fill="#ffffff"/>`;
  }
  return `<g filter="url(#${p}soft)" opacity="0.35">${out}</g><g>${out}</g>`;
}

function bolt(p, x, y, s) {
  const pts = [[14, 0], [2, 30], [12, 30], [4, 58], [26, 22], [15, 22], [24, 0]].map(([a, b]) => `${x + a * s},${y + b * s}`).join(' ');
  return `<polygon points="${pts}" fill="#fff59d" filter="url(#${p}glow)" opacity="0.9"/>
    <polygon points="${pts}" fill="#fffde7" stroke="#ffca28" stroke-width="${1.2 * s}"/>`;
}

function fog(p, x0, x1, y, n, step = 13, h = 7, inset = 18) {
  let out = '';
  for (let i = 0; i < n; i++) out += `<rect x="${x0 + (i % 2) * inset}" y="${y + i * step}" width="${x1 - x0 - 2 * inset}" height="${h}" rx="${h / 2}" fill="#e3e8ee" opacity="${0.85 - i * 0.12}"/>`;
  return `<g filter="url(#${p}soft)">${out}</g>`;
}

function drizzle(p, x0, x1, y0, y1, n, seed) {
  const r = rng(seed); let out = '';
  for (let i = 0; i < n; i++) {
    const x = x0 + r() * (x1 - x0), y = y0 + r() * (y1 - y0) * 0.6, l = 6 + r() * 5;
    out += `<line x1="${x}" y1="${y}" x2="${x - l * 0.25}" y2="${y + l}"/>`;
  }
  return `<g stroke="#b5e0ff" stroke-width="1.6" stroke-linecap="round" opacity="0.85">${out}</g>`;
}

// Fluffy cloud whose bottom edge is lifted so precipitation shows below it.
const C = (p, x, y, w, tone, seed) => cloud(p, x, y, w, tone, seed);

// ------------------------------------------------------------------ scenes
// Wide scene: viewBox 300 x 200. The widget lays the temperature over the lowest ~20 %,
// so the subject sits in the upper part and precipitation ends around y 180.
const SCENES = {
  clear_day: (p) => sun(p, 150, 96, 38),
  clear_night: (p) => stars(p, 300, 200, 20, 5, [0.05, 0.08, 0.95, 0.8]) + moon(p, 150, 96, 42),
  partly_cloudy_day: (p) => sun(p, 198, 78, 30) + C(p, 38, 70, 178, 'white', 4),
  partly_cloudy_night: (p) => stars(p, 300, 200, 12, 9, [0.05, 0.06, 0.95, 0.5]) + moon(p, 200, 66, 30) + C(p, 38, 72, 178, 'white', 4),
  cloudy: (p) => C(p, 95, 22, 175, 'grey', 2) + C(p, 20, 62, 190, 'white', 3) + C(p, 140, 72, 150, 'white', 6),
  fog: (p) => C(p, 62, 18, 176, 'grey', 4) + fog(p, 30, 270, 112, 5),
  drizzle: (p) => drizzle(p, 50, 255, 128, 178, 30, 21) + C(p, 100, 14, 168, 'grey', 2) + C(p, 18, 42, 182, 'white', 3) + C(p, 136, 50, 158, 'grey', 5),
  rain: (p) => rain(p, 45, 260, 124, 184, 26, 11) + C(p, 100, 12, 170, 'storm', 2) + C(p, 15, 42, 185, 'grey', 3) + C(p, 135, 50, 160, 'grey', 5),
  heavy_rain: (p) => rain(p, 35, 268, 124, 184, 42, 17, true) + C(p, 96, 10, 175, 'storm', 2) + C(p, 12, 40, 188, 'storm', 3) + C(p, 132, 48, 164, 'storm', 5),
  sleet: (p) => rain(p, 45, 260, 126, 176, 14, 23) + snow(p, 40, 262, 136, 178, 14, 24) + C(p, 100, 12, 170, 'grey', 2) + C(p, 15, 42, 185, 'white', 3) + C(p, 135, 50, 160, 'grey', 5),
  snow: (p) => snow(p, 35, 265, 132, 178, 24, 12) + C(p, 100, 14, 170, 'grey', 2) + C(p, 15, 44, 185, 'white', 3) + C(p, 135, 52, 160, 'white', 5),
  showers_day: (p) => sun(p, 208, 72, 28) + rain(p, 50, 210, 124, 182, 18, 31) + C(p, 30, 50, 185, 'grey', 4),
  showers_night: (p) => stars(p, 300, 200, 10, 13, [0.55, 0.05, 0.97, 0.45]) + moon(p, 210, 62, 28) + rain(p, 50, 210, 124, 182, 18, 31) + C(p, 30, 50, 185, 'grey', 4),
  thunder: (p) => rain(p, 45, 260, 124, 184, 22, 13, true) + C(p, 100, 10, 170, 'storm', 2) + C(p, 15, 40, 185, 'storm', 3)
    + C(p, 135, 48, 160, 'storm', 5) + bolt(p, 134, 108, 1.15),
  unknown: (p) => `<g opacity="0.75">${C(p, 55, 36, 190, 'grey', 8)}</g>`,
};

// Square icon (forecast row, detail screen): viewBox 100 x 100, the subject fills the box.
const ICONS = {
  clear_day: (p) => sun(p, 50, 50, 21),
  clear_night: (p) => stars(p, 100, 100, 5, 2, [0.1, 0.1, 0.9, 0.9]) + moon(p, 50, 50, 27),
  partly_cloudy_day: (p) => sun(p, 64, 36, 16) + C(p, 6, 36, 80, 'white', 4),
  partly_cloudy_night: (p) => moon(p, 64, 34, 18) + C(p, 6, 36, 80, 'white', 4),
  cloudy: (p) => C(p, 24, 16, 68, 'grey', 2) + C(p, 3, 34, 82, 'white', 3),
  fog: (p) => C(p, 10, 8, 80, 'grey', 4) + fog(p, 4, 96, 60, 3, 11, 6, 6),
  drizzle: (p) => drizzle(p, 20, 82, 68, 96, 12, 5) + C(p, 6, 14, 88, 'grey', 3),
  rain: (p) => rain(p, 18, 84, 66, 97, 9, 3, false, 0.6) + C(p, 6, 14, 88, 'grey', 3),
  heavy_rain: (p) => rain(p, 14, 88, 64, 97, 14, 7, true, 0.55) + C(p, 6, 12, 88, 'storm', 3),
  sleet: (p) => rain(p, 18, 84, 66, 94, 5, 3, false, 0.6) + snow(p, 18, 84, 72, 92, 5, 4) + C(p, 6, 14, 88, 'grey', 3),
  snow: (p) => snow(p, 16, 84, 72, 92, 8, 4) + C(p, 6, 16, 88, 'white', 3),
  showers_day: (p) => sun(p, 64, 35, 14) + rain(p, 16, 72, 66, 97, 7, 9, false, 0.6) + C(p, 4, 30, 80, 'grey', 4),
  showers_night: (p) => moon(p, 66, 32, 17) + rain(p, 16, 72, 66, 97, 7, 9, false, 0.6) + C(p, 4, 30, 80, 'grey', 4),
  thunder: (p) => rain(p, 14, 86, 66, 97, 7, 5, true, 0.55) + C(p, 6, 12, 88, 'storm', 3) + bolt(p, 40, 48, 0.72),
  unknown: (p) => `<g opacity="0.75">${C(p, 6, 22, 88, 'grey', 8)}</g>`,
};

const svg = (vw, vh, p, body) =>
  `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${vw} ${vh}" width="100%" height="100%"><defs>${defsFilters(p)}</defs>${body}</svg>`;

function scene(kind) { const p = nid('S'); return svg(300, 200, p, SCENES[kind](p)); }
function icon(kind) { const p = nid('I'); return svg(100, 100, p, ICONS[kind](p)); }

module.exports = { scene, icon, KINDS: Object.keys(SCENES) };
