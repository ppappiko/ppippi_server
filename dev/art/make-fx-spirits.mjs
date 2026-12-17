// 스킬 이펙트 (2026-12-16): 만월의 추억 달(초승달 -> 반달 -> 보름달 + 달무리), 정령이 깃든 화살 3종(바위 뿔소 · 물 이무기 · 바람 매)과
// 지나간 자리의 이펙트(바위 가시 · 물 고리 · 바람 고리), 검 평타의 앞쪽 검기.
//   node dev/art/make-fx-spirits.mjs  -> pipi-facilities/assets/.../fx_<이름>, 미리보기 dev/art/preview/fx-spirits/
// 규칙: 중심 (8,8,8), 앞 = -z, 좌표 -16..32, 회전은 한 축 ±22.5/±45. shade:false (스스로 빛남), 반투명은 alpha.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { hash, mix } from "./lib-petmodel.mjs";
import { writePng } from "./class-icons/pngio.mjs";
import { quads, render, sheet, cam } from "./lib-render3d.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), A = path.join(here, "../pipi-facilities/assets/pipifacilities"), PV = path.join(here, "preview/fx-spirits");
fs.mkdirSync(PV, { recursive: true });
const D2R = Math.PI / 180, r3 = (v) => Math.round(v * 1000) / 1000, rgb = (s) => [1, 3, 5].map((i) => parseInt(s.slice(i, i + 2), 16)), out = {};

