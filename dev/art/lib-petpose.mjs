// Pet (.bbmodel) at one moment of an animation -> quads for lib-render3d (same bone order and signs as PetModels.java / preview-pets.mjs).
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { readPng } from "./class-icons/pngio.mjs";
import { T, Sc, Rx, Ry, Rz, chainM } from "./lib-render3d.mjs";
const petDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../pipi-facilities/assets/pipifacilities/pets");
const num = v => (typeof v === "number" ? v : parseFloat(v) || 0);
export function load(skin) {
  const m = JSON.parse(fs.readFileSync(path.join(petDir, skin + ".bbmodel"), "utf8"));
  const tex = readPng(Buffer.from(m.textures[0].source.split(",")[1], "base64"));
  const cubes = new Map(m.elements.map(e => [e.uuid, e]));
  const bones = [];
  const walk = (o, parent) => o.map(c => {
    if (typeof c === "string") return cubes.get(c);
    const b = { name: c.name, uuid: c.uuid, origin: c.origin.map(num), rot: (c.rotation || [0, 0, 0]).map(num), visible: c.visibility !== false };
    bones.push(b); b.children = walk(c.children || [], b); return b;
  }).filter(Boolean);
  const roots = walk(m.outliner, null).filter(c => c.children);
  const anims = {};
  for (const a of m.animations || []) {
    const tracks = {};
    for (const [id, an] of Object.entries(a.animators || {})) {
      const ch = {};
      for (const k of an.keyframes || []) (ch[k.channel] ||= []).push({ t: num(k.time), v: [num(k.data_points[0].x), num(k.data_points[0].y), num(k.data_points[0].z)], i: k.interpolation || "linear" });
      for (const c in ch) ch[c].sort((x, y) => x.t - y.t);
      tracks[id] = ch;
    }
    anims[a.name] = { name: a.name, loop: a.loop || "loop", length: num(a.length), tracks };
  }
  return { skin, tex, roots, bones, anims, res: m.resolution || { width: 64, height: 64 } };
}

const cr = (p0, a, b, p3, s) => { const s2 = s * s, s3 = s2 * s; return 0.5 * (2 * a + (-p0 + b) * s + (2 * p0 - 5 * a + 4 * b - p3) * s2 + (-p0 + 3 * a - 3 * b + p3) * s3); };
function sample(ks, t, loop, len) {
  if (t <= ks[0].t) return ks[0].v;
  const last = ks[ks.length - 1]; if (t >= last.t) return last.v;
  const wrap = ks.length > 1 && Math.abs(ks[0].t) < 1e-4 && Math.abs(last.t - len) < 1e-4;
  for (let i = 0; i < ks.length - 1; i++) {
    const a = ks[i], b = ks[i + 1];
    if (t < a.t || t > b.t) continue;
    const f = b.t - a.t <= 1e-6 ? 0 : (t - a.t) / (b.t - a.t);
    if (a.i === "step") return a.v;
    if (["catmullrom", "bezier"].includes(a.i) || ["catmullrom", "bezier"].includes(b.i)) {
      const p0 = i > 0 ? ks[i - 1] : loop && wrap ? ks[ks.length - 2] : a, p3 = i + 1 < ks.length - 1 ? ks[i + 2] : loop && wrap ? ks[1] : b;
      return [0, 1, 2].map(k => cr(p0.v[k], a.v[k], b.v[k], p3.v[k], f));
    }
    return [0, 1, 2].map(k => a.v[k] + (b.v[k] - a.v[k]) * f);
  }
  return last.v;
}
function evalBone(anim, b, t) {
  const r = [0, 0, 0, 0, 0, 0, 1, 1, 1]; const ch = anim?.tracks[b.uuid]; if (!ch) return r;
  const loop = anim.loop === "loop", tt = anim.length <= 0 ? 0 : loop ? t % anim.length : Math.min(t, anim.length);
  if (ch.rotation) { const v = sample(ch.rotation, tt, loop, anim.length); r[0] = -v[0]; r[1] = -v[1]; r[2] = v[2]; }
  if (ch.position) { const v = sample(ch.position, tt, loop, anim.length); r[3] = -v[0]; r[4] = v[1]; r[5] = v[2]; }
  if (ch.scale) { const v = sample(ch.scale, tt, loop, anim.length); r[6] = v[0]; r[7] = v[1]; r[8] = v[2]; }
  return r;
}

const ap = (m, p) => [0, 1, 2].map(i => m[i * 4] * p[0] + m[i * 4 + 1] * p[1] + m[i * 4 + 2] * p[2] + m[i * 4 + 3]);
const turn = (x, y, z) => chainM(Rz(z), Ry(y), Rx(x));
const NRM = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
/** quads of the pet at time t; root = placing matrix */
export function petQuads(model, animName, t, root) {
  const anim = model.anims[animName], out = [], riding = animName.startsWith("ride");
  const cube = (c, m) => {
    if (c.name.startsWith("hitbox")) return;
    const r = (c.rotation || [0, 0, 0]).map(num), o = (c.origin || [0, 0, 0]).map(num); if (r.some(v => v)) m = chainM(m, T(...o), turn(...r), T(...o.map(v => -v)));
    const inf = num(c.inflate || 0), [x, y, z] = [0, 1, 2].map(i => Math.min(num(c.from[i]), num(c.to[i])) - inf), [X, Y, Z] = [0, 1, 2].map(i => Math.max(num(c.from[i]), num(c.to[i])) + inf);
    const V = { north: [[X, Y, z], [x, Y, z], [x, y, z], [X, y, z]], south: [[x, Y, Z], [X, Y, Z], [X, y, Z], [x, y, Z]], east: [[X, Y, Z], [X, Y, z], [X, y, z], [X, y, Z]], west: [[x, Y, z], [x, Y, Z], [x, y, Z], [x, y, z]], up: [[x, Y, z], [X, Y, z], [X, Y, Z], [x, Y, Z]], down: [[x, y, Z], [X, y, Z], [X, y, z], [x, y, z]] };
    for (const f in V) { const face = c.faces?.[f]; if (!face?.uv || face.texture == null) continue;
      const u = face.uv.map(num), q = Math.round(num(face.rotation || 0) / 90) & 3, p = V[f].map(v => ap(m, v)), o0 = ap(m, [0, 0, 0]), n = ap(m, NRM[f]).map((v, i) => v - o0[i]), L = Math.hypot(...n) || 1;
      out.push({ p: p.map((_, i) => p[(i + q) & 3]), uv: [u[0] / model.res.width * 16, u[1] / model.res.height * 16, u[2] / model.res.width * 16, u[3] / model.res.height * 16], tex: model.tex, n: n.map(v => v / L), glow: false }); }
  };
  const draw = (b, m) => {
    if (!b.visible || /_(work|eat)$/.test(b.name) || b.name.endsWith("_ride") && !riding) return;
    const a = evalBone(anim, b, t), M = chainM(m, T(b.origin[0] + a[3], b.origin[1] + a[4], b.origin[2] + a[5]), turn(b.rot[0] + a[0], b.rot[1] + a[1], b.rot[2] + a[2]), Sc(a[6], a[7], a[8]), T(...b.origin.map(v => -v)));
    for (const c of b.children) c.children ? draw(c, M) : cube(c, M);
  };
  for (const b of model.roots) draw(b, root); return out;
}
