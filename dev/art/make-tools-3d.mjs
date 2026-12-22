// 도구 3D 모델(철 곡괭이 · 다이아몬드 곡괭이 · 건설망치 · 낚시대):  node dev/art/make-tools-3d.mjs [--apply]
// --apply 가 없으면 dev/art/preview/tools3d 에만 만든다. 무기처럼 세워서 만들고(손잡이 아래, x=z=8 중심) 좌우 대칭.
// 면마다 픽셀 텍스처를 그린다(1칸 = 2픽셀). 회전은 게임 규칙대로 한 축 0 / 22.5 / 45 도.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Kit, hash, shade, mix } from "./pets/kit.mjs";
import { writePng } from "./class-icons/pngio.mjs";
import { quads, render, sheet, display, mannequin, held, firstPerson, cam } from "./lib-render3d.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), APPLY = process.argv.includes("--apply");
const PV = path.join(here, "preview/tools3d"), ROOT = APPLY ? path.join(here, "../pipi-facilities/assets/pipifacilities") : path.join(PV, "assets");
for (const d of [PV, path.join(ROOT, "models/item"), path.join(ROOT, "textures/item")]) fs.mkdirSync(d, { recursive: true });

// ---------------------------------------------------------------- 재질
/** 금속: 왼쪽 위 밝은 모서리, 오른쪽 아래 어두운 모서리, 비스듬한 반사광. r = [어두움 … 밝음] 5색 */
export const metal = (r, { rivet } = {}) => (x, y, z, f, i, j, w, h) => {
  let v = f === "up" ? 3 : f === "down" ? .6 : 2.3 - 1.1 * (j / Math.max(1, h - 1));
  if (w > 2 && h > 2) { if (j === 0 || i === 0) v = Math.max(v + 1.1, 3); else if (j === h - 1 || i === w - 1) v -= 1; }
  const s = (i + j) % 11; if (w > 5 && (s === 3 || s === 4)) v += .7;
  if (rivet && w > 5 && h > 4 && (i === 1 || i === w - 2) && (j === 1 || j === h - 2)) return rivet;
  v += (hash(i, j, w + h) - .5) * .5; return r[Math.max(0, Math.min(4, Math.round(v)))];
};
/** 다이아몬드: 세로로 긴 깎은 면 + 흰 반짝임 */
export const gemP = (r) => (x, y, z, f, i, j, w, h) => {
  const t = (i * 2 + j) % 9; let v = f === "up" ? 4 : f === "down" ? 1 : t < 3 ? 3 : t < 5 ? 2 : t < 6 ? 4 : 2.4;
  if (j === 0 || i === 0) v = 4; else if (j === h - 1 || i === w - 1) v = 1; if (f === "east" || f === "west") v -= .5;
  return r[Math.max(0, Math.min(4, Math.round(v)))];
};
/** 나무 자루: 세로 결 + 옹이 */
export const woodP = (r) => (x, y, z, f, i, j, w, h) => {
  const t = hash(i, Math.floor(j / 5), 3); let v = 2 + (t - .5) * 1.8 + (i === 0 ? 1 : i === w - 1 ? -1 : 0) + (f === "east" || f === "west" ? -.5 : 0);
  if (hash(Math.floor(x * 2), Math.floor(y), 8) > .93) v -= 1.4; if (f === "up") v = 3; return r[Math.max(0, Math.min(4, Math.round(v)))];
};
/** 감은 가죽/끈: 비스듬한 줄 */
export const wrapP = (r, step = 4) => (x, y, z, f, i, j, w, h) => { const q = (j * 2 + i) % (step * 2); return r[q < 1 ? 0 : q < 3 ? 2 : q < 5 ? 3 : q < 6 ? 4 : 1]; };
const IRON = ["#4a505a", "#757d89", "#9aa3af", "#c3cbd5", "#eef3f8"], STEEL = ["#23272f", "#363c47", "#4c5461", "#697382", "#939eae"], GOLD = ["#7c4708", "#b87412", "#e3a224", "#fbcf4e", "#fff2a6"];
const DIA = ["#0e6a70", "#1a9ea2", "#35cfca", "#7ef0e6", "#e2fffb"], OAK = ["#4a2f15", "#6a4621", "#86602f", "#a37a42", "#c09a5c"], DARK = ["#1e130c", "#321f13", "#47301d", "#5e422a", "#7a593a"];
const LEATHER = ["#3a1d0e", "#5c3018", "#7c4624", "#9a5f35", "#b97f50"], RED = ["#4e0d10", "#7c191b", "#a82a28", "#cc463c", "#ec7a64"], NAVY = ["#0e1a3a", "#182b5e", "#254086", "#3a5cb0", "#6a8cda"], WHITE = ["#8d949e", "#b4bbc4", "#d4dae0", "#eef1f4", "#ffffff"];