class Fx {
  constructor(name, T = 256, D = 2) { Object.assign(this, { name, T, D, px: Buffer.alloc(T * T * 4), u: 0, v: 0, row: 0, els: [] }); }
  alloc(w, h) { if (this.u + w > this.T) { this.u = 0; this.v += this.row; this.row = 0; } if (this.v + h > this.T) throw new Error(this.name + ": 텍스처가 가득 참"); const a = [this.u, this.v]; this.u += w; this.row = Math.max(this.row, h); return a; }
  /** fn(i, j, w, h) -> "#rrggbb" | [색, 알파] | null */
  paint(w, h, fn) { const [u, v] = this.alloc(w, h); for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const c = fn(i, j, w, h); if (!c) continue; const [k, a] = Array.isArray(c) ? c : [c, 255]; this.px.set([...rgb(k), Math.round(a)], ((v + j) * this.T + u + i) * 4); } return { uv: [u, v, u + w, v + h].map((n) => r3(n * 16 / this.T)), texture: "#0" }; }
  el(from, to, faces, rot) {
    if ([...from, ...to].some((v) => v < -16.001 || v > 32.001)) throw new Error(`${this.name}: 범위 밖 ${from} / ${to}`);
    const e = { from: from.map(r3), to: to.map(r3), shade: false, faces };
    if (rot) { if (![22.5, 45].includes(Math.abs(rot[1]))) throw new Error(this.name + " 각도 " + rot[1]); e.rotation = { axis: rot[0], angle: rot[1], origin: (rot[2] ?? from.map((v, i) => (v + to[i]) / 2)).map(r3) }; }
    this.els.push(e);
  }
  /** 칠한 상자. p(x, y, z, 면, i, j, w, h), a = 투명도 */
  box(from, to, p, rot, a = 255) {
    const s = [0, 1, 2].map((i) => to[i] - from[i]), n = s.map((v) => Math.max(1, Math.round(v * this.D))), f = {}, [X, Y, Z] = from, [x1, y1, z1] = to;
    const at = { south: (u, v) => [X + u * s[0], y1 - v * s[1], z1], north: (u, v) => [x1 - u * s[0], y1 - v * s[1], Z], west: (u, v) => [X, y1 - v * s[1], Z + u * s[2]], east: (u, v) => [x1, y1 - v * s[1], z1 - u * s[2]], up: (u, v) => [X + u * s[0], y1, Z + v * s[2]], down: (u, v) => [X + u * s[0], Y, z1 - v * s[2]] };
    for (const k in at) { const [w, h] = k === "up" || k === "down" ? [n[0], n[2]] : k === "east" || k === "west" ? [n[2], n[1]] : [n[0], n[1]]; f[k] = this.paint(w, h, (i, j) => { const c = p(...at[k]((i + .5) / w, (j + .5) / h), k, i, j, w, h); return a < 255 && c ? [c, a] : c; }); }
    this.el(from, to, f, rot);
  }
  /** 오른쪽(+x) 기준으로 쓰고 왼쪽에 똑같이 */
  pair(from, to, p, rot, a) {
    this.box(from, to, p, rot, a); const o = rot?.[2] ?? from.map((v, i) => (v + to[i]) / 2);
    this.box([16 - to[0], from[1], from[2]], [16 - from[0], to[1], to[2]], (x, y, z, f, i, j, w, h) => p(16 - x, y, z, f === "east" ? "west" : f === "west" ? "east" : f, w - 1 - i, j, w, h), rot && [rot[0], rot[0] === "x" ? rot[1] : -rot[1], [16 - o[0], o[1], o[2]]], a);
  }
  /** 얇은 그림 판. dir: "up"(바닥, 위쪽이 -z) | "south"(앞을 보는 판) */
  plane(dir, fn, N, from = [-16, -16, -16], to = [32, 32, 32], rot) {
    const f = this.paint(N, N, fn);
    if (dir === "up") this.el([from[0], 8, from[2]], [to[0], 8, to[2]], { up: f, down: { ...f, uv: [f.uv[0], f.uv[3], f.uv[2], f.uv[1]] } }, rot);
    else this.el([from[0], from[1], 8], [to[0], to[1], 8], { south: f, north: { ...f, uv: [f.uv[2], f.uv[1], f.uv[0], f.uv[3]] } }, rot);
  }
  /** 꼬리로 갈수록 사라지는 빛줄기: 십자로 겹친 판 2장 */
  tail(z0, z1, r, fn) {
    const W = Math.round((z1 - z0) * 1.5), H = Math.round(r * 3), g = (flip) => (i, j, w, h) => fn((flip ? w - .5 - i : i + .5) / w, Math.abs((j + .5) / h * 2 - 1), i, j);
    for (const a of [-45, 45]) this.el([8 - r, 8, z0], [8 + r, 8, z1], (() => { const p = this.paint(H, W, (i, j, w, h) => fn((j + .5) / h, Math.abs((i + .5) / w * 2 - 1), j, i)); return { up: p, down: { ...p, uv: [p.uv[0], p.uv[3], p.uv[2], p.uv[1]] } }; })(), ["z", a, [8, 8, 8]]);
  }
  save() {
    const t = `pipifacilities:item/fx_${this.name}`;
    fs.writeFileSync(path.join(A, `models/item/fx_${this.name}.json`), JSON.stringify({ textures: { 0: t, particle: t }, elements: this.els })); fs.writeFileSync(path.join(A, `textures/item/fx_${this.name}.png`), writePng(this.px, this.T, this.T));
    out[this.name] = { els: this.els, tex: { w: this.T, h: this.T, px: this.px } }; console.log("fx_" + this.name, this.els.length + "조각");
  }
}
const lit = (f) => f === "up" ? 1 : f === "down" ? -1.1 : f === "north" ? .3 : 0, pick = (r, v) => r[Math.max(0, Math.min(r.length - 1, Math.round(v)))];
/** 5색 재질: 위가 밝고 왼쪽 위 모서리가 반짝 */
const mat = (r, o = {}) => (x, y, z, f, i, j, w, h) => {
  let v = 2 + lit(f) + (hash(Math.floor(x * 2), Math.floor(y * 2), Math.floor(z * 2)) - .5) * (o.n ?? 1.4);
  if (w > 2 && h > 2) { if (j === 0 || i === 0) v += .9; else if (j === h - 1 || i === w - 1) v -= .9; }
  if (o.vein && Math.abs(Math.sin(x * .7 + Math.sin(z * .6) * 1.8 + y * .5)) < .13) return pick(o.vein, 1 + hash(i, j, 5) * 2);
  if (o.top && (f === "up" || (j < 2 + hash(i, 3, w) * 3 && f !== "down"))) return pick(o.top, 2 + (hash(i, j, 9) - .4) * 3);
  if (o.scale) { const a = (i + (Math.floor(j / 3) % 2) * 2) % 4, b = j % 3; v += b === 2 || a === 0 ? -1 : a === 2 && b === 0 ? 1.2 : 0; }
  if (o.feather) { v += (o.feather === "z" ? z * 1.4 : x * 1.2) % 2 < 1 ? .5 : -.5; }
  return pick(r, v);
};
const flat = (...c) => (x, y, z, f, i, j) => c[Math.floor(hash(i, j, 2) * c.length)];

