// Shared kit for the pet models (2026-12-11 remake, same approach as make-void-dragon.mjs): natural animal builds from many
// rotated chunky cubes, jointed limbs and tails, and painted pixel textures (fur strands, feathers, curls, plates) at D texels per unit.
// Facing -z (north), feet at y 0, left = -x. Bones keep the names / pivots that make-pet-anims.mjs uses; extra joints are named
// *_low (knee / elbow) and *_b, *_c, *_d (follow-through), their keys are added by make-pets.mjs.
import fs from "node:fs";
import crypto from "node:crypto";
import { hash, mix, shade } from "../lib-petmodel.mjs";
import { writePng } from "../class-icons/pngio.mjs";
export { hash, mix, shade };
export const K = "#15131a", W = "#ffffff";
const hx = s => [parseInt(s.slice(1, 3), 16), parseInt(s.slice(3, 5), 16), parseInt(s.slice(5, 7), 16)];
/** write, retrying while a virus scanner briefly holds the file */
export const save = (file, data) => { for (let n = 0; ; n++) try { return fs.writeFileSync(file, data); } catch (e) { if (n > 20) throw e; Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 150); } };
const r3 = v => Math.round(v * 1000) / 1000;

export class Kit {
  constructor(name, { T = 256, D = 2 } = {}) { Object.assign(this, { name, T, D, px: Buffer.alloc(T * T * 4), shelves: [], top: 0, elements: [] }); }
  alloc(w, h) {
    let best = null;
    for (const s of this.shelves) if (s.h >= h && s.u + w <= this.T && (!best || s.h < best.h)) best = s;
    if (!best || (best.h > h * 1.7 + 4 && this.top + h <= this.T * .8)) {
      if (this.top + h <= this.T) { best = { v: this.top, h, u: 0 }; this.top += h; this.shelves.push(best); }
      else if (!best) throw new Error(this.name + ": texture full");
    }
    const at = [best.u, best.v]; best.u += w; return at;
  }
  /** one cube; rot = [x,y,z] degrees about piv (default: the cube's centre). lean back = x+, tip outwards on the right side = z- */
  c(name, from, to, paint, rot, piv) {
    if (paint.sided) paint = paint.sided(1);
    const D = this.D, [w, h, d] = [0, 1, 2].map(i => Math.max(1, Math.round((to[i] - from[i]) * D))), T = this.T;
    const [u0, v0] = this.alloc(2 * d + 2 * w, d + h), [fx, fy, fz] = from, [tx, ty, tz] = to, sx = (tx - fx) / w, sy = (ty - fy) / h, sz = (tz - fz) / d;
    const fc = { up: [d, 0, w, d], down: [d + w, 0, w, d], east: [0, d, d, h], north: [d, d, w, h], west: [d + w, d, d, h], south: [2 * d + w, d, w, h] };
    const pos = { north: (a, b) => [tx - a * sx, ty - b * sy, fz], south: (a, b) => [fx + a * sx, ty - b * sy, tz], east: (a, b) => [tx, ty - b * sy, tz - a * sz],
      west: (a, b) => [fx, ty - b * sy, fz + a * sz], up: (a, b) => [fx + a * sx, ty, fz + b * sz], down: (a, b) => [fx + a * sx, fy, tz - b * sz] };
    const faces = {};
    for (const [f, [u, v, fw, fh]] of Object.entries(fc)) {
      for (let j = 0; j < fh; j++) for (let i = 0; i < fw; i++) {
        const col = paint(...pos[f](i + .5, j + .5), f, i, j, fw, fh, D); if (!col) continue;
        const o = ((v0 + v + j) * T + u0 + u + i) * 4, [r, g, b] = hx(col); this.px[o] = r; this.px[o + 1] = g; this.px[o + 2] = b; this.px[o + 3] = 255;
      }
      faces[f] = { uv: [u0 + u, v0 + v, u0 + u + fw, v0 + v + fh], texture: 0 };
    }
    const el = { name, uuid: crypto.randomUUID(), type: "cube", from: from.map(r3), to: to.map(r3), origin: piv ?? from.map((v, i) => r3((v + to[i]) / 2)), faces };
    if (rot) el.rotation = rot;
    this.elements.push(el); return el.uuid;
  }
  /** the same cube on both sides, written for the right side (+x); paint may be side(s => painter) */
  s(name, from, to, paint, rot, piv) { return [this.side(-1, name, from, to, paint, rot, piv), this.side(1, name, from, to, paint, rot, piv)]; }
  /** one side (-1 left, 1 right) of such a pair */
  side(s, name, from, to, paint, rot, piv) {
    const p = paint.sided ? paint.sided(s) : paint, m = v => v && [v[0] * s, v[1], v[2]];
    const a = s > 0 ? from : [-to[0], from[1], from[2]], b = s > 0 ? to : [-from[0], to[1], to[2]];
    return this.c(name + (s < 0 ? "_l" : "_r"), a, b, p, rot && [rot[0], rot[1] * s, rot[2] * s], m(piv));
  }
  G(name, origin, children, rotation = [0, 0, 0]) { return { name, uuid: crypto.randomUUID(), origin, rotation, visibility: true, children: children.flat(Infinity).filter(Boolean) }; }
  /** a row of cubes growing from o along +z, each starting where the last ended: [length, half width, half height, pitch (- = up), yaw, painter] */
  chain(name, o, segs) {
    return segs.map(([len, rw, rh, rx, ry, paint], k) => {
      const id = this.c(name + k, [o[0] - rw, o[1] - rh, o[2] - (k ? Math.min(rh, rw) * .6 : 0)], [o[0] + rw, o[1] + rh, o[2] + len], paint, [rx, ry, 0], [...o]);
      const a = rx * Math.PI / 180, b = ry * Math.PI / 180;
      o = [o[0] + Math.cos(a) * Math.sin(b) * len, o[1] - Math.sin(a) * len, o[2] + Math.cos(a) * Math.cos(b) * len]; return id;
    });
  }
  write(outliner, file) {
    save(file, JSON.stringify({ meta: { format_version: "4.10", model_format: "free" }, name: this.name, box_uv: false, resolution: { width: this.T, height: this.T }, elements: this.elements, outliner,
      textures: [{ path: "", name: this.name, folder: "", namespace: "", id: "0", particle: false, render_mode: "default", source: "data:image/png;base64," + writePng(this.px, this.T, this.T).toString("base64") }], animations: [] }));
    return this.elements.length;
  }
}

