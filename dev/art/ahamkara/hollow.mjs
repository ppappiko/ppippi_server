// 심장런의 방해꾼: what the dragon hollowed out. Dark husks of scale and rib that fade into the gloom, burning white from the knees down,
// with one light where the face was (mood of the user's video 2026-12-22; shapes are our own: split dragon-jaw heads, scale plates, horns).
//   husk_servant 심연의 종복 (claws) · husk_archer 비늘 사수 (bone launcher) · husk_captain 비늘 수문장 (jaw cleaver + volley)
// 16 units = 1 block, facing -z, feet at 0, _l = +x. Bones ending in _glow are drawn at full brightness.
import { Blocks, mat, cloth, RAMP, tone, fbm, h2, clamp } from "../lib-blocks.mjs";
import { S, C, PI, poser, keys, loop, shake } from "../sorrow/motion.mjs";
Object.assign(RAMP, { husk: ["#08090f", "#11131c", "#1c1f2c", "#2a2e3f", "#3d4256", "#575d72"], huskb: ["#23262f", "#3b404c", "#5b626e", "#828a94", "#aeb5ba", "#d6dbdc"], lit: ["#26324a", "#4d6484", "#86a3bd", "#bfd4e0", "#e9f4f8", "#ffffff"], oldgold: ["#2a1b10", "#4e3418", "#7d5722", "#ab7f33", "#d2ab55", "#f0d791"] });
const husk = mat("husk"), huskL = mat("husk", { t: .16 }), huskD = mat("husk", { t: -.18 }), rib = mat("huskb"), ribD = mat("huskb", { t: -.2 }), gold = mat("oldgold"), rag = o => cloth("husk", { t: -.05, ...o }), W = () => [255, 255, 255];
/** burning bone: white at y0, cooling to dark blue at y1, with dark cracks */
const lit = (y0, y1) => (x, y, z, f, i, j) => { const u = clamp((y - y0) / (y1 - y0)), n = fbm(x * .55 + 3, y * .38, z * .55 + 8, 2); return tone(RAMP.lit, 1.02 - u * .82 - (Math.abs(n - .5) < .035 ? .34 : 0) - (f === "down" ? .2 : 0), i, j); };
const pair = (k, n, [x, y, z], fn) => { for (const s of [1, -1]) k.bone(n + (s > 0 ? "_l" : "_r"), [x * s, y, z], [0, 0, 0], () => fn(s, (...a) => k.side(s, ...a), (m, p, r, g) => k.bone(m + s, [p[0] * s, p[1], p[2]], [r[0], r[1] * s, r[2] * s], g))); };

