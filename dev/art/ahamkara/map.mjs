// 아함카라 raid map as plain block data (dev/plans/ahamkara-raid.md). One source for the pictures, the checks and the game file.
//   tower(): 우물 (the dragon's shaft) with 시작 바닥, 붉은 방 / 푸른 방 on two storeys and the 합류 층 on top. The dive goes from the top back to the start.
//   maw():   용의 입속 and the heart run (심장런) up to the altar.
//   within(): 심장 속, the room for carriers whose time is over.
// x east, y up, z south. s = -1 붉은 방 (west), +1 푸른 방 (east).
export const Y0 = 48, Y1 = 60, Y2 = 100, YM = 150, SR = 20, ARENA = 48, LIFT = 57, WIN = 15; // floor blocks, shaft radius, arena radius, lift centre |x|, half window
export const h3 = (x, y, z = 0) => { let h = Math.imul(x | 0, 73856093) ^ Math.imul(y | 0, 19349663) ^ Math.imul(z | 0, 83492791); h ^= h >>> 13; h = Math.imul(h, 0x5bd1e995); h ^= h >>> 15; return h & 0x7fffffff; };
export class Grid {
  constructor(name, lo, hi) { Object.assign(this, { name, lo, hi, n: hi.map((v, i) => v - lo[i] + 1), pal: ["air"], id: new Map([["air", 0]]), mark: {} }); this.d = new Uint16Array(this.n[0] * this.n[1] * this.n[2]); }
  ix(x, y, z) { x -= this.lo[0]; y -= this.lo[1]; z -= this.lo[2]; return x < 0 || y < 0 || z < 0 || x >= this.n[0] || y >= this.n[1] || z >= this.n[2] ? -1 : (y * this.n[2] + z) * this.n[0] + x; }
  p(s) { let i = this.id.get(s); if (i === undefined) { i = this.pal.length; this.pal.push(s); this.id.set(s, i); } return i; }
  set(x, y, z, s) { const i = this.ix(x, y, z); if (i < 0) throw new Error(`${this.name}: ${s} outside at ${x} ${y} ${z}`); this.d[i] = this.p(s); }
  get(x, y, z) { const i = this.ix(x, y, z); return i < 0 ? "air" : this.pal[this.d[i]]; }
  box(a, b, f) { for (let y = Math.min(a[1], b[1]); y <= Math.max(a[1], b[1]); y++) for (let z = Math.min(a[2], b[2]); z <= Math.max(a[2], b[2]); z++) for (let x = Math.min(a[0], b[0]); x <= Math.max(a[0], b[0]); x++) { const s = typeof f === "function" ? f(x, y, z) : f; if (s) this.set(x, y, z, s); } }
  disc(cx, cz, r, y0, y1, f) { const R = Math.ceil(r); this.box([cx - R, y0, cz - R], [cx + R, y1, cz + R], (x, y, z) => { const d = Math.hypot(x - cx, z - cz); return d <= r + .3 ? typeof f === "function" ? f(x, y, z, d) : f : null; }); }
}
/** places of the symbol stands in a room: distance from the shaft, z */
export const STANDS = [[27, -15], [27, -9], [27, 4], [27, 18], [33, -17], [33, 17], [37, -6], [37, 6], [40, 0], [40, -17], [40, 17], [44, -10], [42, 4], [51, -17], [36, 13]];
const pick = (list, x, y, z, s = 0) => list[h3(x + s, y, z) % list.length];
const DARK = ["deepslate_tiles", "deepslate_tiles", "deepslate_bricks", "polished_blackstone_bricks", "cracked_deepslate_tiles", "polished_blackstone_bricks"];
const ROOM = { // wall, trim, floor, accent, cloth, light
  "-1": { wall: ["red_nether_bricks", "red_nether_bricks", "nether_bricks", "red_nether_bricks"], beam: "stripped_crimson_stem", plank: "crimson_planks", floor: ["polished_blackstone", "nether_bricks", "polished_blackstone_bricks"], accent: "red_terracotta", cloth: "red_wool", light: "ochre_froglight", lamp: "lantern[hanging=true]" },
  "1": { wall: ["dark_prismarine", "dark_prismarine", "prismarine_bricks", "dark_prismarine"], beam: "stripped_warped_stem", plank: "warped_planks", floor: ["polished_deepslate", "deepslate_tiles", "deepslate_bricks"], accent: "cyan_terracotta", cloth: "light_blue_wool", light: "pearlescent_froglight", lamp: "soul_lantern[hanging=true]" },
};
const SILK = ["blue_wool", "red_wool", "yellow_wool", "white_wool", "black_wool"];
/** wish cloth: strip hanging from (x, y, z) */
const silk = (g, x, y, z, len, w) => { for (let q = 0; q < len; q++) if (g.get(x, y - q, z) === "air") g.set(x, y - q, z, w); };
const lampOn = (g, x, y, z, len, lamp) => { for (let q = 0; q < len; q++) g.set(x, y - q, z, "chain[axis=y]"); g.set(x, y - len, z, lamp); };

