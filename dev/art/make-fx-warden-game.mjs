// Game pieces of the warden effects (approved previews: make-fx-warden.mjs) -> NeoForge OBJ item models fx_w_<id>.
//   node dev/art/make-fx-warden-game.mjs            check only (OUT=<dir> also draws a contact sheet from the written files)
//   node dev/art/make-fx-warden-game.mjs --apply    write models + textures into the PipiFacilities assets
// `norm` = author units per block at display scale 1, so a round piece with norm = its radius is scaled by "radius in blocks". Forward = -z.
import fs from "node:fs"; import os from "node:os"; import path from "node:path"; import { fileURLToPath } from "node:url";
import { Stage, G, hx, wave, bandRing } from "./make-fx-stage.mjs";
import { heart, orb, rock, rib } from "./make-fx-warden.mjs";
import { RAMP, fbm, h2, clamp, render } from "./lib-blocks.mjs";
import { sheet } from "./lib-hires.mjs";
import { WISH } from "./ahamkara/wish-orb.mjs";
import { HEART } from "./ahamkara/heart-fx.mjs";
import { writePng } from "./class-icons/pngio.mjs";
const writePngFile = (f, px, T) => fs.writeFileSync(f, writePng(px, T, T));
const S = Math.sin, C = Math.cos, TAU = Math.PI * 2, O = [0, 0, 0], RED = [226, 14, 18, .8], DIM = [120, 16, 26, .55], WHITE = [255, 236, 228, .95];
const HALF = 55; // raid.deepdark.slam.half-angle
class Part extends Stage { q = 1; dens(D, fn) { return super.dens(D * this.q, fn); } }
const angle = (u, v) => Math.atan2(u, -v) * 57.2958;
const debris = (k, n, R, s) => { for (let q = 0; q < n; q++) { const y = .1 + h2(q, 6) * .9, a = q * 2.4, r = R * Math.sqrt(1 - y * y * .8) * (.6 + .4 * h2(q, 5)), p = [C(a) * r, y * R, S(a) * r], z = s * (.5 + h2(q, 7)); k.at(p, [h2(q, 1) * 90, h2(q, 2) * 90, h2(q, 3) * 90], () => k.c("deb", [p[0] - z, p[1] - z * .7, p[2] - z], [p[0] + z, p[1] + z * .7, p[2] + z], rock)); } };
const halo = (k, r) => k.dens(.7, () => k.g(() => k.ring(O, 27, 12, G(r, { b: 3.4 }), { h: 4, d: 3 }, q => ({ skip: q % 4 === 3, y: h2(q, 3) * 6 - 3, roll: h2(q, 5) * 30 - 15 }))));
const EYE = (u, v) => [.3, .56, .8].some(r => Math.abs(Math.hypot(u, v) - r) < .05) || Math.hypot(u, v) < .12, AIM = (u, v) => Math.abs(Math.hypot(u, v) - .62) < .08 || Math.abs(u) < .07 || Math.abs(v) < .07;
const rect = (k, fn) => k.decal(0, 0, 16, fn);