// ---------------------------------------------------------------- 모델 틀
const C = 8, r3 = (v) => Math.round(v * 1000) / 1000, out = {};
const TOOLD = {   // 손에 든 자세: 검과 같은 기준
  tp: [0, -90, 0], tpT: [0, 5, 1], tpS: .95, fp: [0, -90, 10], fpT: [1.13, 3.4, 1.13], fpS: .62, gui: [0, 0, -45], guiT: [-.8, -.8, 0], guiS: .52,
};
function tool(id, build, dsp = {}) {
  const k = new Kit(id, { T: 256, D: 2 }), q = { ...TOOLD, ...dsp };
  const box = (from, to, paint, rot, glow) => {
    if ([...from, ...to].some((v) => v < -16 || v > 32)) throw new Error(`${id}: 범위 밖 ${from} ${to}`);
    k.c("b", from, to, paint); const e = k.elements.at(-1); delete e.origin; delete e.uuid; delete e.type; delete e.name;
    if (rot) { if (![22.5, 45].includes(Math.abs(rot[1]))) throw new Error(id + ": 각도 " + rot[1]); e.rotation = { axis: rot[0], angle: rot[1], origin: rot[2].map(r3) }; }
    if (glow) e.shade = false;
  };
  const sym = (x, y0, y1, z, p, rot, g) => box([C - x, y0, C - z], [C + x, y1, C + z], p, rot, g);
  /** 오른쪽(+x) 기준으로 쓰고 왼쪽에 똑같이 */
  const pair = (from, to, p, rot, g) => { box(from, to, p, rot, g); box([16 - to[0], from[1], from[2]], [16 - from[0], to[1], to[2]], p, rot && [rot[0], rot[0] === "x" ? rot[1] : -rot[1], [16 - rot[2][0], rot[2][1], rot[2][2]]], g); };
  build({ box, sym, pair });
  const els = k.elements.map((e) => ({ ...e, faces: Object.fromEntries(Object.entries(e.faces).map(([f, v]) => [f, { uv: v.uv.map((n) => r3(n * 16 / k.T)), texture: "#0" }])) }));
  const s = (v) => [v, v, v], m = (r) => [r[0], -r[1], -r[2]];
  const model = { gui_light: "front", textures: { 0: `pipifacilities:item/${id}_3d`, particle: `pipifacilities:item/${id}_3d` }, elements: els, display: {
    thirdperson_righthand: { rotation: q.tp, translation: q.tpT, scale: s(q.tpS) }, thirdperson_lefthand: { rotation: m(q.tp), translation: q.tpT, scale: s(q.tpS) },
    firstperson_righthand: { rotation: q.fp, translation: q.fpT, scale: s(q.fpS) }, firstperson_lefthand: { rotation: m(q.fp), translation: q.fpT, scale: s(q.fpS) },
    gui: { rotation: q.gui, translation: q.guiT, scale: s(q.guiS) }, ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: s(.4) }, fixed: { rotation: q.gui, translation: q.guiT, scale: s(q.guiS) } } };
  if (q.overrides) model.overrides = q.overrides;
  fs.writeFileSync(path.join(ROOT, "models/item", id + ".json"), JSON.stringify(model)); fs.writeFileSync(path.join(ROOT, "textures/item", id + "_3d.png"), writePng(k.px, 256, 256));
  out[id] = { model, tex: { w: 256, h: 256, px: k.px } }; console.log(id, els.length + "조각");
}
/** 점 p 에서 각도 a(도, 아래로 +)로 길이 len 만큼 간 곳 */
const go = ([x, y], a, len) => [x + Math.cos(a * Math.PI / 180) * len, y - Math.sin(a * Math.PI / 180) * len];
/** 곡괭이 날: 안쪽에서 바깥으로 22.5 → 45도로 휘는 마디 */
function arms({ pair }, start, segs) {
  let p = start;
  for (const [a, len, h, z, paint, ridge] of segs) {
    const rot = a ? ["z", -a, [p[0], p[1], C]] : undefined;
    pair([p[0] - .5, p[1] - h / 2, C - z], [p[0] + len, p[1] + h / 2, C + z], paint, rot);
    if (ridge) pair([p[0] - .3, p[1] + h / 2 - .1, C - z * .55], [p[0] + len - .5, p[1] + h / 2 + .8, C + z * .55], ridge, rot);
    p = go(p, a, len);
  }
  return p;
}

