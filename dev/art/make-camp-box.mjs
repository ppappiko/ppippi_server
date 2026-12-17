// 운반상자(2x2, 모델 16px = 2블록) · 수색캠프(3x3, 16px = 3블록) 시설 모델: node dev/art/make-camp-box.mjs
// 덩어리 큰 큐브 몇 개 + 직접 칠한 16x16 도트 텍스처. 정면은 -Z(북쪽).
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Canvas, encodePNG } from "../pipi-pets/lib/bbmodel.mjs";
const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, "../pipi-facilities/assets/pipifacilities");
const hex = s => [1, 3, 5].map(i => parseInt(s.slice(i, i + 2), 16)).concat(255);
const hash = (a, b, c = 0) => { let h = (a * 374761393 + b * 668265263 + c * 1442695041) >>> 0; h = (h ^ (h >>> 13)) * 1274126177 >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const tex = (name, fn) => { const c = new Canvas(16, 16); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const p = fn(x, y); if (p) c.pixel(x, y, hex(p)); } fs.writeFileSync(path.join(root, "textures/item", name + ".png"), encodePNG(c)); };
const pick = (ramp, v) => ramp[Math.max(0, Math.min(ramp.length - 1, Math.floor(v * ramp.length)))];

const WOOD = ["#4b1f1c", "#662b25", "#7c372d", "#8f4336", "#a25241"];
tex("camp_planks", (x, y) => y % 4 === 3 ? "#35130f" : x === (y >> 2) * 5 % 16 ? "#4b1f1c" : pick(WOOD, .35 + hash(x >> 2, y, 3) * .45 + (y % 4 === 0 ? .2 : 0)));
tex("camp_log", (x, y) => pick(WOOD, [.1, .45, .7, .85, .7, .5, .35, .6, .8, .95, .75, .6, .45, .3, .2, .05][x] * .8 + hash(x, y >> 1, 5) * .2));
const GOLD = ["#6b3d12", "#9a5f1c", "#cf8f2e", "#eebc52", "#ffe39a"];
tex("camp_gold", (x, y) => x === 0 || y === 0 ? GOLD[4] : x === 15 || y === 15 ? GOLD[0] : (x % 8 === 4 && y % 8 === 4) ? GOLD[0] : pick(GOLD, .4 + hash(x >> 1, y >> 1, 7) * .3));
const CANVAS = ["#9d2b23", "#b5382b", "#c94634", "#d85a41"], CREAM = ["#c9b48c", "#dcc9a2", "#ebdcb9", "#f5ebcf"];
tex("camp_canvas", (x, y) => { const red = (x >> 2) % 2 === 0, r = red ? CANVAS : CREAM; return x % 4 === 0 ? r[0] : pick(r, .35 + hash(x, y >> 1, 9) * .5 + (y < 2 ? .2 : y > 13 ? -.3 : 0)); });
tex("camp_dark", (x, y) => pick(["#17100f", "#221614", "#2d1d19"], hash(x, y, 4)));
tex("camp_ground", (x, y) => pick(["#5a4630", "#6b5439", "#7a6143", "#88704f"], hash(x, y, 1) * .6 + hash(x >> 1, y >> 1, 2) * .4));
// 탁자 위 지도: 길과 X 표시
tex("camp_map", (x, y) => {
  if (x === 0 || y === 0 || x === 15 || y === 15) return "#b89a63";
  if ((Math.abs(x - 11) === Math.abs(y - 5)) && Math.abs(x - 11) < 3) return "#c03225";
  if (Math.abs(y - (11 - Math.round(Math.sin(x / 2) * 2) - (x >> 2))) === 0 && x % 3 && x < 10) return "#6b4a24";
  if (x < 6 && y < 6 && hash(x >> 1, y >> 1, 6) > .4) return "#8fae62";
  if (x > 8 && y > 10) return "#7fb3c4";
  return pick(["#e2cd98", "#ecdcae", "#f3e7c2"], hash(x, y, 8));
});
// 상자 정면 이름표: 위로 향한 화살표
tex("camp_sign", (x, y) => { const X = x < 8 ? 7 - x : x - 8; if (x === 0 || y === 0 || x === 15 || y === 15) return GOLD[1]; if (y >= 3 && y <= 7 && X <= y - 3 || y > 7 && y < 13 && X < 2) return "#b5382b"; return pick(CREAM, .4 + hash(x, y, 3) * .5); });

