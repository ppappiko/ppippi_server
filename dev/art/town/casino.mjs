// 뒷골목 지하 도박장: a run-down warehouse on the south-east corner of pipi_town with a long stair down to the casino hall.
//   node dev/art/town/casino.mjs -> dev/pipi-rpg/res/casino.json (pasted into the live town by PipiLife CasinoHall) + iso_casino_*.png
// World coordinates. Ground block y 63; the island has stone below y 54 everywhere, so the halls (y 37..52) are dug out of solid rock.
// blocks = runs [x, y, z, length, palette index], air included (that is what digs the hall). Game spots are constants in Casino.java.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { writePng } from "../village2/lib.mjs";
import { writePng as png4 } from "../class-icons/pngio.mjs";
import { colorOf } from "./render.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), root = path.resolve(here, "../../..");
const G = new Map(), K = (x, y, z) => x + "," + y + "," + z;
const h2 = (a, b, s = 0) => { let h = (a * 73856093) ^ (b * 19349663) ^ (s * 83492791); h ^= h >>> 13; h = Math.imul(h, 0x5bd1e995); return ((h ^ (h >>> 15)) >>> 0) % 1000 / 1000; };
const pick = (x, z, s, ...o) => o[Math.floor(h2(x, z, s) * o.length)];
const s = (x, y, z, b) => G.set(K(x, y, z), b), g = (x, y, z) => G.get(K(x, y, z));
const f = (x0, y0, z0, x1, y1, z1, b) => { for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) s(x, y, z, typeof b === "function" ? b(x, y, z) : b); };
const LAN = "lantern[hanging=true]", log = (n, a) => `${n}[axis=${a}]`, stair = (n, d, half = "bottom") => `${n}[facing=${d},half=${half}]`, slab = (n, t = "bottom") => `${n}[type=${t}]`;

// ================================================================ the halls (floor y 45, walk 46, ceiling 52; 주식장 floor y 37, walk 38)
//   lobby x 71..91 z 72..90 | 닭 도박장 x 45..69 z 72..96 | 광물 슬롯 x 93..117 z 72..96 | stairs z 91..98 | 주식장 x 45..117 z 99..125, charts on z 126
// Everything of the box x 43..119, y 36..52, z 71..127 is written, so an older hall underneath disappears.
const TOP = 51;
const WALLB = (x, y, z) => y <= 46 ? "polished_blackstone_bricks" : pick(x + y * 7, z, 1, "deepslate_bricks", "deepslate_bricks", "deepslate_bricks", "cracked_deepslate_bricks", "deepslate_tiles");
f(43, 36, 71, 119, 52, 127, "deepslate");
const room = (x0, z0, x1, z1, y, floor, wall = WALLB) => {
  for (let q = y; q <= TOP; q++) { for (let x = x0 - 1; x <= x1 + 1; x++) for (const z of [z0 - 1, z1 + 1]) s(x, q, z, wall(x, q, z)); for (let z = z0; z <= z1; z++) for (const x of [x0 - 1, x1 + 1]) s(x, q, z, wall(x, q, z)); }
  f(x0, y, z0, x1, y, z1, floor); f(x0, y + 1, z0, x1, TOP, z1, "air");
  f(x0, 52, z0, x1, 52, z1, (x, _, z) => pick(x, z, 2, "deepslate_tiles", "deepslate_tiles", "cobbled_deepslate"));
};
const hang = (x, z, n = 1) => { for (let k = 0; k < n; k++) s(x, TOP - k, z, "chain[axis=y]"); s(x, TOP - n, z, LAN); };
const pillar = (x, z, y, wood = "dark_oak_log") => { f(x, y, z, x, TOP, z, log(wood, "y")); s(x, y, z, "chiseled_polished_blackstone"); };
const beams = (x0, x1, z0, z1, xs, zs) => { for (const x of xs) f(x, TOP, z0, x, TOP, z1, log("dark_oak_log", "z")); for (const z of zs) f(x0, TOP, z, x1, TOP, z, log("stripped_dark_oak_log", "x")); };
/** an arch of dark oak in a wall that runs along z (x fixed) */
const gate = (x, z0, z1, trim) => { f(x, 45, z0, x, 45, z1, trim); f(x, 46, z0, x, 50, z1, "air"); for (const z of [z0 - 1, z1 + 1]) f(x, 46, z, x, 51, z, log("stripped_dark_oak_log", "y")); f(x, 51, z0 - 1, x, 51, z1 + 1, log("stripped_dark_oak_log", "z")); };

