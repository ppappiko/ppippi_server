// 모드 장비/특수 아이템 리소스 (PipiFacilities PipiGear):  node dev/art/make-mod-gear-items.mjs
//   -> dev/pipi-facilities/assets/pipifacilities/models/item/<id>.json + textures/item/*.png
//      lang ko_kr / en_us entries, item tags in dev/pipi-facilities/data/minecraft/tags/item
//   -> dev/art/preview/mod_gear_items.png (contact sheet of the newly painted 16x16 icons)
// Reuses existing art: ItemsAdder pipi_gear weapon/tool models (copied as gear_*), PipiTravel armour/accessory icons and the 귀환석 texture.
// New 16x16 pixel icons (chunky, dark outline, few colours): 땅 문서, 레벨 교환권, 랜덤 스킬북.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { writePng } from "./class-icons/pngio.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(here, "../..");
const FAC = path.join(ROOT, "dev/pipi-facilities");
const ASSETS = path.join(FAC, "assets/pipifacilities");
const MODELS = path.join(ASSETS, "models/item"), TEX = path.join(ASSETS, "textures/item");
const IA = path.join(ROOT, "plugins/ItemsAdder/contents/pipi_gear");
const TRAVEL = path.join(ROOT, "dev/pipi-travel/assets/pipitravel/textures/item");
for (const d of [MODELS, TEX]) fs.mkdirSync(d, { recursive: true });

const writeJson = (file, obj) => { fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, JSON.stringify(obj, null, 2) + "\n"); };
const model = (id, obj) => writeJson(path.join(MODELS, id + ".json"), obj);
const generated = (id, tex) => model(id, { parent: "minecraft:item/generated", textures: { layer0: "pipifacilities:item/" + tex } });
const copy = (from, toName) => fs.copyFileSync(from, path.join(TEX, toName + ".png"));

// ---- 1. ItemsAdder gear models -> pipifacilities:item/gear_<name> ----
const iaModels = path.join(IA, "models/item");
for (const f of fs.readdirSync(iaModels).filter(f => f.endsWith(".json"))) {
  const json = JSON.parse(fs.readFileSync(path.join(iaModels, f), "utf8").replaceAll("pipi_gear:item/", "pipifacilities:item/gear_"));
  // 3D cube models default to "side" GUI lighting, which renders them dim / shadowed next to flat icons: light them from the front
  if (json.elements && !json.gui_light) json.gui_light = "front";
  writeJson(path.join(MODELS, "gear_" + f), json);
}
for (const f of fs.readdirSync(path.join(IA, "textures/item")).filter(f => f.endsWith(".png")))
  fs.copyFileSync(path.join(IA, "textures/item", f), path.join(TEX, "gear_" + f));

const bowOverrides = base => [
  { predicate: { pulling: 1 }, model: base + "_0" },
  { predicate: { pulling: 1, pull: 0.65 }, model: base + "_1" },
  { predicate: { pulling: 1, pull: 0.9 }, model: base + "_2" },
];
for (let t = 0; t <= 5; t++) {
  const sword = t <= 3 ? `gear_weapon_sword_t${t}` : t === 4 ? "gear_diamond_sword" : "gear_netherite_sword";
  model(`t${t}_sword`, { parent: "pipifacilities:item/" + sword });
  const bow = t <= 3 ? `pipifacilities:item/gear_weapon_bow_t${t}` : "pipifacilities:item/gear_bow";
  model(`t${t}_bow`, { parent: bow, overrides: bowOverrides(bow) });
  model(`t${t}_staff`, { parent: "pipifacilities:item/" + (t <= 3 ? `gear_weapon_staff_t${t}` : "gear_staff") });
}
model("pipi_fishing_rod", { parent: "pipifacilities:item/gear_fishing_rod",
  overrides: [{ predicate: { cast: 1 }, model: "pipifacilities:item/gear_fishing_rod_cast" }] });

// ---- 2. armour icons (PipiTravel v5 icons) ----
const FAM = { melee: "warrior", ranged: "archer", magic: "mage" };
const SLOT = { helmet: "helmet", chestplate: "chest", leggings: "legs", boots: "boots" };
for (let t = 0; t <= 5; t++) for (const [fam, cls] of Object.entries(FAM)) for (const [piece, slot] of Object.entries(SLOT)) {
  const tex = `armor_${cls}_t${t}_${slot}`;
  copy(path.join(TRAVEL, `armor/${cls}_t${t}_${slot}.png`), tex);
  generated(`t${t}_${fam}_${piece}`, tex);
}
for (const a of ["necklace", "earring", "bracelet"]) { copy(path.join(TRAVEL, `accessory/${a}_basic.png`), a); generated(a, a); }
copy(path.join(TRAVEL, "return_stone.png"), "return_stone");
generated("return_stone", "return_stone");

