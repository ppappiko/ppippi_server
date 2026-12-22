// High-detail raid models (2026-12-21): smooth meshes instead of cubes. Lofts, cloth sheets, armour shells with trims, blades,
// chains and sculpted faces, all in one painted 1024 atlas; ambient occlusion and metal reflections are baked into vertex colours,
// so the game only needs a plain textured draw. Units: 16 per block, facing -z, feet at y 0. Glow parts are full-bright.
//   const M = new Model("id"); M.bone("body", [0,16,0]); M.loft(...); M.bake(); render(M, {...})
import fs from "node:fs";
import { writePng } from "./class-icons/pngio.mjs";

// ---------------------------------------------------------------- vectors, noise
export const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]], sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], mulS = (a, s) => [a[0] * s, a[1] * s, a[2] * s];
export const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
export const norm = a => { const l = Math.hypot(...a) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };
export const lerp = (a, b, t) => a + (b - a) * t, lerp3 = (a, b, t) => [lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)];
export const clamp = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v)), smooth = (a, b, v) => { v = clamp((v - a) / (b - a)); return v * v * (3 - 2 * v); };
export const TAU = Math.PI * 2, rad = d => d * Math.PI / 180, bump = (x, c, w) => Math.exp(-(((x - c) / w) ** 2));
export const h2 = (x, y, s = 0) => { let h = Math.imul(x | 0, 374761393) ^ Math.imul(y | 0, 668265263) ^ Math.imul(s | 0, 2147483647); h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const vn = (x, y, s) => { const X = Math.floor(x), Y = Math.floor(y), u = x - X, v = y - Y, a = u * u * (3 - 2 * u), b = v * v * (3 - 2 * v); return lerp(lerp(h2(X, Y, s), h2(X + 1, Y, s), a), lerp(h2(X, Y + 1, s), h2(X + 1, Y + 1, s), a), b); };
export const fbm = (x, y, s = 0, o = 4) => { let r = 0, a = .5; for (let i = 0; i < o; i++) { r += a * vn(x, y, s + i * 7); x *= 2.03; y *= 2.03; a *= .5; } return r / (1 - Math.pow(.5, o)); };
/** catmull-rom through control rows (arrays of numbers), t in 0..1 */
export function spline(rows, t) {
  const n = rows.length - 1, f = clamp(t) * n, i = Math.min(n - 1, Math.floor(f)), s = f - i, g = k => rows[Math.max(0, Math.min(n, k))];
  const [p, a, b, q] = [g(i - 1), g(i), g(i + 1), g(i + 2)];
  return a.map((_, k) => .5 * (2 * a[k] + (b[k] - p[k]) * s + (2 * p[k] - 5 * a[k] + 4 * b[k] - q[k]) * s * s + (3 * a[k] - p[k] - 3 * b[k] + q[k]) * s * s * s));
}

// ---------------------------------------------------------------- matrices (3x4)
export const mI = () => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0];
export const mm = (a, b) => { const r = new Array(12); for (let i = 0; i < 3; i++) for (let j = 0; j < 4; j++) r[i * 4 + j] = a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + (j === 3 ? a[i * 4 + 3] : 0); return r; };
export const mT = (x, y, z) => [1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z], mS = (x, y = x, z = x) => [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0];
export const mR = (ax, d) => { const c = Math.cos(rad(d)), s = Math.sin(rad(d)); return ax === "x" ? [1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0] : ax === "y" ? [c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0] : [c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0]; };
export const mP = (m, p) => [0, 1, 2].map(i => m[i * 4] * p[0] + m[i * 4 + 1] * p[1] + m[i * 4 + 2] * p[2] + m[i * 4 + 3]);
/** place at p, turned z, y, x (deg), scaled */
export const place = (p, r = [0, 0, 0], s = 1) => mm(mT(...p), mm(mR("z", r[2]), mm(mR("y", r[1]), mm(mR("x", r[0]), Array.isArray(s) ? mS(...s) : mS(s)))));