// ---- lobby: dark checkers with three coloured ways, one to every game
room(71, 72, 91, 90, 45, (x, y, z) => (x + z) & 1 ? "polished_blackstone" : "deepslate_tiles");
beams(71, 91, 72, 90, [75, 87], [81]);
f(80, 46, 72, 82, 46, 77, "red_carpet");
f(80, 46, 85, 82, 46, 90, "cyan_carpet"); f(71, 46, 80, 76, 46, 82, "orange_carpet"); f(86, 46, 80, 91, 46, 82, "purple_carpet");
for (let z = 77; z <= 85; z++) for (let x = 77; x <= 85; x++) { const r = Math.hypot(x - 81, z - 81); if (r <= 4.4) { s(x, 45, z, r > 3.6 ? "gilded_blackstone" : r > 2.2 ? "red_nether_bricks" : "polished_blackstone_bricks"); s(x, 46, z, "air"); } }
// a big die on a pedestal in the middle: 3 x 3 x 3 with red pips
f(80, 46, 80, 82, 46, 82, "polished_blackstone_bricks"); f(80, 47, 80, 82, 49, 82, "white_concrete");
for (const [x, y, z] of [[81, 48, 80], [80, 49, 82], [80, 47, 80], [82, 49, 81], [82, 48, 81], [82, 47, 81], [80, 49, 80], [82, 47, 80], [80, 49, 82], [82, 47, 82], [81, 49, 81], [81, 48, 82]]) s(x, y, z, "red_concrete");
for (const x of [74, 88]) for (const z of [75, 87]) hang(x, z, 1);
for (const [x, z] of [[71, 72], [91, 72], [71, 90], [91, 90]]) pillar(x, z, 46);
for (const [x, y, z, b] of [[73, 46, 72, "barrel[facing=up]"], [74, 46, 72, "barrel[facing=south]"], [73, 47, 72, "lantern[hanging=false]"], [89, 46, 72, "hay_block[axis=x]"], [88, 46, 72, "barrel[facing=up]"], [89, 47, 72, "lantern[hanging=false]"]]) s(x, y, z, b);
for (const x of [73, 74, 88, 89]) s(x, 46, 77, stair("dark_oak_stairs", x < 81 ? "west" : "east"));

// ---- 닭 도박장 (west): sand ring round block 57 / 84, seats on three sides, red corner west, blue corner east, board on the west wall
room(45, 72, 69, 96, 45, (x, y, z) => pick(x, z, 20, "spruce_planks", "spruce_planks", "stripped_spruce_wood", "dark_oak_planks"), (x, y, z) => y <= 46 ? "stripped_dark_oak_wood" : y === 47 ? "dark_oak_planks" : pick(x + y * 3, z, 21, "packed_mud", "mud_bricks", "packed_mud", "packed_mud"));
beams(45, 69, 72, 96, [45, 51, 63, 69], [78, 90]);
for (let z = 78; z <= 90; z++) for (let x = 51; x <= 63; x++) { const r = Math.max(Math.abs(x - 57), Math.abs(z - 84), (Math.abs(x - 57) + Math.abs(z - 84)) * .72);
  if (r <= 4.2) s(x, 45, z, r < 1 ? "red_sandstone" : pick(x, z, 7, "smooth_sandstone", "sandstone", "smooth_sandstone")); else if (r <= 5.35) { s(x, 45, z, "dark_oak_planks"); s(x, 46, z, "dark_oak_fence"); } }
f(47, 45, 82, 50, 45, 86, "red_concrete"); f(64, 45, 82, 67, 45, 86, "blue_concrete");
for (const [x, z] of [[53, 80], [61, 80], [53, 88], [61, 88]]) { f(x, 45, z, x, 46, z, log("dark_oak_log", "y")); s(x, 47, z, "lantern[hanging=false]"); }
for (const [z, back, d] of [[76, 74, "north"], [92, 94, "south"]]) for (let x = 48; x <= 66; x++) { if (x === 57) { s(x, 46, back, stair("spruce_stairs", d)); continue; } s(x, 46, z, stair("spruce_stairs", d)); s(x, 46, back, "spruce_planks"); s(x, 47, back, stair("spruce_stairs", d)); }
for (const z of [74, 94]) for (const x of [47, 67]) { f(x, 46, z, x, 47, z, "hay_block[axis=y]"); s(x, 48, z, "lantern[hanging=false]"); }
// west wall: a timber frame with straw, barrels and lanterns
f(44, 46, 77, 44, 46, 91, "stripped_dark_oak_log[axis=z]"); f(44, 51, 77, 44, 51, 91, "stripped_dark_oak_log[axis=z]");
for (const z of [77, 82, 86, 91]) f(44, 47, z, 44, 50, z, log("stripped_dark_oak_log", "y"));
f(44, 47, 78, 44, 50, 81, (x, y, z) => y < 49 ? "hay_block[axis=x]" : "spruce_planks"); f(44, 47, 87, 44, 50, 90, (x, y, z) => y < 49 ? "hay_block[axis=x]" : "spruce_planks");
f(44, 47, 83, 44, 50, 85, (x, y, z) => (y + z) % 2 ? "barrel[facing=east]" : "decorated_pot[facing=east]");
for (const x of [54, 57, 60]) for (const z of [81, 87]) hang(x, z, 1); for (const x of [48, 66]) for (const z of [76, 84, 92]) hang(x, z, 1);
for (const [x, y, z, b] of [[45, 46, 72, "hay_block[axis=x]"], [46, 46, 72, "hay_block[axis=y]"], [45, 47, 72, "hay_block[axis=x]"], [45, 46, 96, "barrel[facing=up]"], [46, 46, 96, "barrel[facing=north]"], [45, 47, 96, "barrel[facing=up]"], [69, 46, 72, "barrel[facing=up]"], [69, 46, 96, "hay_block[axis=y]"], [68, 46, 96, "hay_block[axis=x]"]]) s(x, y, z, b);
gate(70, 78, 84, "orange_terracotta"); f(70, 46, 80, 70, 46, 82, "orange_carpet"); f(66, 46, 80, 69, 46, 82, "orange_carpet"); f(66, 46, 81, 67, 46, 82, "orange_carpet");