/** leg: dark thigh, burning shin and clawed foot. h = hip height, w = half width, x = hip */
function legs(k, x, h, w, plate) {
  pair(k, "leg", [x, h, 0], (s, c) => {
    const K = h * .52;
    c("thigh", [x - w, K, -w * 1.1], [x + w, h + 1, w * 1.1], husk); c("thighp", [x + w * .2, K + 1.6, -w * 1.5], [x + w * 1.35, h - .4, w * .9], plate ? huskL : huskD, [0, 0, 5]); c("vein", [x - w * .3, K + .4, -w * 1.25], [x + w * .3, K + h * .22, -w], ribD);
    k.bone("shin" + (s > 0 ? "_l" : "_r"), [x * s, K, 0], [0, 0, 0], () => {
      c("heel", [x - w * .7, .2, -.6], [x + w * .7, 1.4, w * 1.5], ribD);
      k.bone("shin" + (s > 0 ? "l" : "r") + "_glow", [x * s, K, 0], [0, 0, 0], () => {
        c("knee", [x - w * .95, K - 1.2, -w * 1.55], [x + w * .95, K + 1.6, -w * .2], lit(0, K + 1)); c("shin", [x - w * .72, 1.6, -w * .8], [x + w * .72, K, w * .75], lit(0, K)); c("calf", [x - w * .55, K * .42, w * .4], [x + w * .55, K * .92, w * 1.35], lit(-1, K));
        c("foot", [x - w * .95, 0, -w * 1.7], [x + w * .95, 2.1, w * .9], lit(-3, 5)); for (const q of [-1, 0, 1]) c("toe", [x + q * w * .66 - w * .28, 0, -w * 2.6], [x + q * w * .66 + w * .28, 1.4, -w * 1.5], lit(-3, 5), [0, -q * 9, 0]);
      });
    });
  });
}
/** head split down the middle, light burning in the split. y = chin, r = half width */
function head(k, y, z, r, o = {}) {
  k.c("neck", [-r * .42, y - r * 1.1, z + r * .1], [r * .42, y + r * .6, z + r * 1.1], huskD);
  k.s("half", [r * .13, y, z - r * 1.15], [r, y + r * 1.75, z + r * .95], husk, [0, -5, -4]); k.s("snout", [r * .16, y - r * .1, z - r * 1.9], [r * .72, y + r * .72, z - r * .9], huskL, [6, -4, 0]); k.s("cheek", [r * .7, y + r * .1, z - r * 1.05], [r * 1.18, y + r * .9, z + r * .5], huskL, [0, 0, 8]);
  for (const q of [0, 1, 2]) k.s("fang", [r * (.22 + q * .17), y - r * .46, z - r * (1.85 - q * .22)], [r * (.32 + q * .17), y + r * .02, z - r * (1.68 - q * .22)], rib);
  k.bone("face_glow", [0, y + r, z - r], [0, 0, 0], () => { k.c("slit", [-r * .2, y + r * .1, z - r * 1.32], [r * .2, y + r * 1.6, z + r * .2], W); k.c("eye", [-r * .5, y + r * .78, z - r * 1.42], [r * .5, y + r * 1.22, z - r * .9], W, [0, 0, 45], [0, y + r, z - r]); });
  for (const [a, L, p] of o.horns ?? []) k.s("horn", [r * .55, y + r * 1.4, z + r * p - r * .16], [r * .9, y + r * (1.4 + L), z + r * p + r * .2], ribD, [-a, 0, -16], [r * .7, y + r * 1.4, z + r * p]);
}
/** open rib cage with the dark behind it */
function cage(k, y0, y1, w, d, n) {
  k.c("inner", [-w * .62, y0, -d * .5], [w * .62, y1, d * .8], huskD); k.c("spine", [-w * .18, y0 - 1, d * .6], [w * .18, y1 + 1, d * 1.2], ribD); k.c("stern", [-w * .16, y0 + (y1 - y0) * .25, -d * 1.12], [w * .16, y1, -d * .8], rib);
  for (let q = 0; q < n; q++) { const y = y0 + (q + .2) * (y1 - y0) / n, v = 1 - (n - 1 - q) * .07; k.s("rib", [w * .1, y, -d * 1.05], [w * v, y + (y1 - y0) / n * .52, -d * .55], rib, [0, 0, -9]); k.s("ribs", [w * v * .86, y + .3, -d * .8], [w * v * 1.05, y + (y1 - y0) / n * .55 + .3, d * .6], ribD); }
}
const hand = (c, x, y, z, w, L, m = rib) => { c("palm", [x - w, y - w * 1.3, z - w * .8], [x + w, y, z + w * .8], huskL); for (const q of [0, 1, 2]) c("claw", [x - w + q * w * .74, y - w * 1.2 - L, z - w * .9], [x - w * .56 + q * w * .74, y - w * 1.1, z - w * .3], m, [8, 0, (q - 1) * 9], [x - w * .8 + q * w * .74, y - w, z]); c("thumb", [x - w * 1.5, y - w - L * .6, z - w * .8], [x - w * .95, y - w * .4, z - w * .2], m, [12, 0, 12]); };