// ---------------------------------------------------------------- material atlas: 4 x 4 tiles of 256
export const TS = 256, AT = 1024;
const hex = c => [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16));
const ramp = (stops, t) => { t = clamp(t) * (stops.length - 1); const i = Math.min(stops.length - 2, Math.floor(t)), a = hex(stops[i]), b = hex(stops[i + 1]); return lerp3(a, b, t - i); };
const vein = (x, y, s, k) => Math.abs(fbm(x * k, y * k, s, 4) - .5) * 2;
const MATS = {
  gold: (x, y) => { const n = fbm(x * 9, y * 9, 1), w = fbm(x * 40, y * 40, 2), g = fbm(x * 5, y * 5, 9); return ramp(["#5a3608", "#b87a22", "#ffcb5c", "#fff3c4"], .4 + n * .5 + (w - .5) * .25 - (g > .62 ? (g - .62) * 1.8 : 0)); },
  filigree: (x, y) => { // engraved scrolls on gold
    const u = (x * 3) % 1 - .5, v = (y * 3) % 1 - .5, r = Math.hypot(u, v), a = Math.atan2(v, u), sp = Math.abs(((r * 5.2 - a / TAU + 4) % 1) - .5), lf = Math.abs(Math.sin(a * 4)) * .16 + .3;
    const cut = r < .44 ? smooth(.0, .16, sp) : smooth(.0, .05, Math.abs(r - lf - .16)); return ramp(["#2c1804", "#a06a1c", "#ffc654", "#fff0bc"], cut * (.5 + fbm(x * 14, y * 14, 3) * .5)); },
  steel: (x, y) => { const n = fbm(x * 7, y * 7, 4), br = fbm(x * 6, y * 90, 5), sc = vein(x, y, 6, 5) < .008 ? .16 : 0, ru = fbm(x * 12, y * 12, 8); return ramp(["#1a1d2a", "#4b546a", "#98a4bc", "#e6eef8"], .24 + n * .3 + br * .28 + sc - (ru > .64 ? (ru - .64) * 1.6 : 0)); },
  black: (x, y) => { const n = fbm(x * 8, y * 8, 11), e = vein(x, y, 12, 3.2); return ramp(["#0b0a12", "#1f1c2e", "#3b3654", "#8078a6"], .24 + n * .4 + (e < .012 ? .2 : 0)); },
  cloth: (x, y) => { // damask
    const u = Math.abs(((x * 4) % 1) - .5) * 2, v = Math.abs(((y * 4) % 1) - .5) * 2, d = Math.abs(u + v - 1), f = Math.hypot(u - .5, v - .5), w = (Math.floor(x * 256) + Math.floor(y * 256)) & 1;
    return ramp(["#0d0815", "#231733", "#43305e", "#7c62a0"], .22 + fbm(x * 6, y * 6, 14) * .3 + (d < .07 ? .22 : 0) + (f < .13 ? .24 : 0) + w * .05); },
  lining: (x, y) => ramp(["#1a0510", "#4b1027", "#8c2a42", "#c96a72"], .2 + fbm(x * 5, y * 16, 15) * .55 + ((Math.floor(x * 256) & 1) * .06)),
  skin: (x, y) => { const n = fbm(x * 6, y * 6, 16), v = vein(x, y, 17, 2.6), p = fbm(x * 60, y * 60, 18); let c = ramp(["#3a3344", "#6c6478", "#a59cae", "#d6ccd6"], .3 + n * .5 + (p - .5) * .22); if (v < .035) c = lerp3(c, hex("#43335c"), .6); return c; },
  bone: (x, y) => { const n = fbm(x * 5, y * 18, 19), c = vein(x, y, 20, 4); return ramp(["#4a3a26", "#9c8660", "#d9c9a2", "#fbf4dc"], .3 + n * .7 - (c < .025 ? .4 : 0)); },
  porcelain: (x, y) => { const c = vein(x, y, 21, 2.4), c2 = vein(x, y, 23, 5.5), n = fbm(x * 5, y * 5, 22); let k = ramp(["#a9adba", "#dfe2e6", "#fbfbf8"], .35 + n * .7); if (c < .018) k = lerp3(k, hex("#4e4a5c"), .75); else if (c2 < .012) k = lerp3(k, hex("#8c889a"), .5); return k; },
  hair: (x, y) => { const s = fbm(x * 55, y * 3, 24, 3), l = fbm(x * 14, y * 2, 25, 2); return ramp(["#5d6070", "#a2a6b4", "#dfe2e8", "#ffffff"], s * .75 + l * .35 - .05); },
  leather: (x, y) => ramp(["#160d0a", "#3a251b", "#6a4731", "#a27c58"], .2 + fbm(x * 16, y * 16, 26) * .45 + fbm(x * 4, y * 4, 27) * .25),
  glow: (x, y) => { const n = fbm(x * 5, y * 5, 28); return ramp(["#1fb457", "#5dff8f", "#c9ffd9", "#ffffff"], n * 1.1); },
  chitin: (x, y) => { const r = (y * 10 + Math.sin(x * TAU) * .3) % 1, n = fbm(x * 8, y * 8, 29); return ramp(["#130d1e", "#392a52", "#6d5590", "#b7a0d2"], .14 + n * .45 + (r < .12 ? -.12 : r > .8 ? .16 : 0)); },
  fur: (x, y) => { const s = fbm(x * 60, y * 7, 30, 3), l = fbm(x * 9, y * 9, 31); return ramp(["#15121c", "#37313f", "#6d6574", "#b3a9b4"], s * .7 + l * .4 - .08); },
  blue: (x, y) => ramp(["#0d5fd8", "#3fb0ff", "#c4ecff", "#ffffff"], fbm(x * 5, y * 5, 32) * 1.1),
  ember: (x, y) => ramp(["#d43a08", "#ff8a1e", "#ffd86a", "#fffbe0"], fbm(x * 5, y * 5, 33) * 1.1),
};
const NAMES = Object.keys(MATS), GLOW = new Set(["glow", "blue", "ember"]);
let ATLAS = null;
export function atlas() {
  if (ATLAS) return ATLAS; const px = Buffer.alloc(AT * AT * 4);
  NAMES.forEach((n, k) => { const ox = (k % 4) * TS, oy = (k >> 2) * TS; for (let j = 0; j < TS; j++) for (let i = 0; i < TS; i++) { const c = MATS[n](i / TS, j / TS), o = ((oy + j) * AT + ox + i) * 4; for (let q = 0; q < 3; q++) px[o + q] = clamp(c[q], 0, 255); px[o + 3] = 255; } });
  return ATLAS = px;
}
const L1 = norm([-.45, .75, -.5]), L2 = norm([.7, .15, -.6]);
const KIND = {   // baked reflection / soft light by surface normal
  metal: n => { const d = Math.max(0, dot(n, L1)), e = Math.max(0, dot(n, L2)); return .42 + .34 * d + .6 * d ** 7 + .34 * e ** 5 + .1 * Math.abs(Math.sin(n[1] * 6 + n[0] * 3)); },
  soft: n => .7 + .3 * Math.max(0, dot(n, L1)), skin: n => .66 + .34 * (dot(n, L1) * .5 + .5), porc: n => { const d = Math.max(0, dot(n, L1)); return .74 + .16 * d + .2 * d ** 9; } };