// id: [norm, build(k), { px: decal pixels, ext: decal half size in author units }]
const PARTS = {
  tele_disc: [32, k => k.decal(0, 0, 32, (u, v, d) => d > 1 ? null : d > .955 ? WHITE : DIM), { px: 128, ext: 32 }],
  tele_fill: [32, k => k.decal(0, 0, 32, (u, v, d) => d > 1 ? null : RED), { px: 64, ext: 32 }],
  tele_cone: [32, k => k.decal(0, 0, 32, (u, v, d) => { const e = (HALF - Math.abs(angle(u, v))) / 57.3 * d; return d > 1 || e < 0 ? null : d > .97 || e < .03 ? WHITE : DIM; }), { px: 128, ext: 32 }],
  tele_cone_fill: [32, k => k.decal(0, 0, 32, (u, v, d) => d > .97 || Math.abs(angle(u, v)) > HALF - 1.6 ? null : RED), { px: 128, ext: 32 }],
  // 1 x 1 block, z 0 .. -1 = forward; stretched to width x length by the plugin
  tele_lane: [32, k => k.decal(0, -16, 16, (u, v) => { const X = Math.abs(u) * 16, t = (1 - v) / 2; if (X > 15.2 || t > .985 || t < .012) return WHITE; const c = (((t * 9 - (15 - X) * .035) % 1) + 1) % 1; return c < .2 && X < 11 ? [255, 150, 120, .9] : DIM; }), { px: 128, ext: 16, at: -16 }],
  tele_lane_fill: [32, k => k.decal(0, -16, 16, (u, v) => Math.abs(u) > .95 ? null : RED), { px: 16, ext: 16, at: -16 }],
  tele_box: [16, k => rect(k, (u, v) => { const m = Math.max(Math.abs(u), Math.abs(v)); return m > .94 ? WHITE : m > .8 && m < .86 ? [...hx(RAMP.echo[3]), .95] : DIM; }), { px: 64, ext: 16 }],
  tele_box_fill: [16, k => rect(k, () => RED), { px: 16, ext: 16 }],
  ring_echo: [40, k => bandRing(k, O, 40, "echo", 3, 3, 24)], ring_rage: [40, k => bandRing(k, O, 40, "rage", 3, 3, 24)], ring_vio: [40, k => bandRing(k, O, 40, "vio", 4, 4, 20)],
  wave_echo: [40, k => wave(k, O, 40, "echo", 9)], wave_rage: [40, k => wave(k, O, 40, "rage", 9)],
  crater_echo: [54, k => { k.crater(0, 0, 54, "echo", { cell: 10 }); k.slabs(O, 40, 13, 9); }, { px: 128, ext: 54 }],
  crater_rage: [54, k => { k.crater(0, 0, 54, "rage", { cell: 10 }); k.slabs(O, 42, 14, 9); }, { px: 128, ext: 54 }],
  boom_echo: [40, k => k.card(O, 80, 80, .5, null, O), { boom: "echo" }], boom_rage: [40, k => k.card(O, 80, 80, .5, null, O), { boom: "rage" }],
  chunks: [50, k => debris(k, 22, 50, 4)],
  column: [46, k => { k.g(() => k.beam(0, 0, 0, 104, 5, G("echo", { b: 4 }))); [[44.5, 5, 9], [30, 20, 7], [38, 36, 6], [22, 52, 6], [30, 68, 5], [15, 84, 5], [20, 98, 4]].forEach(([r, y, h]) => bandRing(k, [0, y, 0], r, "echo", h, 3, 24)); }],
  // forward sector, length 1
  spikes: [104, k => { for (const a of [-38, 0, 38]) for (let q = 0; q < 6; q++) { const d = 26 + q * 13, t = a / 57.3, x = S(t) * d, z = -C(t) * d, h = 7 + q * (a ? 2 : 3.6), w = 2.6 + q * .35, r = [-26, 0, (h2(q, a, 1) - .5) * 24]; k.at([x, 0, z], [0, -a, 0], () => { k.c("sp", [x - w, -4, z - w], [x + w, h, z + w], rock, r, [x, 0, z]); k.c("st", [x - w * .55, h - 1, z - w * .55], [x + w * .55, h * 1.5, z + w * .55], rock, r, [x, 0, z]); k.g(() => k.c("sg", [x - w * .3, 0, z - w - 1.6], [x + w * .3, h * .9, z - w - .6], G("echo", { b: 4, rim: 0 }), r, [x, 0, z])); }); } }],
  fissure: [104, k => k.decal(0, 0, 104, (u, v, d) => { const a = angle(u, v); if (d > 1 || d < .16) return null; for (const [c, L] of [[-38, .85], [0, 1], [38, .85]]) { const e = Math.abs((a - c) / 57.3 * d + (fbm(d * 14, c, 2, 2) - .5) * .13) / (.055 * (1 - d / L) + .012); if (d < L && e < 1) return [...hx(e < .35 ? RAMP.echo[5] : e < .7 ? RAMP.echo[3] : RAMP.echo[1]), 1]; } return Math.abs(a) < HALF - 3 + (fbm(d * 9, a * .1, 5, 2) - .5) * 14 ? [...hx(RAMP.rock[1 + Math.floor(h2(Math.floor((u + v * .3) * 13), Math.floor((v - u * .3) * 13), 2) * 2)]), .72] : null; }), { px: 256, ext: 104 }],
  tiles: [48, k => { for (let q = 0; q < 20; q++) { const w = 6 + h2(q, 1, 2) * 3, y = 11 * (.3 + h2(q, 1, 3) * .8); k.at(O, [0, q * 18 + h2(q, 1) * 8, 0], () => k.c("tl", [-w, y, -53], [w, y + 5, -43], rock, [18 + h2(q, 7) * 20, 0, (h2(q, 1, 5) - .5) * 30])); } }],
  sigil_echo: [54, k => k.sigil(0, 0, 54, "echo", { fill: .55, emb: EYE }), { px: 256, ext: 54 }],
  sigil_rage: [54, k => k.sigil(0, 0, 54, "rage", { fill: .4, emb: (u, v) => Math.abs(Math.hypot(u, v) - .6) < .08 || Math.abs(v) < .5 * Math.abs(S(u * 9)) + .06 && Math.abs(u) < .5 }), { px: 256, ext: 54 }],
  sigil_gold: [54, k => k.sigil(0, 0, 54, "sun", { fill: .35, emb: AIM }), { px: 256, ext: 54 }], sigil_vio: [34, k => k.sigil(0, 0, 34, "vio", { sat: 6, fill: .5 }), { px: 128, ext: 34 }],
  // around a real 5 x 5 x 9 block pillar standing on the origin
  pillar_rune: [16, k => { k.decal(0, 0, 60, (u, v) => { const m = Math.max(Math.abs(u), Math.abs(v)); return m > .94 || m < .85 && m > .78 ? [...hx(RAMP.echo[4]), .95] : m > .78 && h2(Math.floor(u * 9), Math.floor(v * 9), 1) > .5 ? [...hx(RAMP.echo[2]), .9] : m > .66 ? [8, 26, 34, .75] : null; });
    k.g(() => k.dens(.5, () => { for (const yaw of [0, 90, 180, 270]) k.at(O, [0, yaw, 0], () => { for (let e = 0; e < 3; e++) k.c("rn", [-14, 22 + e * 38, -41.2], [14, 50 + e * 38, -40.9], (X, Y, Z, f, i, j, W, H) => { const u = (i + .5) / W * 2 - 1, v = (j + .5) / H * 2 - 1, d = Math.hypot(u, v); return (f === "north") && (e & 1 ? Math.abs(d - .8) < .16 || d < .3 : Math.abs(Math.abs(u) - .5) < .16 && Math.abs(v) < .9 || Math.abs(v) < .16) ? hx(RAMP.echo[4]) : null; }); }); k.c("fl", [-10, 158, -10], [10, 178, 10], G("echo", { b: 4 }), [35, 45, 0]); })); }, { px: 128, ext: 60 }],
  // sound cone in front of the charging warden (author warden = 1.6 vanilla size)
  shock: [25.6, k => k.dens(.6, () => { [[-52, 9], [-43, 19], [-32, 29], [-19, 38]].forEach(([z, R], n) => k.at([0, 34, z], [90, 0, 0], () => k.g(() => k.ring([0, 34, z], R, 18, G(n & 1 ? "rage" : "echo", { b: 4 - n * .4 }), { h: 3, d: 3 })))); k.g(() => { for (let q = 0; q < 14; q++) { const a = q * 2.4, r = 22 + h2(q, 3) * 20, y = 38 + C(a) * r, x = S(a) * r, z = 10 + h2(q, 5) * 14, L = 30 + h2(q, 6) * 34; if (y > 4) k.c("sl", [x - 1.4, y - 1.4, z], [x + 1.4, y + 1.4, z + L], G(q % 3 ? "echo" : "rage", { b: 3.6, rim: 0 })); } }); })],
  halo_gold: [27, k => halo(k, "sun")], halo_echo: [27, k => halo(k, "echo")],
  reticle: [31, k => k.at(O, [90, 0, 0], () => k.dens(.7, () => k.g(() => { k.ring(O, 17, 20, G("sun", { b: 4 }), { h: 3, d: 3 }); k.ring(O, 24, 20, G("sun", { b: 4 }), { h: 2, d: 2 }); for (let q = 0; q < 4; q++) k.at(O, [0, q * 90 + 45, 0], () => k.c("ar", [-2.4, 0, -31], [2.4, 2, -20], G("sun", { b: 4 }))); })))],
  heart: [16, k => heart(k, 0, 8, 0, 1.75), { q: .8 }],
  ribs: [16, k => { for (let q = 0; q < 7; q++) k.at(O, [0, q * 51 + 20, 0], () => { k.c("rb", [-2.4, -3, -34], [2.4, 26, -29], rib, [-16, 0, 0], [0, 0, -32]); k.c("rb", [-2, 24, -33], [2, 44, -29], rib, [-46, 0, 0], [0, 24, -26]); }); }],
  roots: [86, k => { k.crater(0, 0, 46, "echo", { cell: 9 }); k.decal(0, 0, 86, (u, v, d, a) => { if (d > 1 || d < .42) return null; for (let q = 0; q < 9; q++) { let e = a - q / 9 * TAU - (fbm(d * 5, q * 3, 2, 2) - .5) * .9; e = Math.abs(Math.atan2(S(e), C(e))) * d; if (e < .034 * (1.15 - d)) return [...hx(RAMP.echo[4]), .95]; if (e < .075 * (1.15 - d)) return [...hx(RAMP.sculk[3]), .95]; } return null; }); }, { px: 256, ext: 86 }],
  orb: [16, k => orb(k, 0, 0, 0, 5.4)],
  wipe: [84, k => { k.dens(.45, () => k.g(() => k.beam(0, 0, 0, 134, 11, G("echo", { b: 4, lo: 2 })))); [[68, 6, 18], [54, 30, 10], [62, 48, 9], [40, 66, 8], [50, 84, 8], [27, 100, 7], [36, 116, 6]].forEach(([R, y, h], q) => bandRing(k, [0, y + h / 2, 0], R, q & 1 ? "sculk" : "echo", h, 4, 28)); wave(k, O, 82, "echo", 20); }, { q: .8 }],
  pulse: [100, k => k.decal(0, 0, 100, (u, v, d, a) => { if (d > 1) return null; const t = 1 - d * 1.1 + (fbm(C(a) * 6, S(a) * 6, d * 6, 2) - .5) * .5, q = (d * 9) % 1; return [...hx(RAMP.echo[clamp(Math.round(t * 4 + (q < .2 ? 1.4 : 0)), 0, 5)]), .8]; }), { px: 256, ext: 100 }],
  dome: [34, k => { const R = 34; k.decal(0, 0, R, (u, v, d) => d > 1 ? null : d > .93 ? [...hx(RAMP.vio[4]), .95] : [54, 26, 104, .5]); k.dens(.6, () => k.g(() => { for (let e = 0; e < 5; e++) { const t = e / 5 * 1.45; k.ring(O, R * C(t), 20, G(e & 1 ? "pink" : "vio", { b: 3 }), { h: 2, d: 2, y: R * 1.1 * S(t) }); } for (let q = 0; q < 10; q++) k.at(O, [0, q * 36, 0], () => { for (let e = 0; e < 5; e++) { const t = (e + .5) / 5 * 1.45, r = R * C(t), y = R * 1.1 * S(t); k.c("rb", [-.8, y - 4.4, -r - .8], [.8, y + 4.4, -r + .8], G("vio", { b: 3, rim: 0 }), [t * 52, 0, 0]); } }); })); }, { px: 64, ext: 34 }],
};
Object.assign(PARTS, WISH, HEART);
export const IDS = Object.keys(PARTS);

