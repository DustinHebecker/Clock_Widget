// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

// Renders art.js into the app's weather drawables:
//   wxw_<kind>.webp  wide 3:2 scene (900 x 600) for the widget's main picture
//   wx_<kind>.webp   square icon (192 x 192) for forecast rows and the detail screen
// Usage: node render.js <output drawable-nodpi dir> [preview.png]
// Needs Playwright (Chromium) and Python with Pillow (WebP encoder).
const { chromium } = require('playwright');
const { execFileSync } = require('child_process');
const fs = require('fs'), os = require('os'), path = require('path');
const art = require('./art.js');

const OUT = process.argv[2];
if (!OUT) { console.error('usage: node render.js <drawable-nodpi dir> [preview.png]'); process.exit(1); }
const PREVIEW = process.argv[3];
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'wxart-'));

async function shot(page, svg, w, h, file) {
  await page.setViewportSize({ width: w, height: h });
  await page.setContent(`<html><body style="margin:0;background:transparent"><div style="width:${w}px;height:${h}px">${svg}</div></body></html>`);
  await page.screenshot({ path: file, omitBackground: true });
}

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ deviceScaleFactor: 1 });
  const jobs = [];
  for (const k of art.KINDS) {
    const wide = path.join(tmp, `wxw_${k}.png`), sq = path.join(tmp, `wx_${k}.png`);
    await shot(page, art.scene(k), 900, 600, wide);
    await shot(page, art.icon(k), 192, 192, sq);
    jobs.push(wide, sq);
  }
  if (PREVIEW) {
    const cells = art.KINDS.map((k) => `<div style="display:inline-block;margin:6px;text-align:center;color:#ddd;font:14px sans-serif">
      <div style="width:300px;height:200px;outline:1px dashed #789">${art.scene(k)}</div>
      <div style="display:flex;align-items:center;justify-content:center;gap:8px">${k}<div style="width:40px;height:40px">${art.icon(k)}</div></div></div>`).join('');
    await page.setViewportSize({ width: 1600, height: 1000 });
    await page.setContent(`<html><body style="margin:0;padding:8px;background:linear-gradient(#3d5f87,#9fb8cf)">${cells}</body></html>`);
    await page.screenshot({ path: PREVIEW, fullPage: true });
  }
  await browser.close();
  // Lossy WebP with alpha: ~10x smaller than PNG, decoded natively by every Android version we support.
  execFileSync('python3', ['-I', '-c', `
import sys, os
from PIL import Image
out = sys.argv[1]
for f in sys.argv[2:]:
    im = Image.open(f).convert('RGBA')
    edge = max(max(im.getpixel((x, y))[3] for x in range(im.width) for y in (0, im.height - 1)),
               max(im.getpixel((x, y))[3] for y in range(im.height) for x in (0, im.width - 1)))
    name = os.path.splitext(os.path.basename(f))[0]
    if edge > 40: print('warning: %s touches the border (alpha %d)' % (name, edge))
    im.save(os.path.join(out, name + '.webp'), 'WEBP', quality=88, alpha_quality=90, method=6)
`, OUT, ...jobs], { stdio: 'inherit' });
  fs.rmSync(tmp, { recursive: true, force: true });
  console.log(`rendered ${jobs.length} drawables into ${OUT}`);
})();