const kindOf = m => ["gold", "filigree", "steel", "black", "chitin", "blue"].includes(m) ? "metal" : m === "skin" || m === "bone" ? "skin" : m === "porcelain" ? "porc" : "soft";
const tri = t => { t = ((t % 2) + 2) % 2; return t > 1 ? 2 - t : t; };

// ---------------------------------------------------------------- model
export class Model {
  constructor(name) { this.name = name; this.bones = []; this.stack = [mI()]; this.parts = 0; this.bone("root", [0, 0, 0], null); }
  get m() { return this.stack[this.stack.length - 1]; }
  bone(name, origin = [0, 0, 0], parent = "root") { let b = this.bones.find(q => q.name === name); if (!b) { b = { name, origin, parent, v: [], q: 0 }; this.bones.push(b); } this.cur = b; return this; }
  on(name) { this.cur = this.bones.find(q => q.name === name); if (!this.cur) throw new Error("bone " + name); return this; }
  at(mat, fn) { this.stack.push(mm(this.m, mat)); fn(this); this.stack.pop(); return this; }
  /** both sides: fn(side) written for +x */
  sym(fn) { for (const s of [1, -1]) this.at(mS(s, 1, 1), () => fn(s)); return this; }
  /** nu x nv patch; P(u,v) -> point. o: mat, ru/rv (texture repeats), closeU, flat, col(u,v,p) brightness or [r,g,b], center(v) (normals point away from it), out (fixed direction) */
  grid(nu, nv, P, o = {}) {
    this.parts++;
    const mat = o.mat ?? "cloth", k = NAMES.indexOf(mat); if (k < 0) throw new Error("material " + mat);
    const M = this.m, W = nu + 1, p = [], lp = [];
    for (let j = 0; j <= nv; j++) for (let i = 0; i <= nu; i++) { const q = P(i / nu, j / nv); lp.push(q); p.push(q && mP(M, q)); }
    const det = dot(cross([M[0], M[4], M[8]], [M[1], M[5], M[9]]), [M[2], M[6], M[10]]) < 0 ? -1 : 1;
    const N = p.map(() => [0, 0, 0]), F = []; let sign = 0;
    for (let j = 0; j < nv; j++) for (let i = 0; i < nu; i++) {
      const a = j * W + i, id = [a, a + 1, a + W + 1, a + W]; if (id.some(q => !p[q])) { F.push(null); continue; }
      const n = cross(sub(p[id[2]], p[id[0]]), sub(p[id[3]], p[id[1]])); F.push(n);
      for (const q of id) N[q] = add(N[q], n);
      const c = mulS(add(add(p[id[0]], p[id[1]]), add(p[id[2]], p[id[3]])), .25);
      if (o.center) sign += dot(n, sub(c, mP(M, o.center((j + .5) / nv)))); else if (o.out) { const d = sub(mP(M, o.out), mP(M, [0, 0, 0])); sign += dot(n, d); }
    }
    if (!o.center && !o.out) sign = det;
    sign = sign < 0 ? -1 : 1;
    if (o.closeU) for (let j = 0; j <= nv; j++) { const s = add(N[j * W], N[j * W + nu]); N[j * W] = N[j * W + nu] = s; }
    const ox = (k % 4) * TS, oy = (k >> 2) * TS, ru = o.ru ?? 1, rv = o.rv ?? 1, tu = o.tu ?? h2(this.parts, 3) , tv = o.tv ?? h2(this.parts, 5), glow = GLOW.has(mat), kd = KIND[o.kind ?? kindOf(mat)], B = this.cur;
    const uv = (i, j) => [(ox + 1.5 + tri(i / nu * ru + tu) * (TS - 3)) / AT, (oy + 1.5 + tri(j / nv * rv + tv) * (TS - 3)) / AT];
    for (let j = 0; j < nv; j++) for (let i = 0; i < nu; i++) {
      const f = F[j * nu + i]; if (!f) continue; const a = j * W + i, id = [a, a + 1, a + W + 1, a + W], ij = [[i, j], [i + 1, j], [i + 1, j + 1], [i, j + 1]];
      if (Math.hypot(...f) < 1e-7) continue;
      id.forEach((q, c) => {
        const n = mulS(norm(o.flat || Math.hypot(...N[q]) < 1e-9 ? f : N[q]), sign), t = uv(...ij[c]), cc = o.col ? o.col(ij[c][0] / nu, ij[c][1] / nv, lp[q]) : 1, s = glow ? 1 : kd(n), C = Array.isArray(cc) ? cc : [cc, cc, cc];
        B.v.push([...p[q], ...n, ...t, C[0] * s, C[1] * s, C[2] * s, glow ? 1 : 0]);
      });
      B.q++;
    }
    return this;
  }
  /** tube with elliptical, shaped cross-section. rows: control rows [x,y,z,rx,rz]; o: seg, sides, prof(angle,t)->factor, up (front of the section), cap, twist */
  loft(rows, o = {}) {
    const seg = o.seg ?? 10, sides = o.sides ?? 10, cap = o.cap ?? true, up0 = o.up ?? [0, 0, -1], C = [], FR = [];
    const at = t => spline(rows, t);
    for (let j = 0; j <= seg; j++) {
      const t = j / seg, a = at(t), T = norm(sub(at(Math.min(1, t + .01)), at(Math.max(0, t - .01))).slice(0, 3)); let up = up0;
      if (Math.abs(dot(T, up)) > .92) up = Math.abs(T[1]) > .9 ? [0, 0, -1] : [0, 1, 0];
      const X = norm(cross(T, up)), Y = norm(cross(X, T)); C.push(a); FR.push([X, Y]);
    }
    const nv = seg + (cap ? 2 : 0), J = v => cap ? clamp(Math.round(v * nv) - 1, 0, seg) : Math.round(v * nv);
    return this.grid(sides, nv, (u, v) => {
      const r = Math.round(v * nv), j = J(v), a = C[j], [X, Y] = FR[j], k = cap && (r === 0 || r === nv) ? 0 : 1, an = u * TAU + (o.twist ?? 0) * j / seg + (o.rot ?? 0), pr = o.prof ? o.prof(an, j / seg) : 1;
      return add([a[0], a[1], a[2]], add(mulS(X, Math.sin(an) * a[3] * pr * k), mulS(Y, Math.cos(an) * (a[4] ?? a[3]) * pr * k)));
    }, { ru: 1, rv: 1, ...o, closeU: !o.flat, center: v => C[J(v)].slice(0, 3), col: o.col && ((u, v, p) => o.col(u * TAU, J(v) / seg, p)) });
  }
  tube(pts, r, o = {}) { const n = pts.length - 1; return this.loft(pts.map((p, i) => { const q = typeof r === "function" ? r(i / n) : r; return [...p, q, q]; }), { mat: "gold", sides: 6, seg: n * 2, kindless: 1, ...o }); }
  ball(c, r, o = {}) { const R = Array.isArray(r) ? r : [r, r, r], su = o.sides ?? 10, sv = o.seg ?? 7; return this.grid(su, sv, (u, v) => { const a = u * TAU, b = v * Math.PI, d = o.disp ? o.disp(a, b) : 1; return [c[0] + Math.sin(a) * Math.sin(b) * R[0] * d, c[1] + Math.cos(b) * R[1] * d, c[2] - Math.cos(a) * Math.sin(b) * R[2] * d]; }, { ...o, closeU: !o.flat, center: () => c }); }
  /** faceted jewel */
  gem(c, r, h, o = {}) { return this.loft([[c[0], c[1] - h, c[2], .01], [c[0], c[1] - h * .2, c[2], r], [c[0], c[1] + h * .35, c[2], r * .8], [c[0], c[1] + h, c[2], .01]], { mat: "glow", sides: 6, seg: 3, flat: true, cap: false, ...o }); }
  /** blade / spike: diamond section along control rows [x,y,z,halfWidth,halfThick] */
  blade(rows, o = {}) { return this.loft(rows, { mat: "steel", sides: 4, seg: 8, flat: true, cap: false, ...o }); }
  /** armour shell: surface P(u,v), thickness inwards, trim tube round the border */
  shell(nu, nv, P, o = {}) {
    const th = o.th ?? .35, c = o.center ?? (() => [0, 0, 0]), inn = (u, v) => { const p = P(u, v), q = c(v); return add(p, mulS(norm(sub(q, p)), th)); };
    this.grid(nu, nv, P, { ...o, mat: o.mat ?? "steel", center: c });
    if (o.inner !== false) this.grid(Math.ceil(nu / 2), Math.ceil(nv / 2), inn, { mat: "black", center: c, col: () => .5 });
    if (o.trim) { const E = o.edges ?? "tblr", K = Math.max(nu, nv), run = f => Array.from({ length: K + 1 }, (_, i) => { const p = f(i / K), q = c(.5); return add(p, mulS(norm(sub(p, q)), .05)); });
      const T = pts => this.tube(pts, o.trim, { mat: o.tmat ?? "gold", sides: 5, seg: K, rv: 3 });
      if (E.includes("t")) T(run(t => P(t, 0))); if (E.includes("b")) T(run(t => P(t, 1))); if (E.includes("l")) T(run(t => P(0, t))); if (E.includes("r")) T(run(t => P(1, t))); }
    return this;
  }
  /** hanging chain through points */
  chain(pts, o = {}) {
    const r = o.r ?? .5, L = o.step ?? r * 1.75; let len = 0; const S = []; for (let i = 0; i <= 60; i++) S.push(spline(pts, i / 60));
    const D = [0]; for (let i = 1; i <= 60; i++) D.push(len += Math.hypot(...sub(S[i], S[i - 1])));
    const n = Math.max(1, Math.round(len / L));
    for (let k = 0; k < n; k++) { const d = (k + .5) / n * len; let i = 1; while (i < 60 && D[i] < d) i++; const c = lerp3(S[i - 1], S[i], (d - D[i - 1]) / (D[i] - D[i - 1] || 1)), T = norm(sub(S[i], S[i - 1])); let X = norm(cross(T, Math.abs(T[1]) > .9 ? [0, 0, 1] : [0, 1, 0])), Y = cross(T, X); if (k & 1) X = Y;
      const pt = a => add(c, add(mulS(T, Math.cos(a) * r * 1.25), mulS(X, Math.sin(a) * r * .75))), Z = norm(cross(T, X)), w = r * .24;
      this.grid(4, 7, (u, v) => { const a = v * TAU, b = u * TAU, o2 = norm(sub(pt(a), c)); return add(pt(a), add(mulS(o2, Math.cos(b) * w), mulS(Z, Math.sin(b) * w))); }, { mat: o.mat ?? "steel", closeU: true, center: v => pt(v * TAU) }); }
    return this;
  }
  get quads() { return this.bones.reduce((a, b) => a + b.q, 0); }

