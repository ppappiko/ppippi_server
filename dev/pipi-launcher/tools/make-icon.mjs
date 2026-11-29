// 삐삐서버 런처 아이콘 생성 (의존성 없음): assets/icon.ico (PNG-in-ICO, 256/48/32/16)
// 도안은 src/Theme.cs 의 Mascot.Grid 와 동일한 오리지널 픽셀 병아리 '삐삐'.
import { writeFileSync, mkdirSync } from 'node:fs';
import { deflateSync } from 'node:zlib';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const GRID = [
  '......yYYy......',
  '.......YY.......',
  '....YYYYYYYY....',
  '...YYYYYYYYYY...',
  '..YYYYYYYYYYYY..',
  '..YYKKYYYYKKYY..',
  '..YYKWYYYYKWYY..',
  '..YPPYOOOOYPPY..',
  '..YYYYYOOYYYYY..',
  '..yYYYYYYYYYYy..',
  '.yyYYYYYYYYYYyy.',
  '.yyYYYYYYYYYYyy.',
  '..yYYYYYYYYYYy..',
  '...yyYYYYYYyy...',
  '....OO....OO....',
  '...OOO....OOO...',
];
const PAL = { Y: [0xff, 0xd2, 0x3f], y: [0xf0, 0xb0, 0x10], O: [0xff, 0x8c, 0x1a], K: [0x22, 0x22, 0x22], W: [0xff, 0xff, 0xff], P: [0xff, 0x9a, 0xa2] };
const OUTLINE = [0x4a, 0x32, 0x10];

// 18x18 셀 (1칸 외곽선 포함)
function cell(x, y) {
  const filled = (a, b) => b >= 0 && b < 16 && a >= 0 && a < 16 && GRID[b][a] !== '.';
  if (filled(x, y)) return [...PAL[GRID[y][x]], 255];
  if (filled(x - 1, y) || filled(x + 1, y) || filled(x, y - 1) || filled(x, y + 1)) return [...OUTLINE, 255];
  return [0, 0, 0, 0];
}

function render(size) {
  const px = new Uint8Array(size * size * 4);
  for (let y = 0; y < size; y++)
    for (let x = 0; x < size; x++) {
      const cx = Math.floor((x * 18) / size) - 1, cy = Math.floor((y * 18) / size) - 1;
      px.set(cell(cx, cy), (y * size + x) * 4);
    }
  return px;
}

const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc32 = (buf) => { let c = 0xffffffff; for (const b of buf) c = CRC[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}
function png(size) {
  const px = render(size);
  const raw = Buffer.alloc(size * (size * 4 + 1));
  for (let y = 0; y < size; y++) { raw[y * (size * 4 + 1)] = 0; Buffer.from(px.buffer, y * size * 4, size * 4).copy(raw, y * (size * 4 + 1) + 1); }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(size, 0); ihdr.writeUInt32BE(size, 4); ihdr[8] = 8; ihdr[9] = 6; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk('IHDR', ihdr), chunk('IDAT', deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

const sizes = [256, 48, 32, 16];
const pngs = sizes.map(png);
const head = Buffer.alloc(6); head.writeUInt16LE(0, 0); head.writeUInt16LE(1, 2); head.writeUInt16LE(sizes.length, 4);
let offset = 6 + 16 * sizes.length;
const dir = Buffer.concat(sizes.map((s, i) => {
  const e = Buffer.alloc(16);
  e[0] = s >= 256 ? 0 : s; e[1] = s >= 256 ? 0 : s; e[2] = 0; e[3] = 0;
  e.writeUInt16LE(1, 4); e.writeUInt16LE(32, 6); e.writeUInt32LE(pngs[i].length, 8); e.writeUInt32LE(offset, 12);
  offset += pngs[i].length;
  return e;
}));
const out = join(here, '..', 'assets', 'icon.ico');
mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, Buffer.concat([head, dir, ...pngs]));
writeFileSync(join(here, '..', 'assets', 'mascot-256.png'), pngs[0]);
console.log('wrote', out);
