// Motion engine for the chunky raid models (same approach as make-warden-boss.mjs, but driven by a rig table so one engine moves the
// lord and all eight mourners). Offsets are added to the sculpted rest pose. + = forward for limbs (towards -z) and = leaning back for
// the trunk; out = away from the body; R = the +x limb, L = the -x limb.
import crypto from "node:crypto";
import { lerp, clamp } from "../lib-blocks.mjs";
import { mP } from "../lib-hires.mjs";
export const S = Math.sin, C = Math.cos, PI = Math.PI;
export const EASE = { s: t => t * t * (3 - 2 * t), in: t => t * t * t, out: t => 1 - (1 - t) ** 3, back: t => 1 + 2.4 * (t - 1) ** 3 + 1.4 * (t - 1) ** 2, l: t => t };
/** rig: one = { key: bone }, two = { key: [+x bone, -x bone] }, size = { key: [bone or [+x, -x], rest scale] } */
export function poser(rig) {
  return o => {
    const p = {}, add = (b, c, v) => (p[b] ??= {})[c] = v;
    for (const [n, b] of Object.entries(rig.one)) if (o[n]) add(b, "r", o[n]);
    for (const [n, bs] of Object.entries(rig.two)) for (const s of [1, -1]) {
      const v = o[n + (s > 0 ? "R" : "L")] ?? o[n], b = bs[s > 0 ? 0 : 1];
      if (v !== undefined && b) add(b, "r", n === "shin" ? [-v, 0, 0] : [v[0], (v[2] ?? 0) * s, (v[1] ?? 0) * s]);
    }
    for (const [n, [bs, d]] of Object.entries(rig.size ?? {})) [bs].flat().forEach((b, i, a) => {
      const v = o[n + (a.length > 1 ? "RL"[i] : "")] ?? o[n] ?? d; add(b, "s", Array.isArray(v) ? v : [v, v, v]);
    });
    rig.extra?.(o, add);
    p.root = { r: o.all ?? [0, 0, 0], t: [o.x ?? 0, o.air ?? 0, o.z ?? 0], s: o.big ?? [1, 1, 1] };
    return p;
  };
}
const DEF = [["r", [0, 0, 0]], ["t", [0, 0, 0]], ["s", [1, 1, 1]]];
export const mix = (a, b, t) => {
  const o = {};
  for (const n of new Set([...Object.keys(a), ...Object.keys(b)])) { o[n] = {}; for (const [c, d] of DEF) { const x = a[n]?.[c] ?? d, y = b[n]?.[c] ?? d; o[n][c] = x.map((v, i) => lerp(v, y[i], t)); } }
  return o;
};
/** keyed motion: [time, pose, easing into it] */
export const keys = P => (len, ks, o = {}) => ({ len, ...o, at: t => {
  let i = 0; while (i < ks.length - 1 && ks[i + 1][0] <= t) i++;
  const [a, pa] = ks[i], n = ks[i + 1], p = n ? mix(P(pa), P(n[1]), EASE[n[2] ?? "s"](clamp((t - a) / (n[0] - a)))) : P(pa);
  return o.add ? o.add(p, t) : p;
} });
export const loop = P => (len, f, o = {}) => ({ len, loop: true, ...o, at: t => P(f(t / len * 2 * PI, t)) });
export const shake = (bones, amp, from = 0, to = 99) => (p, t) => {
  if (t < from || t > to) return p;
  const q = { ...p };
  bones.forEach((b, m) => { q[b] = { ...q[b], r: (q[b]?.r ?? [0, 0, 0]).map((v, i) => v + S(t * (47 + i * 11)) * amp * (1 + m * .4) * (i ? .6 : 1)) }; });
  return q;
};

