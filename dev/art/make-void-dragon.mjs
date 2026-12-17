// 공허의 엔더 드래곤 (공허의 탑 보스) -> pipi-facilities/assets/pipifacilities/pets/void_dragon.bbmodel (geometry + texture + animations)
//   node dev/art/make-void-dragon.mjs
//   YAW=-40 PITCH=15 CELL=150 node dev/art/preview-pets.mjs void_dragon idle 2     -> dev/art/preview/pets/void_dragon_idle.png
// Our own dragon, not the vanilla one: black-violet scales, bone horns and spines, torn glowing wings, a crying-obsidian heart in the chest.
// Facing -z (north), feet at y 0. Built at HALF size (RaidMobRenderer draws it x2: 8 units = 1 block), so about 4 blocks tall,
// 16 long and 18 across the open wings. Animation names = VoidTower's states, lengths = its tick counts (20 ticks = 1 s).
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import { Model, hash, mix, shade } from "./lib-petmodel.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const file = path.resolve(here, "../pipi-facilities/assets/pipifacilities/pets/void_dragon.bbmodel");
class Dragon extends Model { set(u, v, c) { if (c) super.set(u, v, c); } }   // null = a hole (torn wings)
const m = new Dragon("void_dragon", 512);

// ---------------------------------------------------------------- paint
const SC = "#392f55", SC_L = "#66548f", SC_D = "#20182f", BELLY = "#8f80b3", BELLY_D = "#5f527f",
  BONE = "#d8cde0", BONE_D = "#8f7fa6", BONE_DD = "#4d4063", ME = "#4b1f78", ME_L = "#8b3fd0", ME_D = "#2a1148", GL = "#c86bff", GL_C = "#f6dcff";
const n3 = (x, y, z, s = 0) => hash(Math.floor(x) + s, Math.floor(y), Math.floor(z));
/** overlapping scales: 4 wide, 3 high, every other row shifted; lit top lip, dark lower edge */
const scales = (base = SC, hi = SC_L, lo = SC_D) => (x, y, z, f, i, j, w, h) => {
  const row = Math.floor(j / 3), a = (i + (row % 2) * 2) % 4, b = j % 3;
  let c = b === 2 ? mix(base, lo, a === 0 ? .15 : a === 2 ? .7 : .42) : a === 0 ? mix(base, lo, b ? .5 : .2) : b === 0 ? mix(base, hi, .22) : a === 2 ? mix(base, hi, .42) : base;
  const t = hash(Math.floor((i + (row % 2) * 2) / 4) + Math.floor(x / 9) * 7, row, Math.floor(z / 9)); c = t > .78 ? mix(c, hi, .3) : t < .25 ? mix(c, lo, .28) : c;   // each scale its own tone
  if (f === "up") c = mix(c, hi, .3); else if (f === "down") c = mix(c, lo, .5); else c = mix(c, lo, .3 * j / Math.max(1, h));
  return c;
};
/** belly plates across the underside, scales on the rest */
const bellied = (x, y, z, f, i, j, w, h) => f === "down" ? (j % 4 === 3 ? BELLY_D : mix(BELLY, BELLY_D, Math.abs(i - (w - 1) / 2) / w)) :
  f !== "up" && j >= h - 3 ? (i % 4 === 3 ? BELLY_D : mix(BELLY, BELLY_D, .35)) : scales()(x, y, z, f, i, j, w, h);