// ---- 광물 슬롯 (east): red and gold, eight machines on the north wall (x 96.4 + 2.6 i, z 72.45), a bar in the south
room(93, 72, 117, 96, 45, (x, y, z) => (x >> 1) + (z >> 1) & 1 ? "red_nether_bricks" : "polished_blackstone", (x, y, z) => y <= 46 ? "polished_blackstone_bricks" : y === 51 ? "gilded_blackstone" : "red_nether_bricks");
beams(93, 117, 72, 96, [93, 101, 109, 117], [84]);
for (let x = 95; x <= 115; x += 2) s(x, 50, 71, "shroomlight");
f(94, 46, 72, 94, 49, 72, log("stripped_dark_oak_log", "y")); f(116, 46, 72, 116, 49, 72, log("stripped_dark_oak_log", "y"));
f(95, 46, 74, 115, 46, 76, "purple_carpet"); f(93, 46, 80, 105, 46, 82, "purple_carpet"); f(103, 46, 77, 107, 46, 83, "purple_carpet");
for (const [cx, cz] of [[97, 87], [113, 80], [113, 87], [98, 92]]) { s(cx, 46, cz, "dark_oak_fence"); s(cx, 47, cz, "red_carpet"); for (const [dx, dz, d] of [[-1, 0, "west"], [1, 0, "east"], [0, 1, "south"], [0, -1, "north"]]) s(cx + dx, 46, cz + dz, stair("dark_oak_stairs", d)); }
f(102, 46, 91, 114, 46, 91, "dark_oak_planks"); f(102, 46, 91, 102, 46, 95, "dark_oak_planks"); s(102, 46, 91, log("stripped_dark_oak_log", "y"));
for (let x = 103; x <= 114; x++) if (x % 2) s(x, 47, 91, pick(x, 3, 2, "potted_wither_rose", "candle[candles=2,lit=true]", "flower_pot"));
f(103, 46, 97, 116, 49, 97, (x, y) => (y + x) % 3 === 0 ? "chiseled_bookshelf[facing=north]" : (y * 3 + x) % 4 === 1 ? "decorated_pot[facing=north]" : "barrel[facing=north]");
for (let x = 104; x <= 113; x += 3) s(x, 46, 89, stair("dark_oak_stairs", "north")); s(110, 46, 95, "brewing_stand"); s(108, 46, 95, "cauldron");
// a heap of ore in the corner, the prizes of the machines
for (const [x, y, z, b] of [[116, 46, 95, "gold_block"], [117, 46, 95, "diamond_block"], [117, 46, 94, "gold_block"], [117, 47, 95, "emerald_block"], [116, 46, 94, "raw_gold_block"], [117, 46, 93, "copper_block"], [93, 46, 95, "coal_block"], [93, 46, 96, "raw_iron_block"], [94, 46, 96, "iron_block"], [93, 47, 96, "gold_block"]]) s(x, y, z, b);
for (const x of [97, 105, 113]) for (const z of [79, 87, 94]) hang(x, z, 1);
gate(92, 78, 84, "purple_terracotta"); f(92, 46, 80, 92, 46, 82, "purple_carpet");