export const MODELS = {
  // starved, bent over, arms almost on the floor
  husk_servant(k) {
    legs(k, 2.4, 13, 1.7);
    k.bone("body", [0, 13, 0], [-30, 0, 0], () => {
      k.c("pelvis", [-2.9, 11.6, -1.9], [2.9, 14.2, 2], huskL); k.c("ragf", [-2.2, 6.4, -2.5], [2.2, 13.2, -1.9], rag({ rag: 3, s: 3 }), [28, 0, 0], [0, 13, -2]); k.c("ragb", [-2.7, 5, 1.9], [2.7, 13.4, 2.5], rag({ rag: 3.6, s: 8 }), [32, 0, 0], [0, 13, 2]); k.c("waist", [-1.5, 13.8, -1], [1.5, 16.6, 1.3], ribD);
      cage(k, 16, 22.4, 3.7, 2.4, 4); k.c("yoke", [-4.9, 21.6, -1.8], [4.9, 24, 2.4], husk); k.s("plate", [3.4, 21.8, -2.4], [6.6, 24.8, 2.8], huskL, [0, 0, -14]); k.s("plateb", [1, 18.6, 2.4], [4.6, 24.4, 3.6], husk, [-8, 0, 6]);
      for (let q = 0; q < 4; q++) k.c("spike", [-.5, 17 + q * 2, 2.6], [.5, 18.2 + q * 2, 5 + (q & 1)], ribD, [-26, 0, 0]);
      k.bone("head", [0, 23.4, -.6], [0, 0, 0], () => k.bone("st_head", [0, 23.4, -.6], [26, 0, 0], () => head(k, 23.8, -2.4, 2.5, { horns: [[58, 1.5, .3]] })));
      pair(k, "arm", [5.4, 22.8, 0], (s, c, b) => { b("st_arm", [5.4, 22.8, 0], [22, 0, 5], () => { c("sh", [4.2, 21.2, -1.5], [6.9, 24, 1.6], huskL); c("upper", [4.7, 14.6, -1], [6.5, 22.4, 1.1], husk); k.bone("fore" + (s > 0 ? "_l" : "_r"), [5.6 * s, 14.8, 0], [18, 0, 0], () => { c("elbow", [4.4, 13.6, -.8], [6.8, 15.8, 1.9], ribD); c("fore", [4.6, 7, -1.1], [6.6, 14.6, 1], husk); c("bone", [5, 7.4, -1.6], [5.6, 13.6, -1], rib); hand(c, 5.6, 7.2, -.1, 1.35, 4.2); }); }); });
    });
  },
  // upright, scale mantle, the left arm grown into a launcher of bone
  husk_archer(k) {
    legs(k, 2.9, 15, 2, true);
    k.bone("body", [0, 15, 0], [-8, 0, 0], () => {
      k.c("pelvis", [-3.6, 13.2, -2.3], [3.6, 16.4, 2.4], huskL); k.c("belt", [-3.9, 15.4, -2.6], [3.9, 16.8, 2.7], gold); k.c("tab", [-1.7, 7.2, -3], [1.7, 15.6, -2.4], rag({ rag: 2, s: 5 }), [10, 0, 0], [0, 15, -2.6]); k.s("skirt", [2.4, 6.4, -2.2], [4.7, 15.6, 2.8], rag({ rag: 3, s: 6 }), [0, 0, 7]); k.c("capeb", [-4.4, 4, 2.8], [4.4, 25.6, 3.6], rag({ rag: 4.4, s: 2 }), [9, 0, 0], [0, 25, 3]);
      k.c("waist", [-2.3, 16.4, -1.5], [2.3, 19, 1.8], ribD); cage(k, 18.4, 25.4, 4.6, 2.9, 4); k.c("yoke", [-5.8, 24.6, -2.4], [5.8, 27.2, 3], husk);
      for (const q of [0, 1, 2]) k.s("scale", [3.8 + q * 1.1, 25.8 - q * 2.1, -3 + q * .2], [8 + q * .5, 28 - q * 2.1, 3.4 - q * .2], q & 1 ? husk : huskL, [0, 0, -16 - q * 9]); k.s("trim", [3.6, 27.6, -3.2], [7.4, 28.3, 3.6], gold, [0, 0, -16]);
      k.bone("head", [0, 27, -.4], [0, 0, 0], () => { head(k, 27.8, -.8, 2.7, { horns: [[72, 2.2, .1], [50, 1.4, .7]] }); k.c("crest", [-.5, 32, -1.8], [.5, 35, 2.4], huskL, [-14, 0, 0]); });
      pair(k, "arm", [6.6, 25.8, 0], (s, c) => { c("upper", [5.6, 17.6, -1.3], [7.8, 25.8, 1.4], husk); k.bone("fore" + (s > 0 ? "_l" : "_r"), [6.7 * s, 18, 0], [s > 0 ? 14 : 34, 0, 0], () => {
        c("elbow", [5.3, 16.6, -1.2], [8.1, 19, 2.2], huskL);
        if (s < 0) { c("fore", [5.6, 10.4, -1.3], [7.8, 18, 1.2], husk); hand(c, 6.7, 10.6, 0, 1.4, 2.8); return; }
        c("barrel", [5, 5.4, -2], [8.4, 17.6, 1.8], husk); c("barp", [4.6, 9, -2.6], [8.8, 11.4, 2.4], ribD); c("barq", [4.6, 13, -2.6], [8.8, 15, 2.4], ribD); for (const [a, e] of [[-1, 1], [1, 1], [0, -1]]) c("prong", [6.3 + a * 1.9, 1, -.6 + e * 1.8], [7.1 + a * 1.9, 7, .3 + e * 1.8], rib, [e * -7, 0, a * -7]);
        k.bone("muzzle_glow", [6.7, 5, 0], [0, 0, 0], () => { c("mz", [5.7, 3.6, -1.1], [7.7, 6, .9], W, [0, 45, 0]); c("ln", [6.4, 8, -2.9], [7, 16.4, -2.5], lit(7, 24)); });
      }); });
    });
  },
  // gatekeeper: broad as a door, a cleaver made of a dragon's jaw
  husk_captain(k) {
    legs(k, 5, 20, 3.3, true);
    k.bone("body", [0, 20, 0], [-12, 0, 0], () => {
      k.c("pelvis", [-6.4, 17.4, -4], [6.4, 22.4, 4.2], huskL); k.c("belt", [-7, 20.8, -4.6], [7, 23, 4.8], gold); k.c("buckle", [-2, 20, -5.4], [2, 24, -4.4], gold, [0, 0, 45]); k.c("tab", [-3, 7, -5.2], [3, 21, -4.5], rag({ rag: 3, s: 5 }), [9, 0, 0], [0, 21, -5]); k.s("skirt", [4.6, 8, -4.4], [8.4, 21.4, 5], rag({ rag: 4, s: 9 }), [0, 0, 8]); k.c("capeb", [-9, 4, 6.4], [9, 38, 7.4], rag({ rag: 6, s: 4 }), [10, 0, 0], [0, 38, 6]);
      k.c("waist", [-5, 22.4, -3], [5, 26.4, 4], huskD); cage(k, 25.6, 37, 9, 5.4, 5); k.c("yoke", [-11, 35, -4.6], [11, 40, 6.4], husk); k.c("hump", [-7.6, 36, 3], [7.6, 43, 8.4], huskL, [14, 0, 0]);
      for (let q = 0; q < 5; q++) k.c("spike", [-1, 27 + q * 3.2, 6], [1, 29.4 + q * 3.2, 10 + (q & 1) * 2], ribD, [-24, 0, 0]);
      k.bone("chest_glow", [0, 31, -3], [0, 0, 0], () => k.c("ember", [-2.4, 28.4, -3.4], [2.4, 33.6, -1.6], lit(22, 44), [0, 0, 45]));
      k.bone("head", [0, 38.6, -4], [0, 0, 0], () => { head(k, 38.4, -6, 4.4, { horns: [[34, 2.5, -.3], [66, 2.1, .4]] }); k.c("browp", [-4.7, 44.6, -11.4], [4.7, 46.6, -5], gold, [-9, 0, 0]); });
      pair(k, "arm", [13, 37.6, 0], (s, c) => {
        c("delt", [9.6, 31.6, -4.6], [16.6, 40, 5.4], husk); for (const q of [0, 1, 2]) c("scale", [9.4 + q * 1.6, 37.6 - q * 3.4, -5.4 + q * .3], [18.4 + q * .8, 41 - q * 3.4, 6.2 - q * .3], q & 1 ? husk : huskL, [0, 0, -14 - q * 9]); c("trim", [9.4, 40.6, -5.6], [18, 41.7, 6.4], gold, [0, 0, -14]); c("upper", [10.6, 24.4, -3], [15.4, 33, 3.4], husk);
        k.bone("fore" + (s > 0 ? "_l" : "_r"), [13 * s, 25, 0], [20, 0, 0], () => {
          c("elbow", [10, 22.4, -2.6], [16, 27, 5], huskL); c("fore", [9.8, 12.4, -3.8], [16.2, 24.6, 3.8], husk); c("cuff", [9.4, 11.6, -4.3], [16.6, 14.4, 4.3], gold); c("line", [12.4, 15, -4.6], [13.6, 23.6, -3.6], rib); hand(c, 13, 11.8, 0, 3, 3.4);
          if (s < 0) k.bone("cleaver", [-13, 9.4, 0], [0, 0, 0], () => { k.c("shaft", [-14, 8.4, -30], [-12, 10.4, 11], ribD); k.c("pommel", [-14.8, 7.6, 10], [-11.2, 11.2, 13], gold); k.c("jawb", [-14.3, 3, -34], [-11.7, 9.4, -13], rib); k.c("jawt", [-14.1, -2, -31], [-11.9, 3.4, -17], ribD); k.c("jawe", [-14.6, 8.6, -36], [-11.4, 12, -26], rib, [12, 0, 0]); for (let q = 0; q < 6; q++) k.c("tooth", [-13.6, -5.4 + (q & 1) * 1.4, -31 + q * 2.5], [-12.4, -1, -29.4 + q * 2.5], rib, [q * 4 - 8, 0, 0]); k.bone("edge_glow", [-13, 0, -24], [0, 0, 0], () => k.c("edge", [-14.5, 2.6, -32], [-11.5, 3.6, -16], lit(-2, 12))); });
        });
      });
    });
  },
};
export const T = { husk_servant: 512, husk_archer: 512, husk_captain: 1024 };
export function hollow(id) { const k = new Blocks(id, { T: T[id], D: id === "husk_captain" ? 1.6 : 2 }); MODELS[id](k); return k.finish(id === "husk_captain" ? { cell: .6, lo: [-40, -8, -44], N: [134, 110, 134] } : {}); }