export function tower() {
  const g = new Grid("tower", [-72, 42, -56], [72, 200, 56]), A = "air", M = g.mark = { start: [], plates: [], lifts: [], rooms: [], pillars: [] };
  // ---------------------------------------------------------------- shells first, then everything is carved out of them
  g.disc(0, 0, SR + 4, Y0 - 4, YM, (x, y, z, d) => pick(DARK, x, y, z));
  for (const s of [-1, 1]) {
    const R = ROOM[s];
    g.box([s * 21, Y0 - 3, -5], [s * 63, Y0 + 7, 5], (x, y, z) => pick(DARK, x, y, z)); g.box([s * 52, Y0 - 3, -23], [s * 63, Y1, 5], (x, y, z) => pick(DARK, x, y, z)); // way up from the start floor
    for (const F of [Y1, Y2]) { g.box([s * 12, F - 3, -25], [s * 66, F + 31, 25], (x, y, z) => Math.hypot(x, z) <= SR + 4.3 ? null : pick(R.wall, x, y, z)); g.box([s * 48, F + 3, 24], [s * 63, F + 17, 38], (x, y, z) => pick(DARK, x, y, z)); }
    g.box([s * 53, Y1 - 3, -4], [s * 61, YM + 9, 4], (x, y, z) => pick(DARK, x, y, z));
  }
  g.disc(0, 0, ARENA + 4, YM - 4, YM + 14, (x, y, z) => pick(DARK, x, y, z));
  const domeH = d => 13 + 30 * Math.sqrt(Math.max(0, 1 - (d / (ARENA + 1.5)) ** 2));
  g.disc(0, 0, ARENA + 4, YM + 15, YM + 46, (x, y, z, d) => y <= YM + domeH(Math.max(0, d - 3)) + 2 ? pick(DARK, x, y, z) : null);
  // ---------------------------------------------------------------- 우물
  g.disc(0, 0, SR, Y0 + 1, YM + 1, A);
  const cz = 2 * Math.PI * (SR + 1);
  for (let y = Y0 + 1; y < YM; y++) for (let a = 0; a < 360; a += 1) { const x = Math.round(Math.cos(a * Math.PI / 180) * (SR + 1)), z = Math.round(Math.sin(a * Math.PI / 180) * (SR + 1)); if (g.get(x, y, z) === A) continue; const q = (y - Y0) % 10; if (q === 0) g.set(x, y, z, h3(x, 1, z) % 6 ? "gilded_blackstone" : "gold_block"); else if (q === 5 && a % 30 === 0) g.set(x, y, z, "shroomlight"); else if (q === 1 || q === 9) g.set(x, y, z, "red_nether_bricks"); }
  // cloths along the wall, turning with the height so the fall reads as movement
  for (let y = Y0 + 16; y < YM - 6; y += 6) for (let k = 0; k < 5; k++) { const a = (k * 72 + y * 5.5) * Math.PI / 180, x = Math.round(Math.cos(a) * (SR - .4)), z = Math.round(Math.sin(a) * (SR - .4)); if (Math.abs(z) > WIN + 1 || (y > YM - 12) || (y > Y1 + 30 && y < Y2 - 6)) silk(g, x, y, z, 5, SILK[k]); }
  // ---------------------------------------------------------------- 시작 바닥: six plates, wish mandala
  g.disc(0, 0, SR, Y0, Y0, (x, y, z, d) => { const a = Math.atan2(z, x) * 180 / Math.PI, ray = Math.abs(((a + 360 + 18) % 36) - 18) * d * Math.PI / 180; return d < 3.4 ? "gold_block" : Math.abs(d - 5) < .6 || Math.abs(d - 15.5) < .6 ? "gilded_blackstone" : Math.abs(d - 18.5) < .6 ? (h3(x, 2, z) % 4 ? "red_terracotta" : "ochre_froglight") : ray < .7 && d < 15 ? "red_nether_bricks" : pick(["polished_blackstone", "polished_blackstone_bricks", "polished_deepslate"], x, y, z); });
  for (let q = 0; q < 6; q++) { const a = (q * 60 + 30) * Math.PI / 180, x = Math.round(Math.cos(a) * 11), z = Math.round(Math.sin(a) * 11); g.box([x - 1, Y0, z - 1], [x + 1, Y0, z + 1], "gold_block"); g.set(x, Y0, z, "ochre_froglight"); M.plates.push([x, Y0 + 1, z]); }
  for (let q = 0; q < 6; q++) M.start.push([-5 + q * 2, Y0 + 1, 16]);
  // ---------------------------------------------------------------- 붉은 방 / 푸른 방, two storeys
  for (const s of [-1, 1]) {
    const R = ROOM[s], X = v => s * v, box = (a, b, f) => g.box([X(a[0]), a[1], a[2]], [X(b[0]), b[1], b[2]], f), put = (x, y, z, b) => g.set(X(x), y, z, b), out = s > 0 ? "east" : "west", inn = s > 0 ? "west" : "east";
    // start floor -> door -> under the lift -> stairs to the back corner of the first storey
    box([19, Y0 + 1, -2], [59, Y0 + 5, 2], A); box([19, Y0, -2], [59, Y0, 2], (x, y, z) => z === 0 ? "gilded_blackstone" : pick(R.floor, x, y, z)); box([21, Y0 + 5, -2], [24, Y0 + 5, 2], (x, y, z) => Math.abs(z) === 2 ? R.beam : null);
    for (let x = 28; x < 56; x += 7) { for (const z of [-2, 2]) box([x, Y0 + 1, z], [x, Y0 + 5, z], R.beam); box([x, Y0 + 5, -1], [x, Y0 + 5, 1], R.beam); put(x + 3, Y0 + 5, 0, R.lamp); }
    box([55, Y0 + 1, -6], [59, Y0 + 5, -2], A); box([55, Y0, -6], [59, Y0, -2], (x, y, z) => pick(R.floor, x, y, z));
    for (const F of [Y1, Y2]) {
      const up = F === Y2, room = { side: s < 0 ? "red" : "blue", floor: up ? 2 : 1, y: F + 1, symbols: [] }; M.rooms.push(room);
      box([23, F + 1, -21], [62, F + 27, 21], A);
      box([23, F, -21], [62, F, 21], (x, y, z) => { const ax = Math.abs(x), b = Math.max(Math.abs(ax - 40), Math.abs(z)); return b === 9 || (b === 14 && h3(x, 5, z) % 3) ? "gilded_blackstone" : (ax - 40) ** 2 + z * z < 8 ? R.accent : (ax + z + 60) % 6 === 0 && b > 9 ? R.accent : pick(R.floor, x, y, z); });
      // the great window onto the shaft
      const arch = z => F + 26 - Math.max(0, Math.abs(z) - 7) ** 2 * .17;
      box([12, F + 1, -WIN], [24, F + 27, WIN], (x, y, z) => { const r = Math.hypot(x, z); return r > SR - .5 && y > F + 2 && y <= arch(z) ? A : null; });
      box([21, F + 1, -WIN - 2], [24, F + 27, WIN + 2], (x, y, z) => { const ax = Math.abs(x), az = Math.abs(z); if (ax < 23 || g.get(x, y, z) === A) return null; return y === F + 2 ? "gold_block" : y <= F + 1 ? "chiseled_polished_blackstone" : az <= WIN + 1 && y <= arch(z) + 2 ? (y + az) % 4 ? "gilded_blackstone" : "gold_block" : null; });
      room.window = { x: X(23), y: [F + 3, F + 26], z: [-WIN, WIN] }; room.boss = [X(13), F + 1, 0];
      // pilasters and beams, four free pillars for cover
      for (const z of [-21, 21]) for (let x = 26; x <= 50; x += 3) box([x, F + 1, z], [x, F + 5, z], R.beam);
      for (const z of [-21, 21]) { box([26, F + 5, z], [50, F + 5, z], "gilded_blackstone"); for (const x of [26, 38, 50]) box([x, F + 6, z], [x, F + 27, z], R.beam); box([24, F + 16, z], [61, F + 16, z], (x, y, b) => Math.abs(x) % 6 === 2 ? R.light : R.plank); box([24, F + 25, z], [61, F + 25, z], (x) => Math.abs(x) % 9 === 4 ? R.light : null); }
      for (const [x, z] of [[33, -11], [33, 11], [47, -11], [47, 11]]) { const cut = up && x === 33 ? 9 : 27; box([x - 1, F + 1, z - 1], [x + 1, F + cut, z + 1], (a, y, b) => y === F + 1 || y === F + 5 ? "gold_block" : y === F + cut && cut < 27 && h3(a, y, b) % 2 ? null : a === X(x) || b === z ? R.beam : "chiseled_polished_blackstone"); if (cut < 27) for (const [a, b] of [[2, 0], [2, 1], [-2, -1]]) put(x + a, F + 1, z + b, "cracked_polished_blackstone_bricks"); else for (const [a, b] of [[2, 0], [-2, 0], [0, 2], [0, -2]]) { put(x + a, F + 7, z + b, R.light); } }
      for (let x = 27; x <= 59; x += 8) { box([x, F + 27, -21], [x, F + 27, 21], R.beam); for (const z of [-16, -5, 5, 16]) if (!(x > 50 && Math.abs(z) < 6)) lampOn(g, X(x), F + 26, z, x > 50 ? 13 : 9 + h3(x, F, z) % 4, R.lamp); if (x < 50) for (const z of [-19, -8, 8, 19]) silk(g, X(x + 3), F + 27, z, 7 + h3(x, z, F) % 6, z % 2 ? R.cloth : SILK[h3(x, z, 3) % 5]); }
      // no stands (user 2026-12-22): the symbols float low over the bare floor at new random places each time (AhamkaraGate.pickSpots).
      // STANDS here is only one sample layout for the films and the map checks.
      for (const [x, z] of STANDS) room.symbols.push([X(x) + .5, F + 1.6, z + .5, "cam"]);
      // 유리 전망대: raised corner; the symbol column stands in a sealed niche behind dark glass that only this platform can see
      box([48, F + 1, 12], [62, F + 5, 21], (x, y, z) => y === F + 5 ? R.plank : pick(R.wall, x, y, z)); box([48, F + 6, 12], [62, F + 6, 12], "polished_blackstone_wall"); box([48, F + 6, 13], [48, F + 6, 21], "polished_blackstone_wall");
      for (let q = 0; q < 5; q++) { box([61, F + 1 + q, 7 + q], [62, F + 1 + q, 7 + q], "polished_blackstone_brick_stairs[facing=south]"); if (q) box([61, F + 1, 7 + q], [62, F + q, 7 + q], (x, y, z) => pick(R.wall, x, y, z)); } box([61, F + 6, 12], [62, F + 6, 12], A);
      // only from up here the lit symbol shows (AhamkaraGate); the old dark-glass niche behind it was taken out (user 2026-12-22)
      for (const x of [53, 57, 61]) put(x, F + 6, 12, R.light);
      // 정해진 기둥: the pillar by the platform ends at F+11, stairs climb to it; only from its top the lit symbol shows (AhamkaraGate.onPerch)
      box([46, F + 12, 10], [48, F + 26, 12], A); box([46, F + 11, 10], [48, F + 11, 12], (x, y, z) => Math.abs(x) === 47 && z === 11 ? "gilded_blackstone" : R.plank);
      for (let i = 0; i < 6; i++) { const z = 17 - i; if (i) box([49, F + 6, z], [49, F + 5 + i, z], (x, y, q) => pick(R.wall, x, y, q)); put(49, F + 6 + i, z, "polished_blackstone_brick_stairs[facing=north]"); }
      room.perch = [X(47) + .5, F + 12, 11.5];
      room.column = [X(56) + (s > 0 ? 0 : 1), F + 9, 34, "north"]; room.view = [X(56), F + 6, 20];
      // lift
      box([54, F + 1, -3], [60, F + 27, 3], (x, y, z) => { const e = Math.abs(Math.abs(x) - LIFT) === 3, f = Math.abs(z) === 3; return e && f ? "gold_block" : e || f ? (y > F + 6 ? pick(R.wall, x, y, z) : R.plank) : null; });
      box([54, F + 1, -1], [54, F + 5, 1], A); box([54, F + 6, -2], [54, F + 6, 2], "gold_block"); M.lifts.push({ side: s, y: F + 1 });
      if (!up) { // stairs come up here
        box([55, F - 2, -20], [59, F + 4, -6], A); for (let q = 0; q < 12; q++) { box([55, Y0 + 1 + q, -7 - q], [59, Y0 + 1 + q, -7 - q], "polished_blackstone_brick_stairs[facing=north]"); box([55, Y0, -7 - q], [59, Y0 + q, -7 - q], (x, y, z) => pick(DARK, x, y, z)); box([55, Y0 + 2 + q, -7 - q], [59, Math.min(F + 4, Y0 + 7 + q), -7 - q], A); }
        box([55, F, -20], [59, F, -19], (x, y, z) => pick(R.floor, x, y, z)); box([54, F + 1, -18], [54, F + 1, -5], "polished_blackstone_wall"); box([60, F + 1, -18], [60, F + 1, -5], "polished_blackstone_wall"); box([54, F + 1, -5], [60, F + 1, -5], "polished_blackstone_wall");
        for (const z of [-9, -14]) put(54, F + 2, z, s < 0 ? "lantern" : "soul_lantern");
      } else for (const [x, z, r] of [[57, -14, 3], [43, -6, 2], [51, 7, 2]]) for (let a = -r; a <= r; a++) for (let b = -r; b <= r; b++) for (let y = 0; y < Math.round((r + .4 - Math.hypot(a, b)) * 1.1); y++) put(x + a, F + 1 + y, z + b, pick([...R.wall, "gilded_blackstone"], a, y, b)); // rubble on the older storey
    }
    // lift tube all the way to the top and the way into the arena
    g.box([X(LIFT) - 2, Y1 + 1, -2], [X(LIFT) + 2, YM + 6, 2], A); g.box([X(LIFT) - 2, Y1, -2], [X(LIFT) + 2, Y1, 2], (x, y, z) => Math.abs(x) === LIFT && z === 0 ? "ochre_froglight" : "gold_block");
    for (let y = Y1 + 12; y < YM; y += 8) for (const z of [-3, 3]) put(LIFT, y, z, R.light);
    box([44, YM + 1, -2], [54, YM + 6, 2], A); box([49, YM, -2], [54, YM, 2], (x, y, z) => z === 0 ? "gilded_blackstone" : pick(R.floor, x, y, z)); M.lifts.push({ side: s, y: YM + 1 });
  }
  // ---------------------------------------------------------------- 합류 층
  g.disc(0, 0, ARENA, YM + 1, YM + 46, (x, y, z, d) => y <= YM + domeH(d) ? A : null);
  g.disc(0, 0, ARENA, YM, YM, (x, y, z, d) => {
    if (d <= SR + .3) return A; const a = (Math.atan2(z, x) * 180 / Math.PI + 360 + 18) % 36 - 18, t = Math.abs(a) * d * Math.PI / 180, k = Math.floor(((Math.atan2(z, x) * 180 / Math.PI + 378) % 360) / 36);
    if (d < SR + 2.3) return h3(x, 3, z) % 5 ? "gilded_blackstone" : "gold_block"; if (Math.abs(d - 45) < .6) return h3(x, 4, z) % 5 ? "gilded_blackstone" : "ochre_froglight";
    const eye = Math.hypot(d - 36, t); if (eye < 1.5) return "ochre_froglight"; if (eye < 2.6) return "black_concrete"; if (eye < 3.6) return "gold_block"; // ten plumes with their eyes, like the fan of the dragon
    const w = d < 41.5 ? 1.2 + (d - 22) * .24 : Math.max(0, (44.5 - d) * 1.9); if (t < .7 && d < 33) return "gold_block"; if (t < w) return t > w - 1 ? "red_terracotta" : pick(["red_nether_bricks", "crimson_planks", "red_nether_bricks"], x, y, z);
    return pick(["polished_blackstone", "polished_blackstone_bricks", "polished_deepslate", "polished_blackstone_bricks"], x, y, z);
  });
  g.disc(0, 0, SR + 1, YM + 1, YM + 1, (x, y, z, d) => d > SR + .3 && Math.abs(z) > 5 && Math.abs(x) > 5 ? "polished_blackstone_brick_slab[type=bottom]" : null);
  for (let q = 0; q < 10; q++) { const a = (q * 36 + 18) * Math.PI / 180, c = Math.cos(a), n = Math.sin(a), x = Math.round(c * 42), z = Math.round(n * 42), top = YM + Math.floor(domeH(42)); // ten pillars between the plumes
    g.box([x - 2, YM + 1, z - 2], [x + 2, top + 1, z + 2], (X, y, Z) => { const e = Math.abs(X - x) === 2, f = Math.abs(Z - z) === 2; if (e && f) return null; const h = y - YM; return h < 3 || h > top - YM - 2 ? "chiseled_polished_blackstone" : h === 3 || h === 9 ? "gold_block" : h === 10 && (e || f) ? "shroomlight" : h === top - YM - 3 || h === top - YM - 6 ? "gold_block" : h > top - YM - 6 ? ((X + Z) % 2 ? "warped_planks" : "dark_prismarine") : e || f ? "red_concrete" : "polished_blackstone_bricks"; }); M.pillars.push([x, YM + 1, z]);
    for (let k = 0; k < 3; k++) { const b = a + (k - 1) * .16, X = Math.round(Math.cos(b) * 33), Z = Math.round(Math.sin(b) * 33), t = YM + Math.floor(domeH(33)); silk(g, X, t, Z, 9 + (k === 1 ? 5 : 0), SILK[(q + k) % 5]); }
    lampOn(g, Math.round(c * 27), YM + Math.floor(domeH(27)), Math.round(n * 27), 14, "lantern[hanging=true]"); }
  // five black monoliths to hide behind when the dragon breathes fire
  M.covers = []; for (let q = 0; q < 10; q += 2) { const a = (q * 36 + 18) * Math.PI / 180, x = Math.round(Math.cos(a) * 31), z = Math.round(Math.sin(a) * 31); g.box([x - 3, YM + 1, z - 3], [x + 3, YM + 8, z + 3], (X, y, Z) => { const dx = X - x, dz = Z - z, o = dx * Math.cos(a) + dz * Math.sin(a), t = -dx * Math.sin(a) + dz * Math.cos(a), h = y - YM; return Math.abs(o) < 1.1 && Math.abs(t) < 2.6 && h <= 8 - Math.abs(t + 1) * .9 ? h === 1 ? "gilded_blackstone" : h3(X, y, Z) % 7 ? "obsidian" : "crying_obsidian" : null; }); M.covers.push([x, YM + 1, z]); }
  // dome: gold ribs up to a moon
  for (let d = 0; d <= ARENA; d += .5) for (let q = 0; q < 10; q++) { const a = q * 36 * Math.PI / 180, x = Math.round(Math.cos(a) * d), z = Math.round(Math.sin(a) * d); let y = YM + Math.floor(domeH(Math.hypot(x, z))) + 1; if (d < 12) continue; g.set(x, y, z, Math.round(d * 2) % 14 < 2 ? "shroomlight" : Math.round(d * 2) % 14 < 4 ? "gold_block" : "gilded_blackstone"); }
  for (let q = 0; q < 40; q++) { const a = q * 9 * Math.PI / 180; g.set(Math.round(Math.cos(a) * 48.6), YM + 9, Math.round(Math.sin(a) * 48.6), q % 4 === 2 ? "shroomlight" : "gilded_blackstone"); }
  g.disc(0, 0, 11, YM + 40, YM + 46, (x, y, z, d) => g.get(x, y, z) !== A && g.get(x, y - 1, z) === A ? d < 8 ? "pearlescent_froglight" : "gold_block" : null);
  M.boss = [0, YM - 1, -5]; M.arena = [[-6, YM + 1, -34], [6, YM + 1, -34]];
  for (let y = Y0 + 12; y < YM; y += 8) for (let q = 0; q < 6; q++) { const a = (q * 60 + y * 7) * Math.PI / 180, x = Math.round(Math.cos(a) * 17), z = Math.round(Math.sin(a) * 17); if (g.get(x, y, z) === A) g.set(x, y, z, "light[level=9]"); }
  return finish(g, 13);
}

