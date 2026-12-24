// Wish stele (소원의 비석, boss gate of 아함카라):  node dev/art/make-wish-stele.mjs
// Designed for its boss (raid-stele-per-boss): the dragon's own red-scaled hand breaks out of a cracked basalt plinth and closes its four
// bone talons around a burning golden wish. A straw rope with five-coloured wish cloths (금줄, 오방색) is tied around the wrist, bone
// spines stand on the corners. The same from all four sides, so builders can place it anywhere. Original design. Model limit: y <= 32.
import fs from "node:fs"; import path from "node:path"; import { fileURLToPath } from "node:url";
import { writePng } from "./class-icons/pngio.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), root = path.resolve(here, "../pipi-facilities/assets/pipifacilities"), tex = path.join(root, "textures/block");
let seed = 6121; const rnd = () => (seed = (seed * 1664525 + 1013904223) >>> 0) / 4294967296;
const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16)), pick = l => hex(l[Math.floor(rnd() * l.length)]);
function img(name, fn, w = 16, h = 16) { const px = Buffer.alloc(w * h * 4); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const c = fn(x, y); if (!c) continue; const i = (y * w + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = 255; } fs.writeFileSync(path.join(tex, "wish_stele_" + name + ".png"), writePng(px, w, h)); }
// overlapping scales, lit from above: dark seam, bright rim
img("scale", (x, y) => { const row = y >> 2, u = (x + (row & 1) * 2) & 3, v = y & 3; return hex(v === 0 ? (u === 0 ? "#3a0d12" : "#d8493c") : v === 1 ? (u === 0 ? "#5c141a" : "#b32f2c") : v === 2 ? (u === 0 ? "#4a1016" : u === 3 ? "#7a1c20" : "#962427") : (u === 1 || u === 2 ? "#7a1c20" : "#2c090e")); });
img("palm", (x, y) => hex(y % 4 === 3 ? "#7d5a3a" : y % 4 === 0 ? "#e6c68e" : x % 7 === 6 ? "#a67c50" : "#cda56c"));
img("bone", (x, y) => { const e = Math.min(x, 15 - x); return e === 0 ? hex("#a8936c") : (x * 5 + y) % 13 === 0 ? hex("#c4b088") : pick(["#efe4c4", "#e6d8b2", "#f6eed6"]); });
img("base", (x, y) => { const g = y % 8 === 7 || (x + (y >> 3) * 8) % 16 === 15; const crack = Math.abs(x - 7 - Math.round(Math.sin(y * .8) * 2)) === 0; return crack ? hex("#ff8a2a") : g ? hex("#17121a") : y % 8 === 0 ? hex("#4d434f") : pick(["#332c38", "#3a323f", "#2e2732"]); });
img("top", (x, y) => { const d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)), k = Math.abs(Math.abs(x - 7.5) - Math.abs(y - 7.5)) < 1; return d > 6 ? hex(d > 7 ? "#4d434f" : "#c8963a") : k ? hex("#e2702a") : pick(["#332c38", "#3a323f", "#2e2732"]); });
img("rope", (x, y) => hex(["#8a6a34", "#d9b566", "#f0d691", "#b48c48"][(x + y) & 3]));
{ const col = ["#2f6fd0", "#d43a35", "#f0c23c", "#f2efe6", "#2f9a5a"], hem = [14, 15, 13, 15, 12, 14, 15, 13, 14, 12, 15, 14, 13, 15, 14, 12]; img("cloth", (x, y) => { const s = Math.floor(x / 3.2); if (x % 3.2 < .7 && x || y > hem[x]) return null; const c = hex(col[Math.min(4, s)]), f = (x + (y >> 2)) % 3 === 0 ? .78 : y < 2 ? .7 : 1; return c.map(v => Math.round(v * f)); }); }
img("orb", (x, y) => { const d = Math.hypot(x - 7.5, y - 7.5) + Math.sin(x * 1.3 + y * .7) * .9; return hex(d < 2.6 ? "#fffbe0" : d < 4.6 ? "#ffe58a" : d < 6.6 ? "#ffc04a" : d < 8.4 ? "#ff9030" : "#f0602a"); });
const GLOW = { block_light: 15, sky_light: 15 }, D = ["north", "east", "south", "west", "up", "down"], els = [];
const uv = (d, f, t) => { const s = [t[0] - f[0], t[1] - f[1], t[2] - f[2]], [w, h] = d === "up" || d === "down" ? [s[0], s[2]] : d === "north" || d === "south" ? [s[0], s[1]] : [s[2], s[1]]; return [0, 0, Math.min(16, w), Math.min(16, h)]; };
function box(f, t, m, o = {}) { const faces = {}; for (const d of o.only || D) faces[d] = { uv: o.uv || uv(d, f, t), texture: "#" + (o.tex?.[d] || m) }; const e = { from: f, to: t, faces }; if (o.glow) { e.shade = false; e.neoforge_data = GLOW; } els.push(e); }
// a quarter turn around the middle: +x -> +z -> -x -> -z
const side = { east: ["east", "south", "west", "north"], west: ["west", "north", "east", "south"], north: ["north", "east", "south", "west"], south: ["south", "west", "north", "east"], up: Array(4).fill("up"), down: Array(4).fill("down") };
function four(f, t, m, o = {}) { for (let q = 0; q < 4; q++) { let a = [f[0], f[2]], b = [t[0], t[2]]; for (let i = 0; i < q; i++) { a = [16 - a[1], a[0]]; b = [16 - b[1], b[0]]; } const map = d => side[d][q];
  box([Math.min(a[0], b[0]), f[1], Math.min(a[1], b[1])], [Math.max(a[0], b[0]), t[1], Math.max(a[1], b[1])], m, { ...o, only: o.only?.map(map), tex: o.tex && Object.fromEntries(Object.entries(o.tex).map(([d, v]) => [map(d), v])) }); } }
