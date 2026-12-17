// 아이템 모델·착용 파츠 미리보기: 텍스처를 픽셀 그대로 입혀 정투영으로 그린다.
// 마인크래프트의 손에 든 모습(display 변환 + 팔 각도)도 게임과 같은 순서로 계산한다.
import { writePng } from "./class-icons/pngio.mjs";
import fs from "node:fs";
const D = Math.PI / 180;
export const mul = (a, b) => Array.from({ length: 16 }, (_, i) => { const r = i >> 2, c = i & 3; return a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c] + a[r * 4 + 3] * b[12 + c]; });
export const T = (x, y, z) => [1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1];
export const Sc = (x, y = x, z = x) => [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0, 0, 0, 0, 1];
export const Rx = (a) => { const c = Math.cos(a * D), s = Math.sin(a * D); return [1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1]; };
export const Ry = (a) => { const c = Math.cos(a * D), s = Math.sin(a * D); return [c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1]; };
export const Rz = (a) => { const c = Math.cos(a * D), s = Math.sin(a * D); return [c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; };
export const chainM = (...m) => m.reduce(mul);
const ap = (m, p) => [0, 1, 2].map((r) => m[r * 4] * p[0] + m[r * 4 + 1] * p[1] + m[r * 4 + 2] * p[2] + m[r * 4 + 3]);
/** 모델 json 의 display 항목 (단위 px, 모델 좌표도 px) */
export const display = (d) => chainM(T(...d.translation), Rx(d.rotation[0]), Ry(d.rotation[1]), Rz(d.rotation[2]), Sc(...d.scale), T(-8, -8, -8));

const F = {   // u, v 방향은 게임의 면 기준과 같다
  south: [[0, 0, 1], (a, b) => [a, 1 - b, 1]], north: [[0, 0, -1], (a, b) => [1 - a, 1 - b, 0]], west: [[-1, 0, 0], (a, b) => [0, 1 - b, a]],
  east: [[1, 0, 0], (a, b) => [1, 1 - b, 1 - a]], up: [[0, 1, 0], (a, b) => [a, 1, b]], down: [[0, -1, 0], (a, b) => [a, 0, 1 - b]],
};
/** 요소 목록 -> 네모 면(정점 4개 + uv + 텍스처). tex = {w, h, px} */
export function quads(elements, tex, m = T(0, 0, 0)) {
  const out = [];
  for (const e of elements) {
    const r = e.rotation, A = r && { x: Rx, y: Ry, z: Rz }[r.axis](r.angle), M = r ? chainM(m, T(...r.origin), A, T(...r.origin.map((v) => -v))) : m;
    for (const [f, q] of Object.entries(e.faces)) {
      const [n, at] = F[f], P = (a, b) => ap(M, at(a, b).map((v, i) => e.from[i] + (e.to[i] - e.from[i]) * v)), o = ap(M, [0, 0, 0]), nn = ap(M, n).map((v, i) => v - o[i]), L = Math.hypot(...nn);
      out.push({ p: [P(0, 0), P(1, 0), P(1, 1), P(0, 1)], uv: q.uv, tex, n: nn.map((v) => v / L), glow: e.shade === false || /glow/.test(e.name ?? "") });
    }
  }
  return out;
}
/** view: 보는 변환(화면 x 오른쪽, y 위, z 카메라 쪽). fit 이 없으면 자동 맞춤 */
export function render(qs, { view = T(0, 0, 0), w = 400, h = 400, scale, center, bg = [32, 44, 60], pad = .9, noCull = false } = {}) {
  const V = qs.map((q) => ({ ...q, s: q.p.map((p) => ap(view, p)) })), xs = V.flatMap((q) => q.s.map((p) => p[0])), ys = V.flatMap((q) => q.s.map((p) => p[1]));
  const x0 = Math.min(...xs), x1 = Math.max(...xs), y0 = Math.min(...ys), y1 = Math.max(...ys);
  scale ??= Math.min(w / (x1 - x0), h / (y1 - y0)) * pad; center ??= [(x0 + x1) / 2, (y0 + y1) / 2];
  const px = Buffer.alloc(w * h * 4), zb = new Float64Array(w * h).fill(-1e9);
  for (let i = 0; i < w * h; i++) px.set([...bg, 255], i * 4);
  const o = ap(view, [0, 0, 0]), soft = (q) => q.s.reduce((a, p) => a + p[2], 0);
  // 1번: 불투명, 2번: 반투명(뒤에서 앞으로 섞기)
  for (const pass of [0, 1]) for (const q of pass ? [...V].sort((a, b) => soft(a) - soft(b)) : V) {
    const n = ap(view, q.n).map((v, i) => v - o[i]); if (!noCull && n[2] / Math.hypot(...n) <= 1e-4) continue;
    const lit = q.glow ? 1.06 : Math.min(1.08, .62 + .3 * Math.max(0, q.n[1]) + .18 * Math.max(0, n[2] / Math.hypot(...n)) + .12 * Math.max(0, -n[0] / Math.hypot(...n)) - .14 * Math.max(0, -q.n[1]) + .12);
    const s = q.s.map((p) => [w / 2 + (p[0] - center[0]) * scale, h / 2 - (p[1] - center[1]) * scale, p[2]]);
    const [A, B, , Dd] = s, ux = B[0] - A[0], uy = B[1] - A[1], vx = Dd[0] - A[0], vy = Dd[1] - A[1], det = ux * vy - uy * vx; if (Math.abs(det) < 1e-9) continue;
    const bx = s.map((p) => p[0]), by = s.map((p) => p[1]);
    for (let y = Math.max(0, Math.floor(Math.min(...by))); y <= Math.min(h - 1, Math.ceil(Math.max(...by))); y++) for (let x = Math.max(0, Math.floor(Math.min(...bx))); x <= Math.min(w - 1, Math.ceil(Math.max(...bx))); x++) {
      const dx = x + .5 - A[0], dy = y + .5 - A[1], a = (dx * vy - dy * vx) / det, b = (ux * dy - uy * dx) / det;
      if (a < -1e-6 || b < -1e-6 || a > 1 + 1e-6 || b > 1 + 1e-6) continue;
      const z = A[2] + a * (B[2] - A[2]) + b * (Dd[2] - A[2]), i = y * w + x; if (z <= zb[i]) continue;
      const t = q.tex, U = q.uv[0] + (q.uv[2] - q.uv[0]) * Math.min(.9999, Math.max(1e-4, a)), Vv = q.uv[1] + (q.uv[3] - q.uv[1]) * Math.min(.9999, Math.max(1e-4, b));
      const k = (Math.floor(Vv / 16 * t.h) * t.w + Math.floor(U / 16 * t.w)) * 4; const al = t.px[k + 3]; if (al < 6 || (al < 250) !== !!pass) continue;
      if (pass) { for (let c = 0; c < 3; c++) px[i * 4 + c] += (Math.min(255, t.px[k + c] * lit) - px[i * 4 + c]) * al / 255; continue; }
      zb[i] = z; for (let c = 0; c < 3; c++) px[i * 4 + c] = Math.min(255, t.px[k + c] * lit);
    }
  }
  return { w, h, px };
}
/** 그림 여러 장을 격자로 */
export function sheet(file, imgs, cols, gap = 8) {
  const w = imgs[0].w, h = imgs[0].h, rows = Math.ceil(imgs.length / cols), W = cols * (w + gap) + gap, H = rows * (h + gap) + gap, px = Buffer.alloc(W * H * 4);
  for (let i = 0; i < W * H; i++) px.set([18, 26, 38, 255], i * 4);
  imgs.forEach((m, n) => { const ox = gap + (n % cols) * (w + gap), oy = gap + Math.floor(n / cols) * (h + gap); for (let y = 0; y < h; y++) m.px.copy(px, ((oy + y) * W + ox) * 4, y * w * 4, (y + 1) * w * 4); });
  fs.writeFileSync(file, writePng(px, W, H));
}

/** 마네킹: 발 0 ~ 머리 32, 가운데 x=8, 앞 = +z. 팔다리 파츠는 이름 끝(_rarm 등)으로 뼈를 고른다 */
const PIV = { head: [8, 24, 8], body: [8, 24, 8], rarm: [3, 22, 8], larm: [13, 22, 8], rleg: [6.1, 12, 8], lleg: [9.9, 12, 8] };
const solid = (c) => ({ w: 1, h: 1, px: Buffer.from([...[1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16)), 255]) });
const BODY = [["head", [4, 24, 4], [12, 32, 12], "#e0b48e"], ["body", [4, 12, 6], [12, 24, 10], "#5c7896"], ["rarm", [0, 12, 6], [4, 24, 10], "#e0b48e"], ["larm", [12, 12, 6], [16, 24, 10], "#e0b48e"],
  ["rleg", [4, 0, 6], [8, 12, 10], "#3c4254"], ["lleg", [8, 0, 6], [12, 12, 10], "#3c4254"], ["rarm", [-.2, 19, 5.8], [4.2, 24.2, 10.2], "#5c7896"], ["larm", [11.8, 19, 5.8], [16.2, 24.2, 10.2], "#5c7896"],
  ["head", [3.6, 29, 3.6], [12.4, 32.4, 11], "#5a3c28"], ["head", [3.6, 25, 3.6], [12.4, 29, 6.4], "#5a3c28"], ["head", [5, 27.6, 11.9], [7, 28.6, 12.05], "#ffffff"], ["head", [9, 27.6, 11.9], [11, 28.6, 12.05], "#ffffff"],
  ["head", [6, 27.6, 12], [7, 28.6, 12.1], "#3a62a8"], ["head", [9, 27.6, 12], [10, 28.6, 12.1], "#3a62a8"], ["head", [7, 25.4, 11.9], [9, 25.9, 12.05], "#a8684c"]];