// ---- grand stairs from the lobby down into the 주식장: step z 91 + k at y 45 - k
for (let z = 91; z <= 98; z++) { const y = 45 - (z - 91); f(75, 36, z, 87, y - 1, z, "polished_blackstone_bricks"); f(75, y + 1, z, 87, TOP, z, "air"); f(75, y, z, 87, y, z, stair("polished_blackstone_brick_stairs", "north")); f(80, y, z, 82, y, z, stair("oxidized_cut_copper_stairs", "north").replace("oxidized", "waxed_oxidized")); for (const x of [74, 88]) { f(x, 37, z, x, TOP, z, WALLB); f(x, y + 1, z, x, y + 1, z, z % 2 ? "polished_blackstone_bricks" : "shroomlight"); } f(75, 52, z, 87, 52, z, "deepslate_tiles"); }

// ---- 주식장 (south): one tall hall, the whole south wall is charts (displays: StockWall.java)
const EX = [45, 99, 117, 125];
room(...EX, 37, (x, y, z) => x === 81 || (z - 99) % 9 === 4 ? "waxed_oxidized_cut_copper" : (x + z) & 1 ? "polished_deepslate" : "deepslate_tiles", (x, y, z) => y <= 38 ? "polished_blackstone_bricks" : y === 45 ? "waxed_oxidized_cut_copper" : pick(x + y * 7, z, 1, "deepslate_bricks", "deepslate_bricks", "deepslate_tiles"));
f(75, 38, 98, 87, TOP, 98, "air"); f(75, 38, 98, 87, 38, 98, stair("polished_blackstone_brick_stairs", "north")); f(80, 38, 98, 82, 38, 98, stair("waxed_oxidized_cut_copper_stairs", "north")); f(75, 37, 98, 87, 37, 98, "polished_blackstone_bricks");
f(57, 39, 126, 104, 51, 126, "black_concrete"); f(45, 39, 126, 55, 51, 126, "black_concrete"); f(106, 39, 126, 117, 51, 126, "black_concrete");
f(45, 38, 126, 117, 38, 126, (x) => x % 6 === 3 ? "shroomlight" : "polished_blackstone_bricks"); for (const x of [56, 105]) f(x, 38, 126, x, 51, 126, log("stripped_dark_oak_log", "y"));
for (const x of [51, 111]) for (const z of [100, 108, 116, 124]) { f(x, 38, z, x, TOP, z, "polished_blackstone_bricks"); s(x, 38, z, "chiseled_polished_blackstone"); s(x, 45, z, "waxed_oxidized_copper"); for (const [dx, dz, d] of [[1, 0, "east"], [-1, 0, "west"]]) s(x + dx, 43, z, "dark_oak_fence"), s(x + dx, 42, z, "chain[axis=y]"), s(x + dx, 41, z, LAN); f(x < 81 ? 52 : 82, TOP, z, x < 81 ? 80 : 110, TOP, z, log("dark_oak_log", "x")); s(81, TOP, z, log("dark_oak_log", "x")); }
for (let x = 48; x <= 114; x += 6) for (let z = 102; z <= 122; z += 5) if (g(x, 38, z) === "air") { s(x, 37, z, "shroomlight"); s(x, 52, z, "shroomlight"); }
// round counter with the owner (81.5, 108.5)
for (let z = 104; z <= 112; z++) for (let x = 77; x <= 85; x++) { const r = Math.hypot(x - 81, z - 108); if (r > 2.5 && r <= 3.6 && !(z === 111 && x === 81)) s(x, 38, z, r > 3.3 ? "dark_oak_planks" : "stripped_dark_oak_log[axis=y]"); if (r <= 2.5) s(x, 37, z, "red_nether_bricks"); }
for (const [x, z] of [[78, 108], [84, 108]]) s(x, 39, z, "lantern[hanging=false]"); s(79, 39, 106, "candle[candles=3,lit=true]"); s(83, 39, 106, "bell[attachment=floor,facing=north]");
// two rows of trading desks looking at the charts
for (const z of [115, 120]) for (const x of [58, 64, 70, 76, 86, 92, 98, 104]) { s(x, 38, z, "lectern[facing=north,has_book=false]"); for (const d of [-1, 1]) s(x + d, 38, z, "dark_oak_planks"); s(x + 1, 39, z, h2(x, z, 21) < .5 ? "candle[candles=2,lit=true]" : "flower_pot"); s(x - 1, 39, z, h2(x, z, 22) < .35 ? "lantern[hanging=false]" : "air"); s(x, 38, z - 2, stair("dark_oak_stairs", "north")); }
// a golden bull (west) and a bronze bear (east) on pedestals beside the stairs
const statue = (cx, cz, parts) => { f(cx - 3, 38, cz - 1, cx + 3, 38, cz + 1, "polished_blackstone_bricks"); for (const [x, y, z, b] of parts) s(cx + x, 39 + y, cz + z, b); };
const GO = "gold_block", CU = "waxed_exposed_copper";
statue(66, 105, [[-2, 0, -1, GO], [-2, 0, 1, GO], [1, 0, -1, GO], [1, 0, 1, GO], ...[-2, -1, 0, 1].flatMap(x => [-1, 0, 1].map(z => [x, 1, z, GO])), ...[-1, 0, 1].flatMap(x => [-1, 0, 1].map(z => [x, 2, z, x ? GO : "raw_gold_block"])), [2, 2, 0, GO], [3, 2, 0, GO], [2, 1, 0, GO], [2, 3, 0, GO], [2, 3, -1, "end_rod[facing=north]"], [2, 3, 1, "end_rod[facing=south]"], [-3, 1, 0, "lightning_rod[facing=down]"]]);
statue(96, 105, [[-1, 0, -1, CU], [-1, 0, 1, CU], [0, 0, -1, CU], [0, 0, 1, CU], ...[-1, 0].flatMap(x => [-1, 0, 1].flatMap(z => [1, 2].map(y => [x, y, z, y === 1 && !z ? "waxed_copper_block" : CU]))), [-1, 3, 0, CU], [0, 3, 0, CU], [-2, 3, 0, "waxed_copper_block"], [-1, 4, 0, CU], [0, 4, -1, "waxed_cut_copper"], [0, 4, 1, "waxed_cut_copper"], [-2, 2, -1, CU], [-2, 2, 1, CU]]);
// ledgers along the side walls
for (let z = 101; z <= 123; z++) { if (z % 8 === 4) continue; for (const [x, d] of [[44, "east"], [118, "west"]]) f(x, 39, z, x, 42, z, (_, y, q) => (y + q) % 3 === 0 ? `chiseled_bookshelf[facing=${d}]` : (y * 3 + q) % 5 === 1 ? `barrel[facing=${d}]` : "bookshelf"); }
for (const [x, z] of [[45, 99], [46, 99], [117, 99], [116, 99], [45, 125], [117, 125]]) s(x, 38, z, h2(x, z, 23) < .5 ? "barrel[facing=up]" : "hay_block[axis=y]");

