// 호박석 자원을 바닐라 느낌 16x16 도트로: node dev/art/make-amber-pixel.mjs
// amber(원석) · amber_ingot · red_jade_ingot(같은 주괴 모양) · amber_core · block/amber_rock(광석)
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Canvas, encodePNG } from "../pipi-pets/lib/bbmodel.mjs";
const here = path.dirname(fileURLToPath(import.meta.url));
const T = path.resolve(here, "../pipi-facilities/assets/pipifacilities/textures");
const hex = s => [1, 3, 5].map(i => parseInt(s.slice(i, i + 2), 16)).concat(255);
const hash = (a, b, c = 0) => { let h = (a * 374761393 + b * 668265263 + c * 1442695041) >>> 0; h = (h ^ (h >>> 13)) * 1274126177 >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const AMBER = { 0: "#5a2a08", 1: "#8f430c", 2: "#c96a12", 3: "#ee9420", 4: "#ffbd45", 5: "#ffe08a", 6: "#fff8dc", b: "#6b3208" };
const JADE = { 0: "#3d0808", 1: "#7a130f", 2: "#ab2417", 3: "#d6401f", 4: "#f2683a", 5: "#ffa06a", 6: "#ffe9d2", b: "#3d0808" };
const draw = (rows, pal) => { const c = new Canvas(16, 16); rows.forEach((r, y) => [...r].forEach((ch, x) => { if (pal[ch]) c.pixel(x, y, hex(pal[ch])); })); return c; };
const save = (p, c) => fs.writeFileSync(path.join(T, p + ".png"), encodePNG(c));

// 원석: 각진 호박 덩어리, 안에 작은 벌레(b)가 갇혀 있음
const GEM = [
  "................",
  "........000.....",
  ".......05540....",
  "......0655430...",
  "......0554320...",
  "...00.05543210..",
  "..0550455432100.",
  ".06554045432110.",
  ".05543045b32110.",
  ".05443045bb2210.",
  ".0443204433b210.",
  ".0433204333221100".slice(0, 16),
  ".0332103322211 0".replace(" ", ""),
  "..02210022211 0.".replace(" ", ""),
  "...000.000000...",
  "................",
];
// 주괴: 윗면(밝음)·왼쪽 끝면·긴 앞면이 나뉘는 바닐라식 사다리꼴 막대, 모서리는 하이라이트(6)
const INGOT = [
  "................",
  "................",
  "..........00....",
  ".......000650...",
  "....0006555540..",
  "..00655555555400",
  ".065555555554420",
  ".036555555443210",
  "0343655544322210",
  "0334365433222210",
  "0333436322222110",
  ".03334322221100.",
  "..0333432100....",
  "...00332100.....",
  ".....000........",
  "................",
];
save("item/amber", draw(GEM, AMBER));
save("item/amber_ingot", draw(INGOT, AMBER));
save("item/red_jade_ingot", draw(INGOT, JADE));

// 코어: 돌 테두리 안에서 빛나는 호박 심
const CORE = [
  "................",
  "......ssss......",
  "....ssttttss....",
  "...sttt00tttd...",
  "..stt004400ttd..",
  "..st0455443 0td..".replace(" ", ""),
  ".stt0456543 0ttd.".replace(" ", ""),
  ".st045665432 0td.".replace(" ", ""),
  ".st045554332 0td.".replace(" ", ""),
  ".stt04543320ttd.",
  "..st0343221 0td..".replace(" ", ""),
  "..dtt002200ttd..",
  "...dttt00ttdd...",
  "....ddttttdd....",
  "......dddd......",
  "................",
];
save("item/amber_core", draw(CORE, { ...AMBER, s: "#a3a3a6", t: "#77777b", d: "#48484c" }));

// 광석: 바닐라 돌 + 모양이 제각각인 호박 알갱이 (홍옥석 광석과 같은 방식)
const S = 16, ore = new Canvas(S, S), STONE = ["#68686b", "#747477", "#7d7d80", "#878789", "#8f8f92"];
for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) ore.pixel(x, y, hex(STONE[Math.min(4, Math.floor((hash(x, y, 21) * .5 + hash(x >> 2, y >> 1, 22) * .5) * 5))]));
const put = (x, y, c) => ore.pixel((x + S) % S, (y + S) % S, hex(c));
for (const [ox, oy, rows] of [
  [2, 1, [".45", "4632", "321."]],
  [10, 2, ["45.", "5432", ".321"]],
  [5, 6, [".454.", "46543", "34321", ".211."]],
  [12, 8, [".4", "43", "21"]],
  [1, 11, ["45.", "432", ".21"]],
  [9, 12, [".45", "4332", "221."]],
]) {
  rows.forEach((r, j) => [...r].forEach((ch, i) => { if (ch !== ".") for (const [dx, dy] of [[1, 0], [0, 1], [-1, 0], [0, -1]]) if (!(rows[j + dy]?.[i + dx] ?? ".").match(/\d/)) put(ox + i + dx, oy + j + dy, dx + dy > 0 ? "#4a2a10" : "#5c5c5f"); }));
  rows.forEach((r, j) => [...r].forEach((ch, i) => { if (ch !== ".") put(ox + i, oy + j, AMBER[ch]); }));
}
save("block/amber_rock", ore);
console.log("amber, amber_ingot, red_jade_ingot, amber_core, amber_rock");
