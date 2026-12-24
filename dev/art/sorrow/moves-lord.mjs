// 비탄의 군주: one motion per pattern of SorrowCrown.java. Seconds = server ticks / 20.
import { S, C, PI, poser, keys, loop, shake } from "./motion.mjs";
const pos = v => Math.max(0, v), Z = [0, 0];
const rig = {
  one: { tor: "body", ch: "chest", hd: "head", beard: "beard", cape: "cape", capeb: "cape_b", bell: "bell" },
  two: { arm: ["arm_r", "arm_l"], fore: ["hand_r", "hand_l"], leg: ["leg_r", "leg_l"], shin: ["shin_r", "shin_l"], axr: ["axe_r_glow", "axe_l_glow"] },
  size: { ax: [["axe_r_glow", "axe_l_glow"], .001], fire: [["fire_r_glow", "fire_l_glow"], .001], open: [["open_r_glow", "open_l_glow"], .001] }, fist: ["hand_r", "hand_l"], drop: /^sun/,
  // the broken sun: spin = degrees, sag = pieces hanging loose, drop = pieces falling off one after the other
  extra: (o, add) => { for (let q = 0; q < 14; q++) if (q !== 9) { const h = (q * 5 % 7) / 7, d = pos((o.drop ?? 0) * 1.7 - h * .7); add("sun" + q, "r", [d * 50, 0, (o.spin ?? 0) + (h - .5) * (o.sag ?? 0)]); if (d) add("sun" + q, "t", [0, Math.min(1, d * d), 0]); } },
};
const P = poser(rig), K = keys(P), O = loop(P), sh = (a, f, t) => shake(["chest", "head"], a, f, t);
const REST = { arm: Z, fore: Z, leg: Z, shin: 0 }, KN = { legR: [6, 12], legL: [16, 12], shinR: 98, shinL: 104 };
const SPREAD = { tor: [8, 0, 0], ch: [26, 0, 0], hd: [18, 0, 0], arm: [-12, 74], fore: [34, 0], legR: [20, 6], legL: [-16, 6], shinR: 12, shinL: 26, cape: [-22, 0, 0], beard: [20, 0, 0] };
const LIMP = { ...KN, tor: [-6, 0, 0], ch: [-10, 0, 0], hd: [-22, 0, 6], arm: [6, 12], fore: [10, 0], sag: 34, cape: [-4, 0, 0] };
const UP = { ch: [22, 0, 0], hd: [20, 0, 0], arm: [146, 30], fore: [16, -10], leg: [2, 9], shin: 6, cape: [-20, 0, 0] };