// ================================================================ stairs: step z = 52 + k at y = 63 - k (x 80..82), arrives on the lounge floor (y 45) at z 70
for (let k = 0; k <= 19; k++) {
  const z = 52 + k, y = Math.max(45, 63 - k), roof = Math.min(y + 5, 63);
  for (let x = 79; x <= 83; x++) for (let q = y - 1; q <= (z <= 56 ? 62 : roof); q++) {
    const wall = x === 79 || x === 83;
    if (wall || q < y) s(x, q, z, pick(x + q, z, 11, "deepslate_bricks", "cobbled_deepslate", "cracked_deepslate_bricks", "deepslate_bricks"));
    else if (q === y) s(x, q, z, y > 45 ? stair("polished_blackstone_brick_stairs", "north") : "red_nether_bricks");
    else if (z > 56 && q === roof) s(x, q, z, stair("deepslate_brick_stairs", "north", "top"));
    else s(x, q, z, "air");
  }
  if (z <= 56) f(80, 64, z, 82, 66, z, "air");
  if (k % 4 === 2 && k > 2) for (const x of [79, 83]) { s(x, y + 2, z, "shroomlight"); }
}
f(80, 46, 70, 82, 49, 71, "air"); f(80, 45, 71, 82, 45, 71, "red_nether_bricks"); f(79, 50, 71, 83, 50, 71, log("stripped_dark_oak_log", "x"));
for (const x of [79, 83]) f(x, 46, 71, x, 49, 71, log("stripped_dark_oak_log", "y"));

