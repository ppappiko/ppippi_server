// 심장런 monsters (ahamkara/hollow.mjs).
//   OUT=<dir> node dev/art/make-ahamkara-mobs.mjs poses [id]          -> <id>_poses.png
//   OUT=<dir> node dev/art/make-ahamkara-mobs.mjs clip <id> [part parts] -> clip_<id>_%03d.png (15 fps)
//   node dev/art/make-ahamkara-mobs.mjs save                          -> pets/<id>.bbmodel of PipiFacilities (drawn by RaidMobRenderer), read back and compared
import fs from "node:fs"; import path from "node:path"; import { fileURLToPath } from "node:url";
import { render } from "./lib-blocks.mjs"; import { sheet, animsOf, poseAt } from "./lib-hires.mjs"; import { posed, animations } from "./sorrow/motion.mjs"; import { hollow, MODELS, MOVES } from "./ahamkara/hollow.mjs";
const [mode, name, part = 0, parts = 1] = process.argv.slice(2), O = process.env.OUT, FIT = { husk_servant: [-20, 20, -3, 37], husk_archer: [-23, 23, -3, 43], husk_captain: [-42, 42, -6, 78] }, CAM = { bg: [[60, 48, 74], [16, 13, 24]], glowHalo: true, halo: .3 };
export const CLIP = { husk_servant: [["rise", .7], ["idle", 1], ["walk", 1.4], ["attack", .5], ["attack", .5], ["idle", .9]], husk_archer: [["rise", .7], ["walk", 1.6], ["attack", .9], ["attack", .9], ["idle", .9]], husk_captain: [["rise", .7], ["walk", 1.1], ["attack", 1.3], ["shoot", 1.3], ["idle", .6]] };
if (process.argv[1]?.endsWith("make-ahamkara-mobs.mjs")) for (const id of name ? [name] : Object.keys(MODELS)) {
  const k = hollow(id), D = MOVES[id];
  if (mode === "poses") {
    const o = { ...CAM, w: 420, h: 420, fit: FIT[id] }, v = (n, t, yaw, pitch = 7) => render(k.scene(posed(k, D, n, t)), { ...o, yaw, pitch });
    sheet([v("idle", 0, 32), v("idle", 0, 0, 3), v("idle", 0, 90), v("idle", 0, 200), v("walk", D.moves.walk.len * .25, 60), v("rise", .2, 32), v("attack", id === "husk_captain" ? .55 : id === "husk_archer" ? .43 : .1, 40), v(...(id === "husk_captain" ? ["attack", .7] : ["attack", id === "husk_archer" ? .5 : .21]), 60), ...(D.moves.shoot ? [v("shoot", .5, 40)] : [])], 4, path.join(O, id + "_poses.png")); console.log(id, k.cubes.length, "cubes, texture", Math.round(k.top / k.T * 100) + "%");
  }
  if (mode === "clip") { let f = 0; for (const [n, d] of CLIP[id]) for (let q = 0; q < Math.round(d * 15); q++, f++) if (f % parts === +part) render(k.scene(posed(k, D, n, q / 15)), { ...CAM, w: 426, h: 480, fit: FIT[id], yaw: 36, pitch: 8, file: path.join(O, `clip_${id}_${String(f).padStart(3, "0")}.png`) }); console.log(id, f, "frames"); }
  if (mode === "save") {
    const f = path.join(path.dirname(fileURLToPath(import.meta.url)), "../pipi-facilities/assets/pipifacilities/pets", id + ".bbmodel"); k.save(f, animations(k, D)); const A = animsOf(f); let worst = 0;
    for (const [n, m] of Object.entries(D.moves)) for (let t = 0; t < m.len - .01; t += .05) { const x = k.mats(posed(k, D, n, t)), y = k.mats(poseAt(A[n], t / m.len)); for (const b of k.bones) for (let i = 0; i < 12; i++) worst = Math.max(worst, Math.abs(x.get(b)[i] - y.get(b)[i])); }
    console.log(id, Object.keys(A).join(" "), Math.round(fs.statSync(f).size / 1024) + " KB, largest matrix error", worst.toFixed(2));
  }
}
