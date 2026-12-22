// 소원의 틈: the wish orb that shows the time left. A shell of tilted plates held by dragon claws; the light in the seams grows through six stages, then the shell bursts.
// Parts of make-fx-warden-game.mjs (written as fx_w_wish_*). norm 12 = shell radius, so display scale = radius in blocks. Flat pictures lie on the floor plane; the plugin tilts them to the viewer.
import { G, hx, bandRing } from "../make-fx-stage.mjs"; import { mat, RAMP, h2 } from "../lib-blocks.mjs";
Object.assign(RAMP, { wish: ["#140c2c", "#21143f", "#331f5c", "#4b2f80", "#6b46a6", "#9a72d0"], claw: ["#4a2a18", "#7c4a20", "#b87a2c", "#e0ac48", "#f6d888", "#fff4cc"] });
const O = [0, 0, 0], S = Math.sin, C = Math.cos, TAU = Math.PI * 2, claw = mat("claw"), dark = mat("wish");
// [shell ramp, tone, core ramp, tone, gap]
export const LEVEL = [["wish", 1, "vio", 2, 0], ["wish", 3, "pink", 2.6, .25], ["vio", 2, "pink", 4, .6], ["pink", 2.6, "sun", 3.4, 1], ["fire", 3.4, "sun", 4.4, 1.5], ["sun", 4.6, "sun", 5, 2.1]];
const LAT = [[-64, 5], [-33, 9], [0, 11], [33, 9], [64, 5]];
function shell(k, lv) {
  const [sr, sb, cr, cb, gap] = LEVEL[lv], R = 9.6 + gap;
  k.dens(.9, () => k.g(() => { for (const t of [[0, 0, 0], [45, 0, 45], [0, 45, 45], [45, 45, 0]]) k.at(O, t, () => k.c("core", [-6.4, -6.4, -6.4], [6.4, 6.4, 6.4], G(cr, { b: cb, rim: 0 }))); }));
  k.dens(1.2, () => LAT.forEach(([la, n], r) => { for (let q = 0; q < n; q++) { const w = TAU * Math.max(4.2, 9.6 * C(la / 57.3)) / n * .43, h = 2.35, out = gap * (h2(q, r, 3) - .4) * .8, tw = (h2(q, r, 4) - .5) * gap * 9;
    k.at(O, [0, (q + (r & 1) * .5) * 360 / n, 0], () => k.at(O, [-la, 0, 0], () => k.g(() => k.c("pl", [-w, -h, -R - 1.6 - out], [w, h, -R + .4 - out], lv === 0 ? dark : G(sr, { b: sb + (h2(q, r, 5) - .5) * .8, rc: Math.min(5, Math.round(sb) + 1) }), [0, 0, tw], [0, 0, -R])))); }
    if (Math.abs(la) > 50) k.at(O, [la > 0 ? 90 : -90, 0, 0], () => k.g(() => k.c("cap", [-2.2, -2.2, -R - 1.4], [2.2, 2.2, -R + .4], lv === 0 ? dark : G(sr, { b: sb })))); }));
}
/** four dragon claws gripping the shell from below */
function claws(k) { k.dens(1.2, () => { const P = [[-16.4, -1], [-15.8, -8], [-9.4, -13.6], [0, -15.6], [8.4, -12.8]];
  for (let q = 0; q < 4; q++) k.at(O, [0, q * 90 + 45, 0], () => { for (let e = 0; e < 4; e++) { const [a, b] = [P[e], P[e + 1]], L = Math.hypot(b[0] - a[0], b[1] - a[1]) / 2 + .7, m = [0, (a[0] + b[0]) / 2, (a[1] + b[1]) / 2], w = 1.9 - e * .35; k.c("cl", [-w, m[1] - L, m[2] - w], [w, m[1] + L, m[2] + w], claw, [Math.atan2(b[1] - a[1], b[0] - a[0]) * 57.2958, 0, 0], m); } });
  k.c("palm", [-3.6, -18.8, -3.6], [3.6, -14.6, 3.6], claw, [0, 45, 0], [0, -16, 0]); k.c("gem", [-1.5, -21, -1.5], [1.5, -18, 1.5], G("pink", { b: 4 }), [0, 0, 45], [0, -19.4, 0]); }); }
const soft = (stops, a0, pow) => (u, v, d) => { if (d >= 1) return null; const t = Math.floor((1 - d) * 14 + h2(Math.floor(u * 24), Math.floor(v * 24), 7) * .8) / 14, i = Math.min(stops.length - 1, Math.floor((1 - t) * stops.length)); return [...hx(stops[i]), Math.min(.95, a0 * t ** pow)]; };
const rays = (n, c, seed) => (u, v, d, a) => { if (d > 1 || d < .06) return null; const q = a / TAU * n, i = Math.round(q), len = .55 + .45 * h2((i + n) % n, seed), e = Math.abs(q - i) * TAU / n * d; if (d > len) return null; const w = .055 * (1 - d / len) + .006; return e > w ? null : [...hx(e < w * .45 ? "#ffffff" : c), .85 * (1 - d / len) ** .6]; };
export const WISH = {
  ...Object.fromEntries(LEVEL.map((l, i) => ["wish_orb_" + i, [12, k => shell(k, i)]])),
  wish_claws: [12, claws],
  wish_glow_0: [16, k => k.decal(0, 0, 16, soft(["#e8c8ff", "#b070f6", "#7f3cdc", "#5220a4"], .75, 1.5)), { px: 64, ext: 16, both: true }],
  wish_glow_1: [16, k => k.decal(0, 0, 16, soft(["#fff3c0", "#ffc860", "#ff8a5a", "#d0489a"], .85, 1.35)), { px: 64, ext: 16, both: true }],
  wish_glow_2: [16, k => k.decal(0, 0, 16, soft(["#ffffff", "#fffbe8", "#ffeeb0", "#ffd070"], 1.5, 1.1)), { px: 64, ext: 16, both: true }],
  wish_rays: [16, k => k.decal(0, 0, 16, rays(14, "#ffe08a", 3)), { px: 128, ext: 16, up: .8, both: true }],
  wish_beam: [16, k => k.dens(.5, () => k.g(() => k.beam(0, 0, 0, 16, 2.2, G("pink", { b: 4, rim: 0 }))))],
  wish_shards: [40, k => k.dens(1.1, () => { for (let q = 0; q < 46; q++) { const y = 1 - (q + .5) / 23, a = q * 2.39996, r = Math.sqrt(1 - y * y), d = 40 * (.62 + .38 * h2(q, 1)), p = [C(a) * r * d, y * d, S(a) * r * d], z = 1.4 + h2(q, 2) * 2.4; k.at(p, [h2(q, 3) * 180, h2(q, 4) * 180, h2(q, 5) * 90], () => k.g(() => k.c("sh", [p[0] - z, p[1] - z * .8, p[2] - z * .3], [p[0] + z, p[1] + z * .8, p[2] + z * .3], G(q % 3 ? "sun" : "pink", { b: 3 + h2(q, 6) * 2 })))); } })],
  wish_wave: [40, k => bandRing(k, O, 40, "sun", 2.4, 3, 32)],
};