// ---------------------------------------------------------------- painters: (x, y, z, face, i, j, w, h, D) -> "#rrggbb" | null
export const side = fn => ({ sided: fn });
const pick = (c, x, y, z, f) => typeof c === "function" ? c(x, y, z, f) : c;
const n3 = (x, y, z, s = 0) => hash(Math.floor(x * 2) + s * 31, Math.floor(y * 2), Math.floor(z * 2) + s);
/** light from above: tops lit, sides fall off, undersides dark, the upper rim of every side face catches light */
const lit = (c, f, i, j, w, h, k = 1) => {
  if (f === "up") return shade(c, .1 * k);
  if (f === "down") return shade(c, -.28 * k);
  let v = .05 - .2 * (j / Math.max(1, h - 1));
  if (j === 0 && h > 3) v += .09;
  if ((i === 0 || i === w - 1) && w > 3) v -= .06;
  if (f === "east" || f === "west") v -= .03;
  return shade(c, v * k);
};
/** fur: staggered strands two texels wide, a light root and a dark tip; col may be (x,y,z,face) => colour, its borders come out jagged like fur */
export const pelt = (col, { a = .13, len = 5, seed = 1 } = {}) => (x, y, z, f, i, j, w, h) => {
  const s = i >> 1, off = Math.floor(hash(s, seed, f.length) * len), q = (j + off) % len, t = hash(s, Math.floor((j + off) / len), seed + 5);
  const flatF = f === "up" || f === "down", jag = (hash(i, seed, 3) - .5) * 1.1, c = pick(col, x + (flatF ? jag * .5 : 0), y + (flatF ? 0 : jag), z + (flatF ? jag : jag * .5), f);
  let v = (t - .5) * a; if (q === len - 1) v -= a * .75; else if (q === 0) v += a * .6; if (i & 1) v -= a * .18;
  return lit(shade(c, v), f, i, j, w, h);
};
/** feathers: rows of rounded tips, each with a lit rim and a shadow above the next row */
export const plume = (col, { a = .17, W: fw = 4, H = 3 } = {}) => (x, y, z, f, i, j, w, h) => {
  const row = Math.floor(j / H), sh = (row % 2) * (fw >> 1), u = (i + sh) % fw, b = j % H, t = hash(Math.floor((i + sh) / fw), row, f.length);
  let v = (t - .5) * a * .7; if (b === H - 1) v += u === 0 ? -a * 1.3 : a * .55; else if (u === 0) v -= a * .7; else if (b === 0) v -= a * .4;
  return lit(shade(pick(col, x, y, z, f), v), f, i, j, w, h);
};
/** wool / cloud: round curls with a lit crown and a shaded lower lip */
export const curl = (col, lo, { S = 5 } = {}) => (x, y, z, f, i, j, w, h) => {
  const row = Math.floor(j / S), sh = (row % 2) * (S >> 1), u = (i + sh) % S, b = j % S, t = hash(Math.floor((i + sh) / S), row, f.length + 2);
  const dx = u - (S - 1) / 2, dy = b - (S - 1) / 2, r = Math.hypot(dx, dy) / (S / 2);
  let c = pick(col, x, y, z, f); const L = pick(lo, x, y, z, f);
  c = r > 1.02 ? mix(c, L, .85) : dy > .9 && r > .55 ? mix(c, L, .5) : dx > .9 && r > .6 ? mix(c, L, .3) : dy < -.6 && dx < .6 ? shade(c, .2) : mix(c, L, t * .16);
  return f === "down" ? mix(c, shade(L, -.2), .5) : f === "up" ? c : mix(c, L, .28 * j / h);
};
/** reptile / armour scales */
export const scale = (col, { a = .2, W: sw = 4, H = 3 } = {}) => (x, y, z, f, i, j, w, h) => {
  const row = Math.floor(j / H), sh = (row % 2) * (sw >> 1), u = (i + sh) % sw, b = j % H, t = hash(Math.floor((i + sh) / sw), row, f.length + 9);
  const v = (b === H - 1 ? -a * (u === 0 ? .5 : 1) : u === 0 ? -a * .5 : b === 0 ? a * .6 : a * .2) + (t - .5) * a * .8;
  return lit(shade(pick(col, x, y, z, f), v), f, i, j, w, h);
};
/** hard material (horn, metal, helmet, leather): bevelled, lit top-left edge, dark bottom-right edge, speckles */
export const hard = (col, { a = .16, rivet = null, grain = .06 } = {}) => (x, y, z, f, i, j, w, h) => {
  const c = pick(col, x, y, z, f); let v = (n3(x, y, z, 7) - .5) * grain * 2;
  if (w > 2 && h > 2) { if (j === 0 || i === 0) v += a; else if (j === h - 1 || i === w - 1) v -= a; else if (j === 1 && i > 1 && i < w * .6) v += a * .3; }
  if (rivet && w > 6 && h > 5 && (i === 2 || i === w - 3) && (j === 2 || j === h - 3)) return rivet;
  return f === "down" ? shade(c, v - .25) : f === "up" ? shade(c, v + .08) : shade(c, v - .12 * j / h);
};
/** wood: grain along the longer side; end = colour of the two end faces (growth rings) */
export const wood = (c, end) => (x, y, z, f, i, j, w, h) => {
  if (end && Math.abs(w - h) <= 1 && w > 2) { const r = Math.round(Math.hypot(i - (w - 1) / 2, j - (h - 1) / 2)); return r >= w / 2 - .4 ? shade(c, -.2) : r % 2 ? shade(end, -.12) : end; }
  const u = w >= h ? j : i, l = w >= h ? i : j, t = hash(u, Math.floor(l / 4), 4);
  return lit(shade(c, (t - .5) * .28 + (u % 3 === 2 ? -.12 : 0)), f, i, j, w, h, .8);
};
/** cloth: fine weave, hem = colour of the lower edge, stripe = [colour, texels] every so many rows */
export const cloth = (c, { hem, stripe, plaid } = {}) => (x, y, z, f, i, j, w, h) => {
  let k = pick(c, x, y, z, f); const flatF = f === "up" || f === "down";
  if (plaid) { const a = i % 6 < 2, b = j % 6 < 2; k = a && b ? shade(plaid, -.25) : a || b ? plaid : k; }
  if (stripe && j % stripe[1] >= stripe[1] - 2 && !flatF) k = stripe[0];
  if (hem && j === h - 1 && !flatF) return hem;
  return lit(shade(k, ((i + j) & 1 ? -.03 : .03) + (n3(x, y, z, 2) - .5) * .07), f, i, j, w, h);
};
export const glow = (c, core) => (x, y, z, f, i, j, w, h) => i > 0 && j > 0 && i < w - 1 && j < h - 1 ? core : c;
export const flat = c => () => c;
/** different painters per face */
export const faces = (map, rest) => (x, y, z, f, ...r) => (map[f] || rest)(x, y, z, f, ...r);
/** A sprite drawn as text on the given faces ('.' = see-through / the base painter); colours by letter. Written for the +x side with
 *  the first column at the outer edge, mirrored on the other side. */
