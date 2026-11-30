// 홍옥석 (red-orange gem) + 고추 (chili) item textures and the 고추 plant (crop, fully grown) block model — preview only, not registered.
//   node dev/art/make-pepper-ruby.mjs
//   node dev/art/preview-station.mjs --model dev/art/crops/models/item/pepper_plant.json --out dev/art/preview/pepper_plant.png
// Writes dev/art/crops/textures/item/{red_jade.png, pepper.png, pepper_plant.png} (32x32 icons, 16x16 plant atlas) + models/item/pepper_plant.json
import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";
import { fileURLToPath } from "node:url";
const here = path.dirname(fileURLToPath(import.meta.url));
const out = path.join(here, "crops");
fs.mkdirSync(path.join(out, "textures/item"), { recursive: true });
fs.mkdirSync(path.join(out, "models/item"), { recursive: true });

// ---------------------------------------------------------------- tiny png writer
const crcT = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = b => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (t, d) => { const T = Buffer.from(t), l = Buffer.alloc(4), c = Buffer.alloc(4); l.writeUInt32BE(d.length); c.writeUInt32BE(crc(Buffer.concat([T, d]))); return Buffer.concat([l, T, d, c]); };
function png(w, h, px) {   // px: (x, y) -> [r, g, b, a] | null
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const c = px(x, y); if (c) raw.set([c[0], c[1], c[2], c[3] ?? 255], y * (w * 4 + 1) + 1 + x * 4); }
  const ih = Buffer.alloc(13); ih.writeUInt32BE(w, 0); ih.writeUInt32BE(h, 4); ih[8] = 8; ih[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", ih), chunk("IDAT", zlib.deflateSync(raw)), chunk("IEND", Buffer.alloc(0))]);
}
const hex = s => [parseInt(s.slice(1, 3), 16), parseInt(s.slice(3, 5), 16), parseInt(s.slice(5, 7), 16)];
const hash = (a, b, c = 0) => { let h = (a * 374761393 + b * 668265263 + c * 2147483647) >>> 0; h = (h ^ (h >>> 13)) * 1274126177 >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };

// ---------------------------------------------------------------- 홍옥석: round red-orange cabochon, warm glow from the lower right, bright top-left highlight, dark rim
{
  const S = 32, cx = 15.5, cy = 16.5, R = 11.6, ry = 10.6;
  const ramp = ["#5a0d0a", "#8e1a10", "#bf2c14", "#de4a1c", "#f06a26", "#fb9244", "#ffc27a", "#fff0d2"];
  const px = (x, y) => {
    const dx = (x + .5 - cx) / R, dy = (y + .5 - cy) / ry, d = Math.hypot(dx, dy);
    if (d > 1) return null;
    if (d > .9) return hex(ramp[0]);                                     // dark outline
    // dome light: lit from top-left, inner glow (refraction) toward bottom-right
    let v = .55 + .38 * (-dx * .55 - dy * .75) * (1 - d * .4) + .28 * Math.max(0, (dx * .6 + dy * .6) - .25) - .35 * Math.max(0, d - .62);
    v += (hash(x, y, 7) - .5) * .06;
    let i = Math.max(1, Math.min(6, Math.round(v * 6)));
    // facet bands: a few slightly darker diagonal facets for a cut-stone feel
    if (Math.abs(((dx - dy) * 3.2) % 1) < .12 && d < .8) i = Math.max(1, i - 1);
    const hl = Math.hypot(dx + .38, dy + .42);
    if (hl < .13) i = 7; else if (hl < .24) i = Math.max(i, 6);          // specular spot
    if (Math.hypot(dx - .45, dy - .5) < .1) i = Math.max(i, 6);          // small secondary glint
    return hex(ramp[i]);
  };
  fs.writeFileSync(path.join(out, "textures/item/red_jade.png"), png(S, S, px));
}

// ---------------------------------------------------------------- 고추: glossy curved red chili with a green cap and stem (diagonal, tip bottom-left)
{
  const S = 32;
  const R = ["#5e0a0a", "#8f1410", "#c0201a", "#e23a26", "#ff6a4a", "#ffb39a"], G = ["#1f3d14", "#2f6a1e", "#4c9a2a", "#7cc24a"];
  // body: thick curved band along a quadratic curve from (23,9) (top right, cap) to (7,26) (tip)
  const P0 = [22.5, 9.5], P1 = [14, 12], P2 = [7, 26];
  const pts = []; for (let t = 0; t <= 1.0001; t += .01) { const u = 1 - t; pts.push([u * u * P0[0] + 2 * u * t * P1[0] + t * t * P2[0], u * u * P0[1] + 2 * u * t * P1[1] + t * t * P2[1], t]); }
  const px = (x, y) => {
    const X = x + .5, Y = y + .5;
    // stem + cap
    if (X >= 23 && X <= 25 && Y >= 3 && Y <= 8 && Math.abs(X - (24 + (Y - 5) * .2)) < 1) return hex(Y < 5 ? G[1] : G[2]);
    const dc = Math.hypot(X - 23.2, Y - 9.3);
    if (dc < 3.2 && Y < 11.2) return hex(dc > 2.4 ? G[0] : Y < 8.6 ? G[3] : G[2]);
    let best = 1e9, bt = 0, side = 0;
    for (const [qx, qy, t] of pts) { const d = Math.hypot(X - qx, Y - qy); if (d < best) { best = d; bt = t; side = (X - qx) * -.6 + (Y - qy) * -.8; } }
    const rad = 4.2 * (1 - bt * .78) + .6;                                 // tapers to a point
    if (best > rad) return null;
    if (best > rad - .9) return hex(R[0]);                               // outline
    const n = side / rad;                                                // -1 .. 1 across the body (top-left lit)
    let i = n > .45 ? 4 : n > .1 ? 3 : n > -.35 ? 2 : 1;
    if (n > .5 && bt > .08 && bt < .55 && best < rad - 1.4) i = 5;       // glossy streak
    return hex(R[i]);
  };
  fs.writeFileSync(path.join(out, "textures/item/pepper.png"), png(S, S, px));
}