const SOFT = /cape|skirt|tab|loin|rag|sash|veil|shawl|shroud|link|pan|wisp|tail|key|bit|cl\d/;
const under = (b, n) => { for (; b; b = b.parent) if (b.name === n) return true; return false; };
const corners = c => [0, 1, 2, 3, 4, 5, 6, 7].map(i => [c[i & 1 ? "b" : "a"][0], c[i & 2 ? "b" : "a"][1], c[i & 4 ? "b" : "a"][2]]);
const low = (k, M, cubes) => { let lo = 1e9; for (const c of cubes) { const m = k.cm(c, M); for (const q of corners(c)) lo = Math.min(lo, mP(m, q)[1]); } return lo; };
function sets(k, rig) {
  const hard = k.cubes.filter(c => !SOFT.test(c.name) && !/_glow$/.test(c.bone.name)), axe = c => under(c.bone, "axe_l") || under(c.bone, "axe_r");
  return { feet: hard.filter(c => rig.two.leg?.some(n => n && under(c.bone, n))), all: hard.filter(c => !axe(c)), fist: (rig.fist ?? []).map(n => n ? hard.filter(c => under(c.bone, n) && !axe(c)) : []) };
}
/** pose of a motion at t: lowest foot / knee (or, for a falling body, its lowest hard part) on the floor, fists kept out of the floor */
export function posed(k, D, name, t) {
  const m = D.moves[name], p = m.at(m.loop ? t % m.len : Math.min(t, m.len)), rig = D.rig;
  if (rig.hover || m.dive) return p;
  const G = k.set ??= sets(k, rig), y = p.root.t[1]; p.root.t[1] = 0;
  const limbs = G.fist.flat(), base = low(k, k.mats(p), m.fall ? G.all.filter(c => !limbs.includes(c)) : G.feet);
  G.fist.forEach((cubes, i) => {
    if (!cubes.length) return;
    const A = rig.two.arm[i], a = p[A]?.r ?? [0, 0, 0], s = i ? -1 : 1, fw = EASE.s(clamp((a[0] + 10) / 40)); // out of the floor forward when it reaches forward, sideways otherwise
    const at = q => { p[A] = { ...p[A], r: [a[0] + fw * q, a[1], a[2] + s * (1 - fw) * q] }; return low(k, k.mats(p), cubes) - base + Math.max(0, y); };
    if (at(0) > -.8) return;
    let lo = 0, hi = 60; for (let q = 0; q < 7; q++) { const c = (lo + hi) / 2; at(c) > -.8 ? hi = c : lo = c; } at(hi);
  });
  p.root.t[1] = y - base;
  // pieces that come loose: t[1] holds how far they have fallen (0..1); they drop straight down in the world whatever the body does
  if (rig.drop) {
    const loose = k.bones.filter(b => rig.drop.test(b.name) && p[b.name]?.t?.[1] > 0), d = loose.map(b => p[b.name].t[1]); if (!loose.length) return p;
    for (const b of loose) p[b.name].t = [0, 0, 0]; const M = k.mats(p);
    loose.forEach((b, i) => { const h = (+b.name.replace(/\D/g, "") * 5 % 14) / 13, v = [(h - .5) * 52 * d[i], -d[i] * low(k, M, b.kids.filter(c => !c.kids)), (i & 1 ? 6 : -10) * d[i]], r = M.get(b.parent); p[b.name].t = [0, 1, 2].map(q => r[q] * v[0] + r[q + 4] * v[1] + r[q + 8] * v[2]); });
  }
  return p;
}
/** the motions as Blockbench animations: 20 fps samples, keys on a straight line dropped */
export function animations(k, D) {
  return Object.entries(D.moves).map(([name, m]) => {
    const n = Math.round(m.len * 20), P = Array.from({ length: n + 1 }, (_, i) => posed(k, D, name, m.loop && i === n ? 0 : i / n * m.len)), animators = {};
    for (const b in m.turn ?? {}) P[n][b] = { ...P[n][b], r: P[n][b].r.map((v, i) => v + m.turn[b][i]) }; // whole turns must not wind back at the end of a loop
    for (const b of k.bones) for (const [c, ch, d, f] of [["r", "rotation", 0, v => [-v[0], -v[1], v[2]]], ["t", "position", 0, v => [-v[0], v[1], v[2]]], ["s", "scale", 1, v => v]]) {
      const V = P.map(p => f(p[b.name]?.[c] ?? [d, d, d]).map(v => Math.round(v * 100) / 100 + 0)); if (V.every(v => v.every(x => x === d))) continue;
      const keep = [0]; for (let i = 1; i < n; i++) { const a = keep.at(-1); let ok = true; for (let j = a + 1; j <= i && ok; j++) ok = V[j].every((x, q) => Math.abs(x - (V[a][q] + (V[i + 1][q] - V[a][q]) * (j - a) / (i + 1 - a))) < (c === "r" ? .25 : c === "t" ? .06 : .01)); if (!ok) keep.push(i); } keep.push(n);
      (animators[b.uuid] ??= { name: b.name, type: "bone", keyframes: [] }).keyframes.push(...keep.map(i => ({ channel: ch, data_points: [{ x: V[i][0], y: V[i][1], z: V[i][2] }], uuid: crypto.randomUUID(), time: i / n * m.len, interpolation: "linear" })));
    }
    return { uuid: crypto.randomUUID(), name, loop: m.loop ? "loop" : "hold", override: false, length: m.len, snapping: 20, selected: false, animators };
  });
}