  /** ambient occlusion from a voxel grid of the whole (rest-pose) model, multiplied into the vertex colours */
  bake({ cell = .55, strength = .76, rays = 22, reach = 9 } = {}) {
    let lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9];
    for (const b of this.bones) for (const v of b.v) for (let k = 0; k < 3; k++) { lo[k] = Math.min(lo[k], v[k]); hi[k] = Math.max(hi[k], v[k]); }
    lo = lo.map(v => v - 2); const D = hi.map((v, k) => Math.ceil((v + 2 - lo[k]) / cell)), occ = new Uint8Array(D[0] * D[1] * D[2]);
    const ix = p => { const a = Math.floor((p[0] - lo[0]) / cell), b = Math.floor((p[1] - lo[1]) / cell), c = Math.floor((p[2] - lo[2]) / cell); return a < 0 || b < 0 || c < 0 || a >= D[0] || b >= D[1] || c >= D[2] ? -1 : (c * D[1] + b) * D[0] + a; };
    for (const b of this.bones) for (let i = 0; i < b.v.length; i += 4) { const q = b.v.slice(i, i + 4); if (q[0][11]) continue;
      const n = Math.min(24, Math.ceil(Math.max(Math.hypot(...sub(q[0], q[1]).slice(0, 3)), Math.hypot(...sub(q[0], q[3]).slice(0, 3)), .1) / cell * 1.5));
      for (let a = 0; a <= n; a++) for (let c = 0; c <= n; c++) { const k = ix(lerp3(lerp3(q[0], q[1], a / n), lerp3(q[3], q[2], a / n), c / n)); if (k >= 0) occ[k] = 1; } }
    const dirs = Array.from({ length: rays * 2 }, (_, i) => { const y = 1 - (i + .5) / rays, r = Math.sqrt(1 - y * y), a = i * 2.39996; return [Math.cos(a) * r, y, Math.sin(a) * r]; });
    for (const b of this.bones) for (const v of b.v) { if (v[11]) continue; const n = [v[3], v[4], v[5]]; let s = 0, w = 0;
      for (const d of dirs) { const c = dot(d, n); if (c < .12) continue; w += c; for (let k = 0; k < reach; k++) { const t = cell * (1.9 + k * 1.05), q = ix([v[0] + n[0] * cell * .5 + d[0] * t, v[1] + n[1] * cell * .5 + d[1] * t, v[2] + n[2] * cell * .5 + d[2] * t]); if (q >= 0 && occ[q]) { s += c * (1 - k / reach * .75); break; } } }
      const ao = 1 - strength * Math.min(1, s / (w || 1) * 1.05); v[8] *= ao; v[9] *= ao * .99 + .01; v[10] *= ao * .96 + .04; }
    return this;
  }
  /** compact file for the mod: bones + quad lists (12 floats per vertex) */
  save(file, anims = []) {
    const r = v => Math.round(v * 1000) / 1000;
    fs.writeFileSync(file, JSON.stringify({ format: "pipi_mesh_1", name: this.name, atlas: "raid_atlas", quads: this.quads, bones: this.bones.map(b => ({ name: b.name, parent: b.parent, origin: b.origin, v: b.v.flatMap(q => q.map((x, i) => i === 6 || i === 7 ? Math.round(x * 1e5) / 1e5 : r(x))) })), animations: anims }));
  }
}