// ---------------------------------------------------------------- 고추 plant (crop, mature): stocky stem, four drooping leaf arms, chunky red peppers hanging under them
const CELLS = { leafDark: "#2c5a1c", leaf: "#3f7f26", leafLight: "#5fa838", stem: "#4a7a2a", stemDark: "#355a1e",
  red: "#d42a1c", redDark: "#9c1a12", redLight: "#f05a3a", cap: "#2f6a1e" };
const names = Object.keys(CELLS);
fs.writeFileSync(path.join(out, "textures/item/pepper_plant.png"), png(16, 16, (x, y) => {
  const i = Math.floor(y / 2) * 8 + Math.floor(x / 2); if (i >= names.length) return [0, 0, 0, 0];
  const c = hex(CELLS[names[i]]), j = (hash(x, y, 3) - .5) * 14; return [c[0] + j, c[1] + j, c[2] + j].map(v => Math.max(0, Math.min(255, Math.round(v))));
}));
const uv = n => { const i = names.indexOf(n); if (i < 0) throw new Error(n); const x = (i % 8) * 2, y = Math.floor(i / 8) * 2; return [x + .3, y + .3, x + 1.7, y + 1.7]; };
const el = [];
const box = (f, t, col, rot) => {
  const c = typeof col === "string" ? { all: col } : col, faces = {};
  for (const [k, v] of Object.entries({ north: c.n, south: c.s, east: c.e, west: c.w, up: c.top, down: c.bottom })) faces[k] = { uv: uv(v ?? c.all), texture: "#0" };
  const e = { from: f.map(v => +v.toFixed(3)), to: t.map(v => +v.toFixed(3)), faces };
  if (rot) e.rotation = { axis: rot[0], angle: rot[1], origin: rot[2] };
  el.push(e);
};
const C = 8;
// one central stem with pepper leaves along it and three peppers hanging from it
box([C - .6, 0, C - .6], [C + .6, 11, C + .6], { all: "stem", n: "stemDark", w: "stemDark", top: "leaf" });
// pointed pepper leaves: a broad base slab + a narrower tip slab, sloping up 22.5 deg away from the stem
const leaf = (ax, s, h, L, W) => {
  const P = (along, side) => ax === "x" ? [C + s * along, C + side] : [C + side, C + s * along];
  const rot = ax === "x" ? ["z", s * 22.5, [C, h, C]] : ["x", -s * 22.5, [C, h, C]];
  const [x0, z0] = P(.5, -W), [x1, z1] = P(L * .65, W);
  box([Math.min(x0, x1), h - .25, Math.min(z0, z1)], [Math.max(x0, x1), h + .25, Math.max(z0, z1)], { all: "leaf", top: "leafLight", bottom: "leafDark" }, rot);
  const [x2, z2] = P(L * .6, -W * .55), [x3, z3] = P(L, W * .55);
  box([Math.min(x2, x3), h - .25, Math.min(z2, z3)], [Math.max(x2, x3), h + .25, Math.max(z2, z3)], { all: "leafDark", top: "leaf" }, rot);
};
leaf("x", -1, 4.5, 5.2, 1.3); leaf("z", 1, 5.5, 5.2, 1.3);      // lower pair
leaf("z", -1, 7.5, 4.6, 1.2); leaf("x", 1, 8.2, 4.6, 1.2);      // middle pair
leaf("x", -1, 10, 3.6, 1.0); leaf("z", 1, 10.4, 3.6, 1.0);      // top pair
box([C - 1, 11, C - 1], [C + 1, 12.2, C + 1], { all: "leaf", top: "leafLight" });   // top bud
// three peppers on short twigs: each = twig, green cap, long red body, narrow tip (hanging down)
const pepper = (dx, dz, y) => {
  const px = C + dx, pz = C + dz;
  box([Math.min(C, px) - .25, y - .2, Math.min(C, pz) - .25], [Math.max(C, px) + .25, y + .3, Math.max(C, pz) + .25], "stem");
  box([px - .55, y - .9, pz - .55], [px + .55, y, pz + .55], "cap");
  box([px - .8, y - 3.6, pz - .8], [px + .8, y - .9, pz + .8], { all: "red", top: "redDark", s: "redLight", e: "redLight" });
  box([px - .45, y - 5, pz - .45], [px + .45, y - 3.6, pz + .45], { all: "redDark", s: "red", e: "red" });
};
pepper(2.6, -.6, 8.0);   // right
pepper(-.6, 2.6, 9.4);   // left, higher
pepper(1.9, 1.9, 5.6);   // front, lowest
fs.writeFileSync(path.join(out, "models/item/pepper_plant.json"), JSON.stringify({
  textures: { "0": "pipifacilities:item/pepper_plant", particle: "pipifacilities:item/pepper_plant" }, elements: el,
}));
console.log("ok", el.length, "elements");
