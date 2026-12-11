// Void stele (공허의 비석, entry of the 경험치 던전 「공허의 탑」 · boss 공허의 엔더 드래곤):  node dev/art/make-void-stele.mjs
// Designed for its boss (raid-stele-per-boss), not a recolour: a black obsidian obelisk on a purpur plinth, a glowing violet dragon
// eye carved into both faces (emissive), two swept-back black horns and a pair of folded bone-black wings framing the top, a slowly
// lit amethyst shard floating above, end rods on the plinth corners. Original design.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { writePng } from "./class-icons/pngio.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, "../pipi-facilities/assets/pipifacilities");
const tex = path.join(root, "textures/block");
let seed = 4711;
const rnd = () => (seed = (seed * 1664525 + 1013904223) >>> 0) / 4294967296;
const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
function img(w, h) {
  const px = Buffer.alloc(w * h * 4);
  return { w, h, px,
    set(x, y, c, a = 255) { if (x < 0 || y < 0 || x >= w || y >= h) return; const i = (y * w + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = a; },
    save(name) { fs.writeFileSync(path.join(tex, name + ".png"), writePng(px, w, h)); } };
}
const pick = l => hex(l[Math.floor(rnd() * l.length)]);

// purpur plinth
{ const t = img(16, 16); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) t.set(x, y, (y % 4 === 0 || (x + (y >> 2) * 4) % 8 === 0) ? hex("#8a5f8a") : pick(["#a97aa9", "#b385b3", "#9f709f"])); t.save("vstele_purpur"); }
// obsidian body: black-violet with faint purple flecks
{ const t = img(16, 16); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) t.set(x, y, rnd() < .07 ? pick(["#5b2f8f", "#3d2266"]) : pick(["#140f1f", "#1b1428", "#100c18", "#211832"])); t.save("vstele_obsidian"); }
// the dragon eye (32 px, front / back): slit pupil in a violet iris with a glow ring, carved frame
{
  const S = 32, t = img(S, S);
  for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
    const dx = (x + .5 - 16) / 13, dy = (y + .5 - 16) / 7.5, d = Math.hypot(dx, dy);
    if (d > 1.18) { t.set(x, y, [0, 0, 0], 0); continue; }
    if (d > 1) { t.set(x, y, hex("#2a1a3a")); continue; }                           // carved lid rim
    const px = Math.abs(x + .5 - 16), slit = px < 1.6 - Math.abs(y + .5 - 16) * .06;
    if (slit) { t.set(x, y, hex("#0a0610")); continue; }                             // slit pupil
    const ring = Math.hypot((x + .5 - 16) / 7.5, (y + .5 - 16) / 7);
    t.set(x, y, ring < .5 ? hex("#f0b8ff") : ring < .8 ? hex("#c77dff") : d < .85 ? hex("#9d4edd") : hex("#6a2fa6"));
  }
  t.save("vstele_eye");
}
// horns / wing bones: black with a pale edge
{ const t = img(16, 16); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) t.set(x, y, x === 0 || y === 0 ? hex("#4a3a5a") : pick(["#16121c", "#1d1826", "#120e17"])); t.save("vstele_horn"); }
// amethyst shard (glowing)
{ const t = img(16, 16); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) t.set(x, y, x === y || x + y === 15 ? hex("#ffe8ff") : pick(["#c77dff", "#b05ee8", "#d9a3ff"])); t.save("vstele_shard"); }

