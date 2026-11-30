// 고추 작물 (2.5D, vanilla-crop style): a painted 32x32 plant texture shown on two crossed planes (like wheat / carrots).
//   node dev/art/make-pepper-cross.mjs
// Writes dev/art/crops/textures/item/pepper_crop.png, dev/art/crops/models/item/pepper_crop.json (parent block/cross style elements)
// and a preview dev/art/preview/pepper_crop.png (flat texture x8 + the crossed planes seen in 3/4 view).
import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";
import { fileURLToPath } from "node:url";
const here = path.dirname(fileURLToPath(import.meta.url));
const crcT = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = b => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (t, d) => { const T = Buffer.from(t), l = Buffer.alloc(4), c = Buffer.alloc(4); l.writeUInt32BE(d.length); c.writeUInt32BE(crc(Buffer.concat([T, d]))); return Buffer.concat([l, T, d, c]); };
const png = (w, h, buf) => {   // buf: Uint8Array w*h*4
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) Buffer.from(buf.buffer, y * w * 4, w * 4).copy(raw, y * (w * 4 + 1) + 1);
  const ih = Buffer.alloc(13); ih.writeUInt32BE(w, 0); ih.writeUInt32BE(h, 4); ih[8] = 8; ih[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", ih), chunk("IDAT", zlib.deflateSync(raw)), chunk("IEND", Buffer.alloc(0))]);
};
const hex = s => [parseInt(s.slice(1, 3), 16), parseInt(s.slice(3, 5), 16), parseInt(s.slice(5, 7), 16), 255];

// ---------------------------------------------------------------- paint the 32x32 plant (y = 0 at the top)
const S = 32, tex = new Uint8Array(S * S * 4);
const fruit = new Set();   // pixels painted by the peppers (drawn last, in front of the leaves)
let painting = null;
const put = (x, y, c) => { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= S || y >= S) return; tex.set(hex(c), (y * S + x) * 4); if (painting) fruit.add(y * S + x); };
const OUT = "#1c3a12", STEM = "#3e7424", STEMD = "#2c561a", L = ["#24501a", "#367a24", "#4f9a30", "#72bd44"], R = ["#6a0e0c", "#a8180f", "#d8291a", "#f05236", "#ff9a7e"], CAP = "#2f6a1e";
// stem: from the ground up to the top bud, slightly bending
for (let y = 31; y >= 6; y--) { const x = 15 + Math.round(Math.sin(y * .25) * .6); put(x, y, STEM); put(x + 1, y, y % 3 ? STEM : STEMD); }
// pointed pepper leaf: an ellipse along a direction, outlined, light midrib
const leaf = (x0, y0, ang, len, wid) => {
  const ca = Math.cos(ang), sa = Math.sin(ang), cells = [];
  for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
    const dx = x + .5 - x0, dy = y + .5 - y0, u = dx * ca + dy * sa, v = -dx * sa + dy * ca;
    if (u < 0 || u > len) continue;
    const half = wid * Math.sin(Math.PI * Math.pow(u / len, .8));   // fat near the base, pointed tip
    if (Math.abs(v) > half) continue;
    cells.push([x, y, Math.abs(v) > half - .9, v, u]);
  }
  for (const [x, y, edge, v, u] of cells) put(x, y, edge ? OUT : Math.abs(v) < .5 && u > 1 ? L[3] : v < 0 ? L[2] : L[1]);
};
leaf(16, 26, Math.PI * 1.12, 12, 3.4);   // lower left
leaf(16, 24, -Math.PI * .1, 12, 3.4);    // lower right
leaf(16, 18, Math.PI * 1.22, 10.5, 3.1); // middle left
leaf(16, 16, -Math.PI * .2, 10.5, 3.1);  // middle right
leaf(16, 11, Math.PI * 1.35, 8, 2.6);    // top left
leaf(16, 10, -Math.PI * .34, 8, 2.6);    // top right
leaf(16, 8, -Math.PI * .5, 6, 2.2);      // top bud
// hanging pepper: green cap + long red body, curved a little, outlined, glossy streak on the left side
const pepper = (x0, y0, len, bend) => {
  for (let x = -1; x <= 1; x++) put(x0 + x, y0, CAP); put(x0, y0 - 1, CAP); put(x0 - 1, y0 + 1, CAP); put(x0 + 1, y0 + 1, CAP);
  for (let t = 0; t <= len; t++) {
    const y = y0 + 1 + t, cx = x0 + bend * (t / len) ** 2, w = t < len * .55 ? 1.6 : t < len * .8 ? 1.1 : .6;
    for (let x = Math.floor(cx - w - .5); x <= Math.ceil(cx + w + .5); x++) {
      const d = x + .5 - (cx + .5);
      if (Math.abs(d) > w + .5) continue;
      put(x, y, Math.abs(d) > w - .5 || t === len ? R[0] : d < -w * .3 && t > 0 && t < len - 2 ? R[4] : d < .2 ? R[3] : R[2]);
    }
  }
};
painting = true;
pepper(8, 13, 10, -1.2);   // left (hangs from the middle leaves)
pepper(24, 11, 10, 1.4);   // right
pepper(18, 16, 8, .6);     // middle, a little lower
painting = null;
// peppers sit in front of the leaves: a dark outline around each pepper where it covers a leaf, plus a soft shadow cast on the
// leaf to the lower right, so the overlap reads as "the pepper hangs in front"
{
  const isFruit = (x, y) => x >= 0 && y >= 0 && x < S && y < S && fruit.has(y * S + x);
  const shadeAt = [];
  for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
    const p = (y * S + x) * 4; if (!tex[p + 3] || isFruit(x, y)) continue;
    const touch = isFruit(x - 1, y) || isFruit(x + 1, y) || isFruit(x, y - 1) || isFruit(x, y + 1);
    const cast = isFruit(x - 1, y - 1) || isFruit(x - 1, y) || isFruit(x, y - 1);
    if (touch) shadeAt.push([x, y, OUT]); else if (cast || isFruit(x - 2, y - 1) || isFruit(x - 1, y - 2)) shadeAt.push([x, y, L[0]]);
  }
  for (const [x, y, c] of shadeAt) tex.set(hex(c), (y * S + x) * 4);
}
// where a leaf pixel pokes out at the outer edge of the side peppers lower ends, it is painted in the pepper outline colour instead
{
  const isFruit = (x, y) => x >= 0 && y >= 0 && x < S && y < S && fruit.has(y * S + x);
  for (const [x0, x1, y0, y1] of [[2, 6, 18, 24], [27, 30, 15, 22]])
    for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
      const p = (y * S + x) * 4;
      if (!tex[p + 3] || isFruit(x, y)) continue;
      if (isFruit(x + 1, y) || isFruit(x - 1, y) || isFruit(x, y - 1) || isFruit(x + 1, y - 1) || isFruit(x - 1, y - 1)) tex.set(hex(R[0]), p);
    }
}
// hand touch-up: the dark seam inside the left pepper where its body narrows to the tip -> pepper red (connects to the tip)
tex.set(hex(R[3]), (22 * S + 7) * 4);
fs.mkdirSync(path.join(here, "crops/textures/item"), { recursive: true });
fs.mkdirSync(path.join(here, "crops/models/item"), { recursive: true });
fs.writeFileSync(path.join(here, "crops/textures/item/pepper_crop.png"), png(S, S, tex));
// the vanilla cross: two full planes at 45 deg (block/cross), so it looks like wheat / carrots in game
const plane = (from, to) => ({ from, to, shade: false, rotation: { origin: [8, 8, 8], axis: "y", angle: 45, rescale: true },
  faces: { north: { uv: [0, 0, 16, 16], texture: "#cross" }, south: { uv: [0, 0, 16, 16], texture: "#cross" } } });