/** 입속 + 심장런. The run is a polyline of floor points; every part has its own look */
export const RUN = [[0, 62, 24], [6, 62, 46], [26, 64, 62], [52, 66, 58], [74, 68, 66], [92, 68, 66], [132, 68, 66], [150, 68, 66], [186, 68, 66], [200, 68, 66], [208, 70, 78], [208, 84, 106], [208, 84, 113], [199, 84, 122], [186, 84, 122], [134, 84, 122], [130, 88, 122], [100, 88, 122]];
export function maw() {
  const g = new Grid("maw", [-26, 40, -54], [236, 122, 152]), A = "air", M = g.mark = {};
  const FLESH = ["nether_wart_block", "red_terracotta", "nether_wart_block", "netherrack", "red_concrete_powder"].filter(v => !/powder/.test(v)), PALE = ["pink_terracotta", "red_terracotta", "pink_terracotta"], fl = (x, y, z) => pick(FLESH, x, y, z);
  const along = (pts, step, f) => { let L = 0; for (let i = 1; i < pts.length; i++) { const a = pts[i - 1], b = pts[i], n = Math.hypot(b[0] - a[0], b[2] - a[2]), dx = (b[0] - a[0]) / n, dz = (b[2] - a[2]) / n; for (let t = 0; t < n; t += step) f(a[0] + dx * t, a[1] + (b[1] - a[1]) * t / n, a[2] + dz * t, dx, dz, L + t, i - 1); L += n; } return L; };
  const ell = (c, r, f) => g.box(c.map((v, i) => Math.floor(v - r[i])), c.map((v, i) => Math.ceil(v + r[i])), (x, y, z) => ((x - c[0]) / r[0]) ** 2 + ((y - c[1]) / r[1]) ** 2 + ((z - c[2]) / r[2]) ** 2 <= 1 ? f(x, y, z) : null);
  const solid = (x, y, z) => g.get(x, y, z) === A ? fl(x, y, z) : null;
  // shells
  const THROAT = [[0, 70, -38], [0, 70, -26], [0, 66, -14], [0, 62, -2]];
  ell([0, 74, -36], [19, 18, 17], solid); along(THROAT, 1, (x, y, z) => ell([x, y + 4, z], [11, 11, 11], solid)); ell([0, 68, 8], [22, 17, 22], solid);
  along(RUN.slice(0, 6), 1, (x, y, z) => ell([x, y + 4, z], [11, 10, 11], solid));
  g.box([90, 41, 40], [136, 98, 92], (x, y, z) => ((z - 66) / 27) ** 2 + ((y - 69) / 29) ** 2 <= 1 ? solid(x, y, z) : null);
  g.box([134, 63, 50], [202, 86, 82], (x, y, z) => pick(DARK, x, y, z)); g.box([190, 63, 56], [218, 96, 92], (x, y, z) => pick(DARK, x, y, z)); g.disc(208, 122, 26, 74, 121, (x, y, z, d) => y <= 116 - (d / 26) ** 2 * 18 ? pick(DARK, x, y, z) : null); g.box([199, 63, 80], [217, 108, 110], (x, y, z) => pick(DARK, x, y, z));
  g.box([124, 79, 112], [192, 101, 132], (x, y, z) => pick(DARK, x, y, z)); g.disc(100, 122, 26, 79, 121, (x, y, z, d) => y <= 120 - (d / 26) ** 2 * 18 ? pick(DARK, x, y, z) : null);
  // ---- mouth: hall behind the teeth, tongue as the way in
  ell([0, 74, -36], [16, 15, 14], () => A); along(THROAT, 1, (x, y, z) => ell([x, y + 4, z], [7.5, 8, 7.5], (X, Y, Z) => Y > y ? A : null)); ell([0, 68, 8], [18, 13, 18], (x, y, z) => y > 62 ? A : null);
  g.box([-16, 60, -50], [16, 70, -26], (x, y, z) => g.get(x, y, z) === A ? pick(PALE, x, y, z) : null);
  along(THROAT, .5, (x, y, z, dx, dz, L) => { for (let w = -4; w <= 4; w++) { const X = Math.round(x + w), Y = Math.round(y), Z = Math.round(z); for (let q = 0; q < 3; q++) if (g.get(X, Y - q, Z) === A || q === 0) g.set(X, Y - q, Z, Math.abs(w) < 1 ? "red_terracotta" : pick(PALE, X, Y, Z)); for (let q = 1; q < 5; q++) if (g.get(X, Y + q, Z) !== A) g.set(X, Y + q, Z, A); } });
  for (let q = 0; q < 14; q++) { const a = (q + .5) / 14 * Math.PI, x = Math.round(Math.cos(a) * 13), z = Math.round(-38 - Math.sin(a) * 9), h = 5 + h3(q, 1) % 3; for (let y = 0; y < h; y++) for (let e = 0; e < 2; e++) if (!(y > h - 3 && e)) { g.set(x + e, 71 + y, z, "bone_block[axis=y]"); if (g.ix(x + e, 86 - y, z) >= 0) g.set(x + e, 86 - y, z, "bone_block[axis=y]"); } }
  for (const [x, y, z] of [[-14, 78, -34], [14, 78, -34], [-11, 82, -28], [11, 82, -28]]) g.box([x - 1, y - 1, z - 1], [x + 1, y + 1, z + 1], (a, b, c) => g.get(a, b, c) === A ? null : "shroomlight");
  M.enter = [0, 71, -36];
  // ---- heart chamber: ribs and a floor of glowing eggs, the heart lies in front of the way out
  g.disc(0, 8, 18, 62, 62, (x, y, z, d) => Math.abs(d - 9) < .6 ? "crying_obsidian" : Math.abs(d - 14) < .6 ? "bone_block[axis=y]" : pick(PALE, x, y, z));
  for (let q = 0; q < 12; q++) { const a = (q + .5) * Math.PI / 6; for (let t = 0; t <= 1; t += .02) { const r = 17.4 * Math.cos(t * 1.25) ** .6, x = Math.round(Math.cos(a) * r), z = Math.round(8 + Math.sin(a) * r), y = Math.round(63 + 17 * Math.sin(t * 1.35)); if (Math.abs(x) < 5 && y < 71) continue; if (g.ix(x, y, z) >= 0) g.set(x, y, z, "bone_block[axis=y]"); } if (q % 2 && Math.abs(Math.cos(a)) > .3) { const x = Math.round(Math.cos(a) * 15), z = Math.round(8 + Math.sin(a) * 15); g.box([x, 63, z], [x, 64, z], "nether_wart_block"); g.set(x, 65, z, "shroomlight"); } }
  for (let q = 0; q < 90; q++) { const a = q * 2.39996, r = 9.5 + h3(q, 3) % 70 / 10, x = Math.round(Math.cos(a) * r), z = Math.round(8 + Math.sin(a) * r), h = 1 + h3(q, 5) % 3; if (Math.abs(x) < 4 || g.get(x, 63, z) !== A || g.get(x, 62, z) === A) continue; for (let y = 0; y < h; y++) if (g.get(x, 63 + y, z) === A) g.set(x, 63 + y, z, y === h - 1 && q % 2 ? "sea_lantern" : "blue_ice"); }
  M.heart = [0, 63, 20];
  // ---- run 1: rib tunnel
  const T = RUN.slice(0, 6); along(T, .5, (x, y, z) => ell([x, y + 4, z], [6.5, 6.5, 6.5], (X, Y, Z) => Y > Math.round(y) ? A : null));
  along(T, .5, (x, y, z, dx, dz) => { for (let w = -6; w <= 6; w += .5) { const X = Math.round(x - dz * w), Z = Math.round(z + dx * w), Y = Math.round(y); if (g.get(X, Y + 1, Z) === A || Math.abs(w) < 4) g.set(X, Y, Z, Math.abs(w) < 1.1 ? "gilded_blackstone" : pick(PALE, X, Y, Z)); } });
  let nx = 6; along(T, .5, (x, y, z, dx, dz, L) => { if (L < nx) return; nx += 7; for (let a = 0; a <= 180; a += 3) { const c = Math.cos(a * Math.PI / 180) * 6.4, h = Math.sin(a * Math.PI / 180) * 6.6; const X = Math.round(x - dz * c), Z = Math.round(z + dx * c), Y = Math.round(y + 3.6 + h); if (Math.abs(c) > 4.6 || h > 4) g.set(X, Y, Z, "bone_block[axis=y]"); } g.set(Math.round(x - dz * 5.4), Math.round(y) + 3, Math.round(z + dx * 5.4), "shroomlight"); g.set(Math.round(x + dz * 5.4), Math.round(y) + 3, Math.round(z - dx * 5.4), "shroomlight"); });
  // ---- run 2: 소원 천 다리 over the dark
  g.box([92, 44, 43], [133, 96, 89], (x, y, z) => ((z - 66) / 23) ** 2 + ((y - 69) / 25) ** 2 <= 1 ? A : null); g.box([88, 69, 62], [94, 75, 70], A); g.box([131, 69, 62], [137, 75, 70], A);
  for (const x of [89, 93]) for (let z = 62; z <= 70; z++) { const e = Math.abs(z - 66), up = e > 3 ? 4 : 1 + (z + (x >> 1)) % 2 * 2; for (let q = 0; q < up; q++) g.set(x, 75 - q, z, "bone_block[axis=y]"); if (e > 2) for (let q = 0; q < e - 2; q++) g.set(x, 69 + q, z, "bone_block[axis=y]"); }
  for (let x = 90; x <= 136; x++) for (let z = 63; z <= 69; z++) { const e = Math.abs(z - 66), miss = e > 1 && x > 96 && x < 130 && h3(x >> 1, z, 7) % 7 === 0; if (!miss) g.set(x, 68, z, e === 0 ? "gilded_blackstone" : e === 3 ? "stripped_crimson_stem[axis=x]" : pick(["crimson_planks", "crimson_planks", "red_nether_bricks"], x, 0, z)); if (e === 3 && x % 5 === 0 && x > 92 && x < 133) { g.set(x, 69, z, "polished_blackstone_wall"); g.set(x, 70, z, x % 10 ? "soul_lantern" : "lantern"); } }
  for (let x = 95; x < 132; x += 4) for (const e of [-1, 1]) { const z = 66 + e * (8 + h3(x, 2) % 7), t = 69 + Math.floor(25 * Math.sqrt(1 - ((z - 66) / 23) ** 2)); silk(g, x, t, z, 14 + h3(x, 4, z) % 16, SILK[h3(x, z) % 5]); } for (let x = 100; x < 130; x += 9) lampOn(g, x, 93, 66, 10, "lantern[hanging=true]");
  for (let x = 96; x < 132; x += 7) for (let q = 0; q < 9; q++) { const a = (q * 40 + x * 9) * Math.PI / 180; g.set(x, Math.round(69 + Math.sin(a) * 25.4), Math.round(66 + Math.cos(a) * 23.4), "shroomlight"); }
  // ---- run 3: 무너진 두 방 (what is left of the red and the blue room), a weave between fallen pillars
  g.box([136, 69, 53], [199, 83, 79], A);
  g.box([135, 68, 53], [200, 68, 79], (x, y, z) => { const R = ROOM[x < 168 ? -1 : 1], d = Math.hypot(x - 151, z - 66); if (x < 168 && d < 13.4) return d < 2 ? "gold_block" : Math.abs(d - 4) < .6 || Math.abs(d - 12.6) < .7 ? "gilded_blackstone" : Math.abs(d - 8) < .6 ? "ochre_froglight" : Math.abs((((Math.atan2(z - 66, x - 151) * 180 / Math.PI + 382.5) % 45) - 22.5) * d * Math.PI / 180) < .8 ? "red_terracotta" : pick(["polished_blackstone", "polished_blackstone_bricks"], x, y, z); return Math.abs(z - 66) < 1 ? "gilded_blackstone" : (x + z) % 7 === 0 ? R.accent : pick(R.floor, x, y, z); });
  g.box([135, 69, 52], [200, 84, 80], (x, y, z) => { const R = ROOM[x < 168 ? -1 : 1], wall = z === 52 || z === 80 || y === 84; return wall ? (y === 78 && x % 6 === 0 ? R.light : y === 74 ? R.plank : pick(R.wall, x, y, z)) : null; }); g.box([167, 69, 53], [169, 83, 79], (x, y, z) => Math.abs(z - 66) < 5 && y < 78 ? null : pick(DARK, x, y, z));
  for (const [x, z0, z1] of [[174, 63, 79], [181, 53, 69], [188, 63, 79], [195, 53, 69]]) { const R = ROOM[x < 168 ? -1 : 1]; g.box([x - 1, 69, z0], [x + 1, 72, z1], (X, y, z) => { const tip = z0 === 53 ? z1 - z : z - z0; if (y === 72 && (X !== x || h3(X, y, z) % 3 === 0)) return null; if (tip < 2 && y > 69 + tip) return null; return z % 6 === 0 ? "gold_block" : X === x ? R.beam + "[axis=z]" : "chiseled_polished_blackstone"; }); }
  for (let x = 139; x < 200; x += 7) for (const z of [56, 76]) lampOn(g, x, 83, z, 6 + h3(x, z) % 4, ROOM[x < 168 ? -1 : 1].lamp);
  for (const [x, z] of [[141, 57], [161, 57], [141, 75], [161, 75]]) { g.box([x - 1, 69, z - 1], [x + 1, 83, z + 1], (X, y) => y < 71 || y > 81 ? "gold_block" : "stripped_crimson_stem[axis=y]"); g.set(x, 76, z + (z < 66 ? 2 : -2), "shroomlight"); }
  // ---- run 4: stairs of wishes
  g.box([199, 69, 61], [215, 84, 80], A); g.box([199, 68, 61], [215, 68, 80], (x, y, z) => (x + z) % 5 ? pick(["polished_blackstone", "polished_blackstone_bricks"], x, y, z) : "red_nether_bricks");
  for (let q = 0; q < 26; q++) { const z = 80 + q, y = 68 + Math.min(16, Math.max(0, Math.round((q - 2) * .72))), pr = 68 + Math.min(16, Math.max(0, Math.round((q - 3) * .72))); g.box([203, y + 1, z], [213, y + 14, z], A); g.box([203, 68, z], [213, y, z], (x, Y) => Y === y && y > pr ? (Math.abs(x - 208) < 1 ? "gilded_blackstone" : "polished_blackstone_brick_stairs[facing=south]") : Math.abs(x - 208) < 1 ? "gilded_blackstone" : pick(["polished_blackstone_bricks", "red_nether_bricks"], x, Y, z)); if (q % 5 === 2) for (const x of [203, 213]) { g.box([x, y + 1, z], [x, y + 8, z], "red_concrete"); g.set(x, y + 3, z, "shroomlight"); } if (q % 5 === 2) { g.box([202, y + 9, z], [214, y + 9, z], "warped_planks"); g.box([201, y + 10, z], [215, y + 10, z], (X, Y, Z) => g.get(X, Y, Z) === A ? "gold_block" : null); for (let x = 204; x < 213; x++) if (x !== 208) silk(g, x, y + 8, z, 1 + h3(x, z) % 3, SILK[x % 5]); } }
  // ---- run 5: 뜰. A garden under a round roof window, the way turns west
  g.disc(208, 122, 21, 85, 112, (x, y, z, d) => y <= 112 - (d / 21) ** 2 * 16 ? A : null); g.box([203, 85, 100], [213, 94, 106], A);
  const way = (x, z) => { const W = [[208, 100], [208, 113], [199, 122], [180, 122]]; let m = 99; for (let i = 0; i < 3; i++) { const [a, b] = [W[i], W[i + 1]], n = Math.hypot(b[0] - a[0], b[1] - a[1]), t = Math.min(1, Math.max(0, ((x - a[0]) * (b[0] - a[0]) + (z - a[1]) * (b[1] - a[1])) / n / n)); m = Math.min(m, Math.hypot(x - a[0] - (b[0] - a[0]) * t, z - a[1] - (b[1] - a[1]) * t)); } return m; };
  g.disc(208, 122, 21, 84, 84, (x, y, z, d) => { if (z < 106 && Math.abs(x - 208) < 6) return null; const w = way(x, z); return w < .8 ? "gilded_blackstone" : w < 3.6 ? pick(["smooth_stone", "smooth_stone", "polished_deepslate"], x, y, z) : Math.abs(d - 13) < .6 ? "calcite" : "moss_block"; });
  g.disc(208, 122, 8, 104, 114, (x, y, z, d) => g.get(x, y, z) !== A && g.get(x, y - 1, z) === A ? d < 6.6 ? "pearlescent_froglight" : "gold_block" : null);
  for (const [cx, cz, h] of [[219, 113, 7], [221, 126, 8], [211, 135, 7], [197, 135, 6], [195, 109, 6]]) { g.disc(cx, cz, 2.4, 85, 85, (x, y, z, d) => d > 1.7 ? "calcite" : "moss_block"); g.box([cx, 86, cz], [cx, 85 + h, cz], "oak_log[axis=y]"); for (const [dx, dy, dz, r] of [[0, h, 0, 3.2], [2, h - 2, 1, 2.2], [-2, h - 1, -1, 2.3]]) g.box([cx + dx - 3, 85 + dy - 1, cz + dz - 3], [cx + dx + 3, 86 + dy, cz + dz + 3], (x, y, z) => g.get(x, y, z) === A && Math.hypot(x - cx - dx, (y - 85 - dy) * 1.7, z - cz - dz) < r ? h3(x, y, z) % 3 ? "azalea_leaves[persistent=true]" : "flowering_azalea_leaves[persistent=true]" : null); }
  for (let q = 0; q < 16; q++) { const a = (q + .5) * Math.PI / 8, x = Math.round(208 + Math.cos(a) * 17.5), z = Math.round(122 + Math.sin(a) * 17.5); if (way(x, z) < 4.4 || g.get(x, 85, z) !== A) continue; g.set(x, 85, z, "polished_blackstone_wall"); g.set(x, 86, z, "lantern"); }
  // ---- run 6: 흰 불의 회랑. The game burns white fire at M.fires
  g.box([129, 85, 116], [188, 97, 128], (x, y, z) => x > 186 && (z < 117 || z > 127 || y > 94) ? null : A); g.box([129, 84, 116], [188, 84, 128], (x, y, z) => x > 186 && g.get(x, y, z) !== A && Math.hypot(x - 208, z - 122) < 21.3 ? null : z === 122 ? "gilded_blackstone" : (x - 129) % 8 === 0 ? "calcite" : pick(["polished_deepslate", "deepslate_tiles", "polished_blackstone"], x, 0, z));
  for (let x = 137; x < 186; x += 8) for (const z of [116, 128]) { g.box([x - 1, 85, z], [x + 1, 97, z], (X, y) => y < 87 || y > 95 ? "gold_block" : X === x ? "calcite" : "polished_blackstone_bricks"); const n = z < 122 ? 1 : -1; g.set(x, 91, z + n, "gold_block"); g.set(x, 90, z + n, "soul_lantern[hanging=true]"); if (x + 4 < 186) { g.box([x + 3, 88, z - n], [x + 5, 93, z - n], (X, y) => y === 88 || y === 93 || X !== x + 4 ? "gold_block" : "pearlescent_froglight"); } }
  M.fires = [[179, 85, 119], [172, 85, 125], [165, 85, 119], [158, 85, 125], [151, 85, 119], [144, 85, 125]];
  for (let q = 1; q <= 4; q++) { const x = 134 - q; g.box([x, 85, 117], [x, 84 + q, 127], (X, y, z) => y === 84 + q ? z === 122 ? "gilded_blackstone" : "polished_blackstone_brick_stairs[facing=west]" : "polished_blackstone_bricks"); for (const z of [116, 128]) g.box([x, 85, z], [x, 85 + q, z], "polished_blackstone_bricks"); }
  // ---- 소원 제단: ring on the floor, the tree of wishes behind it. u = away from the door (west), v = to the side
  const AF = 88, at = (v, u) => [Math.round(100 - u), Math.round(122 + v)];
  g.disc(100, 122, 21, AF + 1, AF + 28, (x, y, z, d) => y <= AF + 28 - (d / 21) ** 2 * 16 ? A : null); g.box([117, AF + 1, 117], [130, AF + 9, 127], A); g.box([118, AF, 116], [130, AF, 128], (x, y, z) => z === 122 ? "gilded_blackstone" : pick(["polished_blackstone", "polished_blackstone_bricks"], x, y, z));
  g.disc(100, 122, 21, AF, AF, (x, y, z, d) => { const a = Math.atan2(z - 122, x - 100) * 180 / Math.PI, t = Math.abs(((a + 378) % 36) - 18) * d * Math.PI / 180; return d < 1.5 ? "gold_block" : d < 4 ? "polished_deepslate" : Math.abs(d - 5) < .6 ? "pearlescent_froglight" : Math.abs(d - 7) < .6 ? "gold_block" : Math.abs(d - 19) < .6 ? "gilded_blackstone" : Math.abs(z - 122) < 1 && x > 100 ? "gilded_blackstone" : t < .7 && d > 7 ? "red_terracotta" : pick(["polished_blackstone", "polished_blackstone_bricks", "polished_deepslate"], x, y, z); });
  for (let q = 0; q < 24; q++) { const a = q * 15 * Math.PI / 180, x = Math.round(100 + Math.cos(a) * 21.8), z = Math.round(122 + Math.sin(a) * 21.8); if (g.get(x, AF + 7, z) !== A) g.set(x, AF + 7, z, q % 3 ? "gilded_blackstone" : "ochre_froglight"); } g.disc(100, 122, 6, AF + 22, AF + 30, (x, y, z, d) => g.get(x, y, z) !== A && g.get(x, y - 1, z) === A ? d < 4.5 ? "pearlescent_froglight" : "gold_block" : null);
  M.altar = [100, AF + 1, 122];
  for (let y = AF + 1; y < AF + 17; y++) { const w = y < AF + 4 ? 3 : 2, [x, z] = at(Math.round(Math.sin(y * .35) * 1.3), 12); g.disc(x, z, w - (y > AF + 12 ? 1 : 0), y, y, "stripped_crimson_hyphae[axis=y]"); }
  for (let q = 0; q < 7; q++) { const a = -Math.PI + (q + .5) * Math.PI / 7, len = 9 + h3(q, 8) % 4; for (let t = 0; t < 1; t += .05) { const [x, z] = at(Math.cos(a) * len * t, 12 + Math.sin(a) * len * t * .8), y = Math.round(AF + 13 + t * 7 - t * t * 4); if (g.get(x, y, z) === A || t < .4) { g.set(x, y, z, "stripped_crimson_hyphae[axis=y]"); if (t > .25 && h3(x, z, q) % 2) silk(g, x, y - 1, z, 3 + h3(x, y, z) % 5, SILK[h3(x, q) % 5]); if (t > .3 && h3(z, x, q) % 5 === 0 && g.get(x, y + 1, z) === A) g.set(x, y + 1, z, "shroomlight"); } } }
  for (let q = 0; q < 8; q++) { const a = (q + .5) * Math.PI / 4, x = Math.round(100 + Math.cos(a) * 17), z = Math.round(122 + Math.sin(a) * 17); g.box([x, AF + 1, z], [x, AF + 3, z], "polished_blackstone_wall"); g.set(x, AF + 4, z, "lantern"); }
  M.length = along(RUN, .5, () => {});
  // places where enemies climb out of the floor when the heart comes near: [x, y, z, servants, archers, captain, spread]. They only get in the way, nothing is closed
  M.ambush = [[44, 66, 59, 3, 0, 0, 1.6], [80, 69, 66, 2, 1, 0, 2.4], [114, 69, 66, 2, 1, 0, 1.4], [151, 69, 66, 1, 1, 1, 3.4], [184, 69, 66, 2, 1, 0, 2], [204, 85, 120, 3, 1, 0, 3], [164, 85, 122, 2, 1, 0, 2.2], [142, 85, 122, 2, 1, 0, 2.2], [116, 89, 122, 3, 2, 0, 3]];
  M.go = [0, 63, 22]; return finish(g, 12);
}