/** soul fire: the hand is up for the last 16 ticks and lets go at .8 s */
const thr = h => {
  const n = h > 0 ? "R" : "L", m = h > 0 ? "L" : "R", bend = { shinL: h > 0 ? 34 : 14, shinR: h > 0 ? 14 : 34 };
  return K(1.6, [[0, REST],
    [.45, { ch: [12, -14 * h, 0], hd: [4, 12 * h, 0], ["arm" + n]: [112, 12], ["fore" + n]: [34, 0], ["arm" + m]: [22, 4], ["fore" + m]: [20, 0], ["leg" + n]: [-10, 4], ["leg" + m]: [12, 4], shin: 12, ["fire" + n]: .7, cape: [-6, 0, 0] }],
    [.7, { ch: [17, -20 * h, 0], hd: [2, 18 * h, 0], ["arm" + n]: [128, 14], ["fore" + n]: [46, 0], ["arm" + m]: [34, 2], ["fore" + m]: [24, 0], ["leg" + n]: [-14, 4], ["leg" + m]: [18, 4], shin: 16, ["fire" + n]: 1.25, cape: [-9, 0, 0] }],
    [.8, { ch: [-12, 18 * h, 0], hd: [12, -12 * h, 0], ["arm" + n]: [74, 0], ["fore" + n]: [4, 0], ["arm" + m]: [-18, 8], ["fore" + m]: [12, 0], ["leg" + n]: [-20, 4], ["leg" + m]: [26, 4], ...bend, cape: [-26, 0, 0], beard: [18, 0, 0] }, "in"],
    [1.05, { ch: [-16, 22 * h, 0], hd: [14, -14 * h, 0], ["arm" + n]: [48, -6], ["fore" + n]: [8, 0], ["arm" + m]: [-20, 8], ["leg" + n]: [-20, 4], ["leg" + m]: [26, 4], ...bend, cape: [-12, 0, 0] }], [1.6, REST]]);
};
/** hit on the glowing hand: reared back for 10 ticks, the axe forms and goes up, comes down on tick 40, sinks away 20-30 ticks later */
const axe = h => {
  const n = h > 0 ? "R" : "L", m = h > 0 ? "L" : "R", e = h > 0 ? 0 : 1, G = (a, f, x, q = 1) => ({ ["arm" + n]: [a[0] + 17 * e, a[1]], ["fore" + n]: [f[0] + 10 * e, f[1]], // the left arm hangs straighter at rest
    ["axr" + n]: [x, 0], ["ax" + n]: q }), lunge = d => ({ ["leg" + n]: [-26, 8], ["leg" + m]: [46 + d, 8], ["shin" + n]: 22, ["shin" + m]: 50 + d });
  return K(3.9, [[0, REST], [.14, { ...SPREAD, sag: 40, ...G([-12, 74], [34, 0], 0, .001) }, "out"], [.5, { ...SPREAD, ch: [21, 0, 0], sag: 16, ...G([-6, 66], [40, 0], 0, .5) }],
    [1.25, { ch: [18, -18 * h, 0], hd: [0, 16 * h, 0], ...G([134, 12], [30, 0], -20), ["arm" + m]: [34, 8], ["fore" + m]: [30, 0], ["leg" + n]: [-18, 6], ["leg" + m]: [18, 6], shin: 16, cape: [-14, 0, 0] }],
    [1.86, { ch: [23, -24 * h, 0], hd: [0, 20 * h, 0], ...G([146, 12], [36, 0], -26), ["arm" + m]: [44, 8], ["fore" + m]: [30, 0], ["leg" + n]: [-20, 6], ["leg" + m]: [22, 6], shin: 18, cape: [-18, 0, 0] }],
    [2, { tor: [-10, 6 * h, 0], ch: [-16, 14 * h, 0], hd: [22, -10 * h, 0], ...G([32, -6], [2, 0], -66), ["arm" + m]: [-34, 18], ["fore" + m]: [20, 0], ...lunge(2), cape: [-28, 0, 0], capeb: [-12, 0, 0], beard: [24, 0, 0], sag: 14 }, "in"],
    [2.12, { tor: [-10, 6 * h, 0], ch: [-13, 14 * h, 0], hd: [20, -10 * h, 0], ...G([34, -6], [4, 0], -68), ["arm" + m]: [-28, 18], ["fore" + m]: [20, 0], ...lunge(0), cape: [-20, 0, 0] }],
    [3, { tor: [-10, 6 * h, 0], ch: [-15, 14 * h, 0], hd: [18, -8 * h, 0], ...G([32, -6], [2, 0], -66), ["arm" + m]: [-24, 14], ["fore" + m]: [18, 0], ...lunge(1) }],
    [3.35, { tor: [-5, 3 * h, 0], ch: [-6, 6 * h, 0], hd: [8, 0, 0], ...G([24, -2], [10, 0], -40, .001), ["leg" + n]: [-12, 5], ["leg" + m]: [24, 5], shin: 26 }], [3.9, REST]], { add: sh(1.2, 1.3, 1.9) });
};
const FLAT = { legR: [-84, 10], legL: [-74, 12], shinR: 12, shinL: 20 };
export default { rig, moves: {
  idle: O(4, a => { const w = S(a); return { ch: [w * 2.4, S(a) * 1.5, 0], hd: [-w * 2 - 2, C(a) * 6, S(a) * 2], arm: [-w * 3, 1.5 + w * 1.6], foreR: [w * 4, 0], foreL: [C(a) * 5, 0], beard: [C(a) * 3, 0, 0], cape: [-3 - C(a) * 3, 0, w * 1.4], capeb: [-4 - S(a - 1.1) * 5, 0, 0], bell: [C(a) * 7, 0, S(a) * 6], sag: 3 + w * 3 }; }),
  appear: K(2.4, [[0, { ...LIMP, air: -112, sag: 0 }], [.9, { ...LIMP, tor: [-14, 0, 0], ch: [-14, 0, 0], arm: [54, 26], fore: [-4, 0], air: -18, sag: 0 }, "out"], [1.35, { ...KN, legL: [54, 12], shinL: 66, tor: [-18, 0, 0], ch: [-10, 0, 0], hd: [10, 0, 0], arm: [34, 18], fore: [4, 0] }], [1.8, { ...UP, arm: [30, 78], fore: [44, 0], ch: [28, 0, 0], hd: [24, 0, 0], cape: [-30, 0, 0] }, "back"], [2.4, REST]], { add: sh(1.5, 1.7, 2.2) }),
  throwR: thr(1), throwL: thr(-1), axeR: axe(1), axeL: axe(-1),
  // 문지기가 모두 쓰러짐: the hands sink and the gem on the brow lies open
  expose: O(3, a => ({ tor: [-5, 0, 0], ch: [-9 + S(a) * 3, 0, 0], hd: [8 + S(a) * 3, S(a) * 7, 0], arm: [4 + S(a) * 3, 9], fore: [4, 0], leg: [10, 7], shin: 24, sag: 16 + S(a) * 6, cape: [-5, 0, 0], bell: [S(a) * 8, 0, 0] })),
  // 진짜 군주 기절: knocked back, then down on both knees
  stun: K(2, [[0, REST], [.16, { ...SPREAD, sag: 60 }, "out"], [.55, { ...SPREAD, ch: [16, 0, 8], hd: [10, 0, 14], arm: [10, 56], legR: [-20, 8], legL: [22, 8], shin: 30, sag: 50, z: 3 }], [.95, { ...KN, tor: [-4, 0, 0], ch: [6, 0, 0], hd: [14, 0, 6], arm: [26, 40], fore: [30, 0], sag: 50, cape: [-20, 0, 0], z: 3 }, "in"], [1.3, { ...LIMP, tor: [-14, 0, 0], ch: [-18, 0, 0], hd: [-26, 0, 6], arm: [26, 16], fore: [4, 0], z: 3 }], [2, { ...LIMP, z: 3 }]]),
  groggy: O(3, a => { const w = S(a); return { ...LIMP, z: 3, tor: [-6 + w * 2, 0, w * 3], ch: [-10 + w * 5, w * 3, 0], hd: [-22 - w * 4, w * 9, 6 + w * 5], arm: [6 + w * 3, 12 + w * 2], sag: 34 + w * 8, bell: [w * 10, 0, 0], beard: [w * 4, 0, 0] }; }),
  rise: K(1.4, [[0, { ...LIMP, z: 3 }], [.5, { ...KN, legL: [58, 12], shinL: 68, tor: [-16, 0, 0], ch: [-14, 0, 0], hd: [6, 0, 0], arm: [30, 8], fore: [30, 0], sag: 10 }], [1.1, { ...UP, ch: [28, 0, 0], arm: [156, 34], cape: [-34, 0, 0], fire: 1 }], [1.4, { ...UP, fire: .75 }]], { add: sh(1.4, .9, 1.35) }),
  // 영혼 촉수 기둥: both hands high, the sun turns and drinks the souls
  gather: { ...O(6, a => { const w = S(a * 3); return { ...UP, ch: [22 + w * 3, 0, 0], hd: [20 - w * 2, S(a) * 5, 0], arm: [146 + w * 5, 30 + w * 5], fore: [16 - w * 5, -10], cape: [-22 - w * 7, 0, 0], capeb: [-10 - S(a * 3 - 1) * 9, 0, 0], beard: [10 + w * 5, 0, 0], fire: .75 + w * .2, spin: -a / PI * 180, bell: [w * 8, 0, 0] }; }), turn: Object.fromEntries(Array.from({ length: 14 }, (_, q) => q).filter(q => q !== 9).map(q => ["sun" + q, [0, 0, -360]])) },
  // 보석이 가득 참: 모두 함께 울어라
  wipe: K(2.4, [[0, { ...UP, fire: .75 }], [.5, { ...UP, ch: [30, 0, 0], arm: [160, 14], fore: [30, -14], fire: 1.4, spin: -60 }], [.68, { tor: [-26, 0, 0], ch: [-24, 0, 0], hd: [34, 0, 0], arm: [56, 0], fore: [2, 0], legR: [30, 12], legL: [14, 12], shinR: 54, shinL: 48, cape: [-26, 0, 0], capeb: [-12, 0, 0], beard: [24, 0, 0], sag: 20, spin: -130 }, "in"], [1.1, { tor: [-24, 0, 0], ch: [-22, 0, 0], hd: [32, 0, 0], arm: [54, 0], fore: [4, 0], legR: [28, 12], legL: [14, 12], shinR: 52, shinL: 46, spin: -150 }], [1.5, { ...SPREAD, ch: [34, 0, 0], hd: [28, 0, 0], arm: [8, 88], spin: -200 }, "back"], [2.1, { ...SPREAD, ch: [30, 0, 0], hd: [28, 0, 0], arm: [4, 80], spin: -300 }], [2.4, { ...REST, spin: -360 }]], { add: sh(2, 1.5, 2.1) }),
  // 허상: folds into itself and is pulled under
  vanish: K(1.5, [[0, REST], [.2, { ...SPREAD, sag: 70 }, "out"], [.7, { ...KN, tor: [-20, 0, 0], ch: [-24, 0, 0], hd: [-20, 0, 0], arm: [58, -18], fore: [66, -14], sag: 90, spin: -40 }], [1.5, { ...KN, tor: [-28, 0, 0], ch: [-26, 0, 0], hd: [-24, 0, 0], arm: [64, -20], fore: [74, -14], sag: 180, spin: -160, all: [0, 200, 0], big: [.04, .4, .04], air: -24 }, "in"]]),
  death: K(4.2, [[0, LIMP], [.4, { ...LIMP, tor: [6, 0, 4], ch: [26, 0, 0], hd: [28, 0, 10], arm: [10, 66], fore: [40, 0], sag: 60 }, "out"], [1.2, { ...KN, tor: [2, 0, 4], ch: [16, 0, 0], hd: [24, 0, 8], armR: [118, 6], foreR: [20, 0], armL: [10, 20], sag: 40, drop: .1 }], [1.9, { ...KN, tor: [-4, 0, 2], ch: [2, 0, 0], hd: [0, 0, 10], armR: [70, 6], foreR: [20, 0], armL: [8, 16], drop: .45 }], [2.6, { ...FLAT, tor: [-70, 0, 5], ch: [2, 0, 0], hd: [34, 20, 0], armR: [140, 34], armL: [30, 30], fore: [4, 0], drop: .8 }, "in"], [4.2, { ...FLAT, tor: [-72, 0, 5], hd: [32, 26, 0], armR: [138, 36], armL: [30, 32], fore: [4, 0], drop: 1 }]], { fall: true }),
} };