// ---------------------------------------------------------------- animation (keys borrowed from a .bbmodel by bone name)
export function animsOf(file) { const m = JSON.parse(fs.readFileSync(file)), out = {}; for (const a of m.animations || []) { const t = {}; for (const v of Object.values(a.animators || {})) { const c = {}; for (const k of v.keyframes || []) (c[k.channel] ||= []).push([+k.time, [+k.data_points[0].x, +k.data_points[0].y, +k.data_points[0].z]]); for (const q in c) c[q].sort((x, y) => x[0] - y[0]); t[v.name] = c; } out[a.name] = { length: +a.length, t }; } return out; }
const keyAt = (ks, t) => { if (t <= ks[0][0]) return ks[0][1]; for (let i = 1; i < ks.length; i++) if (t <= ks[i][0]) return lerp3(ks[i - 1][1], ks[i][1], (t - ks[i - 1][0]) / (ks[i][0] - ks[i - 1][0] || 1)); return ks[ks.length - 1][1]; };

/** pose of a borrowed animation at t (0..1) for Blocks.scene(): Blockbench signs already applied */
export const poseAt = (a, t) => Object.fromEntries(Object.entries(a.t).map(([n, c]) => { const g = (k, d) => c[k] ? keyAt(c[k], t * a.length) : d, r = g("rotation", [0, 0, 0]), p = g("position", [0, 0, 0]); return [n, { r: [-r[0], -r[1], r[2]], t: [-p[0], p[1], p[2]], s: g("scale", [1, 1, 1]) }]; }));