// ---------------------------------------------------------------- motions. Seconds = server ticks / 20 (AhamkaraHeart.java names them through RaidMobs.act)
const pos = v => Math.max(0, v), Z = [0, 0], R0 = { arm: Z, fore: Z, leg: [0, 3], shin: 4 };
const make = (f, fist = []) => { const rig = { one: { tor: "body", hd: "head" }, two: { leg: ["leg_l", "leg_r"], shin: ["shin_l", "shin_r"], arm: ["arm_l", "arm_r"], fore: ["fore_l", "fore_r"] }, fist }, P = poser(rig), O = loop(P);
  const gait = (len, L, A, lean, o = {}) => O(len, a => { const w = S(a), c = C(a); return { tor: [lean, w * (o.tw ?? 5), w * (o.roll ?? 3)], hd: [-lean * .7, -w * 4, 0], legL: [w * L, 2], legR: [-w * L, 2], shinL: pos(c) * L * 1.4 + 6, shinR: pos(-c) * L * 1.4 + 6, armL: [-w * A + (o.arm ?? 0), 4], armR: [w * A + (o.arm ?? 0), 4], foreL: [pos(-w) * A * .6 + (o.fore ?? 0), 0], foreR: [pos(w) * A * .6 + (o.fore ?? 0), 0], air: Math.abs(c) * (o.hop ?? .8), ...o.f?.(a, w) }; });
  return { rig, moves: f({ K: keys(P), O, gait, sh: (a, x, y) => shake(["body", "head"], a, x, y) }) }; };
