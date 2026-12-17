// 스킬 이펙트 모델 공용 도구 (2026-12-17). 좌표는 가운데가 0, 앞 = -z, 위 = +y, 범위 ±24 (16 = 1블록).
// 칠한 그림은 저장할 때 같은 것끼리 합치고 빈틈없이 모아서 텍스처를 작게 만든다.
import { hash, mix } from "./lib-petmodel.mjs";
import { writePng } from "./class-icons/pngio.mjs";
export { hash, mix };
const r3 = (v) => Math.round(v * 1000) / 1000, rgb = (s) => [1, 3, 5].map((i) => parseInt(s.slice(i, i + 2), 16));
export const clamp = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v));

export class Fx {
  constructor(name, D = 2) { Object.assign(this, { name, D, imgs: new Map(), els: [] }); }
  paint(w, h, fn) {
    const px = Buffer.alloc(w * h * 4);
    for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const c = fn(i, j, w, h); if (!c) continue; const [k, a] = Array.isArray(c) ? c : [c, 255]; if (a >= 6) px.set([...rgb(k), Math.round(Math.min(255, a))], (j * w + i) * 4); }
    const key = w + "x" + h + px.toString("base64"); if (!this.imgs.has(key)) this.imgs.set(key, { w, h, px }); return { img: this.imgs.get(key) };
  }
  el(from, to, faces, rot) {
    const cl = (v) => clamp(v + 8, -16, 32), a = from.map(cl), b = to.map(cl), over = Math.max(...from.map((v) => -24 - v), ...to.map((v) => v - 24)); if (a.some((v, i) => v > b[i]) || a.filter((v, i) => v === b[i]).length > 1) return;   // 범위(±24)를 조금 넘으면 잘라 냄
    if (over > 2.5) console.warn(`${this.name}: 범위를 ${r3(over)} 넘어 잘림 ${from.map(r3)} / ${to.map(r3)}`);
    const e = { from: a.map(r3), to: b.map(r3), shade: false, faces };
    if (rot) { if (![22.5, 45].includes(Math.abs(rot[1]))) throw new Error(this.name + " 각도 " + rot[1]); e.rotation = { axis: rot[0], angle: rot[1], origin: (rot[2] ?? from.map((v, i) => (v + to[i]) / 2)).map((v) => r3(v + 8)) }; }
    this.els.push(e);
  }
  /** 상자: 가운데 c, 크기 s. rot = [축, 각도, 중심점?], a = 투명도 */
  b(c, s, p, rot, a = 255) {
    const f0 = c.map((v, i) => v - s[i] / 2), t0 = c.map((v, i) => v + s[i] / 2), n = s.map((v) => Math.max(1, Math.round(v * this.D))), [X, Y, Z] = f0, [x1, y1, z1] = t0, f = {};
    const at = { south: (u, v) => [X + u * s[0], y1 - v * s[1], z1], north: (u, v) => [x1 - u * s[0], y1 - v * s[1], Z], west: (u, v) => [X, y1 - v * s[1], Z + u * s[2]], east: (u, v) => [x1, y1 - v * s[1], z1 - u * s[2]], up: (u, v) => [X + u * s[0], y1, Z + v * s[2]], down: (u, v) => [X + u * s[0], Y, z1 - v * s[2]] };
    for (const k in at) { const [w, h] = k === "up" || k === "down" ? [n[0], n[2]] : k === "east" || k === "west" ? [n[2], n[1]] : [n[0], n[1]]; f[k] = this.paint(w, h, (i, j) => { const q = p(...at[k]((i + .5) / w, (j + .5) / h), k, i, j, w, h); return a < 255 && q ? [q, a] : q; }); }
    this.el(f0, t0, f, rot);
  }
  /** 좌우 한 쌍 (오른쪽 +x 기준) */
  p(c, s, p, rot, a) {
    this.b(c, s, p, rot, a); const o = rot?.[2] ?? c;
    this.b([-c[0], c[1], c[2]], s, (x, y, z, f, i, j, w, h) => p(-x, y, z, f === "east" ? "west" : f === "west" ? "east" : f, w - 1 - i, j, w, h), rot && [rot[0], rot[0] === "x" ? rot[1] : -rot[1], [-o[0], o[1], o[2]]], a);
  }
  /** 축 방향으로 점점 가늘어지는 뿔/칼끝: 시작점 c, dir "x" "-z" ... */
  spike(c, dir, len, r0, r1, n, p, rot, flat = 1) {
    const ax = "xyz".indexOf(dir.at(-1)), s = dir[0] === "-" ? -1 : 1;
    for (let k = 0; k < n; k++) { const r = r0 + (r1 - r0) * k / Math.max(1, n - 1), l = len / n, q = [...c]; q[ax] += s * (k + .5) * l; const z = [r * 2, r * 2, r * 2]; z[ax] = l + .05; if (flat !== 1) z[ax === 1 ? 2 : 1] *= flat; this.b(q, z, p, rot && [rot[0], rot[1], rot[2] ?? c]); }
  }
  /** 원을 따라 놓는 조각 (22.5도씩). 면: "xy" "xz" "yz", s = [두께(반지름 방향), 길이, 깊이] */
  arc(pl, c, r, k0, k1, s, p, a = 255, step = 1) {
    const [A, B, C] = { xy: [0, 1, 2], xz: [2, 0, 1], yz: [1, 2, 0] }[pl], axis = "xyz"[C];
    for (let k = k0; k < k1; k += step) {
      const deg = ((k * 22.5) % 360 + 360) % 360, q = Math.round(deg / 90 - .001), rem = deg - q * 90, t = deg * Math.PI / 180, ct = [...c], z = [0, 0, 0]; ct[A] += r * Math.cos(t); ct[B] += r * Math.sin(t);
      const len = s[1] || 2 * (r + s[0] / 2) * Math.tan(11.25 * Math.PI / 180) * step + .1; z[C] = s[2]; z[A] = q % 2 ? len : s[0]; z[B] = q % 2 ? s[0] : len; this.b(ct, z, typeof p === "function" ? p : p[k % p.length], rem ? [axis, rem, ct] : undefined, a);
    }
  }
  /** 그림 판. 면 "xy"(앞을 봄) "xz"(바닥, 그림 위 = 앞) "yz"(옆, 그림 오른쪽 = 뒤). size = [가로, 세로], fn(x, y, i, j) x, y = -1..1, y 위가 + */
  img(pl, c, size, N, fn, rot) {
    const w = N = Math.round(N), h = Math.max(1, Math.round(N * size[1] / size[0])), f = this.paint(w, h, (i, j) => fn((i + .5) / w * 2 - 1, 1 - (j + .5) / h * 2, i, j)), [a, b] = size.map((v) => v / 2), [x, y, z] = c;
    if (pl === "xy") this.el([x - a, y - b, z], [x + a, y + b, z], { south: f, north: { ...f, flip: "h" } }, rot);
    if (pl === "xz") this.el([x - a, y, z - b], [x + a, y, z + b], { up: f, down: { ...f, flip: "v" } }, rot);
    if (pl === "yz") this.el([x, y - b, z - a], [x, y + b, z + a], { west: f, east: { ...f, flip: "h" } }, rot);
  }
  /** 꼬리 빛: 십자 판 두 장. c = [안쪽, 가운데, 바깥쪽] 색 */
  tail(z0, z1, r, c, a = 235, y = 0, x = 0) {
    for (const g of [-45, 45]) this.img("xz", [x, y, (z0 + z1) / 2], [r * 2, z1 - z0], Math.round(r * 2.4), (u, v, i, j) => { const t = (1 - v) / 2, e = Math.abs(u), al = a * (1 - t) ** 1.2 * (1 - e) ** 1.15 * (hash(Math.floor(i / 2), 5, Math.floor(j / 5)) > .35 ? 1 : .6); return [e < .5 ? mix(c[0], c[1], e * 2) : mix(c[1], c[2], e * 2 - 1), al]; }, ["z", g, [x, y, 0]]);
  }
  /** 둘레를 떠도는 조각 */
  motes(n, r0, r1, z0, z1, s0, s1, ps, seed = 1) { for (let k = 0; k < n; k++) { const a = k * 2.4 + seed, r = r0 + (r1 - r0) * hash(k, seed, 1), s = s0 + (s1 - s0) * hash(k, seed, 2), c = [r * Math.cos(a), r * Math.sin(a), z0 + (z1 - z0) * (k + .5) / n].map((v) => clamp(v, -23 + s, 23 - s)); this.b(c, [s, s, s], ps[k % ps.length], [["x", "y", "z"][k % 3], k % 2 ? 45 : 22.5]); } }
  build() {
    const L = [...this.imgs.values()].sort((a, b) => b.h - a.h || b.w - a.w), area = L.reduce((s, q) => s + q.w * q.h, 0), T = [64, 128, 256, 512].find((t) => t * t >= area * .9 && L.every((q) => q.w <= t)) ?? 512;
    let u = 0, v = 0, row = 0; for (const q of L) { if (u + q.w > T) { u = 0; v += row; row = 0; } q.u = u; q.v = v; u += q.w; row = Math.max(row, q.h); }
    const H = Math.max(16, Math.ceil((v + row) / 16) * 16); if (H > 1024) throw new Error(this.name + ": 텍스처가 너무 큼 " + H);
    const px = Buffer.alloc(T * H * 4); for (const q of L) for (let y = 0; y < q.h; y++) q.px.copy(px, ((q.v + y) * T + q.u) * 4, y * q.w * 4, (y + 1) * q.w * 4);
    const els = this.els.map((e) => ({ ...e, faces: Object.fromEntries(Object.entries(e.faces).map(([k, f]) => { let [a, b, c, d] = [f.img.u / T, f.img.v / H, (f.img.u + f.img.w) / T, (f.img.v + f.img.h) / H].map((n) => Math.round(n * 160000) / 10000); if (f.flip === "h") [a, c] = [c, a]; if (f.flip === "v") [b, d] = [d, b]; return [k, { uv: [a, b, c, d], texture: "#0" }]; })) }));
    return { name: this.name, els, tex: { w: T, h: H, px }, json: () => { const t = `pipifacilities:item/fx_${this.name}`; return JSON.stringify({ textures: { 0: t, particle: t }, elements: els }); }, png: () => writePng(px, T, H) };
  }
}