// ================================================================ 달: 1칸 = 2픽셀 구, 바다(어두운 무늬) · 분화구 · 빛줄기
const moonPal = ["#6f7890", "#8c94aa", "#aab0c0", "#c9ccd2", "#e2e1dc", "#f3f0e2", "#fffdf2"];
const dirs = (seedv, n, r0, r1) => Array.from({ length: n }, (_, k) => { const z = hash(k, seedv, 1) * 2 - 1, a = hash(k, seedv, 2) * 6.283, q = Math.sqrt(1 - z * z); return [q * Math.cos(a), q * Math.sin(a), z, r0 + (r1 - r0) * hash(k, seedv, 3) ** 2]; });
// 얼굴(-z, +z 양쪽)에 잘 보이는 큰 바다, 나머지는 흩뿌림
const face = (x, y, s, r) => [x * s, y, -s * Math.sqrt(Math.max(0, 1 - x * x - y * y)), r];
const SEA = [1, -1].flatMap((s) => [face(-.38, .42, s, .42), face(.12, .5, s, .3), face(.42, .22, s, .3), face(-.55, -.02, s, .34), face(.62, -.12, s, .2), face(-.18, -.3, s, .22)]).concat([[1, .1, 0, .34], [-1, -.1, .1, .3]]);
const CRATER = [1, -1].flatMap((s) => [face(.16, -.62, s, .17), face(-.12, .08, s, .12), face(.44, -.4, s, .13), face(-.5, -.5, s, .11), face(.3, .74, s, .1), face(-.7, .3, s, .09), face(.02, -.28, s, .07)]).concat(dirs(7, 34, .05, .13));
const moonAt = (n) => {
  let v = 4.55 + (hash(Math.floor(n[0] * 11), Math.floor(n[1] * 11), Math.floor(n[2] * 11)) - .5) * .9;
  const w = (Math.sin(n[0] * 9 + n[1] * 5) + Math.sin(n[1] * 11 - n[2] * 7)) * .035, dist = (c) => Math.acos(Math.max(-1, Math.min(1, n[0] * c[0] + n[1] * c[1] + n[2] * c[2])));
  const sea = Math.max(...SEA.map((c) => c[3] * .84 - dist(c) - w)); if (sea > 0) v = sea < .05 ? 3 : 1.2 + hash(Math.floor(n[0] * 8), Math.floor(n[1] * 8), Math.floor(n[2] * 8) + 3) * 1.9;
  for (const c of CRATER) { const d = dist(c) / c[3]; if (d < .62) v = Math.min(v, 2.2) - (n[1] - c[1] > 0 ? .9 : -.3); else if (d < 1) v = Math.max(v, 5) + (n[1] - c[1] > 0 ? .8 : 0); }
  const t = CRATER[0], u = CRATER[7]; for (const c of [t, u]) { const d = dist(c); if (d > c[3] && d < .75 && Math.abs(Math.sin(Math.atan2(n[1] - c[1], n[0] - c[0]) * 4.5)) < .16) v += 1; }       // 큰 분화구에서 뻗은 빛줄기
  return v;
};
function moon(name, phase) {   // phase: 빛나는 부분의 비율 (1 = 보름달)
  const m = new Fx(name, 256), N = 24, R = 16, c = R * 2 / N, on = (x, y, z) => x >= 0 && y >= 0 && z >= 0 && x < N && y < N && z < N && Math.hypot(x + .5 - N / 2, y + .5 - N / 2, z + .5 - N / 2) <= N / 2 + .05;
  const edge = 1 - 2 * phase, col = (p) => { const L = Math.hypot(...p), n = p.map((v) => v / L), side = n[0] * (n[2] < 0 ? -1 : 1) - edge * Math.sqrt(Math.max(0, 1 - n[1] * n[1])); let v = moonAt(n); if (phase < 1 && side < 0) return ["#1a2140", "#232c52", "#2e3966"][Math.max(0, Math.min(2, Math.round(v / 2.4)))]; return pick(moonPal, v); };
  for (let ax = 0; ax < 3; ax++) for (const s of [-1, 1]) for (let l = 0; l < N; l++) {            // 보이는 면만 큰 네모로 묶기
    const at = (a, b) => ax === 0 ? [l, a, b] : ax === 1 ? [a, l, b] : [a, b, l], used = new Set(), vis = (a, b) => { const p = at(a, b); if (!on(...p) || used.has(a * 99 + b)) return false; const q = [...p]; q[ax] += s; return !on(...q); };
    for (let b = 0; b < N; b++) for (let a = 0; a < N; a++) {
      if (!vis(a, b)) continue; let w = 1, h = 1; while (a + w < N && vis(a + w, b)) w++; grow: while (b + h < N) { for (let k = 0; k < w; k++) if (!vis(a + k, b + h)) break grow; h++; }
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) used.add((a + x) * 99 + b + y);
      const f = at(a, b).map((v) => 8 - R + v * c), t = at(a + w - 1, b + h - 1).map((v) => 8 - R + (v + 1) * c), fc = [["west", "east"], ["down", "up"], ["north", "south"]][ax][s > 0 ? 1 : 0], sz = t.map((v, i) => v - f[i]);
      const P = { south: (u, v) => [f[0] + u * sz[0], t[1] - v * sz[1], t[2]], north: (u, v) => [t[0] - u * sz[0], t[1] - v * sz[1], f[2]], west: (u, v) => [f[0], t[1] - v * sz[1], f[2] + u * sz[2]], east: (u, v) => [t[0], t[1] - v * sz[1], t[2] - u * sz[2]], up: (u, v) => [f[0] + u * sz[0], t[1], f[2] + v * sz[2]], down: (u, v) => [f[0] + u * sz[0], f[1], t[2] - v * sz[2]] }[fc];
      const [pw, ph] = (ax === 0 ? [h, w] : [w, h]).map((v) => v * 2);
      m.el(f, t, { [fc]: m.paint(pw, ph, (i, j) => col(P((i + .5) / pw, (j + .5) / ph).map((v) => v - 8))) });
    }
  }
  m.save();
}
moon("moon_true", 1); moon("moon_half", .5); moon("moon_crescent", .2);
{ // 달무리: 달 가장자리에서 번지는 빛 + 얇은 고리 + 별 (항상 보는 사람을 향함)
  const m = new Fx("moon_halo", 128), N = 128;
  m.plane("south", (i, j) => { const x = i + .5 - 64, y = j + .5 - 64, r = Math.hypot(x, y) / 64, a = Math.atan2(y, x); if (r > 1) return null;
    const glow = r < .42 ? 130 : 150 * Math.max(0, 1 - (r - .42) / .46) ** 2.1, ray = r > .42 ? 46 * Math.max(0, Math.cos(a * 6)) ** 14 * (1 - r) * 2 : 0, ring = Math.max(0, 1 - Math.abs(r - .8) / .022) * 120, al = Math.min(235, glow + ray + ring);
    return al < 7 ? null : [mix("#fffbe6", "#7fa8ff", Math.min(1, Math.max(0, (r - .42) / .4))), al]; }, N);
  m.save();
}