// ---------------------------------------------------------------- 철 곡괭이: 대갈못 박힌 강철 머리 + 가죽 감은 참나무 자루
tool("pipi_iron_pickaxe", (m) => {
  const { sym, pair, box } = m;
  sym(1.2, -7, 18, 1.2, woodP(OAK)); sym(1.6, -5, 3, 1.6, wrapP(LEATHER)); sym(1.8, 2.6, 3.6, 1.8, metal(STEEL)); sym(1.8, -5.6, -4.6, 1.8, metal(STEEL)); sym(1.7, -9, -7, 1.7, metal(IRON)); sym(1.1, -9.8, -9, 1.1, metal(STEEL));
  sym(1.5, 12.4, 15.5, 1.5, wrapP(LEATHER, 3)); pair([9.2, 13, 7.3], [9.9, 17, 8.7], metal(STEEL));
  arms(m, [10.4, 19.4], [[0, 2.2, 4.4, 1.5, metal(IRON), metal(STEEL)], [22.5, 4.2, 3.8, 1.25, metal(IRON), metal(STEEL)], [45, 4, 2.8, 1, metal(IRON), metal(STEEL)], [45, 2, 1.8, .75, metal(IRON)], [45, 1.5, 1, .45, metal(WHITE)]]);
  sym(3, 16, 22.6, 2.1, metal(STEEL, { rivet: "#dfe6ee" })); sym(2.1, 17.2, 21.4, 2.6, metal(IRON)); box([7, 18.3, 5], [9, 20.3, 11], metal(GOLD), ["z", 45, [8, 19.3, 8]]); sym(1.7, 22.6, 23.8, 1.5, metal(IRON)); sym(3.3, 15.4, 16.4, 2.3, metal(IRON));
});
// ---------------------------------------------------------------- 다이아몬드 곡괭이: 황금 틀에 물린 수정 날 + 빛나는 심장석
tool("pipi_diamond_pickaxe", (m) => {
  const { sym, pair, box } = m, d = gemP(DIA);
  sym(1.2, -7, 18, 1.2, woodP(DARK)); sym(1.6, -5, 3, 1.6, wrapP(NAVY)); for (const y of [-5.8, 2.8, 10.6]) sym(1.8, y, y + 1, 1.8, metal(GOLD)); sym(1.7, -8.6, -5.8, 1.7, metal(GOLD)); box([7, -11, 7], [9, -8.4, 9], d, ["y", 45, [8, -9, 8]], true);
  sym(1.5, 12.8, 15.6, 1.5, metal(GOLD));
  arms(m, [10.4, 19.6], [[0, 2.4, 4.8, 1.5, d, metal(GOLD)], [22.5, 4.4, 4.2, 1.2, d], [45, 4.4, 3.1, .95, d], [45, 2, 2, .7, d], [45, 1.7, 1, .4, gemP(["#35cfca", "#7ef0e6", "#b4fbf4", "#e2fffb", "#ffffff"])]]);
  pair([12.2, 17.2, 6.2], [13.4, 22, 9.8], metal(GOLD), ["z", -22.5, [12.6, 19.6, 8]]);                                                                           // 날을 무는 발톱
  sym(3, 15.8, 22.8, 2.1, metal(STEEL)); sym(3.3, 15.4, 16.6, 2.4, metal(GOLD)); sym(3.3, 22, 23.2, 2.4, metal(GOLD)); sym(2, 23.2, 24, 1.6, metal(GOLD));
  box([6.2, 17.5, 5.5], [9.8, 21.1, 10.5], metal(GOLD), ["z", 45, [8, 19.3, 8]]); box([7, 18.3, 5], [9, 20.3, 11], gemP(["#35cfca", "#7ef0e6", "#b4fbf4", "#e2fffb", "#ffffff"]), ["z", 45, [8, 19.3, 8]], true);
});
// ---------------------------------------------------------------- 호박석 곡괭이: 홍서나무 뿌리가 감싼 둥근 호박 날 + 벌레가 갇힌 호박
const AMB = ["#8f3f06", "#c8680e", "#ee9a22", "#fdc650", "#fff0ae"], AMBL = ["#d67a12", "#f2a42c", "#fdc650", "#ffe48a", "#fffbe0"], REDW = ["#3c150d", "#5c2416", "#7e3522", "#a04a30", "#c06a48"], LEAF = ["#1f4a1c", "#2f6a28", "#458c38", "#68b04e", "#98d474"];
/** 호박: 꿀처럼 아래가 진하고 위가 밝은 결 + 작은 기포 */
const amberP = (x, y, z, f, i, j, w, h) => { let v = f === "up" ? 4 : f === "down" ? 0 : 3.3 - 2.3 * (j / Math.max(1, h - 1)) + (Math.floor(i / 2 + j / 3) % 3 === 0 ? .5 : 0); if (w > 2 && i === 0) v += .7; if (w > 2 && i === w - 1) v -= .7; if (hash(i, j, w) > .93) v = 4; return AMB[Math.max(0, Math.min(4, Math.round(v)))]; };
const BUG = ["aaAAAAAAaa", "aAkAAAAkAa", "AAAkAAkAAA", "AWWAkkAWWA", "AAWWkkWWAA", "AkAAkkAAkA", "AAkkkkkkAA", "AAAAkkAAAA", "aAkkAAkkAa", "aaAAAAAAaa"], bugP = (x, y, z, f, i, j, w, h) => f !== "south" && f !== "north" ? amberP(x, y, z, f, i, j, w, h) : { a: AMB[2], A: AMB[3], W: "#fff6d0", k: "#3a1606" }[BUG[Math.min(9, Math.floor(j * 10 / h))][Math.min(9, Math.floor(i * 10 / w))]];
tool("pipi_amber_pickaxe", (m) => {
  const { sym, pair, box } = m, w = woodP(REDW);
  sym(1.3, -7, 18, 1.3, w); sym(1.65, -5, 3, 1.65, wrapP(LEAF)); for (const y of [-5.8, 2.8]) sym(1.9, y, y + 1, 1.9, w); sym(1.9, -8.4, -5.8, 1.9, w); sym(1.3, -10, -8.2, 1.3, amberP, null, true);
  pair([8.9, 8, 7], [10.1, 16.5, 9], w, ["z", -22.5, [9, 8, 8]]); box([7.2, 6.6, 8.9], [8.8, 15.6, 9.9], w); box([7.2, 6.6, 6.1], [8.8, 15.6, 7.1], w);                     // 자루를 타고 오르는 뿌리
  arms(m, [10.4, 19.3], [[0, 2.6, 5.6, 1.9, amberP], [22.5, 4, 5, 1.6, amberP], [45, 3.8, 3.9, 1.3, amberP], [45, 2, 2.6, 1, amberP], [45, 1.4, 1.4, .6, metal(AMBL)]]);
  pair([10.6, 21.4, 6.6], [16, 22.8, 9.4], w, ["z", -22.5, [10.6, 22, 8]]); pair([11.4, 16, 5.8], [12.8, 22.6, 10.2], w, ["z", -22.5, [12, 19.3, 8]]); pair([14.6, 16, 6.1], [15.6, 20.8, 9.9], w, ["z", -22.5, [15, 18.4, 8]]);      // 날을 감은 뿌리
  sym(3.2, 15.4, 23, 2.3, w); sym(3.6, 15, 16.4, 2.7, w); sym(3.6, 22.2, 23.6, 2.7, w); box([5.5, 16.8, 4.9], [10.5, 21.8, 11.1], bugP); 
  pair([8.4, 23.4, 7.2], [12, 24.2, 8.8], metal(LEAF), ["z", 22.5, [8.4, 23.4, 8]]); pair([8.2, 24, 7.3], [10.4, 24.8, 8.7], metal(LEAF), ["z", 45, [8.2, 24, 8]]); sym(.9, 23.4, 25.8, .9, amberP, ["y", 45, [8, 24, 8]], true);      // 새잎
});
// ---------------------------------------------------------------- 홍옥석 곡괭이: 검은 강철에 박힌 홍옥 날
const JADE = ["#6e0f14", "#a8222a", "#d23632", "#ee5a4a", "#ff8f78"], JADEL = ["#da3f3a", "#f4604e", "#ff9078", "#ffc4ae", "#fff4ea"], BLACK = ["#0e0c12", "#1c1922", "#2e2935", "#463f50", "#6c6378"], CRIM = ["#2a070c", "#4a0d14", "#74161e", "#9c2a2c", "#c44a40"];
tool("pipi_red_jade_pickaxe", (m) => {
  const { sym, pair, box } = m, d = gemP(JADE), k = metal(BLACK), g = metal(GOLD);
  sym(1.2, -7, 18, 1.2, k); sym(1.6, -5, 3, 1.6, wrapP(CRIM)); for (const y of [-5.8, 2.8]) sym(1.9, y, y + 1, 1.9, g); sym(1.7, -8, -5.8, 1.7, k); box([7, -11, 7], [9, -7.8, 9], d, ["y", 45, [8, -9, 8]], true);
  sym(1.35, 5.4, 11.4, .7, d, null, true); sym(.7, 5.4, 11.4, 1.35, d, null, true); sym(1.7, 11.4, 12.4, 1.7, g); sym(1.6, 12.4, 15.6, 1.6, k);                                       // 자루 속에 흐르는 홍옥
  arms(m, [10.4, 19.8], [[0, 2.6, 5, 1.7, k, d], [22.5, 4.4, 4.4, 1.3, d], [45, 4.2, 3.4, 1, d], [45, 2.4, 2.2, .75, d], [45, 2, 1.1, .4, gemP(JADEL)]]);
  pair([11.8, 15.4, 7.2], [13, 18.4, 8.8], d, ["z", 22.5, [12.4, 18.4, 8]]); pair([12.6, 16.9, 6.2], [13.7, 22.7, 9.8], g, ["z", -22.5, [13, 19.7, 8]]);
  sym(3.1, 15.8, 23, 2.2, k); pair([10.4, 15, 5.4], [11.6, 24, 10.6], g); sym(3.6, 15, 16.2, 2.6, g); sym(3.6, 22.6, 23.8, 2.6, g); sym(2, 23.8, 24.6, 1.7, k);
  box([6.1, 17.4, 5.2], [9.9, 21.2, 10.8], g, ["z", 45, [8, 19.3, 8]]); box([6.8, 18.1, 4.7], [9.2, 20.5, 11.3], gemP(JADEL), ["z", 45, [8, 19.3, 8]], true);
}, { guiS: .48, guiT: [-.6, -.6, 0], fpS: .56 });
// ---------------------------------------------------------------- 건설망치: 네모난 강철 머리 + 톱니 문양 + 붉은 손잡이
tool("hammer", (m) => {
  const { sym, pair, box } = m;
  sym(1.2, -7, 17, 1.2, woodP(OAK)); sym(1.6, -5.4, 4, 1.6, wrapP(RED)); sym(1.8, 3.6, 4.6, 1.8, metal(STEEL)); sym(1.8, -6.2, -5, 1.8, metal(STEEL)); sym(1.6, -8.4, -6.2, 1.6, metal(IRON)); sym(1.7, 12.6, 14.8, 1.7, metal(STEEL));
  sym(5, 15, 23, 3.4, metal(STEEL)); pair([12.4, 14.4, 4], [13.6, 23.6, 12], metal(GOLD)); pair([13.6, 14, 3.6], [16.6, 24, 12.4], metal(IRON)); pair([16.6, 15, 4.6], [17.4, 23, 11.4], metal(WHITE));
  sym(2.4, 23, 24.4, 2.2, metal(GOLD)); sym(2.4, 13.8, 15, 2.2, metal(GOLD));
  box([5.4, 16.4, 4.2], [10.6, 21.6, 11.8], metal(GOLD)); box([5.4, 16.4, 4.2], [10.6, 21.6, 11.8], metal(GOLD), ["z", 45, [8, 19, 8]]); box([6.5, 17.5, 3.8], [9.5, 20.5, 12.2], metal(STEEL)); box([7.2, 18.2, 3.5], [8.8, 19.8, 12.5], metal(RED));        // 톱니바퀴 문양
}, { guiS: .5, guiT: [-1.4, -1.4, 0], fpS: .52 });
// ---------------------------------------------------------------- 낚시대: 나무 손잡이 + 황동 릴 + 휘어지는 대 + 낚싯줄·바늘
const rod = (cast) => ({ sym, pair, box }) => {
  sym(1.3, -10, 1, 1.3, wrapP(LEATHER)); sym(1.6, -11.2, -9.8, 1.6, metal(GOLD)); sym(1.6, .4, 1.6, 1.6, metal(GOLD)); sym(1.1, 1.6, 7, 1.1, woodP(DARK)); sym(1.35, 4, 5, 1.35, metal(GOLD));
  sym(.85, 7, 15, .85, woodP(OAK)); sym(1.1, 9.6, 10.4, 1.1, metal(RED)); sym(.65, 15, 22, .65, woodP(OAK)); sym(.9, 15, 15.8, .9, metal(RED)); sym(.45, 22, 28.6, .45, woodP(OAK)); sym(.7, 21.8, 22.5, .7, metal(RED)); sym(.6, 28.4, 29.4, .6, metal(GOLD));
  box([9.2, 1.6, 6.9], [10.4, 4.6, 9.1], metal(STEEL)); box([10.2, .6, 6], [13.2, 5.6, 10], metal(GOLD)); box([10.2, 1.1, 5.5], [13.2, 5.1, 10.5], metal(GOLD)); box([10.8, 1, 5.3], [12.6, 5.2, 10.7], wrapP(WHITE, 2));                   // 릴과 감긴 줄
  box([11.3, 2.7, 10.5], [12.1, 3.5, 12], metal(STEEL)); box([11.1, .4, 11.6], [12.3, 3.6, 12.4], metal(IRON)); box([11, -.6, 11.4], [12.4, .6, 13], metal(RED));
  for (const y of [11.6, 17.4, 23.6]) { box([8.5, y, 7.6], [9.7, y + .7, 8.4], metal(GOLD)); box([9.5, y - .5, 7.3], [10.2, y + 1.2, 8.7], metal(GOLD)); }
  const l = WHITE.map((c) => c); box([9.75, 5, 7.9], [9.95, 29, 8.1], metal(l)); box([8.4, 28.8, 7.85], [9.95, 29, 8.1], metal(l));
  if (!cast) { box([13.2, 14.6, 7.9], [13.4, 24.4, 8.1], metal(l)); box([9.85, 28.9, 7.9], [13.4, 29.1, 8.1], metal(l)); box([13.2, 24.2, 7.9], [13.4, 29, 8.1], metal(l)); box([12.2, 13, 6.9], [14.4, 15.2, 9.1], metal(WHITE)); box([12.2, 11.2, 6.9], [14.4, 13, 9.1], metal(RED)); box([13, 9, 7.7], [13.6, 11.2, 8.3], metal(IRON)); box([13, 8.4, 7.7], [15, 9, 8.3], metal(IRON)); box([14.5, 9, 7.7], [15, 10.2, 8.3], metal(IRON)); }                                         // 찌와 바늘
};
const RODD = { tpT: [0, 5.5, 1], tpS: .95, guiT: [0, 0, 0], guiS: .52, tp: [0, -90, -10], fp: [0, -90, 0] };
tool("pipi_fishing_rod", rod(false), { ...RODD, overrides: [{ predicate: { cast: 1 }, model: "pipifacilities:item/pipi_fishing_rod_cast" }] });
tool("pipi_fishing_rod_cast", rod(true), RODD);

