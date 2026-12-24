// 탈것 치장이 달릴 때 뒤에 남는 이펙트 (2026-12-24). 움직임은 pipi-facilities/src/TrailMoves.java 와 똑같이 맞춘다 (--samples 로 비교).
//   node dev/art/make-mount-trails.mjs --apply  -> pipi-facilities/assets/pipifacilities/trails/trails.json + textures/entity/trails.png
//   node dev/art/make-mount-trails.mjs --samples <파일>  -> 움직임 비교용 숫자
//   node dev/art/make-mount-trails.mjs [탈것]   -> preview/mount-trails/<탈것>.gif + <탈것>_parts.png
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Fx, mat, flat, hash, mix, clamp } from "./lib-fx.mjs";
import { quads, render, sheet, cam, T, Sc, Rx, Ry, Rz, chainM } from "./lib-render3d.mjs";
import { load, petQuads } from "./lib-petpose.mjs";
import { SIZE } from "./pet-sizes.mjs";
import { gif } from "./lib-gif.mjs";
import { readPng, writePng } from "./class-icons/pngio.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), OUT = path.join(here, "preview/mount-trails"); fs.mkdirSync(OUT, { recursive: true });
const TAU = Math.PI * 2, { sin, cos, abs, max, min, floor } = Math;

// ---------------------------------------------------------------- 재질 (어두움 -> 밝음)
const PINK = ["#c85a92", "#ea8fb8", "#ffb3d2", "#ffd0e4", "#fff0f7"], BLUE = ["#5a8cc8", "#86b4ea", "#aed4ff", "#d0e8ff", "#f2faff"], CREAM = ["#c89a5a", "#e6c288", "#fbe3b4", "#fff2d6", "#ffffff"], MINT = ["#3a9a8c", "#5cc2b0", "#86dccb", "#b8f0e2", "#ecfffa"];
const RED = ["#a4202e", "#cf3a48", "#f05a62", "#ff8a8a", "#ffc4be"], RIND = ["#17502a", "#26803c", "#3f9e4d", "#74c060", "#b8e48a"], RLT = ["#74a850", "#94c868", "#b8e08a", "#d8f0b0", "#f4ffe0"], SEED = ["#1c1014", "#2e1c22", "#3f2a30", "#5a4048", "#8a6a70"], LEAF = ["#24541c", "#3a7c28", "#5aa63a", "#86cc54", "#c0ee84"];
const ROSE = ["#8a1838", "#b82850", "#e04a74", "#ff80a0", "#ffc0d0"], FLAM = ["#d04a78", "#ea6f98", "#ff93b4", "#ffbccf", "#ffe6ee"], SATIN = ["#c84a80", "#ee6fa0", "#ff9cc0", "#ffc8dc", "#ffffff"], WATER = ["#5fb8d8", "#8ad4ea", "#b8ecf8", "#e0faff", "#ffffff"];
const SNOW = ["#8fa8c8", "#b4c8e0", "#d6e4f4", "#eef5fd", "#ffffff"], SCARF = ["#8a1820", "#b42a32", "#e0474f", "#f47a78", "#ffc0b8"], COAL = ["#14141c", "#22222c", "#343440", "#4c4c5a", "#74748a"], CARROT = ["#b85a10", "#e07a20", "#ff9c3c", "#ffbe70", "#ffe0b0"];
const IRON = ["#3a4254", "#5f6c84", "#8f9db4", "#c2ccdc", "#f4f8ff"], TIE = ["#3a2414", "#573820", "#7a5230", "#a07448", "#c89c6c"], SMOKE = ["#8c90a0", "#b0b4c2", "#d0d4de", "#e8eaf0", "#ffffff"], SOOT = ["#4c4c58", "#686874", "#8a8a96", "#acacb8", "#d0d0da"], GOLD = ["#7a4408", "#b87412", "#e8a828", "#ffd45c", "#fff3b4"], GRAV = ["#5c5a5e", "#77757a", "#949298", "#b0aeb4", "#d0ced4"];
const SAK = ["#d86a94", "#f090b4", "#ffb6cf", "#ffd4e2", "#fff2f7"], BARK = ["#33200f", "#4c2f1c", "#6a4630", "#8a6248", "#b08a6c"], NIGHT = ["#100a2c", "#1c1448", "#2e2270", "#48389c", "#6c5cc8"], STAR = ["#e09a20", "#ffc040", "#ffe070", "#fff2b0", "#ffffff"], ICE = ["#3c8cc4", "#62b4e2", "#92d8f6", "#c8f0ff", "#ffffff"], IVIO = ["#6a6ad0", "#8c94ea", "#b4c0fc", "#dce2ff", "#ffffff"];
const P = {}, def = (n, fn, D = 1.5) => { const m = new Fx(n, D); fn(m); P[n] = m.build(); };
const soft = (r, o) => mat(r, { n: 1, ...o }), curlc = (a, b = a) => (x, y, z, f, i, j, w, h) => mat(sin(x * .7 + z * .6 + y * .5) > .1 ? a : b, { n: 1.6 })(x, y, z, f, i, j, w, h);
/** 글자 그림을 두께 있는 네모로. L = { 글자: [재질, 두께] } */
const vox = (m, art, L, u = 2, c = [0, 0, 0]) => art.forEach((row, j) => { for (let i = 0; i < row.length;) { const ch = row[i]; let e = i; while (row[e] === ch) e++; if (L[ch]) { const [p, t = 2, z = 0] = L[ch]; m.b([c[0] + ((i + e) / 2 - row.length / 2) * u, c[1] + (art.length / 2 - j - .5) * u, c[2] + z], [(e - i) * u, u, t], (x, y, zz, f, a, b) => p(x, y, zz, f, a, b, 2, 2)); } i = e; } });
/** 바닥에 까는 그림 */
const floorArt = (m, y, size, N, fn) => m.img("xz", [0, y, 0], size, N, fn);

