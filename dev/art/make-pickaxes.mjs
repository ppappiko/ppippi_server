// 철·다이아몬드 곡괭이 16x16 아이콘 (자루 대각선을 축으로 좌우 대칭) -> pipi-facilities textures/item/pipi_{iron,diamond}_pickaxe.png
//   node dev/art/make-pickaxes.mjs [--preview <png>]
// Only the half above the handle is drawn (cells with x + y <= 15); the other half is its mirror image, so both prongs are identical.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { writePng } from "./class-icons/pngio.mjs";

const HALF = [
  "................",
  "....oooooo......",
  "..ooHHHHHLLLoo..",
  ".oHHLLLLMMMLH...",
  ".oMDoooooDMM....",
  "..oo.....oD.....",
  "........ks......",
  ".......kt.......",
  "......ks........",
  ".....kt.........",
  "....ks..........",
  "...kt...........",
  "..ks............",
  ".kt.............",
  "ks..............",
  "k...............",
];
/** o outline · H highlight · L light · M mid · D dark · k/t/s stick */
export const PICKAXE = HALF.map((_, y) => [...Array(16).keys()].map(x => x + y <= 15 ? HALF[y][x] : HALF[15 - x][15 - y]).join(""));
const STICK = { k: "#2b1d0e", t: "#6b4a22", s: "#95703a" };
export const PICKAXES = {
  pipi_diamond_pickaxe: { o: "#0d3b38", H: "#c4fff3", L: "#4beedb", M: "#27bfae", D: "#148a80", ...STICK },
  pipi_iron_pickaxe: { o: "#363636", H: "#ffffff", L: "#d8d8d8", M: "#a8a8a8", D: "#727272", ...STICK },
};

if (path.resolve(process.argv[1] || "") === fileURLToPath(import.meta.url)) {
  const dst = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../pipi-facilities/assets/pipifacilities/textures/item");
  const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16)), Z = 20, sheet = Buffer.alloc(32 * Z * 16 * Z * 4);
  for (let i = 0; i < sheet.length; i += 4) sheet.set([88, 88, 96, 255], i);
  Object.entries(PICKAXES).forEach(([id, pal], n) => {
    const px = Buffer.alloc(16 * 16 * 4);
    PICKAXE.forEach((row, y) => [...row].forEach((ch, x) => {
      if (ch === ".") return;
      const c = [...hex(pal[ch]), 255];
      px.set(c, (y * 16 + x) * 4);
      for (let a = 0; a < Z; a++) for (let b = 0; b < Z; b++) sheet.set(c, ((y * Z + a) * 32 * Z + (n * 16 + x) * Z + b) * 4);
    }));
    fs.writeFileSync(path.join(dst, id + ".png"), writePng(px, 16, 16));
  });
  const pv = process.argv.indexOf("--preview");
  if (pv > 0) fs.writeFileSync(path.resolve(process.argv[pv + 1]), writePng(sheet, 32 * Z, 16 * Z));
  console.log("pickaxes:", Object.keys(PICKAXES).join(" "));
}
