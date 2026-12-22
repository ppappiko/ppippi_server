// 비탄의 군주 — the grieving king: a hunched giant in a gold-ribbed cuirass, weeping porcelain face under a spired crown, a broken sun-halo
// of blades behind the head, pauldrons that are weeping faces, a torn cape, and two huge detached gauntlets with soul sigils in the palms.
import { Model, face, drape, strip, spike, pauldron, finger, flames, lock, place, mT, mR, mS, mm, add, sub, mulS, norm, lerp, lerp3, clamp, smooth, bump, TAU, rad, h2, spline } from "./kit.mjs";

function lord(M) {
  M.bone("body", [0, 16, 0]);
  // ---- robe: heavy folded skirt, torn over-panels, armoured tassets
  drape(M, [[17.5, 5, 4, 0, -1], [13, 7.4, 6, 0, -.4], [7, 9.6, 8.6, 0, .8], [.2, 13.4, 13, 0, 2.2]], { folds: 13, amp: .085, nu: 110, nv: 22, tear: 1.6, lining: "lining", hem: .2, hemAt: .9 });
  for (const [k, a] of [38, 66, 98, 130, -38, -66, -98, -130, 160, -160].entries()) { const r = rad(a); strip(M, [Math.sin(r) * 5.6, 16.8, -1 - Math.cos(r) * 4.6], a, 13.5 - (k % 3) * 1.6, 4.4, { flare: 6.4, trim: .15, seed: k, mat: k % 2 ? "cloth" : "lining", nu: 8, nv: 14 }); }
  for (let k = 0; k < 4; k++) { const y = 15.4 - k * 3.1, z = -5.6 - k * 1.05 - k * k * .12, w = 3.1 - k * .28;                                    // front: four overlapping filigree plates
    M.shell(12, 8, (u, v) => { const X = u * 2 - 1; return [X * w * (1 - .55 * v ** 3), y - v * 4.2 + X * X * .7 * v, z - .9 * (1 - X * X) - v * 1.1]; }, { mat: k % 2 ? "steel" : "filigree", center: () => [0, y - 2, z + 9], trim: .2, edges: "blr", ru: 1, rv: 1 });
    M.gem([0, y - 2.9, z - 2.05], .42, .8); }
  M.sym(() => { for (let k = 0; k < 3; k++) { const a = rad(34 + k * 27), R = 7.1; M.at(place([Math.sin(a) * R, 15.8 - k * .2, -.8 - Math.cos(a) * R * .85], [0, -(34 + k * 27), 0]), () => { for (let j = 0; j < 3; j++) M.shell(9, 6, (u, v) => { const X = u * 2 - 1; return [X * (2.1 - j * .15) * (1 - .35 * v * v), -j * 2.3 - v * 3 + X * X * .5, -.6 - j * .75 - .7 * (1 - X * X) - v * .7]; }, { mat: j % 2 ? "black" : "steel", center: () => [0, -j * 2.3, 8], trim: .15, edges: "blr" }); }); } });
  // ---- waist, belt, chest
  M.loft([[0, 14.6, -1, 6.2, 5], [0, 17.6, -1.2, 5, 3.9], [0, 21, -1.6, 6, 4.4], [0, 25.5, -1.6, 8.6, 5.7], [0, 29.4, -1.4, 8.6, 5], [0, 32, -3, 4, 3.6]], { mat: "black", sides: 28, seg: 22, ru: 4, rv: 3, prof: a => 1 + .035 * Math.cos(a * 2) });
  for (const [y, rx, rz, r] of [[16.1, 6.05, 4.9, .55], [17.6, 5.6, 4.5, .28], [14.7, 6.7, 5.5, .3]]) M.tube(Array.from({ length: 25 }, (_, i) => { const a = i / 24 * TAU; return [Math.sin(a) * rx, y - .5 * Math.cos(a), -1.1 - Math.cos(a) * rz]; }), r, { mat: r > .5 ? "filigree" : "gold", sides: 8, seg: 48, cap: false, rv: 8 });
  M.at(place([0, 16, -6.4]), () => { M.ball([0, 0, 0], [2.1, 2.1, .7], { mat: "filigree", sides: 20, seg: 10 }); for (let k = 0; k < 10; k++) { const a = k / 10 * TAU; spike(M, [Math.sin(a) * 1.7, Math.cos(a) * 1.7, 0], [Math.sin(a), Math.cos(a), -.1], 1.5 + (k % 2) * .8, .34, { mat: "gold", flat: .5 }); } M.ball([0, 0, -.5], [1.1, 1.25, .6], { mat: "glow", sides: 12, seg: 7 }); });
  // breastplate with a keel, gold ribs curling round it, soul heart
  const br = (u, v) => { const a = lerp(-1.45, 1.45, u), [y, rx, rz, cz] = spline([[30.4, 7, 5.2, -1.6], [27, 8.8, 6.7, -1.7], [23, 7.6, 6.2, -1.6], [18.6, 5.4, 4.7, -1.2]], v), X = Math.abs(u * 2 - 1), pec = .55 * bump(X, .42, .26) * bump(v, .3, .2); return [Math.sin(a) * rx, y - .8 * (1 - X) * v * v * 2, cz - Math.cos(a) * rz - pec - .7 * bump(X, 0, .07)]; };
  M.shell(36, 18, br, { mat: "steel", center: v => [0, lerp(30, 19, v), -1], trim: .3, ru: 3, rv: 2 });
  M.sym(() => { for (let k = 0; k < 6; k++) M.tube(Array.from({ length: 9 }, (_, i) => { const t = i / 8, p = br(.5 + .46 * t, clamp(.24 + k * .115 - .2 * t + .16 * t * t)); return [p[0] * 1.02, p[1], p[2] - .28]; }), t => .34 * (1 - .65 * t), { sides: 6, seg: 14, mat: "gold" });
    for (let k = 0; k < 2; k++) M.tube(Array.from({ length: 15 }, (_, i) => { const t = i / 14, a = t * 7.5, r = 1.35 * (1 - t * .8), p = br(.5 + .27 + Math.sin(a) * r * .06, .2 + k * .3 + Math.cos(a) * r * .07); return [p[0], p[1], p[2] - .2]; }), t => .2 * (1 - .6 * t), { sides: 5, seg: 28 }); });
  M.at(place([0, 20.2, -7.6]), () => { M.gem([0, 0, 0], 1, 2); for (const s of [-1, 1]) { M.tube([[s * .4, 2.3, .2], [s * 1.5, 1.1, 0], [s * 1.5, -.7, 0], [s * .1, -2.6, .1]], .28, { seg: 14 }); spike(M, [s * 1.5, .2, .1], [s, .5, 0], 2.4, .32, { mat: "gold", bend: [0, 1, .5] }); } });
  // ---- high collar of black blades
  for (let k = -7; k <= 7; k++) { const a = rad(180 + k * 17), r = 5.8, L = 6.6 - Math.abs(k) * .42; M.blade([[Math.sin(a) * r, 28.5, -2 - Math.cos(a) * r * .75, 1.05, .22], [Math.sin(a) * (r + 1.7), 28.5 + L * .5, -2 - Math.cos(a) * (r + 1.7) * .8, 1, .2], [Math.sin(a) * (r + 2.2), 28.5 + L, -2 - Math.cos(a) * (r + 1.9) * .8, .03, .03]], { mat: k % 2 ? "black" : "steel", up: [Math.sin(a), 0, -Math.cos(a)], seg: 6 }); }
  // ---- cape: folded, lined, torn
  drape(M, [[31, 8.5, 5, 0, -1], [25, 11.5, 7, 0, .5], [14, 14.6, 10.5, 0, 2.4], [.4, 20, 16, 0, 5]], { from: 96, to: 264, folds: 15, amp: .07, nu: 84, nv: 24, tear: 3.6, lining: "lining", seed: 3, hem: .22, hemAt: .88, ru: 7, rv: 3 });
  M.tube(Array.from({ length: 21 }, (_, i) => { const a = rad(94 + i * 8.6); return [Math.sin(a) * 8.9, 30.6, -1 - Math.cos(a) * 5.4]; }), .5, { mat: "filigree", sides: 8, seg: 40, rv: 5 });
  // ---- shoulders: lames, a weeping face, horns, bell sleeves with soul fire inside
  M.sym(s => {
    pauldron(M, [10, 29.8, 1.8], [6, 4.8, 5], { n: 4, drop: .4, trim: .27, nu: 26, nv: 8 });
    M.at(place([11.2, 32.6, -2.2], [26, -22, -10]), () => { face(M, [0, 0, 0], 2.2, 2.9, 1.7, { nu: 22, nv: 26, open: .5 }); M.tube(Array.from({ length: 17 }, (_, i) => { const a = i / 16 * TAU; return [Math.sin(a) * 2.25 * (Math.cos(a) < 0 ? 1 - .3 * Math.cos(a) ** 2 : 1), Math.cos(a) * 3, .1]; }), .3, { mat: "filigree", seg: 32, cap: false }); });
    for (const [k, [x, z, L]] of [[8.6, 3.4, 8.5], [11, 3.2, 13.5], [13.4, 3, 10.5], [15, 3.4, 7]].entries()) spike(M, [x, 32.6 - k * .55, z], [.35 + k * .22, 1, .12], L, 1.05 - k * .1, { mat: "black", bend: [-1.6 + k * .2, .8, 1.6], sides: 8, seg: 10, prof: (a, t) => 1 + .09 * Math.cos(t * 46) * (1 - t) });
    for (let k = 0; k < 4; k++) { const [x, z] = [[8.6, 3.4], [11, 3.2], [13.4, 3], [15, 3.4]][k]; M.tube(Array.from({ length: 9 }, (_, i) => { const a = i / 8 * TAU; return [x + Math.sin(a) * 1.15, 33.2 - k * .55, z + Math.cos(a) * 1.15]; }), .24, { cap: false }); }
    M.loft([[10, 29, 1.4, 3.2, 3.2], [12.2, 25, 2.2, 2.9, 2.9], [13, 21.4, 2.8, 2.5, 2.6]], { mat: "black", sides: 14, seg: 10 });
    for (let k = 0; k < 3; k++) M.tube(Array.from({ length: 13 }, (_, i) => { const a = i / 12 * TAU; return [12 + k * .35 + Math.sin(a) * 3, 25.6 - k * 1.5, 2.2 + k * .2 + Math.cos(a) * 3]; }), .26, { cap: false });
    drape(M, [[23.6, 2.9, 2.9, 12.8, 2.8], [18, 3.6, 3.6, 13.4, 3.8], [9, 5.2, 5.2, 14, 6]], { folds: 7, amp: .1, nu: 44, nv: 14, tear: 3.4, lining: "lining", seed: 5, hem: .17, hemAt: .84 });
    flames(M, [13.6, 13, 3.8], 2.5, 6, 7, 2);
    M.chain([[8, 30.6, -6.6], [5, 25.6, -9], [1.6, 21.6, -8]], { r: .5, mat: "gold" });
  });
  // ---- neck and head
  M.loft([[0, 30, -2.4, 3, 2.8], [0, 32, -5, 2.4, 2.3], [0, 33.6, -7, 2.5, 2.6]], { mat: "skin", sides: 14, seg: 8 });
  M.ball([0, 34.6, -6.6], [3.3, 4.2, 3.6], { mat: "hair", sides: 22, seg: 14, rv: 1 });
  const S = face(M, [0, 33.4, -7.6], 3.2, 4.4, 2.5, { nu: 46, nv: 56 });
  M.tube(Array.from({ length: 25 }, (_, i) => { const t = i / 24, Y = lerp(.62, -1, Math.abs(t * 2 - 1) < 1 ? 1 - Math.abs(t * 2 - 1) : 0), p = S((t < .5 ? -1 : 1) * .985 * (Math.abs(t * 2 - 1) ** .35), Y); return [p[0] * 1.03, p[1], p[2] + .1]; }), .2, { mat: "gold", seg: 48 });
  // hair and beard: long falling locks
  M.sym(() => { for (let k = 0; k < 11; k++) { const q = h2(k, 4), a = rad(66 + k * 11), x = Math.sin(a) * 3.3, z = -6.8 - Math.cos(a) * 3.2; lock(M, [[x * .8, 37, z], [x * 1.12, 34, z], [x * 1.4 + .3, 30.6 - q, z - .6 + k * .1], [x * 1.5 + q * 1.4, 26.4 - q * 2, z - 1.3 + k * .35], [x * 1.3 + q * 2, 22.4 - q * 3.4, z - 1.2 + k * .4]], .72); }
    for (let k = 0; k < 7; k++) { const q = h2(k, 9), x = .25 + k * .4; lock(M, [[x, 30.4 + k * .28, -9.6 + k * .28], [x * 1.25, 28.2, -10.5 + k * .24], [x * 1.15 + q * .4, 25, -10.6 + k * .16], [x * .7 + q * .4, 23.4 + k * .4 - q, -10.1], [x * .35 + q * .4, 21.2 + k * .7 - q * 1.5, -9.7]], .5); }
    lock(M, [[.5, 31.9, -10.6], [1.7, 31.4, -10.5], [2.7, 29.8, -10], [3.1, 27.4, -9.9]], .5); });
  for (const [y, r] of [[26.4, 1.9], [24, 1.3]]) M.tube(Array.from({ length: 13 }, (_, i) => { const a = i / 12 * TAU; return [Math.sin(a) * r, y, -10.1 - Math.cos(a) * r * .55]; }), .26, { mat: "filigree", cap: false });
  // ---- crown: filigree band, spires, soul shards
  const cr = (a, y, k = 1) => [Math.sin(a) * 3.65 * k, y, -7 - Math.cos(a) * 3.9 * k];
  M.shell(40, 4, (u, v) => { const a = u * TAU; return cr(a, 39 - v * 2 + .55 * Math.cos(a) * -1 * v, 1.02 + .05 * (1 - v)); }, { mat: "filigree", center: () => [0, 38, -7], trim: .2, edges: "tb", ru: 6, rv: 1 });
  for (let k = -7; k <= 7; k++) { const a = rad(k * 23), L = (k % 2 ? 3.4 : 6.6) * (1 - Math.abs(k) * .055) + (k === 0 ? 2.8 : 0), p = cr(a, 38.8), q = cr(a, 38.8 + L * .55, 1.18), e = cr(a, 38.8 + L, 1.12); M.blade([[...p, .75, .3], [...q, .5, .24], [...e, .02, .02]], { mat: k % 2 ? "glow" : "gold", up: [Math.sin(a), 0, -Math.cos(a)], seg: 6 }); if (!(k % 2)) M.tube([cr(a - .19, 38.9, 1.05), cr(a - .1, 40.4, 1.12), cr(a, 40.9, 1.16), cr(a + .1, 40.4, 1.12), cr(a + .19, 38.9, 1.05)], .15, { sides: 5 }); }
  M.gem([0, 38, -11.2], .75, 1.3);
  // ---- halo: a broken sun of blades behind the head
  M.at(place([0, 35.4, -.8], [-10, 0, 0]), () => {
    const ring = (r, w, mat) => M.tube(Array.from({ length: 41 }, (_, i) => { const a = rad(-138 + i * 6.9); return [Math.sin(a) * r, Math.cos(a) * r, 0]; }), w, { mat, sides: 8, seg: 80, rv: 12 });
    ring(8.6, .42, "gold"); ring(10.6, .34, "gold");
    M.grid(64, 2, (u, v) => { const a = rad(lerp(-136, 136, u)), r = lerp(8.7, 10.5, v); return [Math.sin(a) * r, Math.cos(a) * r, -.12]; }, { mat: "filigree", out: [0, 0, -1], ru: 14, rv: 1 });
    M.grid(64, 2, (u, v) => { const a = rad(lerp(-136, 136, u)), r = lerp(8.7, 10.5, v); return [Math.sin(a) * r, Math.cos(a) * r, .12]; }, { mat: "steel", out: [0, 0, 1], ru: 14, rv: 1 });
    for (let k = -11; k <= 11; k++) { const a = rad(k * 12), L = (k % 2 ? 3.6 : 7.6) + (k === 0 ? 4 : 0) - Math.abs(k) * .12, brk = k === 6 || k === -9 ? .4 : 1, D = [Math.sin(a), Math.cos(a), 0], p = r => mulS(D, r); M.blade([[...p(10.5), .55, .22], [...p(10.5 + L * .3 * brk), k % 2 ? .5 : .95, .28], [...p(10.5 + L * .7 * brk), .5, .2], [...p(10.5 + L * brk), brk < 1 ? .35 : .02, .02]], { mat: k % 2 ? "steel" : "gold", up: [0, 0, -1], seg: 7 }); if (k % 2) M.gem(p(9.6), .42, .75); }
    M.sym(() => { M.chain([[7.4, -5.6, 0], [9, -8.4, -1], [9.6, -10.6, -1.4]], { r: .4, mat: "gold" }); M.gem([9.6, -11.6, -1.4], .5, 1.1); }); });
  // ---- the two detached gauntlets
  for (const s of [-1, 1]) { const x = s * 14.6; M.bone(s < 0 ? "hand_l" : "hand_r", [x, 20.75, -4.5]); M.at(mm(mT(x, 20.75, -4.5), mS(s, 1, 1)), () => {
    M.loft([[0, -5.2, .4, 2.5, 1.9], [0, -2.6, .3, 3.5, 1.8], [0, 1.6, .2, 4.2, 1.7], [0, 4.2, .1, 3.9, 1.4]], { mat: "skin", sides: 24, seg: 12, ru: 2, prof: (a, t) => 1 + (Math.cos(a) > 0 ? -.1 * bump(t, .55, .25) * bump(Math.sin(a), 0, .5) : 0) });
    M.ball([-2.6, -1.8, -.9], [1.5, 2.6, 1.2], { mat: "skin", sides: 12, seg: 8 }); M.ball([2.8, -1.4, -.8], [1.2, 2.8, 1.1], { mat: "skin", sides: 12, seg: 8 });
    [[-3, 4, -9, .95, 1], [-1, 4.8, -3, 1, 1.14], [1.05, 4.6, 4, .98, 1.08], [2.95, 3.6, 12, .86, .86]].forEach(([fx, fy, sd, r, L], i) => { finger(M, [fx, fy - .4, .2], sd, [3.5 * L, 2.5 * L, 2.7 * L], r, [6 + i * 2, 24, 30]); M.ball([fx, fy - .1, 1.1], [1.05, 1.1, .9], { mat: "steel", sides: 10, seg: 6 }); spike(M, [fx, fy, 1.6], [0, .5, 1], 1.7, .4, { mat: "gold" }); });
    finger(M, [-3.4, -2, -.4], -58, [3, 2.5, 2.4], 1.08, [14, 16, 26], {});
    for (let k = 0; k < 3; k++) M.shell(16, 5, (u, v) => { const X = u * 2 - 1; return [X * (4.2 - k * .35), 3.6 - k * 2.7 - v * 3.2 - (1 - X * X) * .9 * v, 1 + (1.25 + k * .06) * Math.sqrt(1 - X * X * .85) + v * .15]; }, { mat: k % 2 ? "black" : "filigree", center: () => [0, 0, -3], trim: .19, edges: "blr", inner: false });
    M.gem([0, .8, 2.7], .8, 1.3);
    // flared bracer
    const cuff = (u, v) => { const a = u * TAU, r = 2.6 + 1.9 * v ** 1.7; return [Math.sin(a) * r, -4.4 - v * 5.4 - .8 * Math.cos(a * 6) * v ** 3, .5 - Math.cos(a) * r * .82]; };
    M.shell(36, 9, cuff, { mat: "steel", center: v => [0, -4.4 - v * 5, .5], trim: .27, edges: "tb", ru: 4 }); for (const v of [.3, .62]) M.tube(Array.from({ length: 25 }, (_, i) => { const p = cuff(i / 24, v); return [p[0] * 1.02, p[1], p[2] * 1.02]; }), .22, { mat: "filigree", cap: false });
    for (let k = 0; k < 5; k++) { const a = rad(90 + k * 45), p = cuff(a / TAU, .72); spike(M, p, [Math.sin(a), -.5, -Math.cos(a)], 2.4, .5, { mat: "gold", bend: [0, -.9, 0] }); }
    drape(M, [[-7.4, 2.9, 2.5, 0, .5], [-10.4, 3.7, 3.2, 0, .8], [-14, 3.4, 3, .4, 1.6]], { folds: 7, amp: .13, nu: 36, nv: 8, tear: 4, mat: "lining", seed: 8 });
    flames(M, [0, -12, .8], 2.2, 5.5, 6, 1);
    // palm sigil: ring, tear, rays (weak point)
    const z = -1.72, ci = (r, w, n = 28) => M.tube(Array.from({ length: n + 1 }, (_, i) => { const a = i / n * TAU; return [Math.sin(a) * r, Math.cos(a) * r - .2, z + .02 * r * r]; }), w, { mat: "glow", sides: 5, seg: n, cap: false });
    ci(2.6, .17); ci(2.05, .08); M.ball([0, -.55, z], [.75, .8, .35], { mat: "glow", sides: 12, seg: 7 }); M.loft([[0, -.1, z, .66, .3], [0, .7, z, .34, .2], [0, 1.6, z, .02, .02]], { mat: "glow", sides: 6, seg: 5, cap: false });
    for (let k = 0; k < 12; k++) { const a = k / 12 * TAU, D = r => [Math.sin(a) * r, Math.cos(a) * r - .2, z + .02 * r * r]; M.tube([D(2.05), D(2.6 + (k % 3 ? .3 : 1))], t => .12 * (1 - .8 * t), { mat: "glow", sides: 4, seg: 2 }); } }); }
}
export default { boss_lord: lord };
