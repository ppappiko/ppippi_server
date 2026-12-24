// 치장: the outfits (make-outfits.mjs) and mount skins (make-mount-skins.mjs) as game files of PipiFacilities (Cosmetics.java draws them).
//   node dev/art/make-cosmetics.mjs [out dir]   default = dev/pipi-facilities/assets/pipifacilities/pets
//   cos_<set>.bbmodel  bones head | body skirt_f skirt_b arm_l arm_r leg_l leg_r | foot_l foot_r | back cape   (one group per wardrobe slot)
//   skin_<pet>.bbmodel the skin, with the animations of the pet it dresses
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Kit } from "./pets/kit.mjs";
import { OUTFITS } from "./make-outfits.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), OUT = process.argv[2] ?? path.resolve(here, "../pipi-facilities/assets/pipifacilities/pets");
// cube names (without _l / _r) that belong to the back slot, hang like a cape, or are skirt panels that follow the legs
const BACK = { redpanda: /^(bag|cot2?)$/, thundersheep: /^sl\d$/, ostrich: /^wi\d$/, penguin: /^(sled2?|run)$/, rhino: /^(bo2?|ba|ch2?|sm2?|ga)$/, fairy: /^w[12]$/ };
const CAPE = { tortoise: /^(ca\d|bk\d)$/, deer: /^(c\d|fl\d)$/ };
const SKIRT = { fairy: /^s[23]$/, tortoise: /^ro2$/, deer: /^ct$/ };
const DROP = { ostrich: /^bunr?$/, fairy: /^bn$/ };   // the figure's own hair: players keep theirs
const FOOT = /^(bf|ear)$/, base = n => n.replace(/_[lr]$/, "");
const K = 1.09, up = v => v && [v[0] * K, 28 + (v[1] - 28) * K, v[2] * K];   // hats sit over the hat layer of the player's skin
for (const [n, o] of Object.entries(OUTFITS)) {
  const k = new Kit("cos_" + n), names = new Map(), c0 = k.c.bind(k);
  let hat = false;
  k.c = (name, from, to, paint, rot, piv) => {
    const b = base(name);
    if (DROP[n]?.test(b)) return null;
    if (hat) { piv = up(piv ?? from.map((v, i) => (v + to[i]) / 2)); from = up(from); to = up(to); }
    if (SKIRT[n]?.test(b)) {
      const f = c0(name + "f", from, [to[0], to[1], .6], paint), h = c0(name + "b", [from[0] + .05, from[1] + .05, -.6], [to[0] - .05, to[1] - .05, to[2]], paint);
      names.set(f, "skirt_f"); names.set(h, "skirt_b"); return [f, h];
    }
    const id = c0(name, from, to, paint, rot, piv); names.set(id, b); return id;
  };
  hat = true; const head = o.head(k, () => null).flat(9).filter(Boolean); hat = false;
  const parts = [k.c("shell", [-4.15, 11.9, -2.15], [4.15, 24.1, 2.15], o.torso), o.body(k)].flat(9).filter(Boolean), pick = f => parts.filter(id => f(names.get(id)));
  const back = x => BACK[n]?.test(x), cape = x => CAPE[n]?.test(x);
  const sleeve = n !== "ostrich" ? o.sleeve : (x, y, z, ...r) => y > 21 ? o.sleeve(x, y, z, ...r) : null;   // bare arms show the player's skin
  const arm = s => k.G(s < 0 ? "arm_l" : "arm_r", [5 * s, 22, 0], [k.side(s, "sl", [3.85, 14, -2.15], [8.15, 24.15, 2.15], sleeve), o.glove && k.side(s, "gl", [3.8, 11.85, -2.2], [8.2, 14.2, 2.2], o.glove), o.arm?.(k, s)]);
  const legs = [-1, 1].map(s => { const extra = [o.leg?.(k, s)].flat(9).filter(Boolean), t = s < 0 ? "l" : "r"; return [
    k.G("leg_" + t, [2 * s, 12, 0], [k.side(s, "lg", [-.1, .6, -2.15], [4.15, 12.1, 2.15], o.legs), extra.filter(id => !FOOT.test(names.get(id)))]),
    k.G("foot_" + t, [2 * s, 12, 0], [k.side(s, "sh", [-.2, -.02, -2.75], [4.3, 3.5, 2.45], o.shoe), extra.filter(id => FOOT.test(names.get(id)))])]; }).flat();
  const G = (name, at, ids) => ids.length ? k.G(name, at, ids) : null;
  const tree = [G("head", [0, 24, 0], head), G("body", [0, 24, 0], pick(x => !x.startsWith("skirt_") && !back(x) && !cape(x))), G("skirt_f", [0, 12, 0], pick(x => x === "skirt_f")), G("skirt_b", [0, 12, 0], pick(x => x === "skirt_b")),
    arm(-1), arm(1), ...legs, G("back", [0, 24, 0], pick(back)), G("cape", [0, 23, 3], pick(cape))].filter(Boolean);
  const count = k.write(tree, path.join(OUT, "cos_" + n + ".bbmodel"));
  console.log(("cos_" + n).padEnd(18), count, "cubes", tree.map(b => b.name + ":" + b.children.length).join(" "));
}
for (const n of Object.keys(OUTFITS)) fs.copyFileSync(path.join(here, "preview/mount-skins", n + ".bbmodel"), path.join(OUT, "skin_" + n + ".bbmodel"));