// ================================================================ 모델
{ // 솜사탕 토끼: 솜사탕 뭉치, 막대사탕, 포장 사탕
  const puff = (a, b) => m => { const p = curlc(a, b); m.b([0, 0, 0], [10, 8, 9], p); m.b([-4.5, -1, 1], [6, 6, 7], p); m.b([4.4, -.6, -1], [6, 6.6, 7], p); m.b([.6, 4, .4], [6.4, 4, 6], p); m.b([-1, .4, -4.6], [6, 5, 3], p); m.b([1, -.4, 4.8], [6, 5, 3], p); m.b([2.4, 6.4, .6], [3, 2.4, 3], p); };
  def("cotton_pink", puff(PINK, PINK)); def("cotton_blue", puff(BLUE, BLUE));
  def("lollipop", m => { m.b([0, -9, 0], [1.6, 14, 1.6], soft(CREAM)); const sw = (x, y, z, f) => { const Y = y - 5, a = Math.atan2(Y, x) + Math.hypot(x, Y) * .42, q = ((a / TAU * 3) % 1 + 1) % 1; return f === "north" || f === "south" ? mat(q < .5 ? PINK : CREAM, { n: .6 })(x, y, z, f, 3, 3, 9, 9) : PINK[f === "up" ? 3 : 1]; };
    for (const [w, h] of [[14, 6], [12, 10], [10, 12], [6, 14]]) m.b([0, 5, 0], [w, h, 3 + h * .02], sw); m.b([0, -2.6, -1.4], [2.2, 2.2, 1.6], soft(MINT)); m.p([2.6, -2.4, -1.4], [3.4, 3.4, 1.2], soft(MINT)); m.p([1.6, -5.4, -1.3], [1.6, 3.6, .8], soft(MINT)); }, 2);
  def("candy", m => { const c = (x, y, z, f, i, j, w, h) => mat(sin((x + y) * 1.5) > 0 ? MINT : CREAM, { n: .5 })(x, y, z, f, i, j, w, h); m.b([0, 0, 0], [6, 6, 6], c); m.b([0, 0, 0], [7, 4.4, 4.4], c); m.p([4.3, 0, 0], [2, 2.4, 2.4], soft(MINT)); m.p([6, 0, 0], [2, 5, 4], soft(MINT)); m.p([7.4, 0, 0], [1.2, 6.6, 5.4], soft(CREAM)); }, 2);
}
{ // 수박 양: 수박 조각, 덩굴, 꼬마 수박, 과즙 방울, 씨
  def("melon_slice", m => { const fl = (x, y, z, f, i, j, w, h) => abs(x + 1.2) % 5 < 1 && abs(y - 1) % 5 < 1.6 && (f === "north" || f === "south") ? SEED[1] : mat(RED, { n: .8 })(x, y, z, f, i, j, w, h); [[16, -3], [14, -1], [11, 1], [8, 3], [5, 5], [2.4, 6.8]].forEach(([w, y], k) => m.b([0, y, 0], [w, k === 5 ? 1.6 : 2, 4 - k * .2], fl)); m.b([0, -4.6, 0], [17.4, 1.4, 4.4], soft(CREAM)); m.b([0, -6.2, 0], [17, 2, 4.6], soft(RIND)); m.p([8.4, -5, 0], [1.6, 2.4, 4.5], soft(RIND)); m.b([0, -7.4, 0], [13, 1, 4.2], soft(RIND)); }, 2);
  const rind = (x, y, z, f, i, j, w, h) => mat(sin(Math.atan2(z, x) * 5 + sin(y * 1.2) * .7) > .2 ? RIND : RLT, { n: .8 })(x, y, z, f, i, j, w, h);
  def("baby_melon", m => { for (const s of [[10, 7, 7], [7, 10, 7], [7, 7, 10], [9, 8.6, 5], [5, 8.6, 9], [9, 5, 9]]) m.b([0, 0, 0], s, rind); m.b([0, 5.8, 0], [1.4, 2.4, 1.4], soft(LEAF)); m.b([1.6, 6.6, 0], [2.6, 1, 1], soft(LEAF)); m.b([-2.6, 5.6, 1], [4.4, .8, 3.4], soft(LEAF), ["z", 22.5]); });
  def("vine", m => { for (let k = 0; k < 8; k++) m.b([sin(k / 8 * TAU) * 3, .7, -7 + k * 2], [2 + abs(cos(k / 8 * TAU)) * 1.6, 1.4, 2.3], soft(LEAF)); const lf = mat(LEAF, { feather: "x" }); for (const [x, z, s] of [[7, -4, 1], [-7, 3.4, -1]]) { m.b([x, 1.5, z], [6, .9, 5], lf, ["z", 22.5 * s]); m.b([x, 1.9, z], [4, .9, 7.4], lf, ["z", 22.5 * s]); m.b([x - s * 3.4, 1, z], [2.4, 1, 1], soft(LEAF)); } m.b([-3.6, 1.8, -5], [1, 2.6, 1], soft(RLT)); m.b([-4.6, 2.8, -5], [2, 1, 1], soft(RLT)); m.b([5, 1.6, 5.4], [3.4, 1, 1], soft(STAR)); m.b([5, 1.6, 5.4], [1, 1, 3.4], soft(STAR)); });
  def("juice", m => { m.b([0, 0, 0], [3.4, 3.4, 3.4], soft(RED)); m.b([0, 2.4, 0], [1.8, 1.6, 1.8], soft(RED)); }, 2);
  def("seed", m => { m.b([0, 0, 0], [2, 3, 1.2], soft(SEED)); m.b([0, -.4, 0], [2.8, 1.6, 1.2], soft(SEED)); }, 2);
}
{ // 발레리나 홍학: 물결 무대, 새틴 리본, 깃털, 장미
  const ring = (r, w, a) => (x, y) => { const d = Math.hypot(x, y), e = abs(d - r) / w; return e < 1 ? [e < .35 ? "#ffffff" : e < .7 ? WATER[2] : FLAM[3], a * (1 - e * .45)] : null; };
  def("ripple", m => { const A = ring(.9, .1, 235), B = ring(.6, .07, 190), C = ring(.32, .06, 150); floorArt(m, 0, [40, 40], 40, (x, y) => A(x, y) ?? B(x, y) ?? C(x, y)); });
  def("ribbon", m => { m.b([0, 0, 0], [.8, 3.6, 5], (x, y, z, f, i, j, w, h) => j === 0 || j === h - 1 ? SATIN[4] : SATIN[1 + floor((hash(i, 2, 1) * 1.4 + (j < h / 2 ? 1 : 0)))]); });
  def("feather", m => vox(m, ["...4...", "..343..", ".33433.", ".32433.", ".32423.", "..2423.", "..2422.", "..142..", "...4...", "...4..."], { 1: [soft(FLAM), 1], 2: [mat(FLAM, { feather: "y" }), 1.2], 3: [mat(["#ea6f98", "#ff93b4", "#ffbccf", "#ffe6ee", "#ffffff"], { feather: "y" }), 1.2], 4: [soft(CREAM), 1.8] }, 1.5), 1.4);
  def("rose", m => { m.b([0, -5.4, 0], [1.4, 9, 1.4], soft(LEAF)); m.b([2.4, -5, 0], [4, 1, 2.4], soft(LEAF), ["z", 22.5]); m.b([-2.2, -7, 0], [3.6, 1, 2.2], soft(LEAF), ["z", -22.5]); m.b([0, -.4, 0], [4, 1.6, 4], soft(LEAF)); m.b([0, 2.8, 0], [6.4, 5, 6.4], soft(ROSE)); m.b([0, 2.6, 0], [7.6, 3.4, 4.6], soft(ROSE)); m.b([0, 2.6, 0], [4.6, 3.4, 7.6], soft(ROSE)); m.b([0, 5.4, 0], [4, 1.2, 4], (x, y, z, f, i, j) => ROSE[(i + j) % 3 + 1]); m.b([.4, 6.2, .4], [1.8, 1, 1.8], soft(ROSE)); }, 2);
}
{ // 눈썰매 물범: 눈길 자국, 눈보라, 꼬마 눈사람
  def("sled_track", m => { const s = soft(SNOW); m.b([0, .5, 0], [7.4, 1, 16.4], s); m.p([8, .8, 0], [4, 1.6, 16.4], s); for (let k = 0; k < 4; k++) m.p([10.4 + hash(k, 1, 2) * 1.6, .7, -6 + k * 4], [3, 1.4 + hash(k, 3, 1) * 1.6, 3], s); m.p([4.9, .2, 0], [2.6, .4, 16.4], flat("#8fb0d8", "#9cbce0", "#84a6d0")); });
  def("snow_puff", m => { const s = soft(SNOW); m.b([0, 0, 0], [7, 6, 7], s); m.b([-3, -.6, 1], [4, 4, 4.6], s); m.b([3, .4, -1], [4.4, 4, 4], s); m.b([0, 3, 0], [4, 2.4, 4], s); });
  def("snowman", m => { const s = soft(SNOW), c = soft(COAL), r = mat(SCARF, { stripe: SNOW }); m.b([0, 5, 0], [12, 8, 12], s); m.b([0, 5, 0], [9.6, 10, 9.6], s); m.b([0, 13.6, 0], [9, 8, 9], s); m.b([0, 13.8, 0], [10, 5.6, 7.4], s); m.b([0, 10, 0], [10, 2.2, 10], r); m.b([2.6, 7.4, -5.6], [2.4, 5, 1.2], r); m.p([2.2, 15, -4.6], [1.6, 2, .8], c); m.b([0, 13.4, -6], [1.4, 1.4, 3], soft(CARROT)); m.b([0, 6.6, -6.2], [1.4, 1.4, .8], c); m.b([0, 3.6, -6.2], [1.4, 1.4, .8], c);
    m.p([5.6, 14.2, 0], [2, 4.4, 4.4], soft(SCARF)); m.b([0, 18.4, 0], [10.6, 1.2, 1.6], soft(GOLD)); m.p([5, 16.8, 0], [1.2, 2.4, 1.6], soft(GOLD)); m.p([8, 8, 0], [5, 1.2, 1.2], soft(TIE), ["z", 22.5]); });
  def("mitten", m => { const r = soft(SCARF); m.b([0, 1, 0], [5, 6, 2.6], r); m.b([0, 4.4, 0], [3.6, 1.4, 2.4], r); m.b([3.2, 0, 0], [2, 3.4, 2.4], r, ["z", -22.5]); m.b([0, -3, 0], [5.8, 2.4, 3.4], soft(SNOW)); }, 2);
}
{ // 기관차: 철길, 증기, 불꽃, 신호등
  def("rail", m => { const g = soft(GRAV), t = mat(TIE, { feather: "x" }), r = soft(IRON); m.b([0, .4, 0], [30, .8, 16.2], (x, y, z, f, i, j) => hash(i, j, 4) > .84 && f === "up" ? null : g(x, y, z, f, 3, 3, 9, 9)); for (const z of [-4, 4]) m.b([0, 1.4, z], [32, 1.8, 4], t); m.p([9, 3.4, 0], [2.4, 2.2, 16.2], r); m.p([9, 2.4, 0], [4, .8, 16.2], r); for (const z of [-4, 4]) { m.p([11.6, 2.5, z], [1.4, .8, 1.4], soft(GOLD)); m.p([6.4, 2.5, z], [1.4, .8, 1.4], soft(GOLD)); } });
  const cloud = r => m => { const p = soft(r); m.b([0, 0, 0], [12, 10, 12], p); m.b([-5, -1.6, 2], [7, 7, 7], p); m.b([5, 1, -2], [7, 7, 8], p); m.b([1, 5.4, 1], [8, 4, 7], p); m.b([-1, -.6, -6], [7, 6, 3], p); };
  def("steam", cloud(SMOKE)); def("soot", cloud(SOOT));
  def("spark", m => { m.b([0, 0, 0], [2.4, 2.4, 2.4], flat("#ffffff", "#fff0a0", "#ffd050")); m.b([0, 0, 2.6], [1.6, 1.6, 3], flat("#ffc040", "#ff9a28")); m.b([0, 0, 5], [.9, .9, 2.4], flat("#ff7a20", "#e0501c")); }, 2);
  def("signal", m => { const c = soft(COAL); m.b([0, 1, 0], [6, 2, 6], soft(GRAV)); m.b([0, 11, 0], [2, 20, 2], (x, y, z, f, i, j, w, h) => (y / 4 | 0) % 2 ? mat(SCARF, { n: .6 })(x, y, z, f, i, j, w, h) : mat(SMOKE, { n: .6 })(x, y, z, f, i, j, w, h)); m.b([0, 21, -.2], [9, 6, 3.4], c); m.b([0, 24.4, -1], [10.4, 1, 5], c); m.p([2.2, 21, -2.2], [3, 3, 1], (x, y, z, f, i, j) => x > 0 ? flat("#ff5a4a", "#ff8a70")(x, y, z, f, i, j) : flat("#6a2a28", "#7c3230")(x, y, z, f, i, j)); m.b([0, 16.6, -1.4], [11, 2, .8], soft(GOLD), ["z", 45]); m.b([0, 16.6, -1.6], [11, 2, .8], soft(GOLD), ["z", -45]); });
}
{ // 벚꽃 선녀: 꽃잎, 꽃송이, 어린 벚나무, 꽃잎 길
  def("petal", m => vox(m, ["1.1", "222", "222", ".3."], { 1: [soft(SAK), 1], 2: [mat(SAK.slice(1).concat("#ffffff"), {}), 1.2], 3: [flat("#f06a98", "#e85a8c"), 1] }, 1.5), 2);
  def("sakura", m => { const s = soft(SAK); m.b([0, 0, 0], [3, 2, 3], soft(STAR)); for (let k = 0; k < 5; k++) { const a = k / 5 * TAU, x = sin(a) * 4, z = -cos(a) * 4; m.b([x, 0, z], [4.2, 1.2, 4.2], s); m.b([x * 1.45, .5, z * 1.45], [2.6, 1, 2.6], flat("#ffe4ee", "#fff2f7", "#ffd4e2")); } }, 2);
  def("cherry_tree", m => { const b = mat(BARK, { feather: "y" }), s = curlc(SAK, ["#c8587f", "#e57fa5", "#ffa2c1", "#ffc6d9", "#ffeaf2"]); m.b([0, 5, 0], [3, 10, 3], b); m.b([0, .8, 0], [5, 1.6, 5], b); m.b([3.4, 9.6, 0], [6, 1.8, 1.8], b, ["z", 45]); m.b([-3, 8.6, .6], [5, 1.6, 1.6], b, ["z", -45]); m.b([0, 14.8, 0], [12, 7, 10], s); m.b([0, 15.4, 0], [9, 9, 12], s); m.b([5.6, 13, 3], [8, 6, 8], s); m.b([-6, 13.4, -2], [8, 6.6, 8], s); m.b([-.6, 20, .4], [9, 4, 8], s); m.b([7.6, 15.6, -3.6], [5, 5, 6], s); m.b([-7.6, 11, 4], [6, 5, 6], s); m.b([3, 10.4, -6], [6, 4, 5], s); m.b([2, 22.4, -1], [4, 2, 4], s); });
  def("petal_path", m => floorArt(m, 0, [26, 18], 20, (x, y, i, j) => { const h = hash(floor(i / 1.01), j, 7), d = abs(x); return h > .42 + d * .5 ? [SAK[1 + floor(hash(i, j, 3) * 4)], 255] : null; }));
}
{ // 별지기 드래곤: 은하수 융단, 별, 초승달, 유성, 별자리 선
  def("milkyway", m => floorArt(m, 0, [30, 16.2], 30, (x, y, i, j) => { const e = abs(x), al = 235 * clamp((1 - e) * 2.6), h = hash(i, j, 5); if (h > .955) return ["#ffffff", 255]; if (h > .92) return [STAR[2], 255]; const g = sin(j / 16 * TAU) * .16, c = Math.exp(-(((x - g) / .3) ** 2)); return [mix(mix(NIGHT[1], NIGHT[3], hash(i, j, 8) * .7), "#c88af0", c * (.35 + .45 * hash(i, j, 2))), al]; }));
  def("star", m => vox(m, ["....3....", "...232...", "...222...", "333222333", ".2222222.", "..22222..", "..22222..", ".222.222.", ".33...33."], { 2: [soft(STAR), 3.4], 3: [flat("#ffffff", "#fff2b0"), 2.4] }, 1.5), 2);
  def("little_star", m => { const g = flat("#ffffff", "#fff6c8", "#ffe070"); m.b([0, 0, 0], [2.6, 2.6, 2.6], g); for (const s of [[7, 1.2, 1.2], [1.2, 7, 1.2], [1.2, 1.2, 7]]) m.b([0, 0, 0], s, g); }, 2);
  def("crescent", m => { vox(m, ["...3333..", ".332233..", ".3223....", "3223.....", "323......", "323......", "3223.....", ".3223....", ".332233..", "...3333.."], { 3: [soft(STAR), 3.4], 2: [soft(GOLD), 2.6] }, 1.6); m.b([3.4, 3.4, 0], [.6, 5, .6], soft(GOLD)); for (const s of [[5, 1.8, 1.8], [1.8, 5, 1.8], [3, 3, 2.4]]) m.b([3.4, -.6, 0], s, flat("#ffffff", "#fff2b0")); }, 2);
  def("link", m => m.b([0, 0, 0], [.9, .9, 16], flat("#c8b4ff", "#e4dcff", "#a890f8")));
  def("meteor", m => { m.b([0, 0, -8], [4, 4, 4], flat("#ffffff", "#fff6c8")); m.b([0, 0, -8], [6, 2, 2], flat("#ffe070", "#fff2b0")); m.b([0, 0, -8], [2, 6, 2], flat("#ffe070", "#fff2b0")); [[3.4, -4, "#ffe88a"], [2.8, 0, "#ffc890"], [2.1, 4, "#e09af0"], [1.4, 8, "#9a7cf0"], [.8, 12, "#6c5cc8"]].forEach(([s, z, c]) => m.b([0, 0, z], [s, s, 4.1], flat(c, mix(c, "#ffffff", .25)))); }, 2);
}
{ // 눈꽃 사슴: 얼음 결정, 육각 눈꽃, 오로라 장막, 서리 자국
  def("ice_cluster", m => { const p = mat(ICE, { feather: "y" }), v = mat(IVIO, { feather: "y" }); m.b([0, 6, 0], [4.6, 12, 4.6], p); m.b([0, 13.4, 0], [3, 3, 3], p); m.b([0, 15.6, 0], [1.4, 1.8, 1.4], flat("#ffffff")); for (const [x, z, h, a, ax] of [[4, 0, 9, -22.5, "z"], [-4, 1, 10, 22.5, "z"], [0, 4, 8, 22.5, "x"], [1, -4, 7, -22.5, "x"]]) { m.b([x, h / 2, z], [3.2, h, 3.2], v, [ax, a, [x, 0, z]]); m.b([x, h + .8, z], [1.7, 1.8, 1.7], flat("#ffffff", "#e8f8ff"), [ax, a, [x, 0, z]]); } });
  def("snowflake", m => { const a = soft(ICE), w = flat("#ffffff", "#e8f8ff"); m.b([0, 0, 0], [5, 5, 2.4], w); for (const r of [undefined, ["z", 45], ["z", -45]]) { const c = r && ["z", r[1], [0, 0, 0]]; m.b([0, 0, 0], r ? [1.8, 19, 1.8] : [1.8, 19, 1.8], a, c); if (!r) m.b([0, 0, 0], [19, 1.8, 1.8], a); for (const s of [1, -1]) { m.b([0, 6 * s, 0], [6, 1.5, 1.5], w, c); m.b([0, 8.8 * s, 0], [3, 1.4, 1.5], a, c); if (!r) { m.b([6 * s, 0, 0], [1.5, 6, 1.5], w); m.b([8.8 * s, 0, 0], [1.4, 3, 1.5], a); } } } }, 2);
  def("aurora", m => m.img("yz", [0, 9, 0], [8.4, 26], 9, (u, v, i, j) => { const t = (v + 1) / 2, a = 225 * clamp(t * 7) * (1 - t) ** 1.1 * (.75 + .25 * hash(i, 4, 4)); return [t < .12 ? "#e8fff8" : t < .5 ? mix("#7cf0d8", "#6cc0ff", (t - .12) / .38) : mix("#6cc0ff", "#b48cff", (t - .5) * 2), a]; }));
  def("frost", m => floorArt(m, 0, [22, 22], 22, (x, y, i, j) => { const d = Math.hypot(x, y), a = Math.atan2(y, x), arm = abs(sin(a * 3)), k = arm * d; if (d < .95 && (k < .1 || k < .28 && abs(d * 5 % 1 - .5) < .2 && d > .25)) return ["#f4fcff", 245]; return d < .8 - .15 * hash(i, j, 2) ? ["#a8dcf4", 120] : null; }));
}