const bone = (x, y, z, f, i, j, w, h) => { const c = mix(BONE, BONE_D, n3(x, y, z, 3) * .5); return f === "down" ? BONE_D : j === h - 1 ? mix(c, BONE_DD, .4) : c; };
const horn = k => (x, y, z, f, i, j, w, h) => mix(bone(x, y, z, f, i, j, w, h), BONE_DD, k);   // k: darker towards the root
const glow = (x, y, z, f, i, j, w, h) => i > 0 && j > 0 && i < w - 1 && j < h - 1 ? GL_C : GL;
const solid = c => () => c;
const limb = (x, y, z, f, i, j, w, h) => i === 0 || i === w - 1 ? mix(SC, SC_D, .6) : mix(scales()(x, y, z, f, i, j, w, h), SC_L, .12);
/** wing skin seen from above / below: dark at the arm, violet towards the torn trailing edge, finger bones every `step` */
const skin = (step, side, deep) => (x, y, z, f, i, j, w, h) => {
  if (f !== "up" && f !== "down") return null;
  const u = side > 0 ? i : w - 1 - i, v = f === "up" ? j : h - 1 - j, k = v / h;         // u: from the body outward, v: from the arm back
  const p = u % step / step, end = h * (1 - deep * Math.sin(Math.PI * p)) - hash(u, 5, 9) * 2.4;     // scalloped between the fingers
  if (v > end) return null;
  if (k > .45 && n3(u / 2, v / 3, side, 21) > .965) return null;                                     // little holes
  const finger = u % step < 1.5;
  let c = mix(ME_D, k < .5 ? ME : ME_L, k < .5 ? k * 2 : (k - .5) * 1.5);
  if (finger) c = mix(SC, SC_L, .5);
  else if (v > end - 1.6) c = GL;
  else if (n3(u, v / 2, 4) > .86) c = mix(c, ME_L, .35); else if (n3(u, v / 2, 4) < .12) c = mix(c, ME_D, .5);
  return f === "down" ? shade(c, -.12) : c;
};

// ---------------------------------------------------------------- geometry
const C = (n, a, b, p, r) => m.cube(n, a, b, p, r || {});
const rot = (r, o) => ({ rotation: r, origin: o });
/** spine plate: an upright bone wedge of two steps leaning back */
const spine = (n, x, y, z, s) => [C(n + "a", [x - .8, y - 1, z - s * .5], [x + .8, y + s * .7, z + s * .5], horn(.45), rot([-18, 0, 0], [x, y, z])),
  C(n + "b", [x - .5, y + s * .5, z - s * .1], [x + .5, y + s * 1.35, z + s * .5], bone, rot([-28, 0, 0], [x, y, z]))];
/** a horn growing backwards: [length, half width, pitch (- = up), yaw (+ = +x), darkness] per segment, each starting where the last one ends */
const spike = (n, o, segs) => segs.map(([len, r, rx, ry, dk], k) => {
  const id = C(n + "_" + k, [o[0] - r, o[1] - r, o[2] - (k ? r * .6 : 0)], [o[0] + r, o[1] + r, o[2] + len], horn(dk), rot([rx, ry, 0], [...o]));
  const a = rx * Math.PI / 180, b = ry * Math.PI / 180;
  o = [o[0] + Math.cos(a) * Math.sin(b) * len, o[1] - Math.sin(a) * len, o[2] + Math.cos(a) * Math.cos(b) * len];
  return id;
});
const claws = (n, x, z, w, side = 0) => [-1, 0, 1].map(k => C(`${n}_claw${k}`, [x + k * w * .36 - .9, 0, z - 3], [x + k * w * .36 + .9, 2, z + .6], bone));

// body
const chest = [C("chest", [-10, 17, -19], [10, 36, 1], bellied), C("shoulder", [-11.5, 27, -14], [11.5, 35, -3], scales(mix(SC, SC_L, .25))),
  C("waist", [-8.5, 18.5, 1], [8.5, 34, 19], bellied), C("hip", [-9.5, 19, 12], [9.5, 32, 22], scales(mix(SC, SC_L, .15))),
  ...[-15, -9, -3, 3, 9, 15].flatMap((z, i) => spine("back" + i, 0, z < 1 ? 36 : 34, z, 6.5 - Math.abs(z + 6) * .12))];
const core = [C("heart", [-4, 21, -21.5], [4, 29, -18], glow, rot([0, 0, 45], [0, 25, -19.5])),
  ...[-1, 1].flatMap(s => [0, 1, 2].map(k => C(`crack${s}${k}`, s < 0 ? [-10.25, 22 + k * 2, -13 + k * 5] : [10, 22 + k * 2, -13 + k * 5], s < 0 ? [-10, 23 + k * 2, -8.5 + k * 5] : [10.25, 23 + k * 2, -8.5 + k * 5], solid(GL))))];
