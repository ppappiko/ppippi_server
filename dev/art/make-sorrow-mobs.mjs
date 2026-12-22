// The lord's eight mourners as chunky boss-style .bbmodel files with the live hive_* animations (2026-12-21).
//   OUT=<dir> node dev/art/make-sorrow-mobs.mjs [id...]   -> preview/sorrow-lord/<id>.bbmodel + pictures (idle views, walk, attack)
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Blocks, render } from "./lib-blocks.mjs";
import { sheet, animsOf, poseAt } from "./lib-hires.mjs";
import MOBS from "./sorrow/court.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), DST = path.join(here, "preview/sorrow-lord"), LIVE = path.join(here, "../pipi-facilities/assets/pipifacilities/pets"), P = process.env.OUT, only = process.argv.slice(2);
for (const [id, fn] of Object.entries(MOBS)) {
  if (only.length && !only.includes(id)) continue;
  const k = new Blocks(id, { T: 512, D: 2 }); fn(k); k.finish();
  const live = path.join(LIVE, id + ".bbmodel"), src = JSON.parse(fs.readFileSync(live)), A = animsOf(live), want = new Set(Object.values(A).flatMap(a => Object.keys(a.t)));
  const miss = [...want].filter(n => !k.bones.some(b => b.name === n)), old = {}, W = b => { if (typeof b === "object") { old[b.name] = b; b.children.forEach(W); } }; src.outliner.forEach(W);
  const off = k.bones.filter(b => old[b.name] && b.origin.some((v, i) => Math.abs(v - old[b.name].origin[i]) > .01)).map(b => b.name);
  k.save(path.join(DST, id + ".bbmodel"), src.animations);
  console.log(id.padEnd(14), k.cubes.length, "cubes, texture", Math.round(k.top / k.T * 100) + "%", miss.length ? "MISSING " + miss : "", off.length ? "PIVOT " + off : "");
  if (!P) continue;
  const o = { w: 520, h: 640, bg: [[96, 84, 92], [30, 25, 34]] }, r = (a, t, v, n) => render(k.scene(poseAt(A[a], t)), { ...o, ...v, file: path.join(P, `${id}_${n}.png`) });
  sheet([r("idle", 0, { yaw: 30, pitch: 6 }, "q"), r("idle", 0, { yaw: 0, pitch: 3 }, "f"), r("idle", 0, { yaw: 205, pitch: 8 }, "b"), r("walk", .25, { yaw: 30, pitch: 6 }, "walk"), r("work", .45, { yaw: 30, pitch: 6 }, "work")], 5, path.join(P, id + ".png"));
}
