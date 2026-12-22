// Chunky "boss" models (2026-12-21, after the user's reference video): big readable volumes of freely turned cubes, posed bones,
// soft pixel-art ramps with little noise, ragged see-through cloth edges, and ambient occlusion painted into the texels.
// Plain cubes + bones, so the .bbmodel works with the renderer the mod already has. 16 units = 1 block, facing -z, feet at y 0.
import fs from "node:fs";
import crypto from "node:crypto";
import { writePng } from "./class-icons/pngio.mjs";
import { mI, mm, mT, mS, mR, mP, fbm, h2, clamp, lerp, smooth, norm, dot, render } from "./lib-hires.mjs";
export { fbm, h2, clamp, lerp, smooth, render };

const hx = c => [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16));
const BAY = [[0, 2], [3, 1]];
/** ramp painter: t picks one of the tones (dark -> light), 2x2 dither only between neighbours */
export const tone = (ramp, t, i, j) => hx(ramp[clamp(Math.floor(clamp(t) * (ramp.length - 1) + .5 + (BAY[j & 1][i & 1] / 4 - .375) * .35), 0, ramp.length - 1)]);
export const RAMP = {
  skin: ["#1d2650", "#2c3f7c", "#3f5da6", "#5a80c6", "#7fa4dc", "#abc8ec"], skinD: ["#161c3e", "#222f62", "#304888", "#4568a8", "#6084bf"],
  char: ["#15131d", "#211e2c", "#302c3e", "#423d53", "#59536b", "#767089"], crim: ["#2c0a1a", "#4c1026", "#781a33", "#a52c40", "#cc4c50"],
  gold: ["#4a2411", "#7f4716", "#b8761f", "#e3a835", "#f8d463", "#fff2ab"], iron: ["#181a26", "#2a2e3f", "#424a5f", "#626d84", "#8c98ac", "#bcc6d2"],
  hair: ["#59607e", "#7f88a5", "#a9b2c8", "#cfd6e2", "#edf1f5", "#ffffff"], bone: ["#4b3a35", "#7d6552", "#b39a78", "#dcc9a2", "#f5ecd0"],
  wrap: ["#42383f", "#65575a", "#8f7e78", "#b7a694", "#d8cbb2"], leather: ["#1e1013", "#361d1b", "#553024", "#784a31", "#9d6b45"],
  porc: ["#74788f", "#a3a8b9", "#cfd3da", "#eceeee", "#ffffff"], soul: ["#1b9a55", "#37d976", "#7dff9a", "#c9ffd4", "#ffffff"],
};
/** soft volume shading for one face: light from above, bright upper-left rim, a few big blotches */
const vol = (f, i, j, w, h, x, y, z, k = 1) => { const v = h > 1 ? j / (h - 1) : .5, u = w > 1 ? i / (w - 1) : .5; let t = f === "up" ? .8 : f === "down" ? .16 : .66 - .3 * v - Math.abs(u - .42) * .16; t += (fbm(x * .22 + 9, y * .2 + z * .2, 3, 2) - .5) * .34 * k; if (f !== "down" && w > 3 && h > 3) { if (j === 0) t += .14; else if (j === h - 1) t -= .12; if (i === w - 1) t -= .07; } return t; };
export const mat = (r, o = {}) => (x, y, z, f, i, j, w, h) => { let t = vol(f, i, j, w, h, x, y, z, o.k ?? 1) + (o.t ?? 0); if (o.fn) { const q = o.fn(x, y, z, f, i, j, w, h); if (q === null || Array.isArray(q)) return q; if (typeof q === "string") return hx(q); t += q; } return tone(RAMP[r] ?? r, t, i, j); };
/** cloth: long vertical folds; rag = torn lower edge (units), hem = trim ramp */
export const cloth = (r, o = {}) => (x, y, z, f, i, j, w, h) => {
  const side = f === "up" || f === "down", s = (f === "north" || f === "south") ? x : z, fold = Math.sin(s * (o.f ?? 1.5) + Math.sin(y * .22) * 1.1 + (o.p ?? 0));
  if (o.rag && f === "down") return null;
  if (o.rag && !side) { const c = i >> 1, cut = Math.round((h2(c, 7, o.s ?? 1) * .7 + .3 * h2(i, 3, o.s ?? 1)) * o.rag * 2); if (j >= h - cut) return null; if (o.hem && j >= h - cut - 1 && h2(c, 11) > .3) return tone(RAMP[r], .1, i, j); }
  if (o.hem && !side && j >= (o.hemAt ?? h - 4) && j < (o.hemAt ?? h - 4) + 2) return tone(RAMP[o.hem], .55 + fold * .2 - (j & 1) * .1, i, j);
  return tone(RAMP[r], vol(f, i, j, w, h, x, y, z, .6) + fold * .17 + (o.t ?? 0) - (side ? 0 : .12 * j / h), i, j);
};
/** wrapped bandage: slanted strips */
export const wrap = (r = "wrap") => (x, y, z, f, i, j, w, h) => { const q = ((j + Math.floor(i * .3)) % 5 + 5) % 5; return tone(RAMP[r], vol(f, i, j, w, h, x, y, z, .6) + (q === 0 ? .16 : q === 4 ? -.3 : 0), i, j); };
/** pixel picture on the north face (rows of characters), other faces = base */
export const pic = (rows, pal, base, face = "north") => (x, y, z, f, i, j, w, h) => { if (f === face) { const c = rows[Math.min(rows.length - 1, Math.floor(j / h * rows.length))][Math.floor(i / w * rows[0].length)], p = pal[c]; if (p === null) return null; if (p) return typeof p === "function" ? p(x, y, z, f, i, j, w, h) : hx(p); } return base(x, y, z, f, i, j, w, h); };