function build(id) {
  const [norm, fn, o = {}] = PARTS[id]; let k = null;
  for (const T of [32, 64, 128, 256, 512]) { k = new Part(id); k.T = T; k.px = Buffer.alloc(T * T * 4); k.q = o.q ?? 1; if (o.boom) { k.boom = Stage.prototype.boom; const card = k.card; k.card = (c, w, h, D, f) => f && card.call(k, c, w, h, D, f, O); k.boom(O, 40, o.boom, .18, 4); } else fn(k);
    try { k.finish({ cell: 1, lo: [-110, -10, -110], N: [220, 200, 220], ao: .6 }); break; } catch (e) { if (e.message !== "texture full") throw e; k = null; } }
  if (!k) throw new Error(id + ": texture does not fit");
  const mats = [], v = [], vt = [], vn = [], groups = [];
  const quad = (list, ps, uvs, n) => { const c = [0, 1, 2].map(i => 0), a = ps[1].map((q, i) => q - ps[0][i]), b = ps[2].map((q, i) => q - ps[0][i]); c[0] = a[1] * b[2] - a[2] * b[1]; c[1] = a[2] * b[0] - a[0] * b[2]; c[2] = a[0] * b[1] - a[1] * b[0]; const nn = n.real, ccw = c[0] * nn[0] + c[1] * nn[1] + c[2] * nn[2] > 0, ord = ccw ? [0, 1, 2, 3] : [3, 2, 1, 0]; vn.push(n.lit); const ni = vn.length; list.push(ord.map(i => { v.push(ps[i].map(q => q / norm + .5)); vt.push(uvs[i]); return `${v.length}/${vt.length}/${ni}`; }).join(" ")); };
  if (k.cubes.length) {
    const s = k.scene({}), V = s.bones[0].v, T = k.T, F = [], opaque = (u0, v0, u1, v1) => { for (let y = v0; y < v1; y++) for (let x = u0; x < u1; x++) if (k.px[(y * T + x) * 4 + 3]) return true; return false; };
    for (let i = 0; i < V.length; i += 4) { const q = V.slice(i, i + 4), us = q.map(p => p[6] * T), vs = q.map(p => p[7] * T), b = [Math.min(...us), Math.min(...vs), Math.max(...us), Math.max(...vs)].map(Math.round); if (!opaque(...b)) continue; const n = q[0].slice(3, 6), cu = (b[0] + b[2]) / 2, cv = (b[1] + b[3]) / 2, e = .02; quad(F, q.map(p => p.slice(0, 3)), q.map((p, j) => [(us[j] + (us[j] < cu ? e : -e)) / T, (vs[j] + (vs[j] < cv ? e : -e)) / T]), { real: n, lit: q[0][11] ? [0, 1, 0] : n }); }
    bleed(k.px, T); mats.push({ name: "m" + mats.length, px: k.px, T, F });
  }
  if (k.decals.length) {
    const N = o.px, E = o.ext, az = o.at ?? 0, px = Buffer.alloc(N * N * 4), F = [];
    for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) { const x = ((i + .5) / N * 2 - 1) * E, z = az + ((j + .5) / N * 2 - 1) * E; let c = [0, 0, 0], a = 0; for (const d of k.decals) { const u = (x - d.x) / d.r, w = (z - d.z) / d.r; if (Math.abs(u) > 1 || Math.abs(w) > 1) continue; const q = d.fn(u, w, Math.hypot(u, w), Math.atan2(w, u)); if (!q) continue; const A = q[3] + a * (1 - q[3]); c = c.map((b, m) => (q[m] * q[3] + b * a * (1 - q[3])) / A); a = A; } const p = (j * N + i) * 4; c.forEach((b, m) => px[p + m] = b); px[p + 3] = a * 255; }
    const up = o.up ?? 0; for (const n of o.both ? [1, -1] : [1]) quad(F, [[-E, up, az - E], [E, up, az - E], [E, up, az + E], [-E, up, az + E]], [[0, 0], [1, 0], [1, 1], [0, 1]], { real: [0, n, 0], lit: [0, 1, 0] });
    bleed(px, N); mats.push({ name: "m" + mats.length, px, T: N, F });
  }
  return { id, v, vt, vn, mats };
}
/** colour under transparent pixels = nearest opaque neighbours, so mipmaps do not get dark fringes */
function bleed(px, T) { for (let r = 0; r < 4; r++) { const add = []; for (let y = 0; y < T; y++) for (let x = 0; x < T; x++) { const p = (y * T + x) * 4; if (px[p + 3] || px[p] || px[p + 1] || px[p + 2]) continue; for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const X = x + a, Y = y + b, q = (Y * T + X) * 4; if (X < 0 || Y < 0 || X >= T || Y >= T || !(px[q] || px[q + 1] || px[q + 2])) continue; add.push([p, px[q], px[q + 1], px[q + 2]]); break; } } for (const [p, a, b, c] of add) { px[p] = a; px[p + 1] = b; px[p + 2] = c; } } }
const f5 = q => +q.toFixed(5);
function write(p, dir) {
  const M = path.join(dir, "models/item"), T = path.join(dir, "textures/item"); fs.mkdirSync(M, { recursive: true }); fs.mkdirSync(T, { recursive: true }); const n = "fx_w_" + p.id, tex = {};
  p.mats.forEach((m, i) => { const t = n + (i ? "_" + i : ""); writePngFile(path.join(T, t + ".png"), m.px, m.T); tex[m.name] = "pipifacilities:item/" + t; });
  fs.writeFileSync(path.join(M, n + ".mtl"), p.mats.map(m => `newmtl ${m.name}\nKa 0 0 0\nKd 1 1 1\nmap_Kd #${m.name}\n`).join("\n"));
  fs.writeFileSync(path.join(M, n + ".obj"), [`mtllib ${n}.mtl`, "o fx", ...p.v.map(q => "v " + q.map(f5).join(" ")), ...p.vt.map(q => "vt " + q.map(f5).join(" ")), ...p.vn.map(q => "vn " + q.map(f5).join(" ")), ...p.mats.flatMap(m => ["usemtl " + m.name, ...m.F.map(q => "f " + q)])].join("\n") + "\n");
  fs.writeFileSync(path.join(M, n + ".json"), JSON.stringify({ loader: "neoforge:obj", model: `pipifacilities:models/item/${n}.obj`, automatic_culling: false, shade_quads: true, flip_v: false, textures: { particle: tex.m0, ...tex } }));
}
/** read a written model back for the contact sheet: proves the files, not the generator's memory */
function load(p, dir) {
  const L = fs.readFileSync(path.join(dir, "models/item/fx_w_" + p.id + ".obj"), "utf8").split("\n"), v = [], vt = [], vn = [], out = {}; let m = null;
  for (const l of L) { const [c, ...q] = l.split(" "); if (c === "v") v.push(q.map(Number)); else if (c === "vt") vt.push(q.map(Number)); else if (c === "vn") vn.push(q.map(Number)); else if (c === "usemtl") out[m = q[0]] = []; else if (c === "f") for (const t of q) { const [a, b, d] = t.split("/").map(n => n - 1); out[m].push([...v[a].map(x => x - .5), ...vn[d], ...vt[b], 1, 1, 1, 1]); } }
  return p.mats.map(q => ({ tex: q.px, texSize: q.T, V: out[q.name] }));
}
const apply = process.argv.includes("--apply"), dir = apply ? path.join(path.dirname(fileURLToPath(import.meta.url)), "../pipi-facilities/assets/pipifacilities") : fs.mkdtempSync(path.join(os.tmpdir(), "wfx-"));
const only = process.argv.slice(2).filter(a => a !== "--apply"), cells = []; let quads = 0, texels = 0;
for (const id of IDS) {
  if (only.length && !only.includes(id)) continue; const p = build(id); write(p, dir); const n = p.mats.reduce((a, m) => a + m.F.length, 0); quads += n; texels += p.mats.reduce((a, m) => a + m.T * m.T, 0);
  const b = [0, 1, 2].map(i => [Math.min(...p.v.map(q => q[i])) - .5, Math.max(...p.v.map(q => q[i])) - .5].map(q => q.toFixed(2)).join("..")); console.log(id.padEnd(15), String(n).padStart(5), "quads", p.mats.map(m => m.T).join("+").padEnd(8), "x", b[0], " y", b[1], " z", b[2]);
  if (process.env.OUT) { // merge the materials into one texture for the renderer
    const ms = load(p, dir), T = Math.max(...ms.map(m => m.texSize)) * 2, tx = Buffer.alloc(T * T * 4), V = []; ms.forEach((m, i) => { for (let y = 0; y < m.texSize; y++) for (let x = 0; x < m.texSize; x++) { const a = (y * m.texSize + x) * 4, c = (y * T + x + i * T / 2) * 4; for (let e = 0; e < 4; e++) tx[c + e] = e === 3 ? (m.tex[a + 3] > 90 ? 255 : 0) : m.tex[a + e]; } for (const q of m.V) { const r = [...q]; r[6] = (q[6] * m.texSize + i * T / 2) / T; r[7] = q[7] * m.texSize / T; r[0] *= 16; r[1] *= 16; r[2] *= 16; V.push(r); } });
    cells.push(render({ tex: tx, texSize: T, bones: [{ name: "r", origin: [0, 0, 0], parent: null, v: V }] }, { w: 300, h: 260, yaw: 32, pitch: 27, zoom: .95, glowHalo: false })); }
}
if (process.env.OUT) sheet(cells, 7, path.join(process.env.OUT, "wgame.png"));
console.log("total", quads, "quads,", (texels / 1048576).toFixed(2), "M texels");
if (apply) console.log(IDS.map(i => `"w_${i}"`).join(","));