export const art = (rows, pal, { on = ["north"], base = null } = {}) => side(s => (x, y, z, f, i, j, w, h, D) => {
  if (on.includes(f)) {
    const C = rows[0].length, a = Math.min(C - 1, Math.floor(i * C / w)), b = Math.min(rows.length - 1, Math.floor(j * rows.length / h)), rev = (s < 0) !== (f === "south" || f === "up" || f === "down");
    const ch = rows[b][rev ? C - 1 - a : a]; if (pal[ch]) return pal[ch];
  }
  return base ? base(x, y, z, f, i, j, w, h, D) : null;
});

// ---------------------------------------------------------------- parts
/** A pair of eyes as thin blocks let into the corner of the skull, so they read from the front and from the side.
 *  x = outer edge, y = middle, z = front plane, w x h units. slit: cat pupil, lid: colour of a half-closed upper lid, white: inner corner */
export function eyes(k, x, y, z, { w = 2, h = 2, iris = "#6b3d1a", hi = null, rim = "#1a1418", lid = null, slit = false, white = null, depth = 1.2, pupil = K, name = "eye" } = {}) {
  hi ??= mix(iris, "#ffffff", .35);
  const p = side(s => (px, py, pz, f, i, j, fw, fh) => {
    if (f === "up" || f === "down" || f === "south") return rim;
    if (f !== "north") return (f === "east") !== (s > 0) || j === 0 ? rim : (f === "east" ? i === fw - 1 : i === 0) ? (j < fh / 2 ? iris : hi) : rim;
    const inn = s > 0 ? i : fw - 1 - i;                                         // 0 = outer edge of the face, counted towards the nose
    if (j === 0) return lid ?? rim;
    if (lid && j === 1) return shade(lid, -.3);
    if (white && inn === fw - 1) return white;
    const top = lid ? 2 : 1, mid = Math.floor((fw - 1) / 2), pup = slit ? inn === mid : inn === mid || (fw > 3 && inn === mid + 1);
    if (j === top && i === (fw > 3 ? 1 : 0)) return W;                           // highlight, the same side on both eyes
    if (pup && (slit || j < fh - 1)) return pupil;
    return j >= fh - 1 ? hi : iris;
  });
  return k.s(name, [x - w, y - h / 2, z], [x, y + h / 2, z + depth], p);
}
/** Four-legged leg: shoulder / thigh, then a knee bone with shin, paw, claws. o = old pivot (hip). */
export function leg(k, name, [x, hip, z], { w = 2.4, back = false, fur, low = fur, paw = low, claw = null, knee = hip * .56, pawL = 1.1, lean = back ? -14 : 8, thigh = back ? 1.25 : 1.1, top = hip + 1.2, hoof = false } = {}) {
  const r = w / 2, t = r * thigh, L = k.G(name + "_low", [x, knee, z], [
    k.c(name + "_shin", [x - r * .72, hoof ? .9 : .5, z - r * .72], [x + r * .72, knee + .5, z + r * .72], low),
    k.c(name + "_paw", [x - r, 0, z - r - (hoof ? .1 : pawL * .6)], [x + r, hoof ? 1.5 : Math.min(1.5, knee), z + r], paw),
    ...(claw ? [-1, 0, 1].map(q => k.c(name + "_claw" + q, [x + q * r * .68 - .2, 0, z - r - pawL * .6 - .55], [x + q * r * .68 + .2, .6, z - r - pawL * .6 + .2], claw)) : [])]);
  return k.G(name, [x, hip, z], [k.c(name + "_thigh", [x - t, knee - .2, z - t * 1.15], [x + t, top, z + t * 1.15], fur, [lean, 0, 0], [x, hip, z]), L]);
}
/** all four at once: front / back leg pivots for the right side, options per pair */
export const legs = (k, f, b, o = {}, ob = {}) => [["leg_fl", -1, f, 0], ["leg_fr", 1, f, 0], ["leg_bl", -1, b, 1], ["leg_br", 1, b, 1]].map(([n, s, p, back]) => leg(k, n, [s * p[0], p[1], p[2]], { ...o, ...(back ? { back: true, ...ob } : {}) }));