const lit = (f) => f === "up" ? 1 : f === "down" ? -1.1 : f === "north" ? .3 : 0, pick = (r, v) => r[clamp(Math.round(v), 0, r.length - 1)];
/** 5색(어두움 -> 밝음) 재질. o: n 얼룩, vein 빛줄기 색, top 윗면 색, scale 비늘, feather "x"|"z"|"y" 깃/결, stripe 줄무늬 색, plate 판금 */
export const mat = (r, o = {}) => (x, y, z, f, i, j, w, h) => {
  let v = 2 + lit(f) + (hash(Math.floor(x * 2), Math.floor(y * 2), Math.floor(z * 2)) - .5) * (o.n ?? 1.3);
  if (w > 2 && h > 2) { if (j === 0 || i === 0) v += .9; else if (j === h - 1 || i === w - 1) v -= .9; }
  if (o.vein && Math.abs(Math.sin(x * .7 + Math.sin(z * .6) * 1.8 + y * .5)) < .14) return pick(o.vein, 1 + hash(i, j, 5) * 2);
  if (o.stripe && Math.abs(Math.sin(z * .95 + Math.sin(Math.abs(x) * .8 + y * .5) * 1.1)) < .3 && f !== "down") return pick(o.stripe, v - 1);
  if (o.top && (f === "up" || (j < 2 + hash(i, 3, w) * 3 && f !== "down"))) return pick(o.top, 2 + (hash(i, j, 9) - .4) * 3);
  if (o.scale) { const a = (i + (Math.floor(j / 3) % 2) * 2) % 4, b = j % 3; v += b === 2 || a === 0 ? -1 : a === 2 && b === 0 ? 1.2 : 0; }
  if (o.feather) v += ({ x, y, z }[o.feather] * 1.4 % 2 + 2) % 2 < 1 ? .5 : -.5;
  if (o.plate && w > 5 && h > 5) { if (i === 2 || j === 2 || i === w - 3 || j === h - 3) v -= .8; if ((i === 1 || i === w - 2) && (j === 1 || j === h - 2)) v += 2; }
  return pick(r, v);
};
export const flat = (...c) => (x, y, z, f, i, j) => c[Math.floor(hash(i, j, 2) * c.length)];
/** 검: 앞(-z)으로 뻗음. 손잡이 끝이 z0. {len 날 길이, w 날 폭, blade, edge, guard, grip, gem} */
export function sword(m, o) {
  const { x = 0, y = 0, z0 = 22, len = 30, w = 4, t = 1.4, grip = 7, blade, edge, core, guard, hilt, gem, gw = 12, rot } = o, g = z0 - grip, R = rot;
  m.b([x, y, z0 - grip / 2], [1.6, 1.6, grip], hilt, R); m.b([x, y, z0 - .6], [2.8, 2.8, 2], guard, R ?? ["z", 45]); m.b([x, y, g - .9], [gw, 2.4, 2.2], guard, R); m.b([x, y, g - 1], [2.6, 3.2, 2.8], gem, R);
  const n = 4, tip = w * 1.5, L = len - tip; m.b([x, y, g - 2 - L / 2], [w, t, L], blade, R); m.b([x - w / 2 - .25, y, g - 2 - L / 2], [.7, t * .6, L], edge, R); m.b([x + w / 2 + .25, y, g - 2 - L / 2], [.7, t * .6, L], edge, R); if (core) m.b([x, y, g - 2 - L * .46], [w * .28, t + .5, L * .86], core, R);
  for (let k = 0; k < n; k++) m.b([x, y, g - 2 - L - (k + .5) * tip / n], [w * (1 - (k + .6) / n) + .5, t * .8, tip / n + .05], k > 2 ? edge : blade, R);
}