const ribs = [-1, 1].flatMap(s => [0, 1].map(k => C(`cage${s}${k}`, [s * 5 - 1.2, 20 + k * 6, -21], [s * 5 + 1.2, 23.5 + k * 6, -18.5], horn(.25), rot([0, 0, s * 25], [s * 5, 22 + k * 6, -19]))));

// neck: five links, each a box with one spine, slimmer towards the head. The head sits at the last link's end.
const NECK = 5, NL = 8, ny = 30, nz = -17, neck = [];
for (let i = 0; i < NECK; i++) { const r = 6 - i * .45, z = nz - i * NL; neck.push([C("neck" + i, [-r, ny - r, z - NL - 1], [r, ny + r, z + 1], bellied), ...spine("nsp" + i, 0, ny + r, z - NL / 2, 4.6 - i * .3)]); }
const hz = nz - NECK * NL, hy = ny;
const skull = [C("skull", [-6.5, hy - 4, hz - 12], [6.5, hy + 6, hz + 1], scales(mix(SC, SC_L, .2))), C("snout", [-4.5, hy - 3, hz - 24], [4.5, hy + 3, hz - 11], scales(mix(SC, SC_L, .2))),
  C("brow_l", [-7.2, hy + 3.5, hz - 13.5], [-2.2, hy + 6.8, hz - 6], scales(SC_D, SC)), C("brow_r", [2.2, hy + 3.5, hz - 13.5], [7.2, hy + 6.8, hz - 6], scales(SC_D, SC)),
  C("nose", [-3, hy + 2.5, hz - 24.5], [3, hy + 4.5, hz - 20], horn(.5)), C("nhorn", [-1, hy + 4, hz - 23], [1, hy + 8, hz - 20.5], bone, rot([-20, 0, 0], [0, hy + 4, hz - 21])),
  ...[-1, 1].flatMap(s => [0, 1, 2].map(k => C(`tooth${s}${k}`, [s * 4 - .7, hy - 5.2 - (k === 0 ? 1 : 0), hz - 23 + k * 4], [s * 4 + .7, hy - 2.6, hz - 21.4 + k * 4], bone))),
  ...[-1, 1].flatMap(s => [   // swept horns (three joined segments) and cheek spikes
    ...spike("horn" + s, [s * 4.8, hy + 4.6, hz - 2.5], [[9, 2, -38, s * 22, .55], [9, 1.5, -20, s * 12, .25], [8, .95, 4, s * 2, 0]]),
    ...spike("fin" + s, [s * 6, hy, hz - 3], [[7, 1.4, -8, s * 38, .4], [5, .8, -4, s * 22, .1]]),
    ...spike("cheek" + s, [s * 5.6, hy - 2.6, hz - 4], [[5.5, 1.1, 14, s * 34, .45]])])];
const eyes = [-1, 1].flatMap(s => [C(`eye${s}`, s < 0 ? [-6.8, hy + .6, hz - 11.5] : [6.4, hy + .6, hz - 11.5], s < 0 ? [-6.4, hy + 3.4, hz - 6.5] : [6.8, hy + 3.4, hz - 6.5], glow),
  C(`eyef${s}`, [s * 5.4 - .9, hy + 1, hz - 12.4], [s * 5.4 + .9, hy + 3.4, hz - 11.9], solid(GL_C))]);
const jaw = [C("jaw", [-4, hy - 6.5, hz - 22], [4, hy - 3.6, hz - 3], bellied), C("chin", [-1, hy - 9, hz - 21], [1, hy - 6, hz - 18.5], horn(.3)),
  ...[-1, 1].flatMap(s => [0, 1].map(k => C(`jtooth${s}${k}`, [s * 3.2 - .6, hy - 4, hz - 21.6 + k * 4], [s * 3.2 + .6, hy - 2.2, hz - 20.2 + k * 4], bone)))];
const maw = [C("maw", [-3.4, hy - 3.7, hz - 20], [3.4, hy - 3.3, hz - 5], solid(GL))];

