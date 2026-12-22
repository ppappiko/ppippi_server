// 소원 문양: the 15 call-out symbols of the Ahamkara raid (own designs, Korean wish / folk motifs; one plain spoken word each).
// Every symbol has a different outline, so it can be named across the room. 48x48 pixel stone tablets in three states: dim, lit, clean.
//   node make-ahamkara-symbols.mjs  -> preview/ahamkara/symbols/<id>_{dim,lit,clean}.png + symbols.json, and symbols_raw.png (sheet)
import fs from "node:fs"; import path from "node:path"; import { fileURLToPath } from "node:url";
import { writePng } from "./class-icons/pngio.mjs"; import { h2, fbm, clamp } from "./lib-hires.mjs";
const DST = path.join(path.dirname(fileURLToPath(import.meta.url)), "preview/ahamkara/symbols"); fs.mkdirSync(DST, { recursive: true });
const PI = Math.PI, N = 48, SS = 4, R = 100; // shapes live in a 100 x 100 box, y down
class Ink { // add / cut boolean shapes, later sampled per pixel
  ops = []; put(f, v) { this.ops.push([f, v]); return this; } at(x, y) { let v = 0; for (const [f, s] of this.ops) if (f(x, y)) v = s; return v; }
  c(x, y, r, v = 1) { return this.put((a, b) => (a - x) ** 2 + (b - y) ** 2 < r * r, v); } e(x, y, rx, ry, v = 1) { return this.put((a, b) => ((a - x) / rx) ** 2 + ((b - y) / ry) ** 2 < 1, v); }
  r(x, y, X, Y, v = 1) { return this.put((a, b) => a >= x && a < X && b >= y && b < Y, v); }
  p(pts, v = 1) { return this.put((x, y) => { let q = false; for (let i = 0, j = pts.length - 1; i < pts.length; j = i++) { const [a, b] = pts[i], [c, d] = pts[j]; if (b > y !== d > y && x < (c - a) * (y - b) / (d - b) + a) q = !q; } return q; }, v); }
  l(pts, w, v = 1) { for (let i = 1; i < pts.length; i++) { const [a, b] = pts[i - 1], [c, d] = pts[i], L = (c - a) ** 2 + (d - b) ** 2 || 1; this.put((x, y) => { const t = clamp(((x - a) * (c - a) + (y - b) * (d - b)) / L); return Math.hypot(x - a - t * (c - a), y - b - t * (d - b)) < w / 2; }, v); } return this; }
  m(fn) { fn(x => x); fn(x => 100 - x); return this; } // left-right mirrored
}
const arc = (x, y, r, a, b, n = 24) => Array.from({ length: n + 1 }, (_, i) => { const t = (a + (b - a) * i / n) * PI / 180; return [x + Math.cos(t) * r, y + Math.sin(t) * r]; });
const petal = (x, y, a, L, w) => { const c = Math.cos(a), s = Math.sin(a), q = (u, v) => [x + c * u - s * v, y + s * u + c * v]; return Array.from({ length: 21 }, (_, i) => i / 20).flatMap(t => [q(t * L, Math.sin(t ** .8 * PI) * w)]).concat(Array.from({ length: 21 }, (_, i) => 1 - i / 20).map(t => q(t * L, -Math.sin(t ** .8 * PI) * w))); };
export const SYMBOLS = {
  sun: ["해", k => { k.c(50, 50, 22); for (let q = 0; q < 8; q++) { const a = q * PI / 4, c = Math.cos(a), s = Math.sin(a); k.p([[50 + c * 29 - s * 8, 50 + s * 29 + c * 8], [50 + c * 47, 50 + s * 47], [50 + c * 29 + s * 8, 50 + s * 29 - c * 8]]); } }],
  moon: ["달", k => { k.c(46, 50, 38).c(62, 42, 32, 0).c(70, 46, 6); }],
  star: ["별", k => k.p(Array.from({ length: 10 }, (_, i) => { const a = -PI / 2 + i * PI / 5, r = i & 1 ? 18 : 46; return [50 + Math.cos(a) * r, 53 + Math.sin(a) * r]; }))],
  cloud: ["구름", k => { k.c(28, 55, 18).c(50, 40, 22).c(73, 53, 19).r(26, 52, 75, 73); k.l(arc(46, 58, 13, 200, 330), 5, 0).l([[20, 84], [62, 84]], 7).l([[72, 84], [84, 84]], 7); }],
  mountain: ["산", k => { k.p([[4, 82], [36, 18], [56, 58], [68, 38], [96, 82]]).l([[22, 47], [30, 40], [36, 48], [42, 40], [50, 47]], 5, 0); }],
  wave: ["파도", k => { k.p([[4, 84], [8, 56], [22, 30], [46, 16], [72, 22], [84, 42], [78, 56], [68, 52], [66, 40], [54, 38], [46, 50], [52, 68], [72, 76], [96, 74], [96, 84]]).l(arc(42, 60, 26, 200, 262), 5, 0).c(90, 24, 5).c(92, 52, 4); }],
  lotus: ["연꽃", k => { for (const a of [-160, -20]) k.p(petal(50, 76, a * PI / 180, 46, 11)); for (const a of [-130, -50]) k.p(petal(50, 80, a * PI / 180, 58, 15), 0).p(petal(50, 78, a * PI / 180, 54, 11)); k.p(petal(50, 82, -PI / 2, 74, 20), 0).p(petal(50, 78, -PI / 2, 64, 15)).l([[26, 90], [74, 90]], 7); }],
  butterfly: ["나비", k => { k.m(m => k.p([[m(47), 50], [m(40), 26], [m(18), 12], [m(4), 22], [m(8), 46], [m(26), 56]]).p([[m(47), 54], [m(26), 60], [m(14), 74], [m(24), 90], [m(40), 82]]).c(m(20), 32, 7, 0).c(m(28), 74, 5, 0).l([[m(49), 26], [m(42), 10]], 4)); k.l([[50, 28], [50, 84]], 13, 0).l([[50, 28], [50, 80]], 7); }],
  turtle: ["거북", k => { k.m(m => k.e(m(19), 34, 11, 9).e(m(21), 74, 10, 9)); k.c(50, 15, 11).p([[44, 82], [56, 82], [50, 98]]).e(50, 54, 33, 34, 0).e(50, 54, 28, 30); k.p([[50, 38], [63, 46], [63, 62], [50, 70], [37, 62], [37, 46]], 0).p([[50, 44], [58, 49], [58, 59], [50, 64], [42, 59], [42, 49]]); }],
  gourd: ["호리병", k => { k.c(50, 70, 26).c(50, 36, 17).r(45, 8, 55, 24).l([[50, 12], [64, 6]], 6); k.r(20, 44, 80, 57, 0).l([[34, 50.5], [70, 50.5]], 6).l([[70, 50], [84, 58], [82, 74]], 5); }],
  bell: ["종", k => { k.l(arc(50, 16, 8, 0, 360), 6); k.p([[36, 24], [64, 24], [72, 40], [76, 68], [86, 78], [14, 78], [24, 68], [28, 40]]).r(24, 46, 76, 51, 0).r(20, 63, 80, 67, 0).c(50, 87, 9); }],
  key: ["열쇠", k => { k.c(28, 50, 22).c(28, 50, 10, 0).r(48, 45, 96, 55).r(72, 53, 80, 74).r(86, 53, 94, 68); }],
  fan: ["부채", k => { k.p([[50, 88], ...arc(50, 84, 68, -158, -22)]).c(50, 84, 26, 0); for (let q = 0; q < 7; q++) { const a = (-152 + q * 20.7) * PI / 180, b = a + 5.2 * PI / 180; k.l([[50, 84], [50 + Math.cos(a + .02) * 30, 84 + Math.sin(a + .02) * 30]], 4); if (q) k.l([[50 + Math.cos(a) * 30, 84 + Math.sin(a) * 30], [50 + Math.cos(a) * 72, 84 + Math.sin(a) * 72]], 3.4, 0); } k.c(50, 84, 7); }],
  lantern: ["등불", k => { k.l([[50, 4], [50, 14]], 5).r(34, 12, 66, 20).e(50, 45, 32, 25).r(34, 70, 66, 78).r(43, 78, 47, 96).r(53, 78, 57, 96); k.r(48, 19, 52, 71, 0).e(50, 45, 18, 26, 0).e(50, 45, 14, 25).p([[50, 28], [58, 46], [50, 58], [42, 46]], 0); }],
  pouch: ["복주머니", k => { k.p([[30, 8], [42, 14], [50, 6], [58, 14], [70, 8], [64, 30], [36, 30]]).r(28, 30, 72, 36, 0).p([[36, 36], [64, 36], [84, 58], [84, 78], [70, 92], [30, 92], [16, 78], [16, 58]]).c(50, 65, 14, 0).p([[50, 55], [60, 65], [50, 75], [40, 65]]).l([[70, 32], [88, 28]], 5).l([[30, 32], [12, 28]], 5); }],
};
const mixc = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t), hx = c => [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16));
const PAL = { dim: { hi: "#8d7278", lo: "#5a434c", edge: "#1a1018", rim: ["#5b3d1c", "#8a6428", "#b98d3e"], halo: 0 }, lit: { hi: "#fff2b0", lo: "#ff9a26", edge: "#8a2a10", rim: ["#8a5516", "#d49a2e", "#ffe07a"], halo: 1, gc: "#ff7a1a" }, clean: { hi: "#f2ffff", lo: "#58d6ea", edge: "#125a78", rim: ["#8a5516", "#d49a2e", "#ffe07a"], halo: 1, gc: "#2aa8d8" } };
function tablet(shape, state) {
  const k = new Ink(); shape(k); const P = PAL[state], px = Buffer.alloc(N * N * 4), G = 34, o = (N - G) / 2, cov = Array.from({ length: N }, (_, y) => Array.from({ length: N }, (_, x) => { let s = 0; for (let j = 0; j < SS; j++) for (let i = 0; i < SS; i++) { const u = (x - o + (i + .5) / SS) / G * R, v = (y - o + (j + .5) / SS) / G * R; if (u >= -2 && v >= -2 && u < 102 && v < 102) s += k.at(u, v); } return s / SS / SS >= .5; }));
  const on = (x, y) => cov[y]?.[x] ?? false;
  for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
    const e = Math.min(x, y, N - 1 - x, N - 1 - y), corner = Math.min(x, N - 1 - x) + Math.min(y, N - 1 - y); if (corner < 5) continue; let c;
    const tl = x + y < N; if (e < 1 || corner < 6) c = hx(P.rim[0]); else if (e < 3 || corner < 9) c = hx(P.rim[tl ? 2 : 1]); else if (e < 4 || corner < 10) c = hx("#170b14");
    else { c = mixc([48, 28, 40], [70, 44, 54], fbm(x * .16, y * .16, 5, 3)); if (h2(x, y, 9) > .93) c = mixc(c, [22, 10, 20], .4); if (P.halo) { let d = 9; for (let j = -5; j <= 5; j++) for (let i = -5; i <= 5; i++) if (on(x + i, y + j)) d = Math.min(d, Math.hypot(i, j)); c = mixc(c, hx(P.gc), clamp(.62 - d * .11, 0, .6)); } }
    if (on(x, y)) { const v = (y - o) / G, up = !on(x, y - 1) || !on(x - 1, y), dn = !on(x, y + 1) || !on(x + 1, y); c = mixc(hx(P.hi), hx(P.lo), clamp(v * .95 + (h2(x >> 1, y >> 1, 3) - .5) * .16)); if (state === "dim") c = up ? hx(P.edge) : dn ? hx("#7c6468") : c; else if (up) c = mixc(c, [255, 255, 255], .45); else if (dn) c = mixc(c, hx(P.edge), .3); }
    else if (state !== "dim" && (on(x, y - 1) || on(x - 1, y) || on(x + 1, y) || on(x, y + 1)) && e > 3) c = mixc(c, hx(P.edge), .75);
    const i = (y * N + x) * 4; for (let q = 0; q < 3; q++) px[i + q] = c[q]; px[i + 3] = 255;
  }
  return { px, cov };
}
const ids = Object.keys(SYMBOLS), M = {}, Z = 3, CW = 336, CH = 216, W = CW * 5, H = CH * 3, S = Buffer.alloc(W * H * 4); for (let i = 0; i < W * H; i++) S.set([26, 20, 30, 255], i * 4);
ids.forEach((id, n) => { ["lit", "dim", "clean"].forEach((st, q) => { const t = tablet(SYMBOLS[id][1], st); fs.writeFileSync(path.join(DST, `${id}_${st}.png`), writePng(t.px, N, N)); M[id] = t.cov;
  put(t.px, (n % 5) * CW + (q ? 180 : 20), Math.floor(n / 5) * CH + (q === 2 ? 112 : 14), q ? 2 : Z); }); });
