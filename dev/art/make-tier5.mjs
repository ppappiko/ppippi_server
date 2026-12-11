// 5티어 (홍옥석) 연구 아이템: icons, club / trap models, quarry + chili field station models, blueprint icons.
//   node dev/art/make-tier5.mjs
// The boss soul stone (ahamkara_soul_stone) is drawn by make-soul-eggs.mjs.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { readPng, writePng } from "./class-icons/pngio.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, "../pipi-facilities/assets/pipifacilities");
const tex = path.join(root, "textures/item"), models = path.join(root, "models/item");
const load = n => readPng(fs.readFileSync(path.join(tex, n + ".png")));
const save = (n, im) => { const r = writePng(Buffer.from(im.px), im.w, im.h); fs.writeFileSync(path.join(tex, n + ".png"), r); console.log("texture", n); };
const model = (n, m) => { fs.writeFileSync(path.join(models, n + ".json"), JSON.stringify(m)); console.log("model", n); };
const flat = n => model(n, { parent: "minecraft:item/generated", textures: { layer0: "pipifacilities:item/" + n } });

function rgb2hsv(r, g, b) {
  r /= 255; g /= 255; b /= 255;
  const mx = Math.max(r, g, b), mn = Math.min(r, g, b), d = mx - mn;
  const h = !d ? 0 : mx === r ? ((g - b) / d + 6) % 6 : mx === g ? (b - r) / d + 2 : (r - g) / d + 4;
  return [h * 60, mx ? d / mx : 0, mx];
}
function hsv2rgb(h, s, v) {
  h = (h + 360) % 360;
  const f = n => { const k = (n + h / 60) % 6; return v - v * s * Math.max(0, Math.min(k, 4 - k, 1)); };
  return [f(5), f(3), f(1)].map(x => Math.round(Math.max(0, Math.min(1, x)) * 255));
}
/** per-pixel recolour: fn([h, s, v]) -> [h, s, v] */
function recolour(src, dst, fn) {
  const im = load(src), px = Buffer.from(im.px);
  for (let i = 0; i < px.length; i += 4) if (px[i + 3]) px.set(hsv2rgb(...fn(rgb2hsv(px[i], px[i + 1], px[i + 2]))), i);
  save(dst, { ...im, px });
}

// ---- materials
// carnelian red: highlights stay warm, shadows go to deep crimson
flat("red_jade_ingot");
recolour("vitality_crystal", "courage_crystal", ([h, s, v]) => [(h - 35) * .6 + 344, Math.min(1, s * .95), v]);
flat("courage_crystal");
// steel-clad redwood: wood edge -> redwood red, plate keeps its metal shine with a light copper-rose tint
recolour("reinforced_plank", "redwood_reinforced_plank", ([h, s, v]) => h > 10 && h < 50 && s > .35 ? [356, Math.min(1, s * .85), v * .95] : [352, .22 + s * .2, Math.min(1, v * 1.02)]);
flat("redwood_reinforced_plank");
flat("ahamkara_soul_stone");

// ---- club / trap (same models as the 호박석 ones, red textures)
const red = ([h, s, v]) => h > 15 && h < 50 && s > .55 && v > .5 ? [(h - 33) * .5 + 8, Math.min(1, s * 1.08), v * .95] : [h, s, v];
recolour("amber_club", "red_jade_club", red);
const gemRed = ([h, s, v]) => [(h - 33) * .5 + 8, Math.min(1, s * 1.08), v * .94];
for (const n of ["club_head", "club_rim"]) recolour("amber_" + n, "red_jade_" + n, gemRed);
recolour("trap_amber", "trap_red_jade", gemRed);
const club = JSON.parse(fs.readFileSync(path.join(models, "amber_club.json"), "utf8"));
club.textures.head = "pipifacilities:item/red_jade_club_head"; club.textures.rim = "pipifacilities:item/red_jade_club_rim";
model("red_jade_club", club);
const trap = JSON.parse(fs.readFileSync(path.join(models, "amber_trap.json"), "utf8"));
for (const k of Object.keys(trap.textures)) trap.textures[k] = trap.textures[k].replace("trap_amber", "trap_red_jade");
model("red_jade_trap", trap);

// ---- 홍옥석 채석장: the shared rock pile with red jade crystals
for (const n of ["side", "top"]) recolour("station_gem_amber_" + n, "station_gem_red_jade_" + n, gemRed);
const quarry = JSON.parse(fs.readFileSync(path.join(models, "station_amber_quarry.json"), "utf8"));
for (const k of Object.keys(quarry.textures)) quarry.textures[k] = quarry.textures[k].replace("gem_amber", "gem_red_jade");
model("station_red_jade_quarry", quarry);