/** 심장 속: where a carrier lands when the 15 seconds are over. Trapped players fight here and take the wish orbs (first in = last orb), each one sets the carrier's time back to 15 s */
export function within() {
  const g = new Grid("within", [-34, 56, -34], [34, 97, 34]), A = "air", M = g.mark = { arrive: [], orbs: [], spawns: [], progress: [] }, C = [0, 64, 0], F = 62;
  const skin = (x, y, z) => { const a = Math.atan2(z, x), m = y + Math.sin(a * 5 + y * .3) * 2.2 + Math.sin(a * 2 - y * .17) * 2.6 + h3(x, y, z) % 3; return m < 67 ? "black_terracotta" : m < 71 ? "purple_concrete" : m < 74 ? "magenta_terracotta" : m < 80 ? "red_concrete" : m < 84 ? "red_terracotta" : "nether_wart_block"; }, pol = (a, r) => [Math.round(Math.cos(a * Math.PI / 180) * r), Math.round(Math.sin(a * Math.PI / 180) * r)];
  const ell = (c, r, f) => g.box(c.map((v, i) => Math.floor(v - r[i])).map((v, i) => Math.max(v, g.lo[i])), c.map((v, i) => Math.min(Math.ceil(v + r[i]), g.hi[i])), (x, y, z) => ((x - c[0]) / r[0]) ** 2 + ((y - c[1]) / r[1]) ** 2 + ((z - c[2]) / r[2]) ** 2 <= 1 ? f(x, y, z) : null);
  ell(C, [32, 30, 32], (x, y, z) => y >= 58 ? skin(x, y, z) : null); ell(C, [22, 24, 22], (x, y) => y > F ? A : null);
  // six chambers in the wall: enemies come out of them
  for (let q = 0; q < 6; q++) { const [x, z] = pol(30 + q * 60, 24); ell([x, F, z], [4.6, 7.5, 4.6], (X, y) => y > F ? A : null); const [bx, bz] = pol(30 + q * 60, 26); g.set(bx, F + 1, bz, "crying_obsidian"); g.set(bx, F + 2, bz, "shroomlight"); M.spawns.push([...pol(30 + q * 60, 22)].flatMap((v, i) => i ? [F + 1, v] : [v])); }
  // floor: beating rings, veins from every pillar to the well
  g.disc(0, 0, 29, F, F, (x, y, z, d) => { if (g.get(x, F + 1, z) !== A && d > 21.5) return null; const a = Math.atan2(z, x) * 180 / Math.PI, t = Math.abs(((a + 390) % 60) - 30) * d * Math.PI / 180; return Math.abs(d - 7) < .6 || Math.abs(d - 17) < .6 ? "crying_obsidian" : t < 1 + .8 * Math.sin(d * .7) && d < 18 ? "amethyst_block" : pick(["purple_terracotta", "purple_terracotta", "purple_concrete", "black_terracotta"], x, y, z); });
  // crystals: six tall ones lean over the field, small ones at their feet
  const crystal = (x, z, h, w, lean, dir) => { for (let t = 0; t <= 1; t += .5 / h) { const X = x + Math.cos(dir) * lean * t, Z = z + Math.sin(dir) * lean * t, y = Math.round(F + 1 + h * t), r = t < .75 ? w : w * (1 - t) / .25; g.box([Math.floor(X - w), y, Math.floor(Z - w)], [Math.ceil(X + w), y, Math.ceil(Z + w)], (a, b, c) => { const d = Math.abs(a - X) + Math.abs(c - Z); return d > r * 1.25 + .3 ? null : (a + c + b) % 7 === 0 ? "crying_obsidian" : a < X ? "obsidian" : "amethyst_block"; }); } };
  for (let q = 0; q < 6; q++) { const a = q * Math.PI / 3, [x, z] = pol(q * 60, 18.5), h = 12 + h3(q, 4) % 5; crystal(x, z, h, 1.8, 3.5, a + 2.6 + h3(q, 6) % 10 / 9); const [x2, z2] = pol(q * 60 + (q % 2 ? 9 : -9), 17); crystal(x2, z2, 4 + q % 3, .9, 1.4, a + 1); }
  g.disc(0, 0, 5, 83, 87, (x, y, z, d) => Math.hypot(d, (y - 86) * 1.3) < 4.6 ? y < 84 || h3(x, y, z) % 4 === 0 ? "shroomlight" : "nether_wart_block" : null);
  // the well of wishes in the middle
  g.disc(0, 0, 3, F + 1, F + 1, (x, y, z, d) => d > 2.4 ? "polished_blackstone_brick_slab[type=bottom]" : d < 1.3 ? "pearlescent_froglight" : "gilded_blackstone"); M.well = [0, F + 2, 0];
  for (let q = 0; q < 5; q++) { const [x, z] = pol(-54 + q * 72, 5); M.arrive.push([x, F + 1, z]); }
  // lights in the floor round the well
  for (let q = 0; q < 5; q++) for (let n = 0; n <= q; n++) { const [px, pz] = pol(-54 + q * 72 + (n - q / 2) * 13.5, 9.4); g.set(px, F, pz, "ochre_froglight"); }
  // the time orb comes out of the floor at one of these free places, picked at random every time
  for (const [r, n] of [[8, 8], [12, 12], [16, 16]]) for (let q = 0; q < n; q++) { const [x, z] = pol(q * 360 / n + r * 3, r); let ok = true; for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) for (const y of [1, 2, 3]) if (g.get(x + a, F + y, z + b) !== A || g.get(x + a, F, z + b) === A) ok = false; if (ok) M.orbs.push([x, F + 1, z]); }
  // the way to the altar on the north wall: the game lights one column after the other (a mark is the middle cell, y - 1 to y + 1)
  for (let q = 0; q < 13; q++) { const a = (-90 + (q - 6) * 3.9) * Math.PI / 180; for (let r = 12; r < 27; r += .25) { const x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r); if (g.get(x, 75, z) === A || /wool/.test(g.get(x, 75, z))) continue; if (!M.progress.some(p => p[0] === x && p[2] === z)) M.progress.push([x, 75, z]); for (const [y, s] of [[73, "gold_block"], [74, "black_concrete"], [75, "black_concrete"], [76, "black_concrete"], [77, "gold_block"]]) { g.set(x, y, z, s); for (let k = r - 2; k < r; k += .25) { const X = Math.round(Math.cos(a) * k), Z = Math.round(Math.sin(a) * k); if ((X !== x || Z !== z) && !M.progress.some(p => p[0] === X && p[2] === Z)) g.set(X, y, Z, A); } } break; } }
  return finish(g, 11);
}