// tail: eight links, the last one a bone blade
const TL = 8, ty = 27, tz = 20, tail = [];
for (let i = 0; i < 8; i++) { const r = 5.6 - i * .55, z = tz + i * TL; tail.push(i < 7 ? [C("tail" + i, [-r, ty - r, z - 1], [r, ty + r, z + TL + 1], bellied), ...spine("tsp" + i, 0, ty + r, z + TL / 2, 4.6 - i * .4)]
  : [C("blade_a", [-1.6, ty - 2, z - 1], [1.6, ty + 2, z + 8], horn(.5)), C("blade_l", [-7, ty - .7, z + 2], [-1, ty + .7, z + 9], horn(.25), rot([0, 35, 0], [-1, ty, z + 3])),
    C("blade_r", [1, ty - .7, z + 2], [7, ty + .7, z + 9], horn(.25), rot([0, -35, 0], [1, ty, z + 3])), C("blade_p", [-1.2, ty - 1, z + 7], [1.2, ty + 1, z + 15], bone)]); }

// legs
const leg = (n, s, x, y, z, W, up, low) => {
  const knee = y - up;
  return { up: [C(n + "_up", [s * x - W / 2, knee - 1, z - W / 2 - 1], [s * x + W / 2, y + 1, z + W / 2 + 1], scales()), C(n + "_thigh", [s * x - W / 2 - 1, y - up * .55, z - W / 2 - 2.5], [s * x + W / 2 + 1, y + 4, z + W / 2 + 2.5], scales(mix(SC, SC_L, .15)))],
    low: [C(n + "_low", [s * x - W / 2 + 1, 2, z - W / 2 + (low || 0)], [s * x + W / 2 - 1, knee + 1, z + W / 2 - 1 + (low || 0)], limb), C(n + "_foot", [s * x - W / 2 - .5, 0, z - W / 2 - 2], [s * x + W / 2 + .5, 3, z + W / 2 + 1], scales(mix(SC, SC_L, .2))),
      C(n + "_spur", [s * x - .9, knee - 1, z + W / 2 - .5], [s * x + .9, knee + 1.5, z + W / 2 + 4], horn(.3)), ...claws(n, s * x, z - W / 2 - 2, W)], knee };
};
const FZ = -12, BZ = 15, L = {};
for (const [k, s] of [["l", -1], ["r", 1]]) { L["f" + k] = leg("f" + k, s, 10.5, 22, FZ, 7, 12, 0); L["b" + k] = leg("b" + k, s, 10.5, 24, BZ, 9, 13, 0); }

// wings, open flat: arm out to x 40, hand out to x 76, skin hanging back (+z)
const WX = 9, WY = 33, WZ = -9, EL = 40, TIP = 76;
const wing = s => {
  const X = (a, b) => s > 0 ? [a, b] : [-b, -a], box = (n, a, b, y0, y1, z0, z1, p, r) => { const [x0, x1] = X(a, b); return C(n + s, [x0, y0, z0], [x1, y1, z1], p, r); };
  return {
    arm: [box("arm", WX - 1, EL, WY - 2.4, WY + 2.4, WZ - 2.5, WZ + 2.5, limb), box("elbow", EL - 3, EL + 3, WY - 3, WY + 3, WZ - 3.2, WZ + 3.2, scales(mix(SC, SC_L, .3))),
      box("thumb", EL - 1.2, EL + 1.2, WY - 1, WY + 1, WZ - 10, WZ - 3, bone), box("skin1", WX, EL, WY - .25, WY + .25, WZ + 1, WZ + 39, skin(15.5, s, .2))],
    hand: [box("hand", EL, TIP, WY - 1.7, WY + 1.7, WZ - 1.8, WZ + 1.8, limb), box("wtip", TIP - 1, TIP + 6, WY - .9, WY + .9, WZ - 1, WZ + 1, bone), box("skin2", EL, TIP, WY - .25, WY + .25, WZ + 1, WZ + 37, skin(12, s, .34))],
  };
};
const wl = wing(-1), wr = wing(1);