// ================================================================ 흩어지는 법. at(나이(초), 진행 0~1, 번호) -> { p: [x, y, z] 블록 (앞 = -z), r: [x, y, z] 도, s: 크기 }
const pop = (u, a = .16, b = .75) => u < a ? 1.15 * sin(u / a * Math.PI * .58) : u > b ? max(0, 1 - ((u - b) / (1 - b)) ** 2) : 1, H = (k, q) => hash(k * 7 + 3, q * 13 + 1, 5), side = k => k % 2 ? 1 : -1, G = 9;
const toss = (t, v0, y0 = .3, floorY = .2) => { let y = y0 + v0 * t - G * t * t / 2, v = v0; if (y < floorY) { const th = (v0 + Math.sqrt(v0 * v0 + 2 * G * (y0 - floorY))) / G, q = t - th; v = v0 * .4; y = max(floorY, floorY + v * q - G * q * q / 2); } return y; };
export const TRAILS = {
  redpanda: { name: "솜사탕 토끼", zoom: 5, loops: 2, v: 5, y: .1, parts: [
    { m: k => k % 2 ? "cotton_pink" : "cotton_blue", gap: .62, life: 1.5, at: (t, u, k) => ({ p: [side(k) * (.22 + .2 * H(k, 1)), .22 + t * .16, .35], r: [0, H(k, 2) * 360, 0], s: pop(u, .2, .5) * (.45 + .3 * H(k, 3)) }) },
    { m: "lollipop", gap: 1.7, life: 1.5, at: (t, u, k) => ({ p: [side(k) * .85, .6 * min(1, u * 7) - .12 - (u > .8 ? (u - .8) * 4 : 0), .5], r: [0, 60 + side(k) * 16, sin(t * 9) * 12 * (1 - u)], s: pop(u, .15, .85) * .75 }) },
    { m: "candy", gap: .95, life: 1.1, at: (t, u, k) => ({ p: [side(k + 1) * (.25 + t * (.5 + H(k, 4) * .6)), toss(t, 3.8, .5), .3 + t * .4], r: [t * 300, H(k, 5) * 360, t * 420], s: pop(u, .1, .8) * .55 }) }] },
  thundersheep: { name: "수박 양", up: .23, zoom: 4.6, loops: 4, v: 5, y: 0, parts: [
    { m: "vine", gap: 1, life: 2, at: (t, u, k) => ({ p: [0, .02, .7], r: [0, 0, 0], s: pop(u, .14, .8) }) },
    { m: "baby_melon", gap: 1.5, life: 1.8, at: (t, u, k) => ({ p: [side(k) * .75, .3 * pop(u, .25, .8), .8], r: [0, H(k, 1) * 360, sin(t * 8) * 8 * (1 - u)], s: pop(u, .28, .8) * (.8 + .3 * H(k, 2)) }) },
    { m: "melon_slice", gap: 1.1, life: 1.2, at: (t, u, k) => ({ p: [side(k) * (.35 + t * .9), toss(t, 4.4, .5, .3), .5 + t * .5], r: [0, 80 + H(k, 3) * 50, side(k) * t * 330], s: pop(u, .1, .8) * .72 }) },
    { m: "juice", gap: .22, life: .6, at: (t, u, k) => ({ p: [(H(k, 1) - .5) * (.9 + t * 3), toss(t, 2 + H(k, 2) * 2.4, .15, .08), .7 + t * 1.2], r: [0, H(k, 4) * 360, 0], s: pop(u, .1, .5) * (.5 + .5 * H(k, 3)) }) },
    { m: "seed", gap: .36, life: .9, at: (t, u, k) => ({ p: [(H(k, 5) - .5) * (.8 + t * 3.4), toss(t, 3 + H(k, 6) * 2, .7, .07), .6 + t], r: [t * 500, H(k, 7) * 360, 0], s: pop(u, .1, .8) * .7 }) }] },
  ostrich: { name: "발레리나 홍학", up: .24, zoom: 4, loops: 5, v: 5, y: 0, parts: [
    { m: "ripple", gap: .8, life: 1.3, at: (t, u, k) => ({ p: [side(k) * .22, .04 + u * .01 + (k % 5) * .004, .1], r: [0, 0, 0], s: (.15 + 1.1 * Math.sqrt(u)) * (u > .8 ? 1 - (u - .8) * 4.6 : 1) }) },
    ...[-1, 1].map(q => ({ m: "ribbon", gap: .17, life: 1.15, at: (t, u, k, d) => { const a = d * 2.1 + (q > 0 ? 3.14 : 0), r = .5 + .25 * u, da = 2.1 * r; return { p: [cos(a) * r, 1.45 + sin(a) * r * .8 - u * .25, .75], r: [Math.atan2(-cos(a) * da * .8, 1) * -57, Math.atan2(-sin(a) * da, 1) * -57, 0], s: u > .55 ? 1 - (u - .55) * 2.2 : 1, long: 1.2 }; } })),
    { m: "feather", gap: .55, life: 1.7, at: (t, u, k) => ({ p: [(H(k, 1) - .5) * 2 + sin(t * 4 + k) * .25, 1.7 + H(k, 2) * .6 - t * .85, .8 + t * .1], r: [30 + sin(t * 4 + k) * 25, H(k, 3) * 360 + t * 60, 60 + cos(t * 4 + k) * 25], s: pop(u, .1, .8) * .8 }) },
    { m: "rose", gap: 1.9, life: 1.5, at: (t, u, k) => ({ p: [side(k) * (1.1 - .25 * min(1, t * 2)), max(.16, 1.5 - t * t * 7), .8], r: [78, side(k) * 60 + 30, min(1, t * 2) * 200], s: pop(u, .08, .85) }) }] },
  penguin: { name: "눈썰매 물범", zoom: 5.6, loops: 3, v: 4.6, y: 0, parts: [
    { m: "sled_track", gap: .7, life: 2, at: (t, u) => ({ p: [0, 0, .5], r: [0, 0, 0], s: .7, long: 1, wide: u > .7 ? 1 - (u - .7) * 3.3 : 1 }) },
    { m: "snow_puff", gap: .16, life: .75, at: (t, u, k) => ({ p: [side(k) * (.25 + t * (.8 + H(k, 1) * 1.2)), toss(t, 1.4 + H(k, 2) * 2.4, .1, .05), .3 + t * (.6 + H(k, 5))], r: [t * 200, H(k, 3) * 360, 0], s: pop(u, .12, .4) * (.3 + .5 * H(k, 4)) }) },
    { m: "snowman", gap: 1.9, life: 1.7, at: (t, u, k) => ({ p: [side(k) * 1, 0, .4], r: [0, 160 + side(k) * 25, sin(t * 11) * 9 * (1 - u)], s: pop(u, .16, .84) * .62 }) },
    { m: "mitten", gap: 1.35, life: 1.2, at: (t, u, k) => ({ p: [side(k + 1) * (.2 + t * .7), toss(t, 4.2, .4, .15), .4 + t * .5], r: [t * 200, 90, t * 330], s: pop(u, .1, .8) * .7 }) }] },
  rhino: { name: "증기 기관차", up: .31, zoom: 3.5, loops: 3, v: 5, y: .02, parts: [
    { m: "rail", gap: 1, life: 1.9, at: (t, u) => ({ p: [0, max(0, .5 - t * 5) - (u > .8 ? (u - .8) * 1.6 : 0), .2], r: [0, 0, 0], s: min(1, u * 9) * (u > .85 ? 1 - (u - .85) * 5 : 1) }) },
    { m: k => k % 3 === 2 ? "soot" : "steam", gap: .5, life: 1.5, at: (t, u, k) => ({ p: [(H(k, 1) - .5) * .5 * (1 + u), 2.7 + t * 1.1, -.75 + t * .5], r: [H(k, 2) * 40, H(k, 3) * 360 + t * 40, 0], s: (.5 + u * .95) * (u > .55 ? 1 - (u - .55) * 2.2 : 1) }) },
    { m: "spark", gap: .2, life: .5, at: (t, u, k) => ({ p: [side(k) * (.6 + t * (1 + H(k, 1) * 1.4)), toss(t, 1.4 + H(k, 2) * 2.2, .25, .05), .4 + t * 2.4], r: [-30 + t * 160, side(k) * -28, 0], s: pop(u, .1, .5) * .95 }) },
    { m: "signal", gap: 3.2, life: 1.6, at: (t, u, k) => ({ p: [side(k) * 1.6, (min(1, u * 7) - 1) * 1.3 - (u > .85 ? (u - .85) * 9 : 0), .8], r: [0, 115 - 90 + 90, sin(t * 10) * 6 * (1 - u)], s: 1.05 * pop(u, .1, .92) }) }] },
  fairy: { name: "벚꽃 선녀", zoom: 5.6, loops: 5, v: 4.8, y: .5, size: 1, parts: [
    { m: "petal_path", gap: .8, life: 2, at: (t, u, k) => ({ p: [0, .03 + (k % 3) * .004, .6], r: [0, k % 2 * 180, 0], s: pop(u, .15, .75) * .8 }) },
    { m: "cherry_tree", gap: 2.1, life: 1.75, at: (t, u, k) => ({ p: [side(k) * 1.05, 0, .5], r: [0, H(k, 1) * 360, sin(t * 7) * 5 * (1 - u)], s: pop(u, .22, .85) * .78 }) },
    { m: "sakura", gap: .7, life: 1.5, at: (t, u, k) => ({ p: [side(k) * (.35 + .25 * H(k, 2)), .1, .4], r: [H(k, 3) * 24 - 12, H(k, 4) * 360 + t * 20, 0], s: pop(u, .2, .75) * .6 }) },
    { m: "petal", gap: .12, life: 1.3, at: (t, u, k, d) => { const a = d * 2.4 + t * 2.2, r = .35 + .5 * u + .25 * H(k, 1); return { p: [cos(a) * r, .85 + sin(a) * r * .75 - u * .3, .5], r: [t * 220 + k * 40, k * 70, t * 160], s: pop(u, .12, .7) * (.55 + .35 * H(k, 2)) }; } }] },
  tortoise: { name: "별지기 드래곤", up: .27, zoom: 4.2, loops: 3, v: 4.8, y: .15, parts: [
    { m: "milkyway", gap: 1, life: 2.1, at: (t, u) => ({ p: [0, .03, .2], r: [0, 0, 0], s: 1, wide: min(1, u * 8) * (u > .75 ? 1 - (u - .75) * 4 : 1) }) },
    { m: "star", gap: .9, life: 1.6, at: (t, u, k) => ({ p: [side(k) * (.5 + .4 * H(k, 1)), .55 + sin(u * 3.1) * .8, .8], r: [0, 60 + t * 200, sin(t * 5) * 14], s: pop(u, .16, .75) * (.55 + .3 * H(k, 2)) }) },
    { m: "crescent", gap: 2.9, life: 1.7, at: (t, u, k) => ({ p: [side(k) * 1.25, .4 + min(1, u * 4) * .9, .8], r: [0, 115 - 180, sin(t * 4) * 12], s: pop(u, .15, .85) * .95 }) },
    { m: "little_star", gap: .24, life: 1.2, at: (t, u, k) => ({ p: [(H(k, 1) - .5) * 2.4, .15 + H(k, 2) * 1.7, .6], r: [0, t * 90, 45 * (k % 2)], s: abs(sin(t * 7 + k)) * (1 - u) * .9 }) },
    { m: "meteor", gap: 1.6, life: .9, at: (t, u, k) => ({ p: [side(k) * 1.5 - side(k) * u * .3, 2.5 - u * 2.1, 2.2 - u * 1.3], r: [-32, side(k) * -8, 0], s: pop(u, .15, .7) * .75 }) }] },
  deer: { name: "눈꽃 사슴", up: .27, zoom: 3.9, loops: 2, v: 5, y: 0, parts: [
    { m: "frost", gap: .7, life: 1.8, at: (t, u, k) => ({ p: [side(k) * .28, .03 + (k % 3) * .004, .3], r: [0, H(k, 1) * 60, 0], s: pop(u, .12, .75) * .8 }) },
    { m: "ice_cluster", gap: .95, life: 1.7, at: (t, u, k) => ({ p: [side(k) * (.65 + .3 * H(k, 1)), 0, .5], r: [0, H(k, 2) * 360, side(k) * -14], s: pop(u, .14, .82) * (.6 + .5 * H(k, 3)) }) },
    { m: "snowflake", gap: .8, life: 1.7, at: (t, u, k) => ({ p: [(H(k, 1) - .5) * 2.4, .7 + H(k, 2) * 1.5 + t * .25, .9], r: [15, 90 + sin(t * 2 + k) * 50, t * 110], s: pop(u, .15, .7) * (.4 + .4 * H(k, 3)) }) },
    ...[-1, 1].map(q => ({ m: "aurora", gap: .5, life: 1.5, at: (t, u, k, d) => ({ p: [q * .75 + sin(d * 1.25 + q) * .3, .05 + .2 * sin(d * 1.25) + .2, .6], r: [0, cos(d * 1.25 + q) * .375 * 57, 0], s: 1, tall: min(1, u * 5) * (1 - u * u), long: 1.06 }) }))] },
};

