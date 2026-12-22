// 통곡의 왕좌 raid in high detail (2026-12-21): the lord and his eight mourners as smooth, sculpted dark-fantasy models.
//   node dev/art/make-sorrow-raid.mjs [id...]   -> dev/art/preview/sorrow-raid/<id>.json (+ png previews with OUT=<dir>)
// Same bones and pivots as the hive_* models, so the raid's animations fit. Original designs: a court of mourners, weeping masks,
// black mourning cloth, tarnished gold, soul-green tears (the green stays the weak-point colour).
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Model, render, sheet, animsOf, place, mT, mR, mS, mm, add, sub, mulS, norm, lerp, lerp3, clamp, smooth, bump, TAU, rad, h2, fbm, spline } from "./lib-hires.mjs";
export const here = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.join(here, "preview/sorrow-raid"); fs.mkdirSync(OUT, { recursive: true });
export const MODELS = {};
for (const f of ["lord", "mobs"]) if (fs.existsSync(path.join(here, "sorrow", f + ".mjs"))) Object.assign(MODELS, (await import("./sorrow/" + f + ".mjs")).default);
const only = process.argv.slice(2), P = process.env.OUT;
for (const [id, fn] of Object.entries(MODELS)) {
  if (only.length && !only.includes(id)) continue;
  const M = new Model(id); fn(M); M.bake(); M.save(path.join(OUT, id + ".json"));
  console.log(id.padEnd(14), M.parts, "pieces", M.quads, "quads", M.bones.length, "bones");
  if (!P) continue;
  const boss = id === "boss_lord", w = boss ? 900 : 520, h = boss ? 1000 : 620, live = path.join(here, "../pipi-facilities/assets/pipifacilities/pets", id + ".bbmodel"), A = !boss && fs.existsSync(live) ? animsOf(live) : null;
  if (A) for (const a of Object.values(A)) for (const n of Object.keys(a.t)) if (!M.bones.some(b => b.name === n)) console.log("  missing bone", n);
  const v = (o, t) => render(M, { w, h, ...o, file: path.join(P, `${id}_${t}.png`) });
  const cells = [v({ yaw: 32, pitch: 6 }, "q"), v({ yaw: 0, pitch: 3 }, "f"), v({ yaw: 205, pitch: 8 }, "b")];
  if (A && process.env.ANIM) for (const n of ["walk", "work"]) cells.push(v({ yaw: 32, pitch: 6, anim: A[n], t: .3 }, n));
  sheet(cells, cells.length, path.join(P, id + ".png"));
}