// ---------------------------------------------------------------- skeleton
let nk = [m.G("head", [0, hy, hz], [...skull, m.G("eyes_glow", [0, hy, hz], eyes), m.G("jaw", [0, hy - 3, hz - 3], [...jaw, m.G("maw_glow", [0, hy - 3, hz - 3], maw)])])];
for (let i = NECK - 1; i >= 0; i--) nk = [m.G("n" + i, [0, ny, nz - i * NL], [...neck[i], ...nk])];
let tl = [];
for (let i = 7; i >= 0; i--) tl = [m.G("t" + i, [0, ty, tz + i * TL], [...tail[i], ...tl])];
const legG = k => { const s = k[1] === "l" ? -1 : 1, f = k[0] === "f", z = f ? FZ : BZ; return m.G("leg_" + k, [s * 10.5, f ? 22 : 24, z], [...L[k].up, m.G("shin_" + k, [s * 10.5, L[k].knee, z], L[k].low, [f ? 12 : -20, 0, 0])], [f ? -12 : 20, 0, 0]); };
const wingG = (n, s, w) => m.G("wing_" + n, [s * WX, WY, WZ], [...w.arm, m.G("hand_" + n, [s * EL, WY, WZ], w.hand)]);
const outliner = [m.G("root", [0, 0, 0], [m.G("body", [0, 26, 0], [...chest, ...ribs, m.G("heart_glow", [0, 25, -19], core), ...nk, ...tl, wingG("l", -1, wl), wingG("r", 1, wr), legG("fl"), legG("fr"), legG("bl"), legG("br")])])];

// ---------------------------------------------------------------- animation
// R(x, y, z) = real rotations: +x lifts what points forward (and drops what points back), +y turns forward parts to the dragon's left (-x),
// +z lifts the right side. Wings are posed with W(lift, sweep, handLift, handSweep), mirrored for the left one.
const R = (x, y = 0, z = 0) => [-x, -y, z], TAU = Math.PI * 2, S = (p, ph = 0) => Math.sin(TAU * (p + ph));
const lerp = (a, b, k) => a + (b - a) * k, ease = k => { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); };
/** keyed curve: [[p, v], ...] eased between the keys */
const K = (...ks) => p => { if (p <= ks[0][0]) return ks[0][1]; for (let i = 1; i < ks.length; i++) if (p <= ks[i][0]) return lerp(ks[i - 1][1], ks[i][1], ease((p - ks[i - 1][0]) / (ks[i][0] - ks[i - 1][0]))); return ks[ks.length - 1][1]; };
const num = v => typeof v === "function" ? v : () => v;
/** pose channels: neck [x, y per link], head, jaw, tail [x, y per link], wings (l, r) [lift, sweep, handLift, handSweep], legs [f, shinF, b, shinB] */
function pose(o) {
  const b = {}, g = k => o[k] || {};
  b.body = { rot: p => R(num(o.pitch ?? 0)(p), num(o.yaw ?? 0)(p), num(o.roll ?? 0)(p)), pos: p => [num(o.dx ?? 0)(p), num(o.dy ?? 0)(p), num(o.dz ?? 0)(p)] };
  for (let i = 0; i < NECK; i++) b["n" + i] = { rot: p => R(num(o.nx ?? 0)(p, i), num(o.ny ?? 0)(p, i)) };
  b.head = { rot: p => R(num(o.hx ?? 0)(p), num(o.hy ?? 0)(p), num(o.hz ?? 0)(p)) };
  b.jaw = { rot: p => R(-num(o.jaw ?? 4)(p)) };
  for (let i = 0; i < 8; i++) b["t" + i] = { rot: p => R(num(o.tx ?? 0)(p, i), num(o.ty ?? 0)(p, i)) };
  for (const [n, s] of [["l", -1], ["r", 1]]) {
    const w = o["w" + n] || o.w, v = k => p => num(w[k])(p);
    b["wing_" + n] = { rot: p => R(0, -s * v(1)(p), s * v(0)(p)) };
    b["hand_" + n] = { rot: p => R(0, -s * v(3)(p), s * v(2)(p)) };
  }
  for (const k of ["fl", "fr", "bl", "br"]) { const l = (o.legs || {})[k] || (o.legs || {})[k[0]] || [0, 0]; b["leg_" + k] = { rot: p => R(num(l[0])(p)) }; b["shin_" + k] = { rot: p => R(num(l[1])(p)) }; }
  const beat = o.beat ?? 1; b.heart_glow = { scl: p => { const k = 1 + .1 * Math.max(0, S(p * beat)); return [k, k, k]; } };
  return b;
}
const A = (name, ticks, o, loop = "hold", n) => ({ name, length: ticks / 20, loop, n: n || Math.max(8, Math.round(ticks / 2)), bones: pose(o) });

