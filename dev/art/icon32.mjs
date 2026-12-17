// 32x32 아이템 아이콘 그리기 도구: 도형(함수) + 색 단계 + 명암 + 어두운 톤 테두리
// 좌표는 0~32, 빛은 왼쪽 위. 테두리는 도형 바깥 1칸이므로 도형은 1~31 안에 둔다.
export const N = 32;
const hex = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));

// ── 도형: (x, y) => 안쪽인가
export const P = (...q) => (x, y) => {
  let r = false;
  for (let i = 0, j = q.length - 1; i < q.length; j = i++) {
    const [a, b] = q[i], [c, d] = q[j];
    if ((b > y) !== (d > y) && x < ((c - a) * (y - b)) / (d - b) + a) r = !r;
  }
  return r;
};
export const R = (x0, y0, w, h) => (x, y) => x > x0 && x < x0 + w && y > y0 && y < y0 + h;
export const E = (cx, cy, rx, ry = rx, rot = 0) => {
  const c = Math.cos(rot), s = Math.sin(rot);
  return (x, y) => { const a = x - cx, b = y - cy; return ((a * c + b * s) / rx) ** 2 + ((b * c - a * s) / ry) ** 2 <= 1; };
};
/** 선: 굵기는 숫자 또는 [시작, 끝] */
export const S = (w, ...q) => {
  const [w0, w1] = Array.isArray(w) ? w : [w, w], n = q.length - 1;
  return (x, y) => {
    for (let i = 0; i < n; i++) {
      const [a, b] = q[i], dx = q[i + 1][0] - a, dy = q[i + 1][1] - b;
      const t = Math.max(0, Math.min(1, ((x - a) * dx + (y - b) * dy) / (dx * dx + dy * dy || 1)));
      if (Math.hypot(x - a - dx * t, y - b - dy * t) <= (w0 + ((w1 - w0) * (i + t)) / n) / 2) return true;
    }
    return false;
  };
};
/** 곡선(베지에) 위의 점들 */
export const curve = (a, b, c, d, n = 14) => Array.from({ length: n + 1 }, (_, i) => {
  const t = i / n, u = 1 - t;
  return d ? [0, 1].map((k) => u * u * u * a[k] + 3 * u * u * t * b[k] + 3 * u * t * t * c[k] + t * t * t * d[k])
    : [0, 1].map((k) => u * u * a[k] + 2 * u * t * b[k] + t * t * c[k]);
});
export const U = (...f) => (x, y) => f.some((g) => g(x, y));
export const M = (f, ...g) => (x, y) => f(x, y) && !g.some((h) => h(x, y));
export const I = (...f) => (x, y) => f.every((g) => g(x, y));
export const mir = (f) => (x, y) => f(x, y) || f(N - x, y);
export const rnd = (x, y, s = 0) => { const v = Math.sin(x * 127.1 + y * 311.7 + s * 74.7) * 43758.5453; return v - Math.floor(v); };

export class Icon {
  constructor() { this.c = Array.from({ length: N }, () => Array(N).fill(null)); }
  set(x, y, col) { if (x >= 0 && y >= 0 && x < N && y < N) this.c[y][x] = typeof col === 'string' ? hex(col) : col; }
  /**
   * 도형 칠하기. ramp = [테두리, 어두움 … 밝음] 6색.
   * o: 명암 - 숫자(단색) / 'ball' / 'cloth'(부드럽게) / 함수(x,y)=>단계 / 기본은 모서리가 도드라지는 입체
   * line: 테두리 여부(또는 색), add: 전체 밝기 조절, tex: (x,y)=>더할 값
   */
  d(shape, ramp, o, { line = true, add = 0, tex, clip } = {}) {
    const on = (x, y) => x >= 0 && y >= 0 && x < N && y < N && shape(x + .5, y + .5) && (!clip || clip(x + .5, y + .5));
    const pts = [];
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) if (on(x, y)) pts.push([x, y]);
    if (!pts.length) return this;
    const xs = pts.map((p) => p[0]), ys = pts.map((p) => p[1]);
    const x0 = Math.min(...xs), x1 = Math.max(...xs) + 1, y0 = Math.min(...ys), y1 = Math.max(...ys) + 1;
    const cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, w = x1 - x0, h = y1 - y0;
    if (line) for (const [x, y] of pts) for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]])
      if (!on(x + a, y + b)) this.set(x + a, y + b, typeof line === 'string' ? line : ramp[0]);
    for (const [x, y] of pts) {
      const X = x + .5, Y = y + .5;
      let l;
      if (typeof o === 'number') l = o;
      else if (typeof o === 'function') l = o(X, Y);
      else if (o === 'ball') {
        const a = (X - cx) / (w / 2), b = (Y - cy) / (h / 2), z = Math.sqrt(Math.max(0, 1 - Math.min(1, a * a + b * b)));
        l = 2.1 + 2.9 * (-.5 * a - .62 * b + .6 * z) + .25;
      } else {
        l = 3.2 - 1.5 * ((X - cx) / w + (Y - cy) / h) * (o === 'cloth' ? 1.3 : 1);
        if (o !== 'cloth') {
          if (!on(x - 1, y) || !on(x, y - 1)) l += 1;
          if (!on(x + 1, y) || !on(x, y + 1)) l -= 1;
        }
      }
      l += add + (tex ? tex(X, Y) : 0);
      l = Math.max(1, Math.min(5, Math.round(l * 2) / 2));
      const f = Math.floor(l);
      this.set(x, y, f === l ? hex(ramp[f]) : mix(hex(ramp[f]), hex(ramp[f + 1]), .5));
    }
    return this;
  }
  /** 테두리 없는 얇은 선/무늬 */
  l(shape, ramp, lv = 5, clip) { return this.d(shape, ramp, lv, { line: false, clip }); }
  /** 한 점씩: "x,y x,y" */
  px(list, col) { for (const s of list.trim().split(/\s+/)) { const [x, y] = s.split(',').map(Number); this.set(x, y, col); } return this; }
  /** 글자 그림 찍기 */
  stamp(rows, x0, y0, pal) { rows.forEach((r, y) => [...r].forEach((ch, x) => { if (pal[ch]) this.set(x0 + x, y0 + y, pal[ch]); })); return this; }
  /** 좌우 대칭으로 만들기(왼쪽을 오른쪽으로 복사, 조금 어둡게) */
  sym(dark = .12) {
    for (let y = 0; y < N; y++) for (let x = 0; x < N / 2; x++) {
      const c = this.c[y][x];
      this.c[y][N - 1 - x] = c && mix(c, [10, 8, 20], x < 14 ? dark : dark / 3);
    }
    return this;
  }
}