const plane2 = (from, to) => ({ from, to, shade: false, rotation: { origin: [8, 8, 8], axis: "y", angle: 45, rescale: true },
  faces: { east: { uv: [0, 0, 16, 16], texture: "#cross" }, west: { uv: [0, 0, 16, 16], texture: "#cross" } } });
fs.writeFileSync(path.join(here, "crops/models/item/pepper_crop.json"), JSON.stringify({ ambientocclusion: false,
  textures: { cross: "pipifacilities:item/pepper_crop", particle: "pipifacilities:item/pepper_crop" },
  elements: [plane([.8, 0, 8], [15.2, 16, 8]), plane2([8, 0, .8], [8, 16, 15.2])] }, null, 1));

// ---------------------------------------------------------------- preview: flat texture (x8) | crossed planes in a 3/4 view
const W = 640, H = 300, img = new Uint8Array(W * H * 4), zb = new Float32Array(W * H).fill(1e9);
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) img.set(x < 300 ? (((x >> 4) + (y >> 4)) % 2 ? [205, 205, 210, 255] : [228, 228, 232, 255]) : [128, 158, 98, 255], (y * W + x) * 4);
for (let y = 0; y < S * 8; y++) for (let x = 0; x < S * 8; x++) { const p = ((y >> 3) * S + (x >> 3)) * 4; if (tex[p + 3]) img.set([tex[p], tex[p + 1], tex[p + 2], 255], ((y + 22) * W + x + 22) * 4); }
// 3D: plane A spans x from -1..1 at z=0 then rotated 45; plane B spans z; camera iso from (+x,+z)
const proj = (X, Y, Z) => { const sx = (X - Z) * .866, sy = (X + Z) * .5 * .55 - Y; return [470 + sx * 190, 282 + sy * 190, -(X + Z)]; };
const planes = [[1, 0], [0, 1]].map(([ax, az]) => ({ ax, az }));
for (const [k, ang] of [[0, Math.PI / 4], [1, -Math.PI / 4]]) {
  const dx = Math.cos(ang), dz = Math.sin(ang);
  for (let v = 0; v < S; v += .08) for (let u = 0; u < S; u += .08) {
    const p = ((Math.floor(v) * S) + Math.floor(u)) * 4; if (!tex[p + 3]) continue;
    const t = (u / S - .5) * 0.95 * Math.SQRT2, Y = 1 - v / S;
    const [sx, sy, z] = proj(dx * t, Y * 1.0, dz * t);
    const ix = Math.round(sx), iy = Math.round(sy); if (ix < 300 || iy < 0 || ix >= W || iy >= H) continue;
    if (z < zb[iy * W + ix]) { zb[iy * W + ix] = z; const sh = k ? .86 : 1; img.set([tex[p] * sh, tex[p + 1] * sh, tex[p + 2] * sh, 255].map(Math.round), (iy * W + ix) * 4); }
  }
}
fs.writeFileSync(path.join(here, "preview/pepper_crop.png"), png(W, H, img));
console.log("ok");
