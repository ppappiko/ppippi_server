// Small animated GIF writer (one palette for the whole film, no dithering so the pixel art stays clean).
import fs from "node:fs";
export function gif(file, frames, delay = 5) {
  const { w, h } = frames[0], count = new Map();
  for (const f of frames) for (let i = 0; i < w * h * 4; i += 4) { const k = (f.px[i] >> 3) << 10 | (f.px[i + 1] >> 3) << 5 | f.px[i + 2] >> 3; count.set(k, (count.get(k) ?? 0) + 1); }
  let boxes = [[...count].map(([k, n]) => [[k >> 10, k >> 5 & 31, k & 31], n ** .6])];
  const span = b => { let s = 0, a = 0; for (let c = 0; c < 3; c++) { const v = b.map(e => e[0][c]), d = Math.max(...v) - Math.min(...v); if (d > s) { s = d; a = c; } } return [s, a]; };
  let info = boxes.map(b => [...span(b), b.reduce((s, e) => s + e[1], 0)]);
  while (boxes.length < 256) { let bi = -1, bs = 0; info.forEach(([s, , n], i) => { const v = s * Math.sqrt(n); if (s > 0 && v > bs) { bs = v; bi = i; } }); if (bi < 0) break;
    const b = boxes[bi], a = info[bi][1]; b.sort((x, y) => x[0][a] - y[0][a]); let t = 0, i = 0; const half = info[bi][2] / 2; while (i < b.length - 1 && t < half) t += b[i++][1]; i = Math.max(1, i);
    while (i < b.length && b[i][0][a] === b[i - 1][0][a]) i++; if (i >= b.length) { i = b.length - 1; while (i > 1 && b[i][0][a] === b[i - 1][0][a]) i--; }
    const p = [b.slice(0, i), b.slice(i)]; boxes.splice(bi, 1, ...p); info.splice(bi, 1, ...p.map(q => [...span(q), q.reduce((s, e) => s + e[1], 0)])); }
  const pal = Buffer.alloc(768), map = new Uint8Array(32768);
  boxes.forEach((b, i) => { const n = b.reduce((s, e) => s + e[1], 0); for (let c = 0; c < 3; c++) pal[i * 3 + c] = Math.min(255, Math.round(b.reduce((s, e) => s + (e[0][c] * 8.226) * e[1], 0) / n)); for (const [k] of b) map[k[0] << 10 | k[1] << 5 | k[2]] = i; });
  const out = [Buffer.from("GIF89a"), Buffer.from([w & 255, w >> 8, h & 255, h >> 8, 0xf7, 0, 0]), pal, Buffer.from([0x21, 0xff, 11, ...Buffer.from("NETSCAPE2.0"), 3, 1, 0, 0, 0])];
  for (const f of frames) {
    out.push(Buffer.from([0x21, 0xf9, 4, 4, delay & 255, delay >> 8, 0, 0, 0x2c, 0, 0, 0, 0, w & 255, w >> 8, h & 255, h >> 8, 0, 8]));
    const bytes = []; let acc = 0, nb = 0, size = 9, next = 258, dict = new Map(); const put = c => { acc |= c << nb; nb += size; while (nb >= 8) { bytes.push(acc & 255); acc >>>= 8; nb -= 8; } };
    put(256); let cur = -1;
    for (let i = 0; i < w * h; i++) { const o = i * 4, c = map[(f.px[o] >> 3) << 10 | (f.px[o + 1] >> 3) << 5 | f.px[o + 2] >> 3]; if (cur < 0) { cur = c; continue; }
      const k = cur << 8 | c, d = dict.get(k); if (d !== undefined) { cur = d; continue; }
      put(cur); if (next < 4096) { dict.set(k, next++); if (next > 1 << size && size < 12) size++; } else { put(256); dict = new Map(); next = 258; size = 9; } cur = c; }
    put(cur); put(257); if (nb) bytes.push(acc & 255);
    for (let i = 0; i < bytes.length; i += 255) { const s = bytes.slice(i, i + 255); out.push(Buffer.from([s.length, ...s])); } out.push(Buffer.from([0]));
  }
  out.push(Buffer.from([0x3b])); fs.writeFileSync(file, Buffer.concat(out));
}
