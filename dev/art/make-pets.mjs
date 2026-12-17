// All pet models (2026-12-11 remake in the void dragon's style): geometry + painted texture + animations, one command.
//   node dev/art/make-pets.mjs [skin...]
//   node dev/art/preview-pets.mjs sheet fox,cat,owl out.png            (preview; "walk 6" after the file = frames)
// 1. geometry from pets/*.mjs  2. base motions from make-pet-anims.mjs  3. the extra joints (knees, tail segments) get keys derived
//    from their parent: *_low folds while the leg swings forward, *_b / *_c / *_d trail behind the bone they hang on.
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { execFileSync } from "node:child_process";
import { fileURLToPath, pathToFileURL } from "node:url";
import { Kit, save } from "./pets/kit.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), OUT = path.resolve(here, "../pipi-facilities/assets/pipifacilities/pets");
const PETS = {};
for (const f of fs.readdirSync(path.join(here, "pets"))) if (f !== "kit.mjs" && f.endsWith(".mjs"))
  for (const set of Object.values(await import(pathToFileURL(path.join(here, "pets", f))))) Object.assign(PETS, set);
const only = process.argv.slice(2), names = Object.keys(PETS).filter(n => !only.length || only.includes(n));
for (const n of names) {
  const k = new Kit(n, PETS[n].opts), tree = PETS[n](k), c = k.write(tree, path.join(OUT, n + ".bbmodel"));
  console.log(n.padEnd(13), c, "cubes, texture", k.T, Math.round(k.top / k.T * 100) + "%");
}
execFileSync(process.execPath, [path.join(here, "make-pet-anims.mjs"), ...names], { stdio: ["ignore", "ignore", "inherit"] });

const r3 = v => Math.round(v * 1000) / 1000, TAU = Math.PI * 2;
function joints(m) {
  const par = {}, nm = {};
  const walk = (o, p) => { for (const c of o) if (c.uuid) { par[c.uuid] = p; nm[c.uuid] = c.name; walk(c.children || [], c.uuid); } };
  walk(m.outliner, null);
  for (const a of m.animations) {
    const N = Math.max(8, Math.min(40, Math.round(a.length * 14))), loop = a.loop === "loop";
    const track = id => {
      const ks = a.animators[id]?.keyframes.filter(k => k.channel === "rotation"); if (!ks?.length) return null;
      return t => {
        t = loop ? ((t % a.length) + a.length) % a.length : Math.max(0, Math.min(a.length, t));
        let i = 0; while (i < ks.length - 2 && ks[i + 1].time < t) i++;
        const A = ks[i], B = ks[i + 1] ?? A, f = B.time > A.time ? Math.max(0, Math.min(1, (t - A.time) / (B.time - A.time))) : 0, p = A.data_points[0], q = B.data_points[0];
        return [p.x + (q.x - p.x) * f, p.y + (q.y - p.y) * f, p.z + (q.z - p.z) * f];
      };
    };
    const put = (id, fn) => {
      if (a.animators[id]) return;
      const keys = [];
      for (let i = 0; i <= N; i++) { const t = i / N * a.length, v = fn(t, i / N); keys.push({ channel: "rotation", data_points: [{ x: r3(v[0]), y: r3(v[1]), z: r3(v[2]) }], uuid: crypto.randomUUID(), time: r3(t), color: -1, interpolation: "catmullrom" }); }
      a.animators[id] = { name: nm[id], type: "bone", keyframes: keys };
    };
    for (const [id, name] of Object.entries(nm)) {
      const T = track(par[id]), dt = a.length / 40;
      if (/_low$/.test(name)) {
        if (T) put(id, t => { const v = (T(t + dt)[0] - T(t - dt)[0]) / (2 * dt) * Math.min(1, a.length); return [Math.max(0, Math.min(52, -v * .34)), 0, 0]; });
      } else if (/_[bcd]$/.test(name)) {
        const q = "bcd".indexOf(name.at(-1)) + 1, lag = Math.min(.16, a.length * .12), s = a.name === "idle" || a.name === "ride_idle" ? 1 : .6;
        put(id, (t, p) => { const v = T ? T(t - lag) : [0, 0, 0]; return [v[0] * .55 + s * 3 * Math.sin(TAU * (2 * p - .12 * q)), v[1] * .65 + s * 5 * Math.sin(TAU * (p - .14 * q)), v[2] * .5]; });
      }
    }
  }
}
for (const n of names) { const f = path.join(OUT, n + ".bbmodel"), m = JSON.parse(fs.readFileSync(f)); joints(m); save(f, JSON.stringify(m)); }