// ================================================================ 대지의 화살: 바위 뿔소
const ROCK = ["#37322f", "#544c46", "#736a61", "#938879", "#b8ac98"], MOSS = ["#24431c", "#36622a", "#4d8437", "#6da848", "#9ad06a"], EMER = ["#17a052", "#3fe07e", "#a4ffc0", "#e8fff0"], AMB = ["#a84e08", "#e08414", "#ffb838", "#ffe080", "#fffbe0"], BARK = ["#2f1c10", "#4a2e1a", "#6a4528", "#8a5f3a", "#aa7d50"];
{
  const m = new Fx("spirit_earth", 512), k = mat(ROCK, { vein: EMER }), kt = mat(ROCK, { top: MOSS }), g = flat("#a4ffc0", "#5cf294", "#e8fff0"), am = mat(AMB), horn = mat(["#6b5a44", "#94805f", "#bda983", "#ddcda8", "#f6ecd2"]);
  m.box([2.5, 2.5, -7], [13.5, 13, 4], kt); m.box([3.6, 2, -12], [12.4, 9, -6], k); m.box([4.4, 1, -14], [11.6, 5.6, -10], mat(ROCK)); m.box([5, 8, -13], [11, 10.4, -6], kt, ["x", 22.5]);                                  // 머리 · 주둥이
  m.pair([8.6, 9.2, -9.6], [14.4, 12.4, -5.6], kt, ["z", -22.5]); m.pair([10.4, 7.6, -8.2], [13.2, 9.6, -6.6], g); m.pair([9.2, 2.4, -14.4], [10.6, 3.8, -13.6], g);                                                        // 눈썹 · 빛나는 눈 · 콧구멍
  m.pair([13, 8.4, -5], [18.4, 13, 0], horn, ["z", 22.5]); m.pair([16, 10, -10], [20, 14, -1], horn, ["y", 22.5]); m.pair([14.6, 10.8, -15], [17.4, 13.2, -8], horn, ["y", 22.5]); m.pair([14, 11.3, -16], [15.6, 12.7, -13], am);       // 앞으로 휜 뿔
  m.pair([10.6, 1, -15.4], [12, 2.4, -10], horn, ["x", 22.5]); m.box([6.4, 12.4, -9], [9.6, 17.6, -5.8], am, ["x", -22.5]); m.box([7, 5.6, -16], [9, 7.6, -12], am, ["z", 45]);
  for (const [z, r, t] of [[3, 7.4, 4], [8, 6, 4], [13, 4.8, 3.4], [18, 3.6, 3]]) { m.box([8 - r, 8 - r * .7, z], [8 + r, 8 + r * .7, z + t], k); m.box([8 - r * .74, 8 - r * .74, z + .3], [8 + r * .74, 8 + r * .74, z + t - .3], kt, ["z", 45]); m.pair([8 + r * .4, 8 + r * .4, z + .4], [8 + r * .4 + 2, 8 + r * 1.35, z + 2.4], am, ["z", -22.5]); }   // 바위 등줄기 + 호박 수정
  m.box([7, 7, 2], [9, 9, 31], mat(BARK)); for (const a of [-45, 45]) m.box([2.4, 7.6, 22], [13.6, 8.4, 31], mat(MOSS, { feather: "z" }), ["z", a]);
  for (let n = 0; n < 16; n++) { const a = n * 2.4, r = 10.5 + hash(n, 1, 1) * 4, z = -4 + n * 2, s = .7 + hash(n, 2, 1) * 1.1, c = [8 + r * Math.cos(a), 8 + r * Math.sin(a), z]; m.box(c.map((v) => v - s), c.map((v) => v + s), n % 4 === 0 ? g : n % 4 === 1 ? am : k, [["x", "y", "z"][n % 3], n % 2 ? 45 : 22.5]); }   // 떠도는 돌조각
  m.tail(4, 32, 13, (t, e, i, j) => { const al = 250 * (1 - t) ** 1.2 * (1 - e) ** 1.3 * (hash(Math.floor(i / 3), j, 4) > .4 ? 1 : .5); return al < 10 ? null : [e < .5 ? mix("#d6ffe2", "#57dd86", e * 2) : mix("#57dd86", "#d89a3c", e * 2 - 1), al]; });
  m.save();
}
{ // 땅에서 솟는 바위 가시 무리 (바닥 y = 0)
  const m = new Fx("earth_spike", 512), k = mat(ROCK, { vein: EMER }), kt = mat(ROCK), am = mat(AMB);
  const spire = (x, z, r, h, rot, p) => { for (const [a, b, s] of [[0, .45, 1], [.4, .75, .7], [.7, 1, .38]]) m.box([x - r * s, h * a, z - r * s], [x + r * s, h * b, z + r * s], p, rot && [...rot, [x, 0, z]]); };
  spire(8, 8, 3.4, 26, null, k); spire(13, 10, 2.4, 18, ["z", -22.5], kt); spire(3, 6, 2.4, 17, ["z", 22.5], kt); spire(8, 3, 2, 14, ["x", -22.5], k); spire(8, 14, 2.2, 15, ["x", 22.5], k); spire(11, 5, 1.3, 13, ["z", -22.5], am); spire(5, 11, 1.2, 12, ["z", 22.5], am);
  m.box([1, 0, 1], [15, 1.6, 15], mat(ROCK, { top: MOSS }), ["y", 45]); m.save();
}