function put(p, X, Y, z) { if (!z) return; for (let y = 0; y < N * z; y++) for (let x = 0; x < N * z; x++) { const s = (Math.floor(y / z) * N + Math.floor(x / z)) * 4; if (p[s + 3]) p.copy(S, ((Y + y) * W + X + x) * 4, s, s + 4); } }
fs.writeFileSync(path.join(DST, "symbols.json"), JSON.stringify(Object.fromEntries(ids.map(i => [i, SYMBOLS[i][0]])), null, 1)); fs.writeFileSync(path.join(DST, "../symbols_raw.png"), writePng(S, W, H));
// how alike are two outlines? overlap / union of the glyph pixels, best of small shifts
const pairs = []; ids.forEach((a, i) => ids.slice(i + 1).forEach(b => { let best = 0; for (let dy = -2; dy <= 2; dy++) for (let dx = -2; dx <= 2; dx++) { let n = 0, u = 0; for (let y = 2; y < N - 2; y++) for (let x = 2; x < N - 2; x++) { const p = M[a][y][x], q = M[b][y + dy][x + dx]; n += p && q; u += p || q; } best = Math.max(best, n / u); } pairs.push([best, SYMBOLS[a][0] + "-" + SYMBOLS[b][0]]); }));
console.log(ids.length, "symbols; most alike:", pairs.sort((a, b) => b[0] - a[0]).slice(0, 5).map(p => p[1] + " " + p[0].toFixed(2)).join(", "));