// ================================================================ 그리기
if (process.argv[2] === "--apply") { bake(); process.exit(0); }
if (process.argv[2] === "--samples") { const L = []; for (const id in TRAILS) TRAILS[id].parts.forEach((e, n) => { for (let q = 0; q < 60; q++) { const k = q * 7 % 41, u = (q % 20 + .5) / 20, d = k * e.gap, o = e.at(u * e.life, u, k, d); L.push([id, n, typeof e.m === "function" ? e.m(k) : e.m, e.gap, e.life, k, u, d, ...o.p, ...o.r, o.s, o.wide ?? 1, o.tall ?? 1, o.long ?? 1].join(" ")); } }); fs.writeFileSync(process.argv[3], L.join("\n")); process.exit(0); }
const args = process.argv.slice(2), W = 640, HH = 350, YAW = 118, PITCH = 20;
const grass = (() => { const n = 64, px = Buffer.alloc(n * n * 4), C = ["#5c8a3c", "#669644", "#70a24c", "#7aae54", "#629040"]; for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) { const c = C[floor(hash(x, y, 9) * 5)]; px.set([1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16) - ((x >> 4) + (y >> 4) & 1 ? 6 : 0)).concat(255), (y * n + x) * 4); } return { w: n, h: n, px }; })();
for (const id of args.length ? args : Object.keys(TRAILS)) {
  const D = TRAILS[id], pet = load("skin_" + id), len = pet.anims.ride.length, total = len * D.loops, frames = Math.round(total * 20), dist = D.v * total / 1; // 한 바퀴 동안 간 거리
  const per = Math.max(4, Math.round(dist / 4) * 4), V = per / total, z = D.zoom * 1.22, size = (D.size ?? SIZE[id] ?? 1);
  const film = [], view = cam(YAW, PITCH);
  for (let f = 0; f < frames; f++) {
    const t = f / frames * total, q = [], went = V * t;
    q.push(...petQuads(pet, "ride", t % len, chainM(T(0, D.y * 16, 0), Sc(size))));
    for (const e of D.parts) { const n = Math.max(1, Math.round(per / e.gap)), gap = per / n;
      for (let k = Math.floor(went / gap); k >= (went - V * e.life) / gap - 1; k--) { const age = (went - k * gap) / V; if (age < 0 || age > e.life) continue; const kk = ((k % n) + n) % n, o = e.at(age, age / e.life, kk, per % (TAU / 2.1) ? kk * gap * snap(per) : kk * gap); if (o.s <= .02) continue;
        const M = P[typeof e.m === "function" ? e.m(kk) : e.m], [x, y, zz] = o.p; q.push(...quads(M.els, M.tex, chainM(T(x * 16, y * 16, zz * 16 + V * age * 16), Ry(o.r[1]), Rx(o.r[0]), Rz(o.r[2]), Sc(o.s * (o.wide ?? 1), o.s * (o.tall ?? 1), o.s * (o.long ?? 1)), T(-8, -8, -8)))); } }
    const s0 = (went % 4) * 16; for (let gx = -3; gx < 3; gx++) for (let gz = -4; gz < 6; gz++) q.push({ p: [[gx * 64, 0, gz * 64 + s0], [gx * 64 + 64, 0, gz * 64 + s0], [gx * 64 + 64, 0, gz * 64 + 64 + s0], [gx * 64, 0, gz * 64 + 64 + s0]], uv: [0, 0, 16, 16], tex: grass, n: [0, 1, 0], glow: false });
    film.push(render(q, { view, w: W, h: HH, scale: z * .92, center: [W / z * .3, HH / z * (D.up ?? .2)], bg: [150, 196, 232], noCull: false }));
  }
  gif(path.join(OUT, id + ".gif"), film, 5);
  const pick = [0, 1, 2, 3].map(i => film[Math.floor(i * frames / 4)]); sheet(path.join(OUT, id + "_frames.png"), pick, 2);
  const used = [...new Set(D.parts.flatMap(e => typeof e.m === "function" ? [0, 1, 2].map(e.m) : [e.m]))]; sheet(path.join(OUT, id + "_parts.png"), used.map(n => render(quads(P[n].els, P[n].tex, T(-8, -8, -8)), { view: cam(["frost", "ripple", "milkyway", "petal_path"].includes(n) ? 0 : 205, ["frost", "ripple", "milkyway", "petal_path"].includes(n) ? 70 : 18), w: 200, h: 200, bg: [70, 84, 104], noCull: false })), used.length);
  console.log(id, frames + "f", per + "블록", V.toFixed(1) + "b/s", (fs.statSync(path.join(OUT, id + ".gif")).size / 1e6).toFixed(1) + "MB");
}
/** 나선 무늬가 반복 구간에서 딱 이어지게 */
function snap(per) { const w = Math.max(1, Math.round(per * 2.1 / TAU)); return w * TAU / per / 2.1; }

