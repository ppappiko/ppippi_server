// 소원의 정수 전용 인터페이스 아이콘 3개 (32x32): node dev/art/make-essence-icons.mjs
// e_orb = 정수, e_laser = 평타 레이저, e_release = Q 방출. 테두리는 아함카라 문양과 같은 금색 틀, 안은 청록 빛.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { writePng } from "./class-icons/pngio.mjs";
const DIR = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../pipi-travel/assets/pipitravel/textures/gui/skills"), N = 32;
const hx = s => [1, 3, 5].map(i => parseInt(s.slice(i, i + 2), 16)), mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * Math.max(0, Math.min(1, t)));
const RAMP = ["#0d3a4c", "#177a94", "#35bfd2", "#8cf0ee", "#f2ffff"].map(hx);
const ramp = v => { v = Math.max(0, Math.min(3.999, v * 4)); const i = Math.floor(v); return mix(RAMP[i], RAMP[i + 1], Math.round((v - i) * 3) / 3); };
function icon(name, shape, glow) {
  const px = Buffer.alloc(N * N * 4), on = (x, y) => shape(x, y) != null;
  for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
    const e = Math.min(x, y, N - 1 - x, N - 1 - y), cut = Math.min(x, N - 1 - x) + Math.min(y, N - 1 - y);
    if (cut < 3) continue;
    let c;
    if (e < 2 || cut < 6) { const lit = x + y < N - 1; c = hx(e === 0 || cut === 3 ? (lit ? "#b98a34" : "#6b4517") : lit ? "#ffe08a" : "#c98f2c"); }
    else if (e === 2 || cut === 6) c = hx("#0a0a14");
    else {
      const v = shape(x, y);
      if (v != null) c = ramp(v);
      else if ([[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => on(x + a, y + b))) c = hx("#06202c");
      else c = mix(hx("#141a34"), hx("#1c6f88"), Math.round(glow(x, y) * 6) / 6 * .8);
    }
    const o = (y * N + x) * 4; for (let i = 0; i < 3; i++) px[o + i] = c[i]; px[o + 3] = 255;
  }
  fs.writeFileSync(path.join(DIR, name + ".png"), writePng(px, N, N)); console.log(name);
}
const near = (cx, cy, r) => (x, y) => 1 - Math.hypot(x - cx, y - cy) / r;
// 정수: 물방울 모양 영혼불, 왼쪽 위에서 빛
icon("e_orb", (x, y) => {
  const cx = 15.5 + Math.sin((22 - y) / 4.2) * Math.max(0, 15 - y) * .16, r = y < 17 ? Math.max(0, (y - 4) / 13) ** .8 * 7.6 : Math.sqrt(Math.max(0, 7.8 ** 2 - (y - 18) ** 2));
  if (y < 5 || Math.abs(x - cx) > r) return null;
  const core = 1 - Math.hypot((x - 15.5) / 5, (y - 19.5) / 5.5); if (core > 0) return .62 + core * .6;
  return .5 - (x - cx) * .035 - (y - 15) * .022;
}, near(15.5, 18, 15));
// 레이저: 왼쪽 아래에서 오른쪽 위로 뻗는 굵은 빛줄기, 끝에서 터진다
icon("e_laser", (x, y) => {
  const u = (x - y + 31 - 31) / Math.SQRT2, a = ((x - 6) - (y - 25)) / Math.SQRT2, d = Math.abs((x - 6) + (y - 25)) / Math.SQRT2, bx = x - 22, by = y - 9;
  const star = Math.min(Math.abs(bx) * 2.6 + Math.abs(by) * .75, Math.abs(by) * 2.6 + Math.abs(bx) * .75, (Math.abs(bx) + Math.abs(by)) * 1.05);
  if (star < 5.6) return 1.05 - star * .09;
  if (a > 0 && a < 22 && d < 1.2 + a * .09) return .98 - d * .24;
  return null;
}, near(21, 10, 17));
// 방출: 가운데 정수에서 원형 파동 두 겹이 퍼진다
icon("e_release", (x, y) => {
  const dx = x - 15.5, dy = y - 15.5, d = Math.hypot(dx, dy), a = Math.atan2(dy, dx), gap = Math.abs(((a / (Math.PI / 2) + 4.5) % 1) - .5);
  if (d < 4.2) return 1 - d * .1;
  if (d > 6.2 && d < 8.4 && gap > .1) return .72 - (dx + dy) * .012;
  if (d > 10 && d < 11.8 && gap > .2) return .5 - (dx + dy) * .012;
  if (gap < .055 && d > 6 && d < 11.5) return .85;
  return null;
}, near(15.5, 15.5, 15));
