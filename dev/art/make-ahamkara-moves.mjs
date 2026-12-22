// Motion previews of 아함카라. Nothing here touches the game files.
//   OUT=<dir> node make-ahamkara-moves.mjs poses [motion@sec,...] | clip <panel> [part parts] | save (preview/ahamkara/boss_ahamkara.bbmodel, read back)
import fs from "node:fs"; import path from "node:path"; import { fileURLToPath } from "node:url";
import { Blocks, fbm, h2, render } from "./lib-blocks.mjs"; import { sheet, animsOf, poseAt } from "./lib-hires.mjs";
import { ahamkara } from "./make-ahamkara-boss.mjs"; import { bind, IDS } from "./ahamkara/moves.mjs"; import { posed, animations } from "./sorrow/motion.mjs";
const FIT = [-88, 88, -14, 134], CAM = { bg: [[104, 70, 74], [26, 18, 28]], halo: .3, yaw: 26, pitch: 9 };
function floor() {
  const g = new Blocks("floor", { T: 512, D: 1 }), R = 86; g.Dc = .8;
  g.c("floor", [-R, -2, -R + 12], [R, 0, R - 20], (x, y, z, f) => { if (f !== "up") return [20, 14, 22]; const bx = Math.floor(x / 12), o = (bx & 1) * 6, bz = Math.floor((z + o) / 12), e = x - bx * 12 < 1.6 || z + o - bz * 12 < 1.6, t = (e ? .05 : .3 + h2(bx, bz, 4) * .35) + (fbm(x * .06 + 9, z * .06 + 9, 6, 3) - .5) * .3; return [30 + t * 90, 24 + t * 72, 36 + t * 86]; });
  g.Dc = .05; g.c("under", [-R + .2, -170, -R + 12.2], [R - .2, -2, R - 20.2], () => [17, 12, 20]); return g.finish({ ao: 0, lo: [-90, -6, -90], N: [4, 4, 4] }).scene({});
}
function build() {
  const k = ahamkara(), f = floor(), W = 1536, tex = Buffer.alloc(W * W * 4), put = (px, T, x) => { for (let y = 0; y < T; y++) px.copy(tex, (y * W + x) * 4, y * T * 4, (y + 1) * T * 4); }; put(k.px, k.T, 0); put(f.tex, f.texSize, k.T);
  const uv = (v, T, x) => v.map(a => { const b = a.slice(); b[6] = (a[6] * T + x) / W; b[7] = a[7] * T / W; return b; }), F = uv(f.bones[0].v, f.texSize, k.T);
  return { k, D: bind(k), scene: (p, fl = true) => ({ tex, texSize: W, bones: [{ name: "r", origin: [0, 0, 0], parent: null, v: [...uv(k.scene(p).bones[0].v, k.T, 0), ...(fl ? F : [])] }] }) };
}
const light = (p, lit) => { for (const [id, v] of Object.entries(lit ?? {})) p["eye_" + id + "_glow"] = { s: [v, v, v] }; return p; };
const LIT = { l2: 1, r4: 1 };
export const PANELS = { // [motion, seconds, start, lit(t)]
  appear: [["appear", 3.6], ["idle", 2.4]], claw: [["idle", 1.4], ["clawR", 1.7], ["clawL", 1.7], ["idle", 1.2]], whip: [["whipL", 3], ["whipR", 3]], breath: [["idle", .8], ["breath", 4.4], ["idle", .8]],
  eyes: [["stagger", 2.7, 0, t => t > .7 && LIT], ["eyehit", .8, 0, t => t < .08 ? LIT : { r4: 1 }], ["eyehit", .8, 0, t => t < .08 && { r4: 1 }], ["retreat", 1.7]], fall: [["fall", 6]], wipe: [["idle", .9], ["wipe", 3.8], ["idle", 1.3]], death: [["idle", .6], ["death", 5.4]] };
const [mode, name] = process.argv.slice(2), O = process.env.OUT, FPS = 15;
if (mode === "save") {
  const k = ahamkara(), D = bind(k), f = path.join(path.dirname(fileURLToPath(import.meta.url)), "preview/ahamkara/boss_ahamkara.bbmodel"); k.save(f, animations(k, D)); const A = animsOf(f); let worst = [0];
  for (const [n, m] of Object.entries(D.moves)) for (let t = 0; t < m.len - .01; t += .05) { const x = k.mats(posed(k, D, n, t)), y = k.mats(poseAt(A[n], t / m.len)); for (const b of k.bones) for (let i = 0; i < 12; i++) { const d = Math.abs(x.get(b)[i] - y.get(b)[i]); if (!(d <= worst[0])) worst = [d, n, b.name, t.toFixed(2)]; } }
  console.log(Object.keys(A).length + " motions", Math.round(fs.statSync(f).size / 1024) + " KB", "largest matrix error", worst[0].toFixed(2), worst.slice(1).join(" "));
}
if (mode === "poses") { const m = build(), list = (name ?? "idle@1,appear@1.1,appear@2.2,clawR@.55,clawR@.8,whipL@.9,whipL@1.3,whipR@1.3,breath@.8,breath@1.2,breath@3,stagger@.16,stagger@1.6,eyehit@.1,retreat@.75,retreat@1.3,fall@.5,fall@1.8,wipe@.6,wipe@2.4,wipe@2.65,death@.3,death@2.3,death@4.2").split(",").map(s => s.split("@"));
  sheet(list.map(([n, t]) => render(m.scene(light(posed(m.k, m.D, n, +t), n === "stagger" && +t > .7 && LIT), n !== "fall"), { ...CAM, w: 330, h: 300, fit: FIT, yaw: +(process.env.YAW ?? 26) })), 6, path.join(O, "aham_poses.png")); }
if (mode === "clip") { const m = build(), [part = 0, parts = 1] = process.argv.slice(4).map(Number); let f = 0;
  for (const [n, d, from = 0, lit] of PANELS[name]) for (let q = 0; q < Math.round(d * FPS); q++, f++) { if (f % parts !== part) continue; const t = from + q / FPS; render(m.scene(light(posed(m.k, m.D, n, t), lit?.(t) || null), n !== "fall"), { ...CAM, w: 400, h: 364, fit: FIT, ...(name === "eyes" ? { yaw: 0, pitch: 4 } : {}), file: path.join(O, `clip_a_${name}_${String(f).padStart(3, "0")}.png`) }); } console.log(name, f, "frames"); }
