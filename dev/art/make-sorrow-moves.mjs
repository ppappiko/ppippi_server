// Motion previews of 통곡의 왕좌 (lord + eight mourners). Nothing here touches the game files.
//   OUT=<dir> node dev/art/make-sorrow-moves.mjs poses <id> [motion@sec,...]  -> <id>_poses.png (every motion at key moments)
//   OUT=<dir> node dev/art/make-sorrow-moves.mjs clip <panel> [part parts]    -> clip_<panel>_%03d.png frames
//   node dev/art/make-sorrow-moves.mjs save <id>                               -> preview/sorrow-lord/<id>.bbmodel with the motions, read back and compared
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Blocks, RAMP, fbm, h2, render } from "./lib-blocks.mjs";
import { sheet, animsOf, poseAt } from "./lib-hires.mjs";
import { lord } from "./make-sorrow-lord.mjs";
import COURT from "./sorrow/court.mjs";
import { MOBS } from "./sorrow/moves.mjs";
import { posed, animations } from "./sorrow/motion.mjs";
const hx = c => [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16));
/** floor half size, camera frame */
export const VIEW = { boss_lord: [54, [-50, 50, -12, 80]], hive_runner: [22, [-20, 20, -5, 32]], hive_bomber: [26, [-25, 25, -6, 40]], hive_acolyte: [26, [-26, 26, -6, 42]], hive_knight: [36, [-34, 34, -8, 54]], hive_wizard: [32, [-33, 33, -7, 59]], hive_keeper: [42, [-44, 44, -8, 74]], hive_tentacle: [44, [-46, 46, -8, 76]], hive_ogre: [44, [-40, 40, -9, 64]] };
export function model(id) { if (id === "boss_lord") return lord(); const k = new Blocks(id, { T: 512, D: 2 }); COURT[id](k); return k.finish(); }
/** a slab of the raid's floor; deep, so a sunk model stays hidden */
function floor(R) {
  const g = new Blocks("floor", { T: 512, D: 1 }), u = R / 4; g.Dc = 100 / R / 2;
  g.c("floor", [-R, -2, -R], [R, 0, R], (x, y, z, f) => { if (f !== "up") return [18, 16, 24]; const bx = Math.floor(x / u), s = (bx & 1) * u / 2, bz = Math.floor((z + s) / u), e = x - bx * u < u / 9 || z + s - bz * u < u / 9, t = e ? .08 : .3 + h2(bx, bz, 4) * .22, n = fbm(x / u * .8 + 9, z / u * .8 + 2, 6, 3); return n > .63 ? hx(RAMP.soul[0]).map(v => v * .5) : [44 + t * 58, 42 + t * 50, 56 + t * 62]; });
  g.Dc = .05; g.c("under", [-R + .1, -120, -R + .1], [R - .1, -2, R - .1], () => [15, 14, 21]);
  return g.finish({ cell: 1, lo: [-64, -4, -64], N: [128, 8, 128] }).scene({});
}
/** model and floor share one 1200 texture: model top-left, floor to its right */
function build(id) {
  const k = model(id), f = floor(VIEW[id][0]), W = 1200, tex = Buffer.alloc(W * W * 4), put = (px, T, x) => { for (let y = 0; y < T; y++) px.copy(tex, (y * W + x) * 4, y * T * 4, (y + 1) * T * 4); };
  put(k.px, k.T, 0); put(f.tex, f.texSize, k.T); const uv = (v, T, x) => v.map(a => { const b = a.slice(); b[6] = (a[6] * T + x) / W; b[7] = a[7] * T / W; return b; }), F = uv(f.bones[0].v, f.texSize, k.T);
  return { k, scene: p => ({ tex, texSize: W, bones: [{ name: "r", origin: [0, 0, 0], parent: null, v: [...uv(k.scene(p).bones[0].v, k.T, 0), ...F] }] }) };
}
const CAM = { yaw: 34, pitch: 11, bg: [[96, 84, 92], [30, 25, 34]], glowHalo: true, halo: .22 };
/** `jump`: entity movement the server makes, added only for the preview (the leap of 문지기) */
const pose = (k, id, n, t) => { const p = posed(k, MOBS[id], n, t), j = MOBS[id].moves[n].jump; if (j && t > j[0] && t < j[1]) { const u = (t - j[0]) / (j[1] - j[0]); p.root.t[1] += 4 * u * (1 - u) * j[2]; } return p; };
const L = "boss_lord";
export const PANELS = { // about 6 s each
  appear: [L, [["appear", 2.4], ["idle", 3.6]]], throw: [L, [["idle", .6], ["throwR", 1.6], ["throwL", 1.6], ["throwR", 1.6], ["idle", .6]]], axe: [L, [["idle", .8], ["axeR", 3.9], ["idle", 1.3]]], stun: [L, [["expose", 1.2], ["stun", 2], ["groggy", 2.8]]],
  gather: [L, [["groggy", .4], ["rise", 1.4], ["gather", 4.2]]], wipe: [L, [["gather", 2], ["wipe", 2.4], ["idle", 1.6]]], vanish: [L, [["expose", 1.8], ["vanish", 1.5], [null, 2.7]]], death: [L, [["groggy", 1.2], ["death", 4.8]]],
  runner: ["hive_runner", [["idle", 1.3], ["walk", 1.7], ["attack", .46], ["attack", .46], ["idle", .4], ["death", 1.68]]], bomber: ["hive_bomber", [["idle", 1.1], ["walk", 2.2], ["burst", 1.07], [null, 1.63]]], acolyte: ["hive_acolyte", [["idle", 1], ["walk", 1.6], ["attack", .95], ["idle", .5], ["death", 1.95]]], knight: ["hive_knight", [["walk", 1.4], ["cannon", 1.4], ["bash", .5], ["idle", .5], ["death", 2.2]]],
  wizard: ["hive_wizard", [["idle", 1.2], ["walk", 1.4], ["attack", 1.3], ["death", 2.1]]], keeper: ["hive_keeper", [["walk", 1.3], ["leap", 1.5], ["stun", 1.4], ["death", 1.8]]], tentacle: ["hive_tentacle", [["rise", 1.7], ["drain", 1.8], ["hurt", .6], ["death", 1.9]]], ogre: ["hive_ogre", [["walk", 1.1], ["slam", 1.05], ["beam", 1.6], ["death", 2.25]]],
};
if (process.argv[1]?.endsWith("make-sorrow-moves.mjs")) {
  const [mode, name] = process.argv.slice(2), O = process.env.OUT, FPS = 15;
  if (mode === "save") {
    const k = model(name), D = MOBS[name], f = path.join(path.dirname(fileURLToPath(import.meta.url)), "preview/sorrow-lord", name + ".bbmodel"); k.save(f, animations(k, D)); const A = animsOf(f); let worst = [0];
    for (const [n, m] of Object.entries(D.moves)) for (let t = 0; t < m.len - .01; t += .05) { const x = k.mats(posed(k, D, n, t)), y = k.mats(poseAt(A[n], t / m.len)); for (const b of k.bones) for (let i = 0; i < 12; i++) { const d = Math.abs(x.get(b)[i] - y.get(b)[i]); if (d > worst[0]) worst = [d, n, b.name, t.toFixed(2)]; } }
    console.log(name, Object.keys(A).length + " motions", Math.round(fs.statSync(f).size / 1024) + " KB", "largest matrix error", worst[0].toFixed(2), worst.slice(1).join(" "));
  }
  if (mode === "poses") {
    const m = build(name), D = MOBS[name], list = process.argv[4] ? process.argv[4].split(",").map(s => s.split("@")) : Object.entries(D.moves).flatMap(([n, q]) => (q.loop ? [.2] : [.3, .55, 1]).map(f => [n, f * q.len]));
    sheet(list.map(([n, t]) => render(m.scene(pose(m.k, name, n, +t)), { ...CAM, w: 300, h: 300, fit: VIEW[name][1], yaw: +(process.env.YAW ?? 34) })), 6, path.join(O, name + "_poses.png")); console.log(name, list.map(([n, t]) => n + "@" + (+t).toFixed(2)).join(" "));
  }
  if (mode === "clip") {
    const [id, seq] = PANELS[name], m = build(id), [part = 0, parts = 1] = process.argv.slice(4).map(Number); let f = 0;
    for (const [n, d, from = 0] of seq) for (let q = 0; q < Math.round(d * FPS); q++, f++) { if (f % parts !== part) continue; render(m.scene(n ? pose(m.k, id, n, from + q / FPS) : { root: { t: [0, -200, 0] } }), { ...CAM, w: 400, h: 364, fit: VIEW[id][1], file: path.join(O, `clip_${name}_${String(f).padStart(3, "0")}.png`) }); }
    console.log(name, f, "frames");
  }
}