// ---- 3. new painted 16x16 icons ----
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
// Pickaxes: our own repaint in the vanilla tool layout (head arc top-right, stick diagonal to the bottom-left); shown like vanilla tools
// (flat sprite in the inventory, item/handheld extrusion in hand). o outline · H highlight · L light · M mid · D dark · k/t/s stick.
const PICKAXE = [
  "................",
  "....ooooo.......",
  "...oHHLLLoo.....",
  "...oMMMMLLLo....",
  "....oooooMLLo...",
  "........ksoMLo..",
  ".......kstkoMLo.",
  "......kstk.oDLo.",
  ".....kstk..oDLo.",
  "....kstk...oDMo.",
  "...kstk....oDMo.",
  "..kstk......oo..",
  ".kstk...........",
  "kstk............",
  "ktk.............",
  "kk..............",
];
const STICK = { k: "#2b1d0e", t: "#4a3518", s: "#86622c" };
const ICONS = {
  pipi_diamond_pickaxe: [{ o: "#0d3b38", H: "#c4fff3", L: "#4beedb", M: "#27bfae", D: "#148a80", ...STICK }, PICKAXE],
  pipi_iron_pickaxe: [{ o: "#363636", H: "#ffffff", L: "#d8d8d8", M: "#a8a8a8", D: "#727272", ...STICK }, PICKAXE],
  land_deed: [{ o: "#3b2a1a", H: "#f6e8bf", D: "#b48d55", P: "#e6cf98", l: "#9c7b4a", R: "#a8222a", r: "#ee5a55" }, [
    "................",
    "...oooooooooo...",
    "..oHHHHHHHHHHo..",
    "..oDDDDDDDDDDo..",
    "...oPPPPPPPPo...",
    "...oPllllllPo...",
    "...oPPPPPPPPo...",
    "...oPllllPPPo...",
    "...oPPPPPPPPo...",
    "...oPlllllPPo...",
    "...oPPPPPPRRRo..",
    "...oPPPPPRrrRRo.",
    "..oHHHHHHRrrRRo.",
    "..oDDDDDDDRRRo..",
    "...ooooooooRo...",
    "..........o.....",
  ]],
  level_voucher: [{ o: "#5a3a0a", Y: "#ffd966", y: "#e3a72b", S: "#fff4b8", W: "#ffffff" }, [
    "................",
    "................",
    "................",
    ".oooooooooooooo.",
    ".oYYYYYYYYYYYYo.",
    ".oYyyyyySyyyyYo.",
    ".oYyyyySSSyyyYo.",
    ".ooyySSSWSSSyoo.",
    "..oyyySSSSSyyo..",
    ".ooyyySSySSyyoo.",
    ".oYyyySyyySyyYo.",
    ".oYYYYYYYYYYYYo.",
    ".oooooooooooooo.",
    "................",
    "................",
    "................",
  ]],
  skillbook_random: [{ o: "#1d0d30", G: "#3c1f5c", B: "#8b4fcf", b: "#5a2a91", M: "#f4d2ff", W: "#ece3cf" }, [
    "................",
    "...oooooooooo...",
    "..oGBBBBBBBBBo..",
    "..oGBbbbbbbbBo..",
    "..oGBbbMMMbbBo..",
    "..oGBbMbbbMbBo..",
    "..oGBbbbbbMbBo..",
    "..oGBbbbbMbbBo..",
    "..oGBbbbMbbbBo..",
    "..oGBbbbbbbbBo..",
    "..oGBbbbMbbbBo..",
    "..oGBbbbbbbbBo..",
    "..oGBBBBBBBBBo..",
    "..oGWWWWWWWWWo..",
    "...oooooooooo...",
    "................",
  ]],
};
const painted = [];
for (const [id, [pal, rows]] of Object.entries(ICONS)) {
  if (rows.length !== 16 || rows.some(r => r.length !== 16)) throw new Error(id + ": grid must be 16x16");
  const px = Buffer.alloc(16 * 16 * 4);
  rows.forEach((row, y) => [...row].forEach((ch, x) => {
    if (ch === ".") return;
    if (!pal[ch]) throw new Error(id + ": no colour for " + ch);
    hex(pal[ch]).forEach((v, k) => { px[(y * 16 + x) * 4 + k] = v; });
  }));
  fs.writeFileSync(path.join(TEX, id + ".png"), writePng(px, 16, 16));
  painted.push(px);
  if (id.endsWith("_pickaxe")) model(id, { parent: "minecraft:item/handheld", textures: { layer0: "pipifacilities:item/" + id } });
  else generated(id, id);
}
// contact sheet: 8x scale, one row
{
  const S = 8, W = painted.length * 16 * S + (painted.length + 1) * 4, H = 16 * S + 8;
  const sheet = Buffer.alloc(W * H * 4);
  for (let i = 0; i < W * H; i++) sheet.set([40, 44, 52, 255], i * 4);
  painted.forEach((px, n) => {
    const ox = 4 + n * (16 * S + 4);
    for (let y = 0; y < 16 * S; y++) for (let x = 0; x < 16 * S; x++) {
      const s = ((y / S | 0) * 16 + (x / S | 0)) * 4;
      if (px[s + 3]) sheet.set(px.subarray(s, s + 4), ((4 + y) * W + ox + x) * 4);
    }
  });
  fs.mkdirSync(path.join(here, "preview"), { recursive: true });
  fs.writeFileSync(path.join(here, "preview/mod_gear_items.png"), writePng(sheet, W, H));
}