/** climbs out of the light: 14 ticks */
const rise = (K, h) => ({ ...K(.7, [[0, { tor: [-46, 0, 0], hd: [-20, 0, 0], arm: [60, 20], fore: [30, 0], leg: [40, 6], shin: 80, air: -h }], [.4, { tor: [-34, 8, 0], hd: [20, 0, 0], arm: [80, 40], fore: [10, 0], leg: [34, 8], shin: 60, air: -h * .12 }, "out"], [.7, R0]]) });
export const MOVES = {
  husk_servant: make(({ K, O, gait }) => ({
    idle: O(1.8, a => { const tw = pos(S(a * 2 + 1)) ** 8; return { tor: [S(a) * 3, 0, S(a) * 2], hd: [-S(a) * 4, S(a) * 12 + tw * 16, tw * 18], arm: [S(a) * 5 + 6, 4 + C(a) * 3], fore: [C(a) * 6, 0], legR: [14, 4], legL: [-8, 4], shinR: 24, shinL: 18 }; }),
    walk: gait(.45, 50, 40, -12, { hop: 2, arm: 10, fore: 16, tw: 12, roll: 5 }),
    // claws land on tick 4 of 10
    attack: K(.5, [[0, { ...R0, armR: [70, 30], foreR: [40, 0] }], [.1, { armR: [136, 30], foreR: [36, 0], armL: [20, 14], tor: [18, -28, 0], hd: [-6, 22, 0], legR: [-16, 4], legL: [26, 4], shinL: 30, shinR: 14 }], [.21, { armR: [52, -24], foreR: [4, 0], armL: [80, 26], foreL: [30, 0], tor: [-22, 26, 0], hd: [24, -20, 0], legR: [-32, 4], legL: [42, 4], shinL: 40, shinR: 20, z: -3 }, "in"], [.34, { armR: [16, 0], foreR: [10, 0], armL: [48, -22], tor: [-20, -18, 0], hd: [18, 14, 0], legR: [-30, 4], legL: [40, 4], shinL: 40, shinR: 20, z: -3 }, "in"], [.5, R0]]),
    rise: rise(K, 34),
  }), ["fore_l", "fore_r"]),
  husk_archer: make(({ K, O, gait }) => ({
    idle: O(2.6, a => ({ tor: [S(a) * 1.5, S(a) * 3, 0], hd: [-S(a) * 2, C(a) * 12, 0], armR: [14 + S(a) * 3, 4], foreR: [20, 0], armL: [6 - S(a) * 3, 6], foreL: [S(a) * 4, 0], legR: [8, 3], legL: [-6, 3], shin: 10 })),
    walk: gait(.8, 28, 12, -6, { f: (a, w) => ({ armR: [30 + w * 6, 4], foreR: [26, 0], armL: [w * 22, 6] }) }),
    // the streak leaves on tick 9 of 18
    attack: K(.9, [[0, R0], [.3, { tor: [-2, -26, 0], hd: [4, 24, 0], armR: [70, 0, 24], foreR: [6, 0], armL: [46, -18], foreL: [40, -10], legL: [18, 3], legR: [-18, 4], shin: 16 }], [.43, { tor: [-3, -28, 0], hd: [5, 26, 0], armR: [73, 0, 26], foreR: [6, 0], armL: [48, -18], foreL: [42, -10], legL: [20, 3], legR: [-20, 4], shin: 18 }], [.5, { tor: [12, -36, 0], hd: [-6, 32, 0], armR: [80, 0, 28], foreR: [10, 0], armL: [38, -14], foreL: [40, -10], legL: [16, 3], legR: [-26, 4], shin: 14, z: 2 }, "out"], [.9, R0]]),
    rise: rise(K, 40),
  }), ["fore_l", null]),
  husk_captain: make(({ K, O, gait, sh }) => ({
    idle: O(3, a => ({ tor: [S(a) * 1.6, 0, 0], hd: [-S(a), C(a) * 10, 0], armL: [16 + S(a) * 2, 8], foreL: [34, 0], armR: [4 + S(a) * 2, 8], foreR: [10, 0], leg: [2, 6], shin: 10 })),
    walk: gait(1.05, 27, 16, -7, { tw: 7, roll: 5, f: (a, w) => ({ armL: [24 + w * 8, 8], foreL: [36, 0], armR: [-w * 22, 8] }) }),
    // the cleaver lands on tick 13 of 26
    attack: K(1.3, [[0, R0], [.35, { tor: [10, 16, 0], hd: [6, -10, 0], armL: [120, 10], foreL: [40, 0], armR: [96, -10], foreR: [40, -10], legL: [-14, 6], legR: [16, 6], shinL: 12, shinR: 26 }], [.55, { tor: [16, 18, 0], hd: [2, -10, 0], armL: [140, 8], foreL: [48, 0], armR: [116, -10], foreR: [44, -10], legL: [-18, 6], legR: [20, 6], shinL: 12, shinR: 30, air: 1 }], [.65, { tor: [-34, -8, 0], hd: [30, 6, 0], armL: [54, 0], foreL: [8, 0], armR: [60, -14], foreR: [20, -10], legL: [44, 6], legR: [-26, 6], shinL: 44, shinR: 24, z: -5 }, "in"], [.95, { tor: [-32, -8, 0], hd: [28, 6, 0], armL: [50, 0], foreL: [8, 0], armR: [50, -8], foreR: [20, -8], legL: [42, 6], legR: [-24, 6], shinL: 44, shinR: 24, z: -5 }], [1.3, R0]]),
    // volley from the open hand: streaks on ticks 10, 14, 18 of 26
    shoot: K(1.3, [[0, R0], [.4, { tor: [-2, -30, 0], hd: [4, 28, 0], armR: [86, 0, 28], foreR: [4, 0], armL: [-20, 20], foreL: [40, 0], legL: [22, 6], legR: [-20, 6], shin: 20 }], ...[.5, .7, .9].flatMap((t, q) => [[t, { tor: [6, -38, 0], hd: [-2, 34, 0], armR: [92, 0, 32], foreR: [8, 0], armL: [-24, 24], foreL: [44, 0], legL: [18, 6], legR: [-26, 6], shin: 16, z: 1.5 }, "out"], [t + .1, { tor: [-2, -30, 0], hd: [4, 28, 0], armR: [86, 0, 28], foreR: [4, 0], armL: [-20, 20], foreL: [40, 0], legL: [22, 6], legR: [-20, 6], shin: 20 }]]), [1.3, R0]], { add: sh(.7, .4, 1) }),
    rise: rise(K, 58),
  }), ["fore_l", null]),
};