// ================================================================ 수압 화살: 물 이무기
const SEAW = ["#0d3f9c", "#1664cc", "#2a93ee", "#62c8fb", "#c4f2ff"], FOAM = ["#7fd8ff", "#aee9ff", "#d6f6ff", "#f2fdff", "#ffffff"], DEEPW = ["#0a2a78", "#12449e", "#1e66c8", "#3c90e6", "#86ccfa"];
{
  const m = new Fx("spirit_water", 512), s = mat(SEAW, { scale: 1 }), d = mat(DEEPW, { scale: 1 }), w = mat(FOAM), e = flat("#ffffff", "#fff6b0", "#ffe868");
  m.box([3.6, 5, -7], [12.4, 12.4, 2], s); m.box([4.6, 5.6, -12.6], [11.4, 10.2, -6], s); m.box([5.8, 6, -15.4], [10.2, 8.8, -12], w); m.box([5.2, 2, -12], [10.8, 4.2, -2], d, ["x", -22.5, [8, 5, -2]]);                          // 머리 · 벌린 턱
  m.pair([9.4, 4.6, -12.2], [10.4, 6, -11.2], w); m.pair([9.8, 4.6, -9.6], [10.6, 5.8, -8.8], w); m.pair([10.8, 8.6, -8], [13, 10.6, -5], e); m.pair([8.8, 10.8, -8.6], [13, 12.6, -3.4], d, ["z", -22.5]);                        // 이빨 · 눈 · 눈썹
  m.pair([10, 12, -3], [11.8, 13.8, 7], w, ["x", -22.5, [10, 12, -3]]); m.pair([10.2, 15.2, 5.4], [11.6, 16.6, 12], w, ["x", -45, [10, 15.4, 5.4]]);                                                                             // 사슴뿔처럼 뻗은 물뿔
  for (const [y, l, r] of [[9.4, 10, -22.5], [6.6, 8.5, 22.5]]) m.pair([12, y, -3], [12 + l, y + .7, 3.4], mat(SEAW, { feather: "x" }), ["z", r, [12, y, 0]], 190);                                                               // 귀 지느러미
  for (const z of [-5, -1.6, 1.8]) m.box([7.5, 12, z], [8.5, 16 - Math.abs(z + 1) * .3, z + 3], w, ["x", -22.5], 225);
  const N = 24; for (let n = 0; n < N; n++) { const t = n / (N - 1), a = t * 4.2 * Math.PI + 1.57, r = 6.2 * Math.sin(Math.min(1, t * 2.4) * Math.PI / 2), z = 1.6 + t * 28, q = 3.3 * (1 - t * .72), c = [8 + r * Math.cos(a), 8 + r * Math.sin(a), z]; m.box(c.map((v, i) => v - (i === 2 ? Math.min(q, 1.6) : q)), c.map((v, i) => Math.min(32, v + (i === 2 ? Math.min(q, 1.6) : q))), n % 2 ? d : s, n % 2 ? ["z", 45] : undefined); if (n % 3 === 1) { const o = r + q * 1.5, f = [8 + o * Math.cos(a), 8 + o * Math.sin(a), z]; m.box(f.map((v) => v - .9), f.map((v) => Math.min(32, v + .9)), w, ["z", 45]); } }   // 감아 도는 몸통 + 물갈기
  m.box([6.4, 6.4, 1], [9.6, 9.6, 31], mat(FOAM, { feather: "z" }), undefined, 170);
  for (let n = 0; n < 14; n++) { const a = n * 2.1, r = 10 + hash(n, 4, 1) * 4, z = -2 + n * 2.2, q = .5 + hash(n, 5, 1) * .7, c = [8 + r * Math.cos(a), 8 + r * Math.sin(a), z]; m.box(c.map((v) => v - q), c.map((v) => v + q), n % 2 ? w : s, undefined, 220); }
  m.tail(2, 32, 14, (t, e2, i, j) => { const al = 250 * (1 - t) ** 1.1 * (1 - e2) ** 1.2 * (hash(1, j, 4) > .35 ? 1 : .55); return al < 10 ? null : [e2 < .5 ? mix("#ffffff", "#7fdcff", e2 * 2) : mix("#7fdcff", "#2a86f0", e2 * 2 - 1), al]; });
  m.save();
}
{ // 수압 고리: 왕관처럼 튀는 물
  const m = new Fx("water_ring", 128);
  m.plane("south", (i, j) => { const x = i - 63.5, y = j - 63.5, a = Math.atan2(y, x), r = Math.hypot(x, y), o = 50 + 8 * Math.max(0, Math.sin(a * 9)) ** 3 + 3 * Math.sin(a * 4), u = (o - r) / 13; if (r > 63) return null; if (u >= 0 && u <= 1) return [u < .18 ? "#ffffff" : u < .4 ? "#b8f0ff" : u < .7 ? "#4fb8f6" : "#1c6ee0", 245 * (1 - u * .62)];
    if (u > 1 && u < 2.4 && Math.sin(a * 22 + r * .5) > .55) return ["#8fe2ff", 110 * (2.4 - u) / 1.4]; return u < 0 && hash(Math.floor(a * 14), Math.floor(r / 3), 2) > .9 ? ["#d8f8ff", 200] : null; }, 128);
  m.save();
}