// ---------------------------------------------------------------- preview: the game's entity lighting, 2x supersampled
const G1 = norm([.2, 1, -.7]), G2 = norm([-.2, 1, .7]);
export function render(M, { w = 900, h = 1000, yaw = -32, pitch = 8, zoom = 1, center = null, anim = null, t = 0, file = null, bg = [[46, 48, 60], [14, 14, 20]], glowHalo = true, halo = .45, fit = null } = {}) {
  const tex = M.tex ?? atlas(), AT = M.texSize ?? 1024, SSA = 2, WW = w * SSA, HH = h * SSA, col = new Float32Array(WW * HH * 3), zb = new Float32Array(WW * HH).fill(1e9), em = new Float32Array(WW * HH * 3);
  const mats = {}; for (const b of M.bones) { let m = b.parent ? mats[b.parent] : mI(); const c = anim?.t[b.name], g = (k, d) => c?.[k] ? keyAt(c[k], t * anim.length) : d, r = g("rotation", [0, 0, 0]), p = g("position", [0, 0, 0]), s = g("scale", [1, 1, 1]);
    m = mm(m, mT(b.origin[0] - p[0], b.origin[1] + p[1], b.origin[2] + p[2])); m = mm(m, mm(mR("z", r[2]), mm(mR("y", -r[1]), mR("x", -r[0])))); m = mm(mm(m, mS(...s)), mT(-b.origin[0], -b.origin[1], -b.origin[2])); mats[b.name] = m; }
  const V = mm(mR("x", -pitch), mR("y", yaw)), all = []; let x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
  for (const b of M.bones) { const m = mats[b.name]; for (const v of b.v) { const p = mP(m, v), n = norm([m[0] * v[3] + m[1] * v[4] + m[2] * v[5], m[4] * v[3] + m[5] * v[4] + m[6] * v[5], m[8] * v[3] + m[9] * v[4] + m[10] * v[5]]), s = mP(V, p);
    const L = v[11] ? 1 : Math.min(1, (Math.max(0, dot(n, G1)) + Math.max(0, dot(n, G2))) * .6 + .4); all.push([s[0], s[1], s[2], v[6] * AT, v[7] * AT, Math.min(1, v[8]) * L, Math.min(1, v[9]) * L, Math.min(1, v[10]) * L, v[11]]); x0 = Math.min(x0, s[0]); x1 = Math.max(x1, s[0]); y0 = Math.min(y0, s[1]); y1 = Math.max(y1, s[1]); } }
  if (fit) [x0, x1, y0, y1] = fit;
  const k = Math.min(WW * .92 / (x1 - x0), HH * .92 / (y1 - y0)) * zoom, cx = center ? center[0] : (x0 + x1) / 2, cy = center ? center[1] : (y0 + y1) / 2;
  for (const p of all) { p[0] = WW / 2 - (p[0] - cx) * k; p[1] = HH / 2 - (p[1] - cy) * k; }
  const T3 = (a, b, c) => { const X0 = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))), X1 = Math.min(WW - 1, Math.ceil(Math.max(a[0], b[0], c[0]))), Y0 = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))), Y1 = Math.min(HH - 1, Math.ceil(Math.max(a[1], b[1], c[1]))), D = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1]); if (Math.abs(D) < 1e-9) return;
    for (let y = Y0; y <= Y1; y++) for (let x = X0; x <= X1; x++) { const A = ((b[1] - c[1]) * (x + .5 - c[0]) + (c[0] - b[0]) * (y + .5 - c[1])) / D, B = ((c[1] - a[1]) * (x + .5 - c[0]) + (a[0] - c[0]) * (y + .5 - c[1])) / D, C = 1 - A - B; if (A < -1e-4 || B < -1e-4 || C < -1e-4) continue;
      const z = A * a[2] + B * b[2] + C * c[2], i = y * WW + x; if (z >= zb[i]) continue; const u = Math.floor(A * a[3] + B * b[3] + C * c[3]), v = Math.floor(A * a[4] + B * b[4] + C * c[4]), o = (clamp(v, 0, AT - 1) * AT + clamp(u, 0, AT - 1)) * 4; if (tex[o + 3] < 128) continue; zb[i] = z;
      for (let q = 0; q < 3; q++) { const r = tex[o + q] * (A * a[5 + q] + B * b[5 + q] + C * c[5 + q]); col[i * 3 + q] = r; em[i * 3 + q] = a[8] ? r : 0; } } };
  for (let i = 0; i < all.length; i += 4) { T3(all[i], all[i + 1], all[i + 2]); T3(all[i], all[i + 2], all[i + 3]); }
  const px = Buffer.alloc(w * h * 4), E = new Float32Array(w * h * 3), O = new Float32Array(w * h * 3);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const d = clamp(Math.hypot((x / w - .5) * 1.3, y / h - .45) * 1.6), g = lerp3(bg[0], bg[1], d), i = (y * w + x) * 3; for (let a = 0; a < 4; a++) { const s = (y * 2 + (a >> 1)) * WW + x * 2 + (a & 1), hit = zb[s] < 1e9; for (let q = 0; q < 3; q++) { O[i + q] += (hit ? col[s * 3 + q] : g[q]) / 4; E[i + q] += em[s * 3 + q] / 4; } } }
  if (glowHalo) { const R = Math.round(w / 90); for (const ax of [1, w]) for (let r = 0; r < 2; r++) { const S = E.slice(); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const i = y * w + x; for (let q = 0; q < 3; q++) { let s = 0; for (let d = -R; d <= R; d++) { const xx = ax === 1 ? x + d : x, yy = ax === 1 ? y : y + d; if (xx >= 0 && yy >= 0 && xx < w && yy < h) s += S[(yy * w + xx) * 3 + q]; } E[i * 3 + q] = s / (2 * R + 1); } } } }
  for (let i = 0; i < w * h; i++) { for (let q = 0; q < 3; q++) px[i * 4 + q] = clamp(O[i * 3 + q] + (glowHalo ? E[i * 3 + q] * halo : 0), 0, 255); px[i * 4 + 3] = 255; }
  if (file) fs.writeFileSync(file, writePng(px, w, h)); return { px, w, h };
}
export function sheet(cells, cols, file) { const { w, h } = cells[0], rows = Math.ceil(cells.length / cols), W = cols * w, px = Buffer.alloc(W * rows * h * 4); cells.forEach((c, n) => { for (let y = 0; y < h; y++) c.px.copy(px, ((Math.floor(n / cols) * h + y) * W + (n % cols) * w) * 4, y * w * 4, (y + 1) * w * 4); }); fs.writeFileSync(file, writePng(px, W, rows * h)); }
