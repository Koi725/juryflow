"use strict";

// Renders build/icon.svg into build/icon.png (512 px) and build/icon.ico (16-256 px) with the Chromium that Playwright
// already installed for the client tests. Run it only when the artwork changes: `node scripts/make-icon.cjs`.
const fs = require("node:fs");
const path = require("node:path");
const { chromium } = require(path.resolve(__dirname, "..", "..", "client", "node_modules", "playwright"));

const SIZES = [16, 24, 32, 48, 64, 128, 256];
const buildDir = path.resolve(__dirname, "..", "build");

/** An .ico container whose images are PNGs (supported since Windows Vista). */
function ico(images) {
  const header = Buffer.alloc(6);
  header.writeUInt16LE(1, 2);
  header.writeUInt16LE(images.length, 4);
  const entries = Buffer.alloc(16 * images.length);
  let offset = header.length + entries.length;
  images.forEach(({ size, png }, index) => {
    const at = index * 16;
    entries.writeUInt8(size === 256 ? 0 : size, at);
    entries.writeUInt8(size === 256 ? 0 : size, at + 1);
    entries.writeUInt16LE(1, at + 4);
    entries.writeUInt16LE(32, at + 6);
    entries.writeUInt32LE(png.length, at + 8);
    entries.writeUInt32LE(offset, at + 12);
    offset += png.length;
  });
  return Buffer.concat([header, entries, ...images.map((image) => image.png)]);
}

(async () => {
  const svg = fs.readFileSync(path.join(buildDir, "icon.svg"), "utf8");
  const browser = await chromium.launch();
  const render = async (size) => {
    const page = await browser.newPage({ viewport: { width: size, height: size } });
    await page.setContent(`<style>html,body{margin:0;background:transparent}svg{display:block;width:${size}px;height:${size}px}</style>${svg}`);
    const png = await page.screenshot({ omitBackground: true, clip: { x: 0, y: 0, width: size, height: size } });
    await page.close();
    return png;
  };
  fs.writeFileSync(path.join(buildDir, "icon.png"), await render(512));
  const images = [];
  for (const size of SIZES) images.push({ size, png: await render(size) });
  fs.writeFileSync(path.join(buildDir, "icon.ico"), ico(images));
  await browser.close();
  console.log(`wrote build/icon.png and build/icon.ico (${SIZES.join(", ")} px)`);
})();