// resting shapes. The neck rises in an S from the chest; ground wings are half folded, hands pointing down and back.
const NX = [24, 14, 0, -14, -22], restN = k => (p, i) => NX[i] * k, GW = [52, 28, -104, 22], TX = [8, 5, 2, -2, -4, -4, -3, -2];
const ground = { nx: (p, i) => NX[i] + 1.6 * S(p, i * .1), hx: p => -4 + 2 * S(p, .5), tx: (p, i) => TX[i], ty: (p, i) => 5 * S(p, -i * .09), w: [p => GW[0] + 3 * S(p), GW[1], p => GW[2] + 3 * S(p, .1), GW[3]], dy: p => .5 * S(p, .2), jaw: p => 4 + 2 * S(p, .3), beat: 2 };
const step = (ph, k = 1) => [p => 24 * k * S(p, ph), p => -26 * k * Math.max(0, S(p, ph + .25))];
const tuck = { f: [-38, -62], b: [-58, 50] };
const flap = (amp, up = 8) => [p => up + amp * S(p), p => 4 - 6 * S(p, .25), p => amp * .75 * S(p, -.17) - 4, 4];

const anims = [
  A("idle", 60, ground, "loop", 24),
  A("walk", 28, { ...ground, beat: 1, ny: (p, i) => 3 * S(p, i * .06), roll: p => 2.5 * S(p), dy: p => .8 * S(p * 2, .1), ty: (p, i) => 8 * S(p, -i * .09), nx: (p, i) => NX[i] - 2 + 1.5 * S(p * 2, i * .1), legs: { fl: step(0), br: step(.05), fr: step(.5), bl: step(.55) } }, "loop", 24),
  A("fly", 20, { nx: (p, i) => 5 - i * 3 + 2 * S(p, .5), hx: 4, tx: (p, i) => 2 + 3 * S(p, -i * .1), ty: (p, i) => 3 * S(p, -i * .08), w: flap(36, 12), dy: p => -4 * S(p, .02), legs: tuck, jaw: 6 }, "loop", 20),
  // crossing the island while breathing straight down: wings wide, slow beats, head low, jaw open
  A("pass", 30, { nx: (p, i) => [-6, -8, -8, -4, 0][i], hx: -18, jaw: 34, tx: (p, i) => 1 + 2 * S(p, -i * .1), w: flap(12, 10), dy: p => -1.5 * S(p), legs: tuck }, "loop", 20),
  // TAIL: 14 ticks coil to the right, the blow lands at tick 14, swings through to the left until 20, then the leap follows
  A("tail", 22, { ...ground, yaw: K([0, 0], [.5, 14], [.62, 4], [.85, -22], [1, -14]), nx: (p, i) => NX[i] - 3, ny: (p, i) => K([0, 0], [.5, 9], [.85, -6], [1, -3])(p), tx: (p, i) => [5, 1, 0, 0, 0, 0, 0, 0][i],
    ty: (p, i) => K([0, 0], [.5, 11 + i], [.6, 6 + i], [.85, -13 - i], [1, -7])(p), jaw: K([0, 5], [.4, 24], [1, 8]), legs: { f: [8, -8], b: [-6, 6] } }),
  // LEAP / HOP: crouch, wings snap open, land
  A("leap", 12, { nx: (p, i) => NX[i] * .5, hx: 4, tx: (p, i) => K([0, 0], [.5, 4], [1, 2])(p), pitch: K([0, 6], [.4, -8], [.8, 6], [1, 0]), w: [K([0, 20], [.25, 62], [.6, -22], [1, 30]), 8, K([0, -30], [.25, 10], [.6, -18], [1, -60]), 6], legs: { f: [K([0, 10], [.4, -30], [1, 0]), K([0, -20], [.4, -50], [1, 0])], b: [K([0, -10], [.4, -50], [1, 0]), K([0, 10], [.4, 45], [1, 0])] } }),
  A("hop", 10, { nx: (p, i) => NX[i] * .8, hx: -2, tx: (p, i) => K([0, 2], [.5, -3], [1, 3])(p), pitch: K([0, -4], [.45, 14], [1, 0]), w: [K([0, 30], [.3, 58], [.65, -14], [1, 36]), 10, K([0, -40], [.3, 8], [.65, -12], [1, -70]), 8], legs: { f: [K([0, 0], [.4, 34], [1, 0]), K([0, 0], [.4, -50], [1, 0])], b: [K([0, 8], [.4, -24], [1, 0]), K([0, 0], [.4, 20], [1, 0])] } }),
  // WING: rears up on 12 ticks with the left wing cocked back, then it rakes the ground from the left round to the right (ticks 12-22)
  A("wing", 26, { ...ground, pitch: K([0, 0], [.42, 13], [.6, 3], [.85, 0], [1, 0]), yaw: K([0, 0], [.42, 26], [.85, -52], [1, -36]), roll: K([0, 0], [.42, 9], [.62, -11], [.85, -8], [1, -2]), dy: K([0, 0], [.42, 5], [.6, 0], [1, 0]), nx: (p, i) => NX[i] + K([0, 0], [.42, 5], [.7, -5], [1, 0])(p), ny: (p, i) => K([0, 0], [.42, -5], [.85, 8], [1, 5])(p), jaw: K([0, 5], [.4, 30], [1, 10]),
    wl: [K([0, 52], [.42, 48], [.52, -16], [.85, -14], [1, 20]), K([0, 28], [.42, 34], [.6, -10], [.85, -52], [1, -20]), K([0, -104], [.42, -8], [.52, -4], [.85, -4], [1, -60]), K([0, 22], [.42, 14], [.85, -10], [1, 10])],
    wr: [K([0, 52], [.42, 62], [1, 54]), 34, K([0, -104], [.42, -70], [1, -100]), 22], legs: { f: [K([0, 0], [.42, 26], [.6, 0], [1, 0]), K([0, 0], [.42, -34], [.6, 0], [1, 0])] } }),
  // BREATH: 8 ticks inhale (head back), then the neck stretches out low and sweeps a little
  A("breath", 50, { ...ground, nx: (p, i) => lerp(NX[i], [5, -5, -8, -3, 4][i], K([0, 0], [.05, -.4], [.17, -.5], [.28, 1], [.93, 1], [1, .6])(p)), ny: (p, i) => 4 * S(p * 2) * K([0, 0], [.3, 1], [.9, 1], [1, 0])(p), hx: K([0, 0], [.17, 16], [.28, 4], [1, 0]), jaw: K([0, 5], [.17, 12], [.26, 40], [.92, 38], [1, 8]), pitch: K([0, 0], [.17, 5], [.28, -3], [.92, -3], [1, 0]), w: [K([0, 52], [.28, 66], [1, 54]), 24, K([0, -104], [.28, -78], [1, -100]), 20], legs: { f: [K([0, 0], [.28, 10], [1, 0]), K([0, 0], [.28, -12], [1, 0])] }, beat: 5 }),
  // SLAM: dives belly first, wings swept up, claws out
  A("dive", 8, { nx: (p, i) => NX[i] * .35, hx: -8, jaw: 36, pitch: K([0, 8], [.5, -12], [1, 0]), tx: (p, i) => -4, w: [K([0, 30], [.4, 64], [1, 70]), K([0, 10], [1, 30]), K([0, 0], [1, 14]), 10], legs: { f: [40, -30], b: [-20, 24] } }),
  A("land", 14, { ...ground, dy: K([0, -5], [.4, -3], [1, 0]), pitch: K([0, -5], [1, 0]), nx: (p, i) => NX[i] + K([0, -9], [.5, 3], [1, 0])(p), w: [K([0, 6], [.5, 30], [1, 52]), K([0, 0], [1, 28]), K([0, -14], [1, -104]), K([0, 6], [1, 22])], jaw: K([0, 34], [1, 5]) }),
  A("roar", 36, { ...ground, pitch: K([0, 0], [.2, -4], [.4, 10], [.85, 9], [1, 0]), nx: (p, i) => NX[i] + K([0, 0], [.2, -8], [.4, 9], [.85, 8], [1, 0])(p), hx: p => K([0, 0], [.2, -10], [.4, -8], [.85, -6], [1, 0])(p) + 2 * S(p * 9), jaw: K([0, 5], [.25, 6], [.4, 44], [.85, 42], [1, 5]), w: [K([0, 52], [.2, 40], [.42, 34], [.85, 36], [1, 52]), K([0, 28], [.42, -6], [.85, -6], [1, 28]), K([0, -104], [.42, 6], [.85, 4], [1, -104]), K([0, 22], [.42, -6], [.85, -6], [1, 22])], ty: (p, i) => 6 * S(p * 2, -i * .1), beat: 6 }, "hold", 36),
  // DEATH: staggers, the head drops, it rolls onto its side and lies still
  A("death", 50, { ...ground, pitch: K([0, 0], [.2, 8], [.5, -3], [1, -2]), roll: K([0, 0], [.3, -5], [.75, 20], [1, 18]), dy: K([0, 0], [.3, 0], [.7, -15], [1, -16]), nx: (p, i) => lerp(NX[i] + K([0, 0], [.2, 9], [.35, 4])(p), [-14, -6, 4, 7, 6][i], K([0, 0], [.3, 0], [.8, 1])(p)), ny: (p, i) => K([0, 0], [.4, 4], [1, 11])(p), jaw: K([0, 5], [.2, 42], [.7, 20], [1, 14]), tx: (p, i) => lerp(TX[i], i ? -1 : 2, K([0, 0], [.8, 1])(p)), ty: (p, i) => K([0, 0], [1, 8])(p),
    wl: [K([0, 52], [.3, 60], [.8, 6], [1, 2]), K([0, 28], [1, 20]), K([0, -104], [.3, -60], [.8, -8], [1, -2]), K([0, 22], [1, 24])], wr: [K([0, 52], [.3, 66], [.8, -22], [1, -26]), K([0, 28], [1, 30]), K([0, -104], [.3, -50], [.8, -4], [1, 0]), K([0, 22], [1, 26])], legs: { f: [K([0, 0], [.7, 52], [1, 56]), K([0, 0], [.7, -60], [1, -62])], b: [K([0, 0], [.7, -48], [1, -52]), K([0, 0], [.7, 60], [1, 62])] }, beat: 1 }),
];

