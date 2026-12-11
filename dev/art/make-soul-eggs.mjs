// Boss soul stones: the boss's own head as the silhouette (no egg), 16-column pixel maps mirrored to 32 x 32:
//   node dev/art/make-soul-eggs.mjs [--preview <png>]
// warden_soul_stone (1보스 워든) / sorrow_soul_stone (2보스 통곡의 왕좌 · 비탄의 군주), 32 x 32 -> pipi-facilities item textures.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Canvas, encodePNG } from "../pipi-pets/lib/bbmodel.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const modDst = path.resolve(here, "../pipi-facilities/assets/pipifacilities/textures/item");
const S = 32;

const hash = (x, y, k = 0) => { let h = x * 374761393 + y * 668265263 + k * 1442695041; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };

/** left-half (16 col) pixel map mirrored to 32 columns */
const mirror = rows => rows.map(r => r + [...r].reverse().join(""));

/** free silhouette (no egg): mirrored pixel map, scale chars get speckle, every edge gets a dark outline */
function head(rows, pal, outline) {
  const c = new Canvas(S, S), map = mirror(rows), at = (x, y) => map[y]?.[x] && map[y][x] !== ".";
  for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
    if (!at(x, y)) { if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) c.pixel(x, y, outline); continue; }
    const ch = map[y][x], k = "sSd".includes(ch) ? (hash(x, y, 4) - .5) * .34 + (x < 16 ? .1 : -.12) : "Bb".includes(ch) ? (hash(x >> 1, y, 6) - .5) * .1 + (x < 16 ? .03 : -.06) : 0;
    c.pixel(x, y, pal[ch].map((v, n) => n === 3 ? v : Math.max(0, Math.min(255, Math.round(v * (1 + k))))));
  }
  return c;
}
// ---- 1보스 워든: 눈 없는 넓적한 머리, 양옆으로 갈라져 뻗은 빛나는 촉수, 이빨 입, 그 아래 갈비뼈 사이의 영혼 심장
const warden = head(
  [
    "................",
    ".c..............",
    ".cC..c..........",
    ".cCc.cC.........",
    "..cCccC.........",
    "..qcCCc...SSSSSS",
    "...qcCCcSSSSSSSS",
    "....qcCCSSSSSSSS",
    ".....qccSSSSSSSS",
    "......qsSSSSSSSS",
    ".......sSSSSSSSS",
    ".......sSSSSSSSS",
    ".......ssSSSSSSS",
    ".......sskkkkkkk",
    ".......sskTkTTkT",
    ".......sskkkkkkk",
    ".......sskTTkTkT",
    ".......dsssssssS",
    "........ddssssss",
    ".....ssss.dddddd",
    "....sSSSSsssssss",
    "....sSSBBBBBkkqc",
    "....sSSkkkkkkqcC",
    "....dsSBBBBBkcCW",
    "....dssbkkkkkqcC",
    ".....dsBBBBBkkqc",
    ".....ddskkkkkkkq",
    "......ddssssssss",
    "........dddddddd",
  ],
  { S: [34, 78, 88, 255], s: [22, 56, 66, 255], d: [12, 36, 46, 255], c: [41, 214, 228, 255], C: [176, 252, 255, 255], W: [240, 255, 255, 255],
    q: [16, 124, 138, 255], k: [4, 12, 18, 255], T: [206, 216, 190, 255], B: [196, 204, 176, 255], b: [140, 152, 134, 255] },
  [3, 14, 20, 255]);