// ================================================================ the warehouse on top: x 75..87, z 49..58
const PL = (x, y, z) => pick(x * 3 + y, z * 5 + y, 12, "spruce_planks", "spruce_planks", "dark_oak_planks", "stripped_spruce_wood", "spruce_planks");
f(75, 63, 49, 87, 63, 58, (x, y, z) => { const o = g(x, y, z); return x >= 79 && x <= 83 && z >= 52 && z <= 57 && o ? o : pick(x, z, 13, "cobblestone", "mossy_cobblestone", "coarse_dirt", "cobblestone"); });
f(80, 63, 53, 82, 63, 56, "air"); f(80, 63, 57, 82, 63, 57, "cobblestone");
for (let y = 64; y <= 67; y++) for (let x = 75; x <= 87; x++) for (const z of [49, 58]) s(x, y, z, y === 64 ? pick(x, z, 14, "cobblestone", "mossy_cobblestone") : PL(x, y, z));
for (let y = 64; y <= 67; y++) for (let z = 49; z <= 58; z++) for (const x of [75, 87]) s(x, y, z, y === 64 ? pick(x, z, 14, "cobblestone", "mossy_cobblestone") : PL(x, y, z));
for (const x of [75, 79, 83, 87]) for (const z of [49, 58]) f(x, 64, z, x, 67, z, log("dark_oak_log", "y"));
for (let x = 74; x <= 88; x++) for (const z of [49, 58]) s(x, 68, z, log("dark_oak_log", "x"));
// roof: ridge along x, patched copper and dark oak, two holes
for (let x = 74; x <= 88; x++) for (let k = 0; k <= 5; k++) { const m = h2(Math.floor(x / 2), k, 15) < .45 ? "weathered_cut_copper_stairs" : "dark_oak_stairs"; s(x, 68 + k, 48 + k, stair(m, "south")); s(x, 68 + k, 59 - k, stair(m, "north")); }
for (const x of [75, 87]) for (let k = 0; k <= 4; k++) for (let z = 50 + k; z <= 57 - k; z++) s(x, 68 + k, z, PL(x, 68 + k, z));
s(78, 70, 50, "air"); s(85, 71, 56, "air"); s(84, 71, 56, "cobweb");
// open front, boarded windows, weak lantern, a red one only insiders notice
f(80, 64, 49, 82, 66, 49, "air"); s(80, 67, 49, "dark_oak_planks"); s(81, 67, 49, "dark_oak_planks"); s(82, 67, 49, "dark_oak_planks");
for (const x of [77, 85]) { s(x, 66, 49, "iron_bars"); s(x, 66, 58, "iron_bars"); } for (const z of [52, 55]) { s(75, 66, z, "iron_bars"); s(87, 66, z, "iron_bars"); }
s(83, 66, 48, "dark_oak_fence"); s(83, 67, 48, "dark_oak_fence"); s(84, 66, 48, "air");
s(79, 66, 48, "wall_torch[facing=north]"); s(83, 66, 48, "redstone_wall_torch[facing=north,lit=true]"); s(83, 67, 48, "air");
// inside: crates, hay, tools, rail around the stair
for (const z of [52, 53, 54, 55, 56, 57]) for (const x of [79, 83]) s(x, 64, z, "spruce_fence");
f(80, 64, 57, 82, 64, 57, "spruce_fence");
for (const [x, y, z, b] of [[76, 64, 50, "barrel[facing=up]"], [76, 65, 50, "barrel[facing=south]"], [77, 64, 50, "barrel[facing=south]"], [76, 64, 51, "hay_block[axis=x]"], [76, 64, 55, "hay_block[axis=y]"], [76, 64, 56, "hay_block[axis=x]"], [76, 65, 56, "hay_block[axis=z]"], [77, 64, 57, "barrel[facing=up]"], [86, 64, 50, "barrel[facing=up]"], [86, 64, 51, "barrel[facing=west]"], [86, 65, 50, "lantern[hanging=false]"], [86, 64, 56, "cauldron"], [85, 64, 57, "barrel[facing=up]"], [86, 64, 57, "barrel[facing=west]"], [86, 65, 57, "barrel[facing=up]"], [84, 64, 57, "cobweb"], [76, 67, 57, "cobweb"], [86, 67, 50, "cobweb"], [81, 69, 54, "chain[axis=y]"], [81, 70, 54, "chain[axis=y]"], [81, 71, 54, "chain[axis=y]"], [81, 68, 54, LAN]]) s(x, y, z, b);
f(76, 72, 54, 86, 72, 54, log("dark_oak_log", "x"));
// yard: broken cart, crates, a muddy trail to the north
for (const [x, y, z, b] of [[74, 64, 51, "barrel[facing=up]"], [74, 64, 52, "hay_block[axis=z]"], [88, 64, 53, "barrel[facing=up]"], [88, 64, 54, "barrel[facing=east]"], [88, 65, 53, "barrel[facing=up]"], [78, 64, 47, "barrel[facing=up]"]]) s(x, y, z, b);
for (let z = 43; z <= 48; z++) for (let x = 79; x <= 83; x++) { const w = 1.6 + h2(z, 0, 16); if (Math.abs(x - 81) <= w && h2(x, z, 17) < (z - 40) / 6) s(x, 63, z, pick(x, z, 18, "dirt_path", "coarse_dirt", "gravel", "dirt_path")); }

// ---------------------------------------------------------------- fences / bars / walls: connection states (blocks are pasted without updates)
const solid = b => b && !/^(air|.*fence|.*lantern|chain|.*carpet|cobweb|.*candle|bell|lectern|end_rod|lightning_rod|.*torch|.*stairs|.*slab|potted|flower_pot|fern|azalea|flowering_azalea|brewing|cauldron|iron_bars|decorated)/.test(b);
for (const [k, b] of [...G]) if (/fence$|^iron_bars$/.test(b)) { const [x, y, z] = k.split(",").map(Number); const c = Object.entries({ east: [1, 0], north: [0, -1], south: [0, 1], west: [-1, 0] }).map(([d, [dx, dz]]) => { const n = g(x + dx, y, z + dz); return d + "=" + (!!n && (solid(n) || n.split("[")[0] === b)); }); G.set(k, b + "[" + c.join(",") + "]"); }