box([-2, 0, -2], [18, 2, 18], "base", { tex: { up: "top" }, uv: [0, 0, 16, 16], only: ["up"] }); box([-2, 0, -2], [18, 2, 18], "base", { only: ["north", "east", "south", "west", "down"] });
box([.5, 2, .5], [15.5, 3.6, 15.5], "base", { tex: { up: "top" } });
four([12, 3.6, 2], [14, 5.2, 4.6], "base"); four([11, 3.6, 3], [12.6, 4.5, 5], "base");              // the floor it broke through
four([15.4, 2, -1], [17.4, 5, 1], "bone"); four([15.8, 5, -.6], [17, 7.6, .6], "bone"); four([16.1, 7.6, -.3], [16.7, 9.4, .3], "bone");   // corner spines
box([4.6, 3.6, 4.6], [11.4, 11, 11.4], "scale"); four([11.4, 4.2, 7], [12.4, 6.6, 9], "bone");        // wrist
box([3.9, 9, 3.9], [12.1, 10.6, 12.1], "rope"); four([12.1, 8.6, 6.8], [13, 11, 9.2], "rope");        // straw rope with its knots
four([12.6, 3.7, 3.4], [12.62, 9.3, 12.6], "cloth", { only: ["east", "west"], uv: [0, 0, 16, 16] });  // wish cloths
box([3.4, 11, 3.4], [12.6, 13.6, 12.6], "scale", { tex: { up: "palm" } });
four([11.4, 12, 5.9], [15, 15.4, 10.1], "scale", { tex: { west: "palm", up: "palm" } });              // fingers: out, up, in
four([13.2, 15.4, 6.1], [16.6, 20, 9.9], "scale", { tex: { west: "palm" } }); four([16.6, 16.6, 7.2], [17.6, 18.6, 8.8], "bone");
four([12.8, 20, 6.3], [16, 24, 9.7], "scale", { tex: { west: "palm" } }); four([11.6, 23.6, 6.6], [14.8, 26.2, 9.4], "scale", { tex: { west: "palm" } });
four([11, 26.2, 6.9], [13.8, 28.4, 9.1], "bone"); four([10, 28, 7.2], [12.2, 30, 8.8], "bone"); four([9.3, 29.7, 7.5], [10.8, 31.2, 8.5], "bone");   // talons
box([4.9, 16.9, 4.9], [11.1, 23.1, 11.1], "orb", { glow: true, uv: [0, 0, 16, 16] });                 // the wish
box([5.8, 15.6, 5.8], [10.2, 24.4, 10.2], "orb", { glow: true, uv: [2, 2, 14, 14] }); box([3.8, 17.8, 5.8], [12.2, 22.2, 10.2], "orb", { glow: true, uv: [2, 2, 14, 14] }); box([5.8, 17.8, 3.8], [10.2, 22.2, 12.2], "orb", { glow: true, uv: [2, 2, 14, 14] });
four([10.8, 13.8, 10.8], [11.7, 15.2, 11.7], "orb", { glow: true, uv: [6, 6, 10, 10] }); box([7.4, 26, 7.4], [8.6, 28.2, 8.6], "orb", { glow: true, uv: [6, 6, 10, 10] });   // sparks
for (const e of els) for (let i = 0; i < 3; i++) if (e.from[i] < -16 || e.to[i] > 32 || e.from[i] >= e.to[i]) throw Error("bounds " + JSON.stringify([e.from, e.to]));
const textures = Object.fromEntries(["scale", "palm", "bone", "base", "top", "rope", "cloth", "orb"].map(n => [n, "pipifacilities:block/wish_stele_" + n])); textures.particle = textures.scale;
const put = (f, o) => fs.writeFileSync(path.join(root, f), JSON.stringify(o));
put("models/block/wish_stele.json", { textures, render_type: "minecraft:cutout", ambientocclusion: false, elements: els });
put("blockstates/wish_stele.json", { variants: { "": { model: "pipifacilities:block/wish_stele" } } });
put("models/item/wish_stele.json", { ...JSON.parse(fs.readFileSync(path.join(root, "models/item/wailing_stele.json"))), parent: "pipifacilities:block/wish_stele" });
console.log("wish_stele: " + els.length + " elements");