// ---- 2보스 비탄의 군주: 해진 보랏빛 두건을 쓴 해골 얼굴, 높은 금관, 보라색 눈과 흘러내리는 눈물
const sorrow = head(
  [
    "...............Y",
    "......Y........Y",
    "......G...Y...YG",
    "......GY..G...YG",
    "......GG.YG..YGG",
    "......GGYGGGYGPp",
    "......gGGGGGGGpp",
    "......gGgpGGgGGG",
    ".....Sgggggggggg",
    "....SSSkkkkkkkkk",
    "....SSkkBBBBBBBB",
    "...sSSkBBBBBBBBB",
    "...sSkkBBBBBBBBB",
    "...sSkbBkkkkBBBB",
    "...sSkbkkeekkBBB",
    "...sSkbkeEEekBBB",
    "...sSkbkkeekkBBB",
    "...sSkbBkttkBBBk",
    "...sSkkbBttBBBkk",
    "..ssSSkkbttBBBBB",
    "..ssSSSkkttbBBBB",
    "..dsSSSSkttkTkTk",
    "..dssSSSkktkTkTk",
    "..dssSSSSktkkkkk",
    "..d.sssSSkkbbBbB",
    "..d.dssSSSkkkbbb",
    "....d.sssSSSkkkk",
    "....d.dssssSSSSS",
    "......d.dsssssSS",
    "........d.dsds.s",
    "..........d..d..",
  ],
  { Y: [255, 238, 150, 255], G: [232, 184, 62, 255], g: [156, 102, 30, 255], P: [240, 208, 255, 255], p: [164, 74, 222, 255],
    S: [98, 70, 140, 255], s: [70, 46, 106, 255], d: [44, 28, 72, 255], B: [240, 234, 240, 255], b: [184, 172, 196, 255],
    k: [26, 12, 38, 255], e: [186, 92, 255, 255], E: [250, 230, 255, 255], t: [150, 120, 255, 255], T: [250, 246, 240, 255] },
  [18, 8, 28, 255]);

// ---- 3보스 아함카라 (소원을 들어주는 용): 달걀이 아니라 용 머리 그대로. 진홍 비늘, 뼈 얼굴, 주황빛 눈 두 쌍, 금테를 두른 이마의 소원 보석
const ahamkara = head(
  [
    "................",
    "..H.............",
    "..HH............",
    "..hHH...........",
    "...hHH........ww",
    "...hHHH.....wwgG",
    "....hHHH.SSSwgGG",
    "....hhHHSSSSwgGG",
    ".....hhSSSSSSwgG",
    "..s...sSSBBBBSww",
    "..ss.sSSBBBBBBSS",
    "...sssSBkkkBBBBS",
    "....ssSBkEekkBBB",
    "..s..sSBBkeEekBB",
    "..ss.sSBBBkkkkBB",
    "...sssSbkkkBBBBB",
    "....ssSbkEekkBBB",
    ".....ssbbkkkkBBB",
    ".....dssbbBBBBBB",
    "......dsbbBBBkkB",
    "......dssbbBBkkB",
    ".......dsbbbbbbb",
    ".......dskTkkTkk",
    ".......dskTrrTrr",
    ".......dskrrTrrT",
    "........dsbbbbbb",
    ".........dssbbbb",
    "..........ddssss",
    "............dddd",
  ],
  { H: [246, 214, 138, 255], h: [176, 122, 52, 255], S: [196, 44, 40, 255], s: [146, 26, 34, 255], d: [96, 14, 28, 255],
    B: [244, 230, 200, 255], b: [198, 170, 134, 255], k: [36, 8, 14, 255], e: [255, 140, 24, 255], E: [255, 236, 130, 255],
    w: [232, 176, 56, 255], g: [255, 92, 150, 255], G: [255, 206, 226, 255], T: [255, 250, 236, 255], r: [168, 30, 36, 255] },
  [40, 8, 16, 255]);

fs.writeFileSync(path.join(modDst, "ahamkara_soul_stone.png"), encodePNG(ahamkara));
fs.writeFileSync(path.join(modDst, "warden_soul_stone.png"), encodePNG(warden));
fs.writeFileSync(path.join(modDst, "sorrow_soul_stone.png"), encodePNG(sorrow));
console.log("warden_soul_stone, sorrow_soul_stone, ahamkara_soul_stone (boss heads)");

const pv = process.argv.indexOf("--preview");
if (pv > 0) {   // all three side by side at 10x on a checkerboard
  const Z = 10, out = new Canvas(S * Z * 3 + 40, S * Z + 20);
  for (let y = 0; y < out.height; y++) for (let x = 0; x < out.width; x++) out.pixel(x, y, ((x >> 4) + (y >> 4)) % 2 ? [70, 70, 78, 255] : [86, 86, 94, 255]);
  [warden, sorrow, ahamkara].forEach((cv, k) => {
    for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
      const i = (y * S + x) * 4, p = [...cv.data.slice(i, i + 4)];
      if (!p || p[3] === 0) continue;
      for (let dy = 0; dy < Z; dy++) for (let dx = 0; dx < Z; dx++) out.pixel(10 + k * (S * Z + 10) + x * Z + dx, 10 + y * Z + dy, p);
    }
  });
  fs.writeFileSync(path.resolve(process.argv[pv + 1]), encodePNG(out));
}