/** 소원의 틈: a dark sky with floating rocks. After the dive the party is thrown in here and hops from rock to rock up to the light, then the last stand begins */
/** the orb hangs this high over the last rock of the rift (AhamkaraRift.ORB_UP) */
export const ORB_UP = 14;
/** true if a loose rock at p would hide the orb from someone on a route rock */
function blocksOrb(rocks, p, r) { const E = rocks[rocks.length - 1], T = [E[0], E[1] + ORB_UP, E[2]]; return rocks.some(q => { const a = [q[0], q[1] + 1.6, q[2]], d = T.map((v, i) => v - a[i]), t = Math.max(0, Math.min(1, d.reduce((s, v, i) => s + v * (p[i] - a[i]), 0) / d.reduce((s, v) => s + v * v, 0))); return Math.hypot(...p.map((v, i) => v - a[i] - d[i] * t)) < r + 5; }); }
/** AhamkaraRift.java FOES: rock, servants, archers, captain */
export const RIFT_FOES = [[4, 1, 1, 0], [6, 0, 1, 0], [8, 2, 0, 0], [10, 0, 1, 0], [12, 0, 0, 1], [14, 0, 1, 0]];
export function rift() {
  const g = new Grid("rift", [-44, 40, -44], [44, 122, 44]), A = "air", M = g.mark = { rocks: [], foes: RIFT_FOES };
  const wall = (x, y, z) => { const n = h3(x, y, z) % 90; return n === 0 ? "pearlescent_froglight" : Math.sin(x * .13 + y * .09) + Math.sin(z * .12 - y * .07) > .1 ? "blue_wool" : "black_concrete"; };
  g.box([-43, 41, -43], [43, 121, 43], (x, y, z) => { const d = Math.hypot(x / 42, (y - 81) / 40, z / 42); return d <= 1 && d > .945 ? wall(x, y, z) : null; });
  const rock = (cx, cy, cz, r, seed) => g.box([cx - r - 1, cy - r - 3, cz - r - 1], [cx + r + 1, cy, cz + r + 1], (x, y, z) => { const e = Math.hypot(x - cx, z - cz) + (h3(x >> 1, seed, z >> 1) % 10) * .08, h = cy - y; return e <= r + .4 - h * .62 - (h > r ? 1 : 0) ? h === 0 ? (e < 1 ? "gilded_blackstone" : pick(["polished_blackstone", "polished_deepslate", "purple_terracotta"], x, y, z)) : pick(["obsidian", "deepslate_tiles", "cracked_deepslate_tiles", "obsidian"], x, y, z) : null; });
  const N = 17; for (let q = 0; q < N; q++) { const a = q * 20.5 * Math.PI / 180, R = 25 - q * .5, r = q === 0 ? 5 : q === N - 1 ? 5 : q % 4 === 0 ? 4 : 3, x = Math.round(Math.cos(a) * R), z = Math.round(Math.sin(a) * R), y = 58 + q; rock(x, y, z, r, q); M.rocks.push([x, y + 1, z, r]); g.set(x, y, z, "pearlescent_froglight"); }
  for (let q = 0; q < 26; q++) { const a = h3(q, 5) % 360 * Math.PI / 180, R = h3(q, 6) % 9, y = 52 + h3(q, 7) % 50; if (blocksOrb(M.rocks, [Math.cos(a) * R, y - 1, Math.sin(a) * R], 1 + h3(q, 8) % 3)) continue; rock(Math.round(Math.cos(a) * R), y, Math.round(Math.sin(a) * R), 1 + h3(q, 8) % 3, q + 50); }
  const [ex, ey, ez] = M.rocks[N - 1]; g.disc(ex, ez, 2, ey - 1, ey - 1, "pearlescent_froglight"); M.exit = [ex, ey, ez]; M.arrive = M.rocks[0].slice(0, 3); return finish(g, 13);
}