/** 모든 모델을 그림 한 장 + 네모 목록으로 (가운데 0, 앞 -z, 16 = 1블록) */
function bake() {
  const A = path.join(here, "../pipi-facilities/assets/pipifacilities"), L = Object.entries(P).sort((a, b) => b[1].tex.h - a[1].tex.h || b[1].tex.w - a[1].tex.w), TW = 512, at = {}; let x = 0, y = 0, row = 0;
  for (const [n, m] of L) { if (x + m.tex.w > TW) { x = 0; y += row; row = 0; } at[n] = [x, y]; x += m.tex.w; row = max(row, m.tex.h); }
  const TH = [64, 128, 256, 512, 1024, 2048].find(v => v >= y + row), px = Buffer.alloc(TW * TH * 4), models = {}; let kept = 0, all = 0;
  for (const [n, m] of L) { const [ox, oy] = at[n]; for (let j = 0; j < m.tex.h; j++) m.tex.px.copy(px, ((oy + j) * TW + ox) * 4, j * m.tex.w * 4, (j + 1) * m.tex.w * 4);
    let soft = false; for (let i = 3; i < m.tex.px.length; i += 4) if (m.tex.px[i] > 5 && m.tex.px[i] < 250) soft = true;
    const solid = m.els.filter(e => !e.rotation), out = [];
    for (const e of m.els) { const flatAx = [0, 1, 2].findIndex(i => e.from[i] === e.to[i]), faces = Object.entries(e.faces), use = Object.fromEntries(flatAx < 0 ? faces : faces.filter(([f]) => ["up", "south", "west"].includes(f)));
      const g = flatAx < 0 ? (m.els.indexOf(e) % 10) * .035 : 0;   // 같은 자리에 겹친 면이 게임에서 깜빡이지 않게 상자마다 조금씩 키운다
      for (const q of quads([{ ...e, from: e.from.map(v => v - g), to: e.to.map(v => v + g), faces: use }], m.tex, T(0, 0, 0))) { all++; if (solid.some(b => b !== e && q.p.every(p => p.every((v, i) => v > b.from[i] + .01 && v < b.to[i] - .01)))) continue; kept++;
        const [u0, v0, u1, v1] = q.uv, U = u => +((ox + u / 16 * m.tex.w) / TW).toFixed(5), V = v => +((oy + v / 16 * m.tex.h) / TH).toFixed(5), uv = [[u0, v0], [u1, v0], [u1, v1], [u0, v1]];
        out.push(q.p.flatMap((p, i) => [...p.map(v => +(v - 8).toFixed(3)), U(uv[i][0]), V(uv[i][1])])); } }
    models[n] = { soft, quads: out }; }
  for (const d of ["trails", "textures/entity"]) fs.mkdirSync(path.join(A, d), { recursive: true }); fs.writeFileSync(path.join(A, "trails/trails.json"), JSON.stringify(models)); fs.writeFileSync(path.join(A, "textures/entity/trails.png"), writePng(px, TW, TH));
  // 저장한 파일을 다시 읽어 그려 본다
  const back = JSON.parse(fs.readFileSync(path.join(A, "trails/trails.json"), "utf8")), png = readPng(fs.readFileSync(path.join(A, "textures/entity/trails.png")));
  const tex = { w: png.w ?? png.width, h: png.h ?? png.height, px: png.px ?? png.data };
  sheet(path.join(OUT, "baked.png"), Object.keys(TRAILS).flatMap(id => [...new Set(TRAILS[id].parts.flatMap(e => typeof e.m === "function" ? [0, 1, 2].map(e.m) : [e.m]))]).map(n => { const top = ["frost", "ripple", "milkyway", "petal_path"].includes(n); return render(back[n].quads.map(q => { const p = [0, 1, 2, 3].map(i => q.slice(i * 5, i * 5 + 3)); return { p, uv: [q[3] * 16, q[4] * 16, q[13] * 16, q[14] * 16], tex, n: [0, 1, 0], glow: true }; }), { view: cam(top ? 0 : 205, top ? 70 : 18), w: 180, h: 180, bg: [70, 84, 104], noCull: true }); }), 9);
  console.log("모델", L.length, "면", kept + "/" + all, "그림", TW + "x" + TH, Object.entries(models).filter(([, m]) => m.soft).map(([n]) => n).join(","));
}