const NR = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
export class Blocks {
  constructor(name, { T = 512, D = 2 } = {}) { Object.assign(this, { name, T, D, px: Buffer.alloc(T * T * 4), sh: [], top: 0, cubes: [], bones: [] }); this.stack = [this.mk("root", [0, 0, 0], [0, 0, 0], null)]; }
  mk(name, origin, rot, parent) { const b = { name, origin, rot, parent, uuid: crypto.randomUUID(), kids: [] }; this.bones.push(b); parent?.kids.push(b); return b; }
  /** posed bone: everything made inside fn belongs to it */
  dy = 0;
  bone(name, origin, rot, fn) { origin = [origin[0], origin[1] + this.dy, origin[2]]; this.stack.push(this.mk(name, origin, rot, this.stack.at(-1))); fn(this); this.stack.pop(); return this; }
  c(name, a, b, paint, rot = null, piv = null) { const up = p => [p[0], p[1] + this.dy, p[2]]; a = up(a); b = up(b); piv = piv && up(piv); const c = { name, a, b, paint, rot, piv: piv ?? a.map((v, i) => (v + b[i]) / 2), D: this.Dc, bone: this.stack.at(-1), uuid: crypto.randomUUID() }; c.bone.kids.push(c); this.cubes.push(c); return this; }
  /** right-side (+x) coordinates, mirrored for s = -1 */
  side(s, name, a, b, paint, rot, piv) { return s > 0 ? this.c(name, a, b, paint, rot, piv) : this.c(name, [-b[0], a[1], a[2]], [-a[0], b[1], b[2]], paint, rot && [rot[0], -rot[1], -rot[2]], piv && [-piv[0], piv[1], piv[2]]); }
  s(...q) { this.side(-1, ...q); return this.side(1, ...q); }
  alloc(w, h) { let best = null; for (const s of this.sh) if (s.h >= h && s.h <= h * 1.6 + 3 && s.u + w <= this.T && (!best || s.h < best.h)) best = s; if (!best) { if (this.top + h > this.T) throw new Error("texture full"); best = { v: this.top, h, u: 0 }; this.top += h; this.sh.push(best); } const r = [best.u, best.v]; best.u += w; return r; }
  mats(pose = {}) { const out = new Map(); for (const b of this.bones) { const p = pose[b.name] ?? {}, r = b.rot.map((v, i) => v + (p.r?.[i] ?? 0)), t = p.t ?? [0, 0, 0], o = b.origin; out.set(b, mm(b.parent ? out.get(b.parent) : mI(), mm(mT(o[0] + t[0], o[1] + t[1], o[2] + t[2]), mm(mm(mm(mR("z", r[2]), mm(mR("y", r[1]), mR("x", r[0]))), mS(...(p.s ?? [1, 1, 1]))), mT(-o[0], -o[1], -o[2]))))); } return out; }
  cm(c, M) { const m = M.get(c.bone); return c.rot ? mm(m, mm(mT(...c.piv), mm(mm(mR("z", c.rot[2]), mm(mR("y", c.rot[1]), mR("x", c.rot[0]))), mT(...c.piv.map(v => -v))))) : m; }
  /** paint every face, then darken creases (ambient occlusion in the rest pose, stepped like hand-painted shadow) */
  finish({ cell = .5, ao = .72, lo = [-46, -4, -46], N = [184, 150, 184] } = {}) {
    const M = this.mats(), occ = new Uint8Array(N[0] * N[1] * N[2]);
    const ix = p => { const q = p.map((v, i) => Math.floor((v - lo[i]) / cell)); return q.some((v, i) => v < 0 || v >= N[i]) ? -1 : (q[2] * N[1] + q[1]) * N[0] + q[0]; };
    const glow = c => { for (let b = c.bone; b; b = b.parent) if (b.name.endsWith("_glow")) return true; return false; };
    for (const c of this.cubes) { c.m = this.cm(c, M); c.glow = glow(c); if (c.glow) continue; const n = c.a.map((v, i) => Math.max(1, Math.ceil((c.b[i] - v) / cell * 1.3))); for (let i = 0; i <= n[0]; i++) for (let j = 0; j <= n[1]; j++) for (let k = 0; k <= n[2]; k++) { const q = ix(mP(c.m, [lerp(c.a[0], c.b[0], i / n[0]), lerp(c.a[1], c.b[1], j / n[1]), lerp(c.a[2], c.b[2], k / n[2])])); if (q >= 0) occ[q] = 1; } }
    const dirs = Array.from({ length: 40 }, (_, i) => { const y = 1 - (i + .5) / 20, r = Math.sqrt(1 - y * y), a = i * 2.39996; return [Math.cos(a) * r, y, Math.sin(a) * r]; });
    for (const c of this.cubes) {
      const [w, h, d] = [0, 1, 2].map(i => Math.max(1, Math.round((c.b[i] - c.a[i]) * (c.D ?? this.D)))), [u0, v0] = this.alloc(2 * (w + d), d + h), [fx, fy, fz] = c.a, [tx, ty, tz] = c.b, sx = (tx - fx) / w, sy = (ty - fy) / h, sz = (tz - fz) / d;
      const fc = { up: [d, 0, w, d], down: [d + w, 0, w, d], east: [0, d, d, h], north: [d, d, w, h], west: [d + w, d, d, h], south: [2 * d + w, d, w, h] };
      const pos = { north: (a, b) => [tx - a * sx, ty - b * sy, fz], south: (a, b) => [fx + a * sx, ty - b * sy, tz], east: (a, b) => [tx, ty - b * sy, tz - a * sz], west: (a, b) => [fx, ty - b * sy, fz + a * sz], up: (a, b) => [fx + a * sx, ty, fz + b * sz], down: (a, b) => [fx + a * sx, fy, tz - b * sz] };
      c.uv = {}; for (const [f, [u, v, W, H]] of Object.entries(fc)) {
        c.uv[f] = [u0 + u, v0 + v, u0 + u + W, v0 + v + H]; const m = c.m, n0 = NR[f], n = norm([0, 1, 2].map(i => m[i * 4] * n0[0] + m[i * 4 + 1] * n0[1] + m[i * 4 + 2] * n0[2])), ds = dirs.map(q => [q, dot(q, n)]).filter(q => q[1] > .15);
        for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) { const p = pos[f](i + .5, j + .5), col = c.paint(...p, f, i, j, W, H); if (!col) continue; let k = 1;
          if (!c.glow && !col[3]) { const q = mP(m, p); let s = 0, t = 0; for (const [g, cs] of ds) { t += cs; for (let e = 0; e < 8; e++) { const r = 1 + e * .75, o = ix([q[0] + n[0] * .55 + g[0] * r, q[1] + n[1] * .55 + g[1] * r, q[2] + n[2] * .55 + g[2] * r]); if (o >= 0 && occ[o]) { s += cs * (1 - e / 11); break; } } } k = 1 - ao * Math.round(clamp(s / t * 1.1) * 7 + (BAY[j & 1][i & 1] / 4 - .375) * .6) / 7; }
          const o = ((v0 + v + j) * this.T + u0 + u + i) * 4; this.px[o] = clamp(col[0] * k, 0, 255); this.px[o + 1] = clamp(col[1] * (k * .97 + .03), 0, 255); this.px[o + 2] = clamp(col[2] * (k * .86 + .14), 0, 255); this.px[o + 3] = 255; }
      } }
    return this;
  }
  /** quads for lib-hires render(), optionally posed: { bone: { r:[x,y,z], t:[x,y,z] } } */
  scene(pose, extra = []) {
    const M = this.mats(pose), V = [], T = this.T;
    for (const c of this.cubes) { const m = this.cm(c, M), [x, y, z] = c.a, [X, Y, Z] = c.b;
      const F = { north: [[X, Y, z], [x, Y, z], [x, y, z], [X, y, z]], south: [[x, Y, Z], [X, Y, Z], [X, y, Z], [x, y, Z]], east: [[X, Y, Z], [X, Y, z], [X, y, z], [X, y, Z]], west: [[x, Y, z], [x, Y, Z], [x, y, Z], [x, y, z]], up: [[x, Y, z], [X, Y, z], [X, Y, Z], [x, Y, Z]], down: [[x, y, Z], [X, y, Z], [X, y, z], [x, y, z]] };
      for (const f in F) { const [a, b, e, g] = c.uv[f], n0 = NR[f], n = [0, 1, 2].map(i => m[i * 4] * n0[0] + m[i * 4 + 1] * n0[1] + m[i * 4 + 2] * n0[2]), uv = [[a, b], [e, b], [e, g], [a, g]]; F[f].forEach((p, i) => V.push([...mP(m, p), ...n, uv[i][0] / T, uv[i][1] / T, 1, 1, 1, c.glow ? 1 : 0])); } }
    return { tex: this.px, texSize: T, bones: [{ name: "r", origin: [0, 0, 0], parent: null, v: V }] };
  }
  save(file, animations = []) {
    // borrowed animations point at bones by uuid: re-key them to ours
    animations = animations.map(a => ({ ...a, animators: Object.fromEntries(Object.values(a.animators || {}).map(v => [this.bones.find(b => b.name === v.name)?.uuid ?? crypto.randomUUID(), v])) }));
    const F = c => Object.fromEntries(Object.entries(c.uv).map(([f, uv]) => [f, { uv, texture: 0 }])), out = b => ({ name: b.name, uuid: b.uuid, origin: b.origin, rotation: b.rot, visibility: true, children: b.kids.map(k => k.kids ? out(k) : k.uuid) });
    fs.writeFileSync(file, JSON.stringify({ meta: { format_version: "4.10", model_format: "free" }, name: this.name, box_uv: false, resolution: { width: this.T, height: this.T }, elements: this.cubes.map(c => ({ name: c.name, uuid: c.uuid, type: "cube", from: c.a, to: c.b, origin: c.piv, rotation: c.rot ?? [0, 0, 0], faces: F(c) })), outliner: [out(this.bones[0])], textures: [{ name: this.name, id: "0", source: "data:image/png;base64," + writePng(this.px, this.T, this.T).toString("base64") }], animations }));
  }
}