/** hidden light blocks over dark floor, and walls joined to their neighbours (blocks are placed without updates) */
function finish(g, level) {
  const lamp = /lantern|froglight|shroomlight|light\[/, src = []; for (let i = 0; i < g.d.length; i++) if (lamp.test(g.pal[g.d[i]])) src.push([i % g.n[0] + g.lo[0], Math.floor(i / g.n[0] / g.n[2]) + g.lo[1], Math.floor(i / g.n[0]) % g.n[2] + g.lo[2]]);
  const [a, b, c] = g.lo, [A, B, C] = g.hi, key = (x, y, z) => (x >> 3) + "," + (y >> 3) + "," + (z >> 3), near = new Map(), put = p => { const k = key(...p); near.has(k) ? near.get(k).push(p) : near.set(k, [p]); }; src.forEach(put);
  const lit = (x, y, z, R) => { for (let i = -1; i <= 1; i++) for (let j = -1; j <= 1; j++) for (let k = -1; k <= 1; k++) for (const p of near.get(((x >> 3) + i) + "," + ((y >> 3) + j) + "," + ((z >> 3) + k)) ?? []) if (Math.abs(p[0] - x) + Math.abs(p[1] - y) + Math.abs(p[2] - z) <= R) return true; return false; };
  for (let y = b + 1; y < B - 3; y++) for (let z = c; z <= C; z++) for (let x = a; x <= A; x++) if (g.get(x, y, z) === "air" && g.get(x, y + 1, z) === "air" && g.get(x, y + 2, z) === "air" && !/^(air|light|lantern|soul|chain)/.test(g.get(x, y - 1, z)) && !lit(x, y, z, 6)) { g.set(x, y + 2, z, "light[level=" + level + "]"); put([x, y + 2, z]); }
  const W = []; for (let i = 0; i < g.d.length; i++) if (/_wall$/.test(g.pal[g.d[i]])) W.push([i % g.n[0] + a, Math.floor(i / g.n[0] / g.n[2]) + b, Math.floor(i / g.n[0]) % g.n[2] + c]);
  const J = W.map(([x, y, z]) => [["north", 0, -1], ["south", 0, 1], ["east", 1, 0], ["west", -1, 0]].map(([n, dx, dz]) => { const q = g.get(x + dx, y, z + dz); return n + "=" + (q === "air" || /light|lantern|chain|stairs|slab/.test(q) && !/froglight|shroomlight/.test(q) ? "none" : "low"); }).join(",")); W.forEach((p, i) => g.set(...p, "polished_blackstone_wall[" + J[i] + ",up=true]")); return g;
}