// ---------------------------------------------------------------- 미리보기: 위 = 비스듬히, 가운데 = 손에 든 모습(앞·옆), 맨 아래 = 1인칭 화면(오른쪽)
const ids = ["pipi_iron_pickaxe", "pipi_diamond_pickaxe", "pipi_amber_pickaxe", "pipi_red_jade_pickaxe", "hammer", "pipi_fishing_rod"], imgs = [];
for (const id of ids) imgs.push(render(quads(out[id].model.elements, out[id].tex), { view: cam(-28, 14), w: 380, h: 460 }));
for (const yaw of [-35, -90]) for (const id of ids) imgs.push(render([...mannequin({ arm: 18 }), ...held(out[id].model, out[id].tex, 18)], { view: cam(yaw, 10), w: 380, h: 460, pad: .86 }));
for (const id of ids) imgs.push(render(firstPerson(out[id].model, out[id].tex), { w: 380, h: 460, scale: 460 / 2 / Math.tan(35 * Math.PI / 180), center: [.75, 0], noCull: true }));
sheet(path.join(PV, "도구_3D.png"), imgs, 6);
const picks = ids.slice(0, 4).map((id, n) => n), N = ids.length; sheet(path.join(PV, "곡괭이_4종.png"), [0, 1, 3].flatMap((row) => picks.map((n) => imgs[row * N + n])), 4);
const gui = ids.map((id) => render(quads(out[id].model.elements, out[id].tex, display(out[id].model.display.gui)), { w: 192, h: 192, scale: 12, center: [0, 0], bg: [139, 139, 139] }));
sheet(path.join(PV, "도구_인벤토리.png"), gui, 6);