const T = { 0: "planks", 1: "log", 2: "gold", 3: "canvas", 4: "dark", 5: "ground", 6: "map", 7: "sign" };
const clampUv = v => Math.max(0, Math.min(16, v));
/** box with face uvs taken from its own size (1 px = 1 texel x k) so pixels stay chunky; only = {face: tex} overrides */
const box = (from, to, t, { only = {}, k = 1, rot } = {}) => {
  const [w, h, d] = to.map((v, i) => Math.abs(v - from[i]));
  const uv = (a, b) => [0, 0, clampUv(a * k), clampUv(b * k)];
  const faces = {};
  for (const [f, u] of Object.entries({ north: uv(w, h), south: uv(w, h), east: uv(d, h), west: uv(d, h), up: uv(w, d), down: uv(w, d) }))
    faces[f] = { uv: f in only ? [0, 0, 16, 16] : u, texture: "#" + (only[f] ?? t) };
  return { from, to, faces, ...(rot ? { rotation: rot } : {}) };
};
const used = els => { const s = new Set(els.flatMap(e => Object.values(e.faces).map(f => f.texture.slice(1)))); return Object.fromEntries([...s].sort().map(i => [i, "pipifacilities:item/camp_" + T[i]])); };
const display = JSON.parse(fs.readFileSync(path.join(root, "models/item/station_chili_farm.json"), "utf8")).display;
const model = (n, els) => fs.writeFileSync(path.join(root, "models/item", n + ".json"), JSON.stringify({ textures: { ...used(els), particle: "pipifacilities:item/camp_planks" }, elements: els, ...(display ? { display } : {}) }));

// ---- 운반상자: 큰 나무 궤짝, 금색 모서리와 띠, 살짝 들린 뚜껑, 앞면 화살표 표지, 양옆 손잡이
const crate = [
  box([1, 0, 1], [15, 1, 15], 1),
  box([1.5, 1, 1.5], [14.5, 9, 14.5], 0, { k: 1.15 }),
  box([1, 9, 1], [15, 9.6, 15], 4),
  box([.8, 9.6, .8], [15.2, 12, 15.2], 0),
  box([3, 12, 3], [13, 12.8, 13], 1),
];
for (const x of [1, 13]) for (const z of [1, 13]) crate.push(box([x, 1, z], [x + 2, 9, z + 2], 2));
for (const x of [.5, 13.2]) for (const z of [.5, 13.2]) crate.push(box([x, 9.4, z], [x + 2.3, 12.3, z + 2.3], 2));
crate.push(box([4.5, 2, .9], [11.5, 8, 1.5], 0, { only: { north: 7 } }));
crate.push(box([6.8, 8.2, .4], [9.2, 10.8, 1.2], 2));
for (const [a, b] of [[.4, 1.5], [14.5, 15.6]]) { crate.push(box([a, 5.5, 5], [b, 6.6, 11], 1)); }
model("station_transport_box", crate);

// ---- 수색캠프: 줄무늬 천막 + 입구, 앞마당의 지도 탁자, 깃발, 배낭 상자
const camp = [
  box([0, 0, 0], [16, .5, 16], 5),
  // 천막: 뒤쪽 절반, 계단식 지붕
  box([2, .5, 7], [2.6, 5.5, 15], 3), box([13.4, .5, 7], [14, 5.5, 15], 3),
  box([2, .5, 14.4], [14, 5.5, 15], 3),
  box([2, .5, 7], [5.8, 5.5, 7.6], 3), box([10.2, .5, 7], [14, 5.5, 7.6], 3),
  box([5.8, .5, 8.4], [10.2, 5.5, 8.6], 4),
  box([1.4, 5.5, 6.4], [14.6, 6.7, 15.6], 3), box([3, 6.7, 6.6], [13, 7.9, 15.4], 3), box([4.8, 7.9, 6.8], [11.2, 9.1, 15.2], 3), box([6.6, 9.1, 7], [9.4, 10, 15], 3),
  box([1.6, .5, 6.6], [2.4, 6, 7.4], 1), box([13.6, .5, 6.6], [14.4, 6, 7.4], 1),
  // 지도 탁자
  box([2.4, .5, 1.8], [3, 2.8, 2.4], 1), box([7, .5, 1.8], [7.6, 2.8, 2.4], 1), box([2.4, .5, 4.4], [3, 2.8, 5], 1), box([7, .5, 4.4], [7.6, 2.8, 5], 1),
  box([2, 2.8, 1.4], [8, 3.4, 5.4], 0), box([2.5, 3.4, 1.8], [7.5, 3.55, 5], 6, { only: { up: 6 } }),
  // 깃대와 깃발
  box([12.6, .5, 2.6], [13.3, 13, 3.3], 1), box([12.4, 13, 2.4], [13.5, 13.9, 3.5], 2), box([8.6, 9.4, 2.8], [12.6, 12.4, 3.1], 3),
  // 배낭 상자와 침낭
  box([10, .5, 4], [12, 2.1, 5.6], 0), box([9.9, 1.3, 3.9], [12.1, 1.7, 5.7], 2), box([13.2, .5, 4.2], [15, 1.7, 6], 3),
];
model("station_search_camp", camp);
console.log("station_transport_box", crate.length, "station_search_camp", camp.length);