const bone = (b, rx = 0) => chainM(T(...PIV[b]), Rx(rx), T(...PIV[b].map((v) => -v)));
const full = (from, to) => ({ from, to, faces: Object.fromEntries(Object.keys(F).map((f) => [f, { uv: [0, 0, 16, 16] }])) });
/** arm = 오른팔 들기(도, 앞으로 +), armor = 갑옷 두께 표시 */
export function mannequin({ arm = 0, armor = false } = {}) {
  const A = { rarm: -arm }, out = BODY.flatMap(([b, f, t, c]) => quads([full(f, t)], solid(c), bone(b, A[b])));
  if (armor) for (const [b, f, t] of [["head", [3, 29, 3], [13, 33, 13]], ["head", [3, 24, 3], [13, 29, 11]], ["body", [3, 11, 5], [13, 25, 11]], ["rarm", [-1, 15.5, 5], [5, 25, 11]], ["larm", [11, 15.5, 5], [17, 25, 11]]]) out.push(...quads([full(f, t)], solid("#8c94a2"), bone(b, A[b])));
  return out;
}
export const worn = (elements, tex, { arm = 0 } = {}) => elements.flatMap((e) => { const b = (e.name.match(/_(head|rarm|larm|rleg|lleg)$/) ?? [0, "body"])[1]; return quads([e], tex, bone(b, b === "rarm" ? -arm : 0)); });
/** 오른손에 든 아이템: 게임 ItemInHandLayer 와 같은 순서 */
export function held(model, tex, arm) {
  // 게임 모델 좌표(px, y 아래, z 뒤) -> 마네킹 좌표
  const toMan = chainM(T(8, 24, 8), Sc(1, -1, -1));
  const m = chainM(toMan, T(-5, 2, 0), Rx(-arm), Rx(-90), Ry(180), T(1, 2, -10), display(model.display.thirdperson_righthand));
  return quads(model.elements, tex, m);
}
/** 1인칭 오른손(가만히 들고 있을 때): 화면 좌표로 원근 투영한 면. 시야각 70도 */
export function firstPerson(model, tex) {
  const m = chainM(T(.56, -.52, -.72), Sc(1 / 16), display(model.display.firstperson_righthand));
  return quads(model.elements, tex, m).map((q) => ({ ...q, p: q.p.map(([x, y, z]) => [x / -z, y / -z, 1 / -z]) }));
}
export const cam = (yaw, pitch = 12) => mul(Rx(pitch), Ry(yaw));
