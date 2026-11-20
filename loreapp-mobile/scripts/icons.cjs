// Regenerates the Android app icon from ONE master drawing: resources/LoreApp_icon.png
//   npm run icons
//
// 1. Splits the master into resources/icon-foreground.png, icon-background.png and icon-only.png
//    (drawing centred inside the adaptive-icon safe zone, plain-colour background).
// 2. Runs @capacitor/assets to create the launcher icons.
// 3. Fixes what the tool leaves poor: it shrinks the adaptive layers into a transparent margin and ships a
//    192 px foreground, which looks blurry and leaves dark slivers at the edge of round masks.
//    Here the foreground is exported at full resolution per density and the background is a plain colour.
const fs = require('fs');
const path = require('path');
const { execSync } = require('child_process');
const sharp = require('sharp');

const root = path.join(__dirname, '..');
const resources = path.join(root, 'resources');
const res = path.join(root, 'android', 'app', 'src', 'main', 'res');
const master = path.join(resources, 'LoreApp_icon.png');
const SIZE = 1024;

// Adaptive icons are drawn on a 108 dp canvas; Android keeps ~66 dp (a circle of radius 313 of 1024) always visible.
const SAFE_RADIUS = 320;
const DENSITIES = { mdpi: 108, hdpi: 162, xhdpi: 216, xxhdpi: 324, xxxhdpi: 432 };

async function buildSources() {
  const { data, info } = await sharp(master).ensureAlpha().raw().toBuffer({ resolveWithObject: true });
  const w = info.width, h = info.height;
  const bg = [data[0], data[1], data[2]];     // plain background colour = top-left pixel of the master
  const TOL = 24;
  const isBg = (i) => Math.abs(data[i] - bg[0]) <= TOL && Math.abs(data[i + 1] - bg[1]) <= TOL && Math.abs(data[i + 2] - bg[2]) <= TOL;

  // Flood fill from the borders so only the OUTER background becomes transparent (white inside the bubble stays).
  const outside = new Uint8Array(w * h);
  const stack = [];
  const push = (x, y) => {
    if (x < 0 || y < 0 || x >= w || y >= h) return;
    const k = y * w + x;
    if (outside[k] || !isBg(k * 4)) return;
    outside[k] = 1; stack.push(k);
  };
  for (let x = 0; x < w; x++) { push(x, 0); push(x, h - 1); }
  for (let y = 0; y < h; y++) { push(0, y); push(w - 1, y); }
  while (stack.length) {
    const k = stack.pop(), x = k % w, y = (k - x) / w;
    push(x + 1, y); push(x - 1, y); push(x, y + 1); push(x, y - 1);
  }

  let minX = w, minY = h, maxX = -1, maxY = -1;
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const k = y * w + x;
    data[k * 4 + 3] = outside[k] ? 0 : 255;
    if (!outside[k]) { minX = Math.min(minX, x); minY = Math.min(minY, y); maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); }
  }
  const bw = maxX - minX + 1, bh = maxY - minY + 1;
  const cx = (minX + maxX) / 2, cy = (minY + maxY) / 2;
  let rMax = 0;
  for (let y = minY; y <= maxY; y++) for (let x = minX; x <= maxX; x++) {
    if (data[(y * w + x) * 4 + 3] !== 0) rMax = Math.max(rMax, Math.hypot(x - cx, y - cy));
  }

  const cropped = await sharp(data, { raw: { width: w, height: h, channels: 4 } })
    .extract({ left: minX, top: minY, width: bw, height: bh }).png().toBuffer();
  const onCanvas = async (scale, background) => {
    const tw = Math.round(bw * scale), th = Math.round(bh * scale);
    const piece = await sharp(cropped).resize(tw, th, { kernel: 'lanczos3' }).png().toBuffer();
    return sharp({ create: { width: SIZE, height: SIZE, channels: 4, background } })
      .composite([{ input: piece, left: Math.round((SIZE - tw) / 2), top: Math.round((SIZE - th) / 2) }]);
  };

  await (await onCanvas(SAFE_RADIUS / rMax, { r: 0, g: 0, b: 0, alpha: 0 }))
    .png().toFile(path.join(resources, 'icon-foreground.png'));
  await sharp({ create: { width: SIZE, height: SIZE, channels: 3, background: { r: bg[0], g: bg[1], b: bg[2] } } })
    .png().toFile(path.join(resources, 'icon-background.png'));
  const full = Math.min((SIZE * 0.78) / bh, (SIZE * 0.78) / bw);
  await (await onCanvas(full, { r: bg[0], g: bg[1], b: bg[2], alpha: 1 }))
    .flatten({ background: { r: bg[0], g: bg[1], b: bg[2] } }).removeAlpha().png()
    .toFile(path.join(resources, 'icon-only.png'));
  return '#' + bg.map((v) => v.toString(16).padStart(2, '0')).join('').toUpperCase();
}

async function fixAdaptive(color) {
  for (const [density, px] of Object.entries(DENSITIES)) {
    await sharp(path.join(resources, 'icon-foreground.png')).resize(px, px, { kernel: 'lanczos3' }).png()
      .toFile(path.join(res, `mipmap-${density}`, 'ic_launcher_foreground.png'));
  }
  // Leftovers of the tool: the tiny solid background images (a colour is used instead) and the ldpi layers.
  for (const dir of fs.readdirSync(res).filter((d) => d.startsWith('mipmap-'))) {
    for (const f of ['ic_launcher_background.png']) fs.rmSync(path.join(res, dir, f), { force: true });
  }
  fs.rmSync(path.join(res, 'mipmap-ldpi', 'ic_launcher_foreground.png'), { force: true });

  const adaptive = `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
`;
  fs.writeFileSync(path.join(res, 'mipmap-anydpi-v26', 'ic_launcher.xml'), adaptive);
  fs.writeFileSync(path.join(res, 'mipmap-anydpi-v26', 'ic_launcher_round.xml'), adaptive);
  fs.writeFileSync(path.join(res, 'values', 'ic_launcher_background.xml'),
    `<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">${color}</color>\n</resources>\n`);
}

// The small app icon shown in the top bars: the full icon (white rounded square with the drawing), small.
async function buildHeaderIcon() {
  await sharp(path.join(resources, 'icon-only.png'))
    .resize(96, 96, { kernel: 'lanczos3' }).png()
    .toFile(path.join(root, 'src', 'assets', 'icon', 'app-icon.png'));
}

(async () => {
  const color = await buildSources();
  await buildHeaderIcon();
  execSync(`npx capacitor-assets generate --android --iconBackgroundColor "${color}"`, { cwd: root, stdio: 'inherit' });
  await fixAdaptive(color);
  console.log(`Icons ready (background ${color}). Rebuild and reinstall the app to see them.`);
})().catch((e) => { console.error(e); process.exit(1); });
