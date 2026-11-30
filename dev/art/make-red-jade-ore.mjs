// 홍옥석 광석 (red_jade_ore): 16x16 block texture - grey stone with red-orange jade nuggets set into it.
//   node dev/art/make-red-jade-ore.mjs [--install]
// Writes dev/art/crops/textures/block/red_jade_ore.png + dev/art/preview/red_jade_ore.png (texture x8, 3x3 tiling, iso cube).
// --install also copies the texture into the PipiFacilities assets (textures/block/red_jade_ore.png).
import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";
import { fileURLToPath } from "node:url";
const here = path.dirname(fileURLToPath(import.meta.url));
const crcT = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = b => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (t, d) => { const T = Buffer.from(t), l = Buffer.alloc(4), c = Buffer.alloc(4); l.writeUInt32BE(d.length); c.writeUInt32BE(crc(Buffer.concat([T, d]))); return Buffer.concat([l, T, d, c]); };
const png = (w, h, buf) => {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) Buffer.from(buf.buffer, y * w * 4, w * 4).copy(raw, y * (w * 4 + 1) + 1);
  const ih = Buffer.alloc(13); ih.writeUInt32BE(w, 0); ih.writeUInt32BE(h, 4); ih[8] = 8; ih[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", ih), chunk("IDAT", zlib.deflateSync(raw)), chunk("IEND", Buffer.alloc(0))]);
};
const hex = s => [parseInt(s.slice(1, 3), 16), parseInt(s.slice(3, 5), 16), parseInt(s.slice(5, 7), 16), 255];
const hash = (a, b, c = 0) => { let h = (a * 374761393 + b * 668265263 + c * 2147483647) >>> 0; h = (h ^ (h >>> 13)) * 1274126177 >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };

const S = 16, tex = new Uint8Array(S * S * 4);
// stone: vanilla-like grey with soft blotches and a few darker cracks (tiles seamlessly: noise only, no edges)
const STONE = ["#5f5f62", "#6d6d70", "#7b7b7e", "#88888b", "#959598"];
for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
  const n = hash(x, y, 11) * .55 + hash(x >> 1, y >> 1, 12) * .45;
  tex.set(hex(STONE[Math.min(4, Math.floor(n * 5))]), (y * S + x) * 4);
}
// red jade nuggets: each a small rounded cluster - dark rim, red body, orange core, a bright glint on the top-left pixel
const RJ = { rim: "#4e0c09", deep: "#9a1a10", body: "#cf3416", warm: "#ef6a26", light: "#ffae62", glint: "#fff0d2" };
const nuggets = [ // [cx, cy, shape rows relative to cx-1, cy-1]  "o" = gem pixel
  [3, 3, ["oo.", "ooo", ".oo"]],
  [11, 2, [".oo", "ooo", "oo."]],
  [7, 8, [".oo.", "oooo", "oooo", ".oo."]],
  [2, 12, ["oo", "oo"]],
  [12, 11, [".o.", "ooo", "oo."]],
];
for (const [cx, cy, rows] of nuggets) {
  const cells = [];
  rows.forEach((r, j) => [...r].forEach((ch, i) => { if (ch === "o") cells.push([cx - 1 + i, cy - 1 + j]); }));
  const set = new Set(cells.map(([x, y]) => x + "," + y));
  // dark rim around the cluster (where it meets the stone)
  for (const [x, y] of cells) for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
    const X = (x + dx + S) % S, Y = (y + dy + S) % S;
    if (!set.has(X + "," + Y)) tex.set(hex(dx > 0 || dy > 0 ? RJ.rim : STONE[0]), (Y * S + X) * 4);
  }
  const minx = Math.min(...cells.map(c => c[0])), miny = Math.min(...cells.map(c => c[1]));
  for (const [x, y] of cells) {
    const u = x - minx, v = y - miny, lit = u + v;   // light from the top-left
    const c = lit === 0 ? RJ.glint : lit === 1 ? RJ.light : !set.has((x + 1) + "," + y) || !set.has(x + "," + (y + 1)) ? RJ.deep : lit <= 2 ? RJ.warm : RJ.body;
    tex.set(hex(c), (((y + S) % S) * S + (x + S) % S) * 4);
  }
}
fs.mkdirSync(path.join(here, "crops/textures/block"), { recursive: true });
fs.writeFileSync(path.join(here, "crops/textures/block/red_jade_ore.png"), png(S, S, tex));
if (process.argv.includes("--install")) fs.copyFileSync(path.join(here, "crops/textures/block/red_jade_ore.png"), path.resolve(here, "../pipi-facilities/assets/pipifacilities/textures/block/red_jade_ore.png"));

// ---------------------------------------------------------------- preview: texture x8 | 3x3 tiling x4 | iso cube
const W = 760, H = 300, img = new Uint8Array(W * H * 4);
for (let i = 0; i < W * H; i++) img.set([120, 150, 95, 255], i * 4);
const px = (x, y) => { const p = (((y % S) + S) % S * S + ((x % S) + S) % S) * 4; return [tex[p], tex[p + 1], tex[p + 2]]; };
for (let y = 0; y < S * 8; y++) for (let x = 0; x < S * 8; x++) img.set([...px(x >> 3, y >> 3), 255], ((y + 20) * W + x + 20) * 4);
for (let y = 0; y < S * 3 * 4; y++) for (let x = 0; x < S * 3 * 4; x++) img.set([...px(x >> 2, y >> 2), 255], ((y + 20 + 2) * W + x + 170) * 4);
// iso cube: top / left / right faces with simple shading
const cx = 600, cy = 150, s = 7;
for (let v = 0; v < S; v += .05) for (let u = 0; u < S; u += .05) {
  const c = px(Math.floor(u), Math.floor(v));
  const put = (X, Y, k) => { X = Math.round(X); Y = Math.round(Y); if (X >= 0 && Y >= 0 && X < W && Y < H) img.set([c[0] * k, c[1] * k, c[2] * k, 255].map(Math.round), (Y * W + X) * 4); };
  put(cx + (u - v) * s * .866, cy - S * s * .5 + (u + v) * s * .5 - S * s * .5, 1);            // top
  put(cx - S * s * .866 + u * s * .866, cy + u * s * .5 - S * s * .5 + v * s, .78);              // left (front-left)
  put(cx + u * s * .866, cy + S * s * .5 - u * s * .5 - S * s * .5 + v * s, .62);                // right
}
fs.writeFileSync(path.join(here, "preview/red_jade_ore.png"), png(W, H, img));
console.log("ok");