// ---- 4. lang ----
const WEAPON = { sword: ["검", "Sword"], bow: ["활", "Bow"], staff: ["지팡이", "Staff"] };
const FAMILY = { melee: ["근거리", "Melee"], ranged: ["원거리", "Ranged"], magic: ["마법", "Magic"] };
const PIECE = { helmet: ["투구", "Helmet"], chestplate: ["갑옷", "Chestplate"], leggings: ["각반", "Leggings"], boots: ["신발", "Boots"] };
const names = {};
for (let t = 0; t <= 5; t++) {
  for (const [w, [ko, en]] of Object.entries(WEAPON)) names[`t${t}_${w}`] = [`${t}티어 ${ko}`, `Tier ${t} ${en}`];
  for (const [f, [fko, fen]] of Object.entries(FAMILY)) for (const [p, [pko, pen]] of Object.entries(PIECE))
    names[`t${t}_${f}_${p}`] = [`${t}티어 ${fko} ${pko}`, `Tier ${t} ${fen} ${pen}`];
}
Object.assign(names, {
  pipi_iron_pickaxe: ["철 곡괭이", "Iron Pickaxe"], pipi_diamond_pickaxe: ["다이아몬드 곡괭이", "Diamond Pickaxe"],
  pipi_fishing_rod: ["낚시대", "Fishing Rod"],
  return_stone: ["귀환석", "Return Stone"], land_deed: ["거주지 땅 문서", "Residence Deed"], level_voucher: ["레벨 +1 교환권", "Level +1 Voucher"],
  skillbook_random: ["스킬북", "Skill Book"], necklace: ["목걸이", "Necklace"], earring: ["귀걸이", "Earring"], bracelet: ["팔찌", "Bracelet"],
});
const REMOVED = ["sword", "axe", "helmet", "chestplate", "leggings", "boots"].map(p => "refined_diamond_" + p); // 제련 다이아 장비 (삭제됨)
for (const id of REMOVED) for (const f of [path.join(MODELS, id + ".json"), path.join(TEX, id + ".png")]) fs.rmSync(f, { force: true });
for (const [file, idx] of [["ko_kr", 0], ["en_us", 1]]) {
  const f = path.join(ASSETS, "lang", file + ".json");
  const lang = JSON.parse(fs.readFileSync(f, "utf8"));
  for (const id of REMOVED) delete lang["item.pipifacilities." + id];
  for (const [id, pair] of Object.entries(names)) lang["item.pipifacilities." + id] = pair[idx];
  fs.writeFileSync(f, JSON.stringify(lang, null, 2) + "\n");
}

// ---- 5. item tags (vanilla enchant / equipment rules follow these) ----
const ids = Object.keys(names), ns = id => "pipifacilities:" + id;
const tag = (name, values) => writeJson(path.join(FAC, "data/minecraft/tags/item", name + ".json"), { replace: false, values: values.map(ns) });
tag("swords", ids.filter(i => i.endsWith("_sword")));
tag("axes", ids.filter(i => i.endsWith("_axe")));
tag("pickaxes", ids.filter(i => i.endsWith("_pickaxe")));
tag("head_armor", ids.filter(i => i.endsWith("_helmet")));
tag("chest_armor", ids.filter(i => i.endsWith("_chestplate")));
tag("leg_armor", ids.filter(i => i.endsWith("_leggings")));
tag("foot_armor", ids.filter(i => i.endsWith("_boots")));
tag("enchantable/bow", ids.filter(i => i.endsWith("_bow")));
tag("enchantable/fishing", ["pipi_fishing_rod"]);
tag("enchantable/durability", [...ids.filter(i => i.endsWith("_bow")), "pipi_fishing_rod"]);

// sanity: every registered id has a model whose textures/parents resolve
let missing = 0;
const resolves = ref => {
  const [nsp, p] = ref.split(":");
  if (nsp === "minecraft") return true;
  return fs.existsSync(path.join(ASSETS, "models", p + ".json")) || fs.existsSync(path.join(ASSETS, "textures", p + ".png"));
};
for (const id of ids) {
  const f = path.join(MODELS, id + ".json");
  if (!fs.existsSync(f)) { console.error("missing model " + id); missing++; continue; }
  const m = JSON.parse(fs.readFileSync(f, "utf8"));
  for (const ref of [m.parent, ...Object.values(m.textures ?? {}), ...(m.overrides ?? []).map(o => o.model)].filter(Boolean))
    if (!resolves(ref)) { console.error(id + ": unresolved " + ref); missing++; }
}
if (missing) process.exit(1);
console.log(`wrote ${ids.length} item models, ${painted.length} painted icons`);