// ---- 고추밭: the farm crate (first 46 elements of the cabbage farm = crate) + soil + crossed chili plants (the chili_crop block texture)
const base = JSON.parse(fs.readFileSync(path.join(models, "station_cabbage_farm.json"), "utf8"));
const soilUv = base.elements[1].faces.up.uv, els = base.elements.slice(0, 46);
const box = (from, to) => ({ from, to, faces: Object.fromEntries(["north", "south", "east", "west", "up"].map(f => [f, { uv: soilUv, texture: "#0" }])) });
els.push(box([1.6, 4.1, 1.6], [14.4, 5.2, 14.4]));
for (let i = 0; i < 3; i++) els.push(box([2 + i * 4.2, 5.2, 1.8], [5.4 + i * 4.2, 5.8, 14.2]));   // three ridges
for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) {
  const x = 3.7 + i * 4.2, z = 3.7 + j * 4.2, y = 5.7, h = 7 + ((i * 2 + j) % 3) * .5, r = 2.9;
  const origin = [x, y, z], uv = [0, 0, 16, 16], both = (a, b) => ({ [a]: { uv, texture: "#1" }, [b]: { uv, texture: "#1" } });
  els.push({ from: [x - r, y, z], to: [x + r, y + h, z], rotation: { axis: "y", angle: 45, origin }, shade: false, faces: both("north", "south") });
  els.push({ from: [x, y, z - r], to: [x, y + h, z + r], rotation: { axis: "y", angle: 45, origin }, shade: false, faces: both("east", "west") });
}
model("station_chili_farm", { textures: { ...base.textures, 1: "pipifacilities:block/chili_crop" }, elements: els, display: base.display });

// ---- blueprints: crimson paper (5티어). quarry / field reuse their drawings, the camps and the box get their own line drawing
const paper = ([h, s, v]) => [352, Math.min(1, Math.max(s * .95, .4)), v * .86];
const bp = n => model(n + "_blueprint", { parent: "minecraft:item/generated", textures: { layer0: "pipifacilities:item/bp_" + n } });
recolour("bp_quarry", "bp_red_jade_quarry", paper); bp("red_jade_quarry");
recolour("bp_farm", "bp_chili_farm", paper); bp("chili_farm");
const DRAW = {
  fishing_camp: [   // rod, line and a fish on the hook
    "...........##.....",
    ".........##..#....",
    ".......##....#....",
    ".....##......#....",
    "...##........#....",
    "..#..........#....",
    ".#..........##....",
    "............#.....",
    ".......####.#.....",
    ".#...########.....",
    ".##.####.#####....",
    "..###########.....",
    ".##.#########.....",
    ".#....#####.......",
    "..................",
    ".##..##..##..##...",
    "#..##..##..##..#..",
  ],
  search_camp: [   // tent with a magnifying glass
    "......#...........",
    ".....###..........",
    "....##.##.........",
    "...##...##........",
    "..##..#..##.####..",
    ".##..###..##....#.",
    "##...###..#......#",
    "#...##.##.#......#",
    "#...#...#.#......#",
    "#..##...##.#....#.",
    "#..#.....#..####..",
    "##########....##..",
    "...............##.",
    "................##",
    "#.#.#.#.#.#.#.#...",
  ],
  transport_box: [   // strapped crate with a carry arrow
    ".....##########...",
    "..............##..",
    ".....##########...",
    "..............#...",
    "..................",
    ".################.",
    ".#....#....#....#.",
    ".################.",
    ".#..............#.",
    ".#.############.#.",
    ".#.#..........#.#.",
    ".#.############.#.",
    ".#..............#.",
    ".################.",
    "..##..........##..",
  ],
};
for (const [n, rows] of Object.entries(DRAW)) {
  const im = load("blueprint_paper"), px = Buffer.from(im.px);
  for (let i = 0; i < px.length; i += 4) if (px[i + 3]) px.set(hsv2rgb(...paper(rgb2hsv(px[i], px[i + 1], px[i + 2]))), i);
  const ox = 7, oy = 10;
  rows.forEach((r, y) => [...r].forEach((c, x) => { const i = ((oy + y) * im.w + ox + x) * 4; if (c === "#" && px[i + 3]) px.set([255, 190, 190], i); }));
  save("bp_" + n, { ...im, px }); bp(n);
}