// ---------------------------------------------------------------- export
const pal = [], pid = new Map(), runs = [], cells = [...G].map(([k, b]) => [...k.split(",").map(Number), "minecraft:" + b]).sort((a, b) => a[1] - b[1] || a[2] - b[2] || a[0] - b[0]);
for (const [x, y, z, b] of cells) { let i = pid.get(b); if (i === undefined) { i = pal.length; pal.push(b); pid.set(b, i); } const l = runs.at(-1); if (l && l[1] === y && l[2] === z && l[4] === i && l[0] + l[3] === x) l[3]++; else runs.push([x, y, z, 1, i]); }
fs.writeFileSync(path.join(root, "dev/pipi-rpg/res/casino.json"), JSON.stringify({ name: "도박장", palette: pal, runs: runs.flat() }));
console.log("casino.json", cells.length, "blocks", runs.length, "runs", pal.length, "types");
// floating / blocked checks: every spot players stand on
const free = (x, y, z) => { const n = g(x, y, z); return n === undefined ? y >= 64 : /air|carpet|moss_carpet/.test(n.replace("minecraft:", "")); };
for (let k = 0; k <= 18; k++) for (let x = 80; x <= 82; x++) for (let q = 1; q <= 3; q++) if (!free(x, 63 - k + q, 52 + k)) console.log("BLOCKED stair", x, 63 - k + q, 52 + k, g(x, 63 - k + q, 52 + k));
for (let z = 48; z <= 51; z++) for (let x = 80; x <= 82; x++) for (const y of [64, 65]) if (!free(x, y, z)) console.log("BLOCKED door", x, y, z);

// ways: flood over walkable floor from the bottom of the stair; every game spot must be reached
{ const seen = new Set(["81,46,72"]), q = [[81, 46, 72]], stand = (x, y, z) => free(x, y, z) && free(x, y + 1, z) && g(x, y - 1, z) !== undefined && !free(x, y - 1, z) && !/fence|lantern|chain|candle|lectern/.test(g(x, y - 1, z)); while (q.length) { const [x, y, z] = q.pop(); for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) for (const dy of [0, 1, -1]) { const k = K(x + dx, y + dy, z + dz); if (!seen.has(k) && stand(x + dx, y + dy, z + dz)) { seen.add(k); q.push([x + dx, y + dy, z + dz]); } } }
  for (const [n, x, y, z] of [["ring", 64, 46, 84], ["ring west", 50, 46, 84], ["slot 1", 96, 46, 74], ["slot 8", 114, 46, 74], ["bar", 107, 46, 88], ["counter", 81, 38, 103], ["desk", 64, 38, 117], ["charts", 81, 38, 123], ["bull", 66, 38, 102]]) if (!seen.has(K(x, y, z))) console.log("NOT REACHED", n, x, y, z, g(x, y, z), g(x, y - 1, z)); console.log("walkable", seen.size); }