// ---- model ----
const T = { pur: "#pur", obs: "#obs", eye: "#eye", horn: "#horn", shard: "#shard" };
const GLOW = { block_light: 15, sky_light: 15 };
function faceUv(dir, f, t) {
  const sx = t[0] - f[0], sy = t[1] - f[1], sz = t[2] - f[2];
  const [w, h] = dir === "up" || dir === "down" ? [sx, sz] : dir === "north" || dir === "south" ? [sx, sy] : [sz, sy];
  return [0, 0, Math.min(16, w), Math.min(16, h)];
}
function box(from, to, texture, opts = {}) {
  const faces = {};
  for (const dir of opts.only || ["north", "east", "south", "west", "up", "down"]) faces[dir] = { uv: opts.uvAll || faceUv(dir, from, to), texture };
  const el = { from, to, faces };
  if (opts.rot) el.rotation = opts.rot;
  if (opts.glow) { el.shade = false; el.neoforge_data = GLOW; }
  return el;
}
const elements = [
  // plinth (two steps) + end rods on the corners
  box([-2, 0, -2], [18, 2, 18], T.pur), box([0, 2, 0], [16, 3.5, 16], T.pur),
  ...[[-1.5, -1.5], [16.5, -1.5], [-1.5, 16.5], [16.5, 16.5]].map(([x, z]) => box([x - .5, 2, z - .5], [x + .5, 7, z + .5], T.shard, { glow: true })),
  // the obelisk, tapering
  box([3, 3.5, 4.5], [13, 20, 11.5], T.obs), box([4, 20, 5], [12, 25, 11], T.obs), box([5.5, 25, 6], [10.5, 28, 10], T.obs), box([7, 28, 7], [9, 29.6, 9], T.obs),
  // the dragon eye on both faces (emissive)
  box([3.5, 9, 4.4], [12.5, 16, 4.5], T.eye, { only: ["north"], uvAll: [0, 0, 16, 16], glow: true }),
  box([3.5, 9, 11.5], [12.5, 16, 11.6], T.eye, { only: ["south"], uvAll: [0, 0, 16, 16], glow: true }),
  // swept-back horns from the top shoulders
  box([3.5, 24, 7], [5, 30, 8.5], T.horn, { rot: { origin: [4.25, 24, 7.75], axis: "z", angle: 22.5 } }),
  box([11, 24, 7], [12.5, 30, 8.5], T.horn, { rot: { origin: [11.75, 24, 7.75], axis: "z", angle: -22.5 } }),
  // folded wings: a bone spar and a thin membrane leaning against each side
  box([1.5, 12, 7.2], [3, 26, 8.8], T.horn, { rot: { origin: [2.25, 12, 8], axis: "z", angle: 22.5 } }),
  box([13, 12, 7.2], [14.5, 26, 8.8], T.horn, { rot: { origin: [13.75, 12, 8], axis: "z", angle: -22.5 } }),
  box([2.2, 6, 7.9], [3.4, 24, 8.1], T.horn, { only: ["north", "south"] }),
  box([12.6, 6, 7.9], [13.8, 24, 8.1], T.horn, { only: ["north", "south"] }),
  // the floating shard over the tip
  box([7.2, 30.4, 7.2], [8.8, 32, 8.8], T.shard, { glow: true, rot: { origin: [8, 31.2, 8], axis: "y", angle: 45 } }),   // (model limit: y <= 32)
];
const ns = n => "pipifacilities:block/" + n;
fs.writeFileSync(path.join(root, "models/block/void_stele.json"), JSON.stringify({
  textures: { pur: ns("vstele_purpur"), obs: ns("vstele_obsidian"), eye: ns("vstele_eye"), horn: ns("vstele_horn"), shard: ns("vstele_shard"), particle: ns("vstele_obsidian") },
  render_type: "minecraft:cutout", ambientocclusion: false, elements }));
fs.writeFileSync(path.join(root, "blockstates/void_stele.json"), JSON.stringify({ variants: { "": { model: "pipifacilities:block/void_stele" } } }));
fs.writeFileSync(path.join(root, "models/item/void_stele.json"), JSON.stringify({ parent: "pipifacilities:block/void_stele",
  display: { gui: { rotation: [30, 225, 0], translation: [0, -3.5, 0], scale: [0.36, 0.36, 0.36] }, ground: { rotation: [0, 0, 0], translation: [0, 3, 0], scale: [0.25, 0.25, 0.25] },
    fixed: { rotation: [0, 0, 0], translation: [0, -3, 0], scale: [0.4, 0.4, 0.4] }, thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.25, 0.25, 0.25] },
    firstperson_righthand: { rotation: [0, 45, 0], translation: [0, 0, 0], scale: [0.25, 0.25, 0.25] } } }));
console.log("void_stele: " + elements.length + " elements");