// ================================================================ 질풍 화살: 바람 매
const SKY = ["#3c9cc0", "#66c4dc", "#98e4ee", "#cdf7f6", "#ffffff"], MINT = ["#2fae9c", "#55d2b8", "#8eeed2", "#c8fde8", "#ffffff"], GOLDB = ["#a86a10", "#e09a20", "#ffc84a", "#ffe794", "#fffbe0"];
{
  const m = new Fx("spirit_wind", 512), s = mat(SKY), t = mat(MINT, { feather: "z" }), w = mat(["#98dfe8", "#c2f2f4", "#e2fbfa", "#ffffff", "#ffffff"]), e = flat("#fff27a", "#ffffff", "#ffd23a");
  m.box([4.8, 5.6, -11], [11.2, 12, -4], w); m.box([6.4, 6.6, -15], [9.6, 10, -10], mat(GOLDB)); m.box([7, 5, -15.8], [9, 8.4, -13.6], mat(GOLDB), ["x", 22.5]);                                                                  // 머리 · 갈고리 부리
  m.pair([10.4, 8.6, -9.4], [11.8, 10.4, -7], e); m.pair([8.8, 10.4, -10.4], [12, 11.8, -5.4], s, ["z", -22.5]); m.box([7, 11.4, -8], [9, 13, 2], t, ["x", -22.5, [8, 11.4, -8]]); m.pair([9, 11, -6], [10.4, 12.2, 3], t, ["x", -22.5, [9, 11, -6]]);   // 눈 · 눈썹 · 볏
  m.box([3.6, 4.2, -5], [12.4, 12, 7], s); m.box([4.6, 3.4, -4], [11.4, 5.4, 5], w); m.box([5, 5, 6], [11, 11, 15], s); m.box([4, 4.8, -2], [12, 11.2, 5], w, ["z", 45]);
  for (let n = 0; n < 7; n++) { const x = 11.4 + n * 2.6, z = -6 + n * 1.5 + (n > 4 ? n - 4 : 0) * 1.4, l = 10 + n * 1.6; m.pair([x, 8, z], [x + 3, 9.2, Math.min(31, z + l)], n % 2 ? t : mat(SKY, { feather: "z" }), ["z", 22.5, [11, 8, 0]]); m.pair([x, 8.9, z - .6], [x + 3, 10.2, z + l * .4], w, ["z", 22.5, [11, 8, 0]]); m.pair([x + .6, 8.2, Math.min(27, z + l - .4)], [x + 2.4, 9, Math.min(32, z + l + 4)], w, ["z", 22.5, [11, 8, 0]], 190); }   // 펼친 날개깃
  for (const [a, x] of [[0, 0], [22.5, 0], [-22.5, 0]]) m.box([6.4, 7.6, 13], [9.6, 8.6, 31], a ? t : w, a ? ["y", a, [8, 8, 13]] : undefined, 235);
  m.tail(2, 32, 12, (u, e2, i, j) => { const al = 250 * (1 - u) ** 1.1 * (1 - e2) * (Math.sin(j * .9 + i * .35) > -.1 ? 1 : .35); return al < 10 ? null : [mix("#ffffff", "#7ceadb", e2), al]; });
  m.save();
}
{ // 바람 고리: 세 갈래로 감기는 돌풍
  const m = new Fx("wind_ring", 128);
  m.plane("south", (i, j) => { const x = i - 63.5, y = j - 63.5, r = Math.hypot(x, y) / 63; if (r > 1 || r < .34) return null; const a = Math.atan2(y, x), q = ((a / 6.283 * 3 + r * 1.5) % 1 + 1) % 1, th = .42 * Math.sin((r - .34) / .66 * Math.PI) + .04; if (q > th) return null;
    const u = q / th; return [u < .25 ? "#ffffff" : u < .6 ? "#c4fbf0" : "#62d8d0", 235 * (1 - u * .7)]; }, 128);
  m.save();
}