const r3 = v => Math.round(v * 1000) / 1000;
m.write(outliner, file);
const j = JSON.parse(fs.readFileSync(file, "utf8")), ids = {};
(function walk(o) { for (const c of o) if (typeof c !== "string") { ids[c.name] = c.uuid; walk(c.children || []); } })(j.outliner);
j.animations = anims.map(a => {
  const out = { uuid: crypto.randomUUID(), name: a.name, loop: a.loop, override: false, length: a.length, snapping: 20, selected: false, animators: {} };
  for (const [b, ch] of Object.entries(a.bones)) {
    if (!ids[b]) throw new Error(a.name + ": no bone " + b);
    const keys = [];
    for (const [k, channel] of [["rot", "rotation"], ["pos", "position"], ["scl", "scale"]]) {
      if (!ch[k]) continue;
      for (let i = 0; i <= a.n; i++) { const v = ch[k](i / a.n); keys.push({ channel, data_points: [{ x: r3(v[0]), y: r3(v[1]), z: r3(v[2]) }], uuid: crypto.randomUUID(), time: r3(i / a.n * a.length), color: -1, interpolation: "linear" }); }
    }
    out.animators[ids[b]] = { name: b, type: "bone", keyframes: keys };
  }
  return out;
});
fs.writeFileSync(file, JSON.stringify(j));
console.log("void_dragon", m.elements.length, "cubes,", anims.map(a => a.name).join(" "), Math.round(fs.statSync(file).size / 1024) + " KB");