// ---------------------------------------------------------------- preview: isometric cutaway
export function iso(file, [x0, x1, y0, y1, z0, z1], a = 9, skip = () => false) {
  const W = (x1 - x0 + z1 - z0 + 4) * a, H = Math.round((x1 - x0 + z1 - z0) * a / 2 + (y1 - y0 + 4) * a), buf = new Uint8Array(W * H * 3).fill(24), get = (x, y, z) => x < x0 || x > x1 || y < y0 || y > y1 || z < z0 || z > z1 || skip(x, y, z) ? null : g(x, y, z);
  const poly = (P, c) => { let a0 = 1e9, a1 = -1e9; for (const p of P) { a0 = Math.min(a0, p[1]); a1 = Math.max(a1, p[1]); } for (let y = Math.max(0, Math.ceil(a0)); y <= Math.min(H - 1, a1); y++) { const xs = []; P.forEach((p, i) => { const q = P[(i + 1) % P.length]; if ((p[1] <= y && q[1] > y) || (q[1] <= y && p[1] > y)) xs.push(p[0] + (y - p[1]) / (q[1] - p[1]) * (q[0] - p[0])); }); xs.sort((m, n) => m - n); for (let i = 0; i + 1 < xs.length; i += 2) for (let x = Math.max(0, Math.round(xs[i])); x < Math.min(W, Math.round(xs[i + 1])); x++) { const o = (y * W + x) * 3; buf[o] = Math.min(255, c[0]); buf[o + 1] = Math.min(255, c[1]); buf[o + 2] = Math.min(255, c[2]); } } };
  // seen from the north-west corner side: near = small z, small x
  for (let d = x1 + z1; d >= x0 + z0; d--) for (let x = x1; x >= x0; x--) { const z = d - x; if (z < z0 || z > z1) continue; for (let y = y0; y <= y1; y++) { const b = get(x, y, z); if (!b || /^air/.test(b)) continue; let c = colorOf("minecraft:" + b); if (/red_nether|red_carpet/.test(b)) c = [130, 28, 32]; if (/^orange_/.test(b)) c = [214, 118, 40]; if (/^purple_/.test(b)) c = [120, 56, 160]; if (/^cyan_/.test(b)) c = [30, 140, 150]; if (/^red_concrete/.test(b)) c = [170, 34, 34]; if (/^blue_concrete/.test(b)) c = [48, 60, 160]; if (/cut_copper|copper/.test(b)) c = /waxed/.test(b) ? [188, 112, 80] : [96, 150, 126]; if (/shroomlight|lantern/.test(b)) c = [255, 190, 90]; if (/packed_mud/.test(b)) c = [142, 106, 80]; if (/brown_terra/.test(b)) c = [122, 86, 64]; if (/black_concrete/.test(b)) c = [16, 18, 22]; if (/white_concrete/.test(b)) c = [230, 230, 230]; if (/moss|azalea|fern/.test(b)) c = [90, 130, 50];
      const thin = /fence|chain|lantern|bars|candle|torch/.test(b) ? .3 : 0, low = /carpet/.test(b) ? .08 : 1, X = u => u, sx = (u, v) => ((v - z0) - (u - x0)) * a + (x1 - x0 + 2) * a, sy = (u, v, w) => H - 2 * a - ((u - x0) + (v - z0)) * -0 - ((x1 - x0 + z1 - z0) - 0) * 0 - (w - y0) * a - ((u - x0) + (v - z0)) * a / 2;
      const P = (u, v, w) => [sx(x + (u ? 1 - thin : thin), z + (v ? 1 - thin : thin)), sy(x + (u ? 1 - thin : thin), z + (v ? 1 - thin : thin), y + w * low)], sh = (k) => c.map(v => v * k);
      poly([P(0, 0, 1), P(1, 0, 1), P(1, 1, 1), P(0, 1, 1)], sh(1.1)); poly([P(0, 0, 1), P(1, 0, 1), P(1, 0, 0), P(0, 0, 0)], sh(.8)); poly([P(0, 0, 1), P(0, 1, 1), P(0, 1, 0), P(0, 0, 0)], sh(.62)); } }
  writePng(path.join(here, file), W, H, buf); console.log(file, W, H);
}
iso("iso_casino_hall.png", [44, 118, 36, 50, 71, 127], 9, (x, y, z) => z <= 71 && y > 45 || x <= 44 && y > (z > 98 ? 37 : 45) || y > 45 && z >= 97 && z <= 98 && (x < 74 || x > 88) || y > 45 && (x === 70 || x === 92) && z < 97 && y > 47 || z === 98 && y > 38 && (x < 74 || x > 88) || y > 38 && z === 99 && false);
iso("iso_casino_top.png", [73, 89, 62, 74, 40, 60], 16);
iso("iso_casino_stair.png", [81, 83, 43, 74, 48, 74], 14);
// ---------------------------------------------------------------- 16x16 map icon: a shabby shed with a die on it
{ const R = ["................", ".....kkkkkk.....", "...kkcbbcbbkk...", "..kbbbcbbbbcbk..", ".kbcbbbbcbbbbbk.", ".kkkkkkkkkkkkkk.", "..kppwwwwwwppk..", "..kPpwrwwrwpPk..", "..kppwwwwwwppk..", "..kPpwwrrwwpPk..", "..kppwwwwwwppk..", "..kPpwrwwrwpPk..", "..kppwwwwwwppk..", "..kPpPpPpPpPpk..", "..kkkkkkkkkkkk..", "................"];
  const C = { k: "#1c1518", c: "#4f9a86", b: "#6a4326", p: "#7d5836", P: "#694728", w: "#f4ecdc", r: "#c9202c" }, px = Buffer.alloc(1024);
  R.forEach((row, y) => [...row].forEach((ch, x) => { if (ch === ".") return; const h = C[ch], o = (y * 16 + x) * 4; for (let i = 0; i < 3; i++) px[o + i] = parseInt(h.slice(1 + i * 2, 3 + i * 2), 16); px[o + 3] = 255; }));
  fs.writeFileSync(path.join(root, "dev/pipi-travel/assets/pipitravel/textures/gui/casino.png"), png4(px, 16, 16)); }