// ================================================================ 검 평타: 앞쪽(±58도)만 가르는 초승달. 색은 검기 난사와 같음
// 검이 왼쪽에서 오른쪽으로 지나간 만큼만 보이는 장면 1~3, 다 그려진 front_crescent, 흩어지는 장면 fade (반대 방향은 뒤집어서 씀)
for (const [name, upto, fade] of [["front_slash_1", .3], ["front_slash_2", .56], ["front_slash_3", .8], ["front_crescent", 1], ["front_fade", 1, 1]]) {
  const m = new Fx(name, 128), band = [[0, "#fff6e0"], [.14, "#ffd27a"], [.32, "#ff8a2a"], [.55, "#e8321e"], [.8, "#a3141a"], [1, "#5c0a12"]], A0 = 58 * D2R;
  m.plane("up", (i, j) => {
    const x = i - 63.5, y = 63.5 - j, r = Math.hypot(x, y), a = Math.atan2(x, y), t = (a / A0 + 1) / 2; if (y < 0 || t < -.03 || t > upto + .02) return null;
    const head = upto < 1 ? Math.max(0, 1 - (upto - t) / .1) : 0, taper = upto < 1 ? Math.min(1, (upto - t) / .05 + .35) : 1, th = (fade ? 9 : 19) * Math.cos(Math.min(1, Math.abs(a) / A0) * Math.PI / 2) ** .75 * taper, u = (60 - r) / Math.max(.6, th);
    if (u < 0) return r < 63.5 && hash(Math.floor(a * 20), 3, 8) > .72 && Math.abs(a) < A0 * .9 ? ["#ffe7a8", 220] : null; if (u > 1) return null;
    if (fade && hash(Math.floor(a * 26), Math.floor(r / 2), 6) > .62) return null;
    let k = 0; while (k < 4 && u > band[k + 1][0]) k++; const c = mix(mix(band[k][1], band[k + 1][1], (u - band[k][0]) / (band[k + 1][0] - band[k][0])), "#fff6e0", head * .8);
    return [Math.floor(a * 14 + 50) % 2 && u > .2 && u < .9 ? mix(c, "#000000", .12) : c, 255 * (u < .65 ? 1 : 1 - (u - .65) / .35 * .7)];
  }, 128);
  m.save();
}

// ================================================================ 미리보기
const show = (n, v, o = {}) => render((Array.isArray(n) ? n : [n]).flatMap((k) => quads(out[k].els, out[k].tex)), { view: v, w: 420, h: 420, ...o });
const flyV = cam(148, 20);
sheet(path.join(PV, "달.png"), [show("moon_crescent", cam(180, 0)), show("moon_half", cam(180, 0)), show(["moon_true"], cam(180, 0)), show("moon_halo", cam(0, 0), { bg: [10, 14, 34] }), show("moon_true", cam(140, 16)), show("moon_true", cam(20, 10))], 3);
sheet(path.join(PV, "정령화살.png"), ["spirit_earth", "spirit_water", "spirit_wind"].map((n) => show(n, flyV)).concat(["spirit_earth", "spirit_water", "spirit_wind"].map((n) => show(n, cam(180, 6)))).concat([show("earth_spike", cam(30, 18)), show("water_ring", cam(0, 0)), show("wind_ring", cam(0, 0))]), 3);
sheet(path.join(PV, "평타검기.png"), ["front_slash_1", "front_slash_2", "front_slash_3", "front_crescent", "front_fade"].map((n) => show(n, cam(0, 89), { scale: 8.4, center: [8, -8] })), 5);

