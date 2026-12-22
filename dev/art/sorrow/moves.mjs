// What the eight mourners of 통곡의 왕좌 do, one motion per attack of HiveMobs.java. Seconds = server ticks / 20.
import { S, C, PI, poser, keys, loop, shake } from "./motion.mjs";
import lord from "./moves-lord.mjs";
const pos = v => Math.max(0, v), Z = [0, 0], R0 = { arm: Z, leg: Z, shin: 0, fore: Z };
const legs = ["leg_l", "leg_r"], shins = ["shin_l", "shin_r"], arms = ["arm_l", "arm_r"], fores = ["fore_l", "fore_r"];
/** walking: L = leg swing, A = arm swing */
const gait = (P, len, L, A, lean, o = {}) => loop(P)(len, a => { const w = S(a), c = C(a); return { tor: [lean, w * (o.tw ?? 5), w * (o.roll ?? 3)], hd: [-lean * .7, -w * 3, -w * 3], legL: [w * L, 0], legR: [-w * L, 0], shinL: pos(c) * L * 1.4 + 5, shinR: pos(-c) * L * 1.4 + 5, armL: [-w * A + (o.arm ?? 0), o.out ?? 3], armR: [w * A + (o.arm ?? 0), o.out ?? 3], foreL: [pos(-w) * A * .7 + (o.fore ?? 0), 0], foreR: [pos(w) * A * .7 + (o.fore ?? 0), 0], air: Math.abs(c) * (o.hop ?? 0), jaw: o.jaw, ...(o.f?.(a, w, c)) }; });
const mob = (two, one, f, o = {}) => { const rig = { one: { tor: "body", hd: "head", ...one }, two: { leg: legs, arm: arms, ...two }, ...o }, P = poser(rig); return { rig, moves: f({ K: keys(P), O: loop(P), G: (...a) => gait(P, ...a), sh: (a, x, y) => shake(["body", "head"], a, x, y) }) }; };

export const MOBS = {
  boss_lord: lord,
  // 굶주린 구울: claws on tick 3 of 9
  hive_runner: mob({ shin: shins, fore: ["st_fore1", "st_fore-1"] }, { jaw: "st_jaw" }, ({ K, O, G }) => ({
    idle: O(1.6, a => { const tw = pos(S(a * 2 + 1)) ** 8; return { tor: [S(a) * 3, 0, S(a) * 2], hd: [-S(a) * 4, S(a) * 12 + tw * 14, tw * 16], arm: [S(a) * 5 + 14, 4 + C(a) * 3], fore: [C(a) * 7, 0], legR: [16, 4], legL: [-8, 4], shinR: 26, shinL: 18, jaw: [-6 - S(a) * 6, 0, 0] }; }),
    walk: G(.4, 54, 46, -14, { hop: 2.4, arm: 16, fore: 14, tw: 12, roll: 5, jaw: [-12, 0, 0] }),
    attack: K(.45, [[0, { ...R0, armR: [120, 26], foreR: [30, 0], armL: [30, 10], tor: [16, -26, 0], hd: [10, 20, 0], legR: [-14, 4], legL: [30, 4], shinL: 34, shinR: 14, jaw: [-26, 0, 0] }],
      [.15, { armR: [58, -26], foreR: [-10, 0], armL: [104, 30], foreL: [34, 0], tor: [-20, 24, 0], hd: [22, -18, 0], legR: [-34, 4], legL: [44, 4], shinL: 40, shinR: 20, jaw: [-34, 0, 0], z: -3 }, "in"],
      [.29, { armR: [10, 4], foreR: [10, 0], armL: [52, -28], foreL: [-10, 0], tor: [-24, -20, 0], hd: [22, 16, 0], legR: [-34, 4], legL: [46, 4], shinL: 42, shinR: 20, jaw: [6, 0, 0], z: -4 }, "in"], [.45, { ...R0, arm: [20, 6], tor: [-2, 0, 0], leg: [6, 4], shin: 16 }]]),
    death: K(1.1, [[0, R0], [.18, { tor: [40, 20, 0], hd: [30, 0, 20], arm: [60, 50], fore: [30, 0], legR: [34, 4], legL: [-10, 4], shin: 20, jaw: [-34, 0, 0] }, "out"], [.6, { tor: [-34, 24, 30], hd: [-10, 30, 0], arm: [40, 50], legR: [-30, 10], legL: [-24, 10], shin: 70, jaw: [-30, 0, 0] }, "in"], [1.1, { tor: [-48, 24, 34], hd: [6, 40, 0], armR: [150, 24], armL: [20, 40], fore: [6, 0], legR: [-84, 10], legL: [-70, 10], shin: 22, jaw: [-24, 0, 0] }]], { fall: true }),
  }), { fist: ["st_fore1", "st_fore-1"] }),

  // 부패 구울: swells for 20 ticks, then bursts
  hive_bomber: mob({ shin: shins, fore: ["st_fb1", "st_fb-1"] }, {}, ({ K, O, G, sh }) => ({
    idle: O(2.2, a => ({ tor: [S(a) * 2, 0, S(a) * 3], hd: [S(a) * 5, S(a) * 6, -8 + S(a) * 6], arm: [S(a) * 5, 2], fore: [C(a) * 4, 0], leg: [2, 4], shin: 8, belly: [1 + S(a) * .035, 1 - S(a) * .02, 1 + S(a) * .06] })),
    walk: G(1.1, 24, 20, -5, { tw: 8, roll: 9, out: 6, f: (a, w) => ({ belly: [1 + S(a * 2) * .04, 1 + C(a * 2) * .05, 1 + S(a * 2) * .04], hd: [4, 0, -10 + w * 8] }) }),
    burst: K(1.05, [[0, R0], [.15, { tor: [-10, 0, 0], hd: [-16, 0, 0], arm: [44, -10], fore: [40, -14], leg: [8, 8], shin: 22, belly: .9 }], [.4, { tor: [10, 0, 0], hd: [20, 0, -10], arm: [12, 40], fore: [20, 0], leg: [2, 12], shin: 12, belly: 1.18 }], [.55, { tor: [6, 0, 0], hd: [14, 0, 12], arm: [16, 36], fore: [24, 0], leg: [4, 12], shin: 16, belly: 1.1 }],
      [.8, { tor: [16, 0, 0], hd: [30, 0, -8], arm: [4, 64], fore: [16, 0], leg: [0, 14], shin: 10, belly: 1.42 }], [1, { tor: [20, 0, 0], hd: [38, 0, 0], arm: [0, 84], fore: [10, 0], leg: [-2, 16], shin: 6, belly: 1.7, air: 2 }, "in"], [1.05, { tor: [24, 0, 0], hd: [50, 0, 0], arm: [-6, 104], leg: [-4, 26], shin: 4, belly: 2, big: [1.12, 1.12, 1.12], air: 3 }]], { add: sh(2.2, .4, 1) }),
    death: K(1.2, [[0, R0], [.2, { tor: [18, 0, 0], hd: [24, 0, 10], arm: [30, 50], leg: [6, 8], shin: 24, belly: 1.15 }, "out"], [.7, { tor: [-30, 0, 10], hd: [-20, 0, 0], arm: [50, 30], leg: [4, 12], shin: 96, belly: 1.25 }, "in"], [1.2, { tor: [-70, 0, 12], hd: [10, 20, 0], armR: [140, 40], armL: [16, 40], legR: [-84, 14], legL: [-74, 14], shin: 18, belly: [1.2, 1.1, .5] }]], { fall: true }),
  }), { size: { belly: ["belly", 1] }, fist: ["st_fb1", "st_fb-1"] }),

  // 군체 사도: the cannon is the -x arm; shots on ticks 6, 9, 12 of 18
  hive_acolyte: mob({ fore: ["fore_l", null] }, {}, ({ K, O, G }) => ({
    idle: O(2.6, a => ({ tor: [S(a) * 1.5, S(a) * 3, 0], hd: [-S(a) * 2, C(a) * 8, 0], armR: [16 + S(a) * 3, 4], foreR: [44 + S(a) * 6, 0], armL: [6 + S(a) * 2, 6] })),
    walk: G(.95, 18, 8, -6, { f: (a, w) => ({ armR: [20 + w * 8, 4], foreR: [44 - w * 8, 0], armL: [30 + S(a * 2) * 3, 4] }) }),
    attack: K(.95, [[0, R0], [.24, { tor: [-4, 26, 0], hd: [2, -24, 0], armL: [88, 0, 26], armR: [52, -14], foreR: [54, -14], legL: [-14, 2], legR: [14, 2] }],
      ...[.3, .45, .6].flatMap((t, q) => [[t, { tor: [-3, 26, 0], hd: [2, -24, 0], armL: [89, 0, 26], armR: [52, -14], foreR: [54, -14], legL: [-14, 2], legR: [14, 2] }, "l"], [t + .05, { tor: [7, 32, 0], hd: [0, -30, 0], armL: [106 + q * 2, 0, 31], armR: [54, -10], foreR: [58, -14], legL: [-18, 2], legR: [10, 2], z: 1 + q * .4 }, "out"]]), [.95, R0]]),
    death: K(1.3, [[0, R0], [.2, { tor: [14, 10, 0], hd: [26, 0, 12], arm: [40, 40], foreR: [40, 0], leg: [6, 2] }, "out"], [.75, { tor: [-26, 10, 6], hd: [-20, 0, 0], arm: [50, 16], legR: [-34, 3], legL: [-28, 3] }, "in"], [1.3, { tor: [-8, 6, 6], hd: [22, 20, 0], armR: [150, 24], armL: [8, 26], legR: [-8, 3], legL: [2, 3], all: [-80, 0, 0] }, "in"]], { fall: true }),
  }), { fist: ["fore_l", null] }),

  // 통곡 기사: the cannon (-x) fires on tick 16 of 28, the shield bash lands on tick 3 of 8
  hive_knight: mob({ shin: shins, fore: fores }, {}, ({ K, O, G, sh }) => ({
    idle: O(3, a => ({ tor: [S(a) * 1.2, 0, 0], hd: [-S(a), C(a) * 9, 0], armR: [14 + S(a) * 2, 2, 26], foreR: [22, 0], armL: [6 + S(a) * 2, 4], foreL: [12, 0], leg: [4, 5], shin: 9 })),
    walk: G(1.15, 24, 12, -5, { tw: 6, roll: 5, f: (a, w) => ({ armR: [22 + w * 6, 2, 30], foreR: [34, 0], armL: [6 - w * 14, 4], foreL: [18, 0] }) }),
    cannon: K(1.4, [[0, R0], [.35, { tor: [-6, 22, 0], hd: [4, -20, 0], armL: [70, 2, 22], foreL: [20, 0], armR: [44, 4, 20], foreR: [40, 0], legL: [-20, 8], legR: [22, 8], shinL: 14, shinR: 34 }], [.79, { tor: [-9, 24, 0], hd: [6, -22, 0], armL: [68, 0, 24], foreL: [23, 0], armR: [50, 4, 24], foreR: [40, 0], legL: [-24, 8], legR: [26, 8], shinL: 16, shinR: 40 }],
      [.87, { tor: [16, 38, 0], hd: [-4, -34, 0], armL: [84, 4, 36], foreL: [22, 0], armR: [26, 24, 10], foreR: [30, 0], legL: [-34, 8], legR: [10, 8], shinL: 14, shinR: 14, z: 5 }, "out"], [1.1, { tor: [4, 28, 0], hd: [0, -24, 0], armL: [80, 2, 28], foreL: [26, 0], armR: [34, 8, 16], foreR: [30, 0], legL: [-28, 8], legR: [18, 8], shinL: 14, shinR: 26, z: 5 }], [1.4, R0]], { add: sh(.9, .35, .79) }),
    bash: K(.5, [[0, { tor: [4, -26, 0], hd: [0, 22, 0], armR: [30, 8, 30], foreR: [60, 0], armL: [-10, 6], legR: [-12, 6], legL: [20, 6], shin: 20 }], [.15, { tor: [-18, 46, 0], hd: [14, -40, 0], armR: [76, 6, 40], foreR: [14, 0], armL: [-36, 10], legR: [44, 6], legL: [-32, 6], shinR: 44, shinL: 20, z: -5 }, "in"], [.26, { tor: [-18, 46, 0], hd: [14, -40, 0], armR: [72, 6, 40], foreR: [18, 0], armL: [-32, 10], legR: [44, 6], legL: [-32, 6], shinR: 44, shinL: 20, z: -5 }], [.5, R0]]),
    death: K(2, [[0, R0], [.3, { tor: [10, 0, 6], hd: [20, 0, 8], arm: [24, 34], fore: [30, 0], legR: [16, 6], legL: [-14, 6], shin: 26 }, "out"], [.8, { tor: [-10, 0, 0], hd: [-20, 0, 0], armR: [40, 6], armL: [20, 10], fore: [16, 0], leg: [4, 8], shin: 94 }, "in"], [1.25, { tor: [-13, 0, 0], hd: [-26, 0, 0], armR: [40, 6], armL: [20, 10], fore: [16, 0], leg: [4, 8], shin: 94 }], [1.7, { tor: [-82, 0, 6], hd: [16, 16, 0], armR: [12, 30], armL: [146, 16], legR: [-84, 8], legL: [-76, 8], shin: 14 }, "in"], [2, { tor: [-80, 0, 6], hd: [12, 16, 0], armR: [12, 30], armL: [144, 16], legR: [-82, 8], legL: [-76, 8], shin: 14 }]], { fall: true }),
  }), { fist: ["fore_l", null] }),

  // 군체 주술사: floats; the +x hand throws on tick 6, the other on tick 14, of 24
  hive_wizard: mob({ leg: [null, null], fore: fores }, { robe: "robe", halo: "st_halo" }, ({ K, O }) => ({
    idle: O(3, a => ({ air: 5 + S(a) * 1.6, tor: [S(a) * 2, S(a) * 3, 0], hd: [-S(a) * 2, C(a) * 6, S(a) * 3], arm: [18 + S(a) * 5, 8 + C(a) * 4], fore: [30 + S(a) * 6, 0], robe: [-4 - C(a) * 5, 0, S(a) * 3], orb: 1 + S(a * 3) * .12 })),
    walk: O(1.4, a => ({ air: 5 + S(a * 2), tor: [-16, S(a) * 4, S(a) * 3], hd: [14, 0, -S(a) * 3], arm: [-14 + S(a) * 6, 16], fore: [18, 0], robe: [-20 - C(a * 2) * 6, 0, S(a) * 5] })),
    attack: K(1.3, [[0, { air: 5, arm: [18, 8], fore: [30, 0] }], [.18, { air: 7, tor: [12, -20, 0], hd: [0, 16, 0], armR: [136, 18], foreR: [40, 0], orbR: 1.9, armL: [40, 10], foreL: [44, 0], robe: [10, 0, 0] }], [.3, { air: 5, tor: [-14, 22, 0], hd: [10, -18, 0], armR: [86, -8], foreR: [4, 0], orbR: .3, armL: [60, 16], foreL: [50, 0], orbL: 1.3, robe: [-18, 0, 0] }, "in"],
      [.55, { air: 7, tor: [12, 20, 0], hd: [0, -16, 0], armR: [40, 10], foreR: [30, 0], orbR: .5, armL: [138, 18], foreL: [40, 0], orbL: 1.9, robe: [10, 0, 0] }], [.7, { air: 5, tor: [-14, -22, 0], hd: [10, 18, 0], armL: [86, -8], foreL: [4, 0], orbL: .3, armR: [24, 14], foreR: [36, 0], orbR: .8, robe: [-18, 0, 0] }, "in"], [1.3, { air: 5, arm: [18, 8], fore: [30, 0] }]]),
    death: K(1.6, [[0, { air: 5 }], [.25, { air: 9, tor: [22, 0, 0], hd: [34, 0, 0], arm: [20, 80], fore: [20, 0], robe: [20, 0, 0], orb: 2 }, "out"], [1, { air: -2, tor: [-26, 0, 6], hd: [-30, 0, 0], arm: [50, 6], fore: [20, 0], robe: [20, 0, 0], orb: .2, robeS: [1.5, .4, 1.5] }, "in"], [1.6, { air: -9, tor: [-58, 0, 8], hd: [-10, 20, 0], arm: [70, 30], robe: [40, 0, 0], orb: .001, robeS: [1.7, .16, 1.7] }]]),
  }), { hover: true, size: { orb: [["hand_l_glow", "hand_r_glow"], 1], robeS: ["robe", 1] } }),

  // 문지기: crouch, leap on tick 3, both axes come down on landing (about tick 21)
  hive_keeper: mob({ shin: shins, fore: fores, axe: ["axe_l", "axe_r"] }, { braid: "st_braid" }, ({ K, O, G }) => { const KN = { leg: [6, 12], shin: 98 }, FLAT = { legR: [-84, 18], legL: [-76, 18], shin: 16, tor: [-84, 0, 0], hd: [6, 0, 0], arm: [140, 56], axe: [60, 0] }; return {
    idle: O(2.4, a => ({ tor: [S(a) * 2, 0, S(a) * 2], hd: [-S(a) * 2, C(a) * 10, 0], arm: [8 + S(a) * 4, 6], fore: [16 + C(a) * 5, 0], leg: [3, 5], shin: 9, braid: [S(a) * 6, 0, 0], axe: [S(a) * 4, 0] })),
    walk: G(.9, 26, 22, -6, { tw: 9, roll: 8, out: 8, fore: 14, f: a => ({ braid: [S(a * 2) * 10, 0, 0] }) }),
    leap: K(1.5, [[0, R0], [.14, { tor: [-18, 0, 0], hd: [16, 0, 0], arm: [-34, 16], fore: [20, 0], leg: [44, 10], shin: 74 }, "out"], [.3, { tor: [-6, 0, 0], hd: [12, 0, 0], arm: [96, 18], fore: [20, 0], legR: [-14, 6], legL: [-26, 6], shin: 14, axe: [-10, 0] }, "out"], [.62, { tor: [18, 0, 0], hd: [2, 0, 0], arm: [164, 16], fore: [24, 0], legR: [50, 8], legL: [34, 8], shin: 62, axe: [-30, 0], braid: [-30, 0, 0] }], [.95, { tor: [18, 0, 0], hd: [2, 0, 0], arm: [170, 14], fore: [30, 0], legR: [42, 8], legL: [30, 8], shin: 44, axe: [-34, 0] }],
      [1.05, { tor: [-30, 0, 0], hd: [30, 0, 0], arm: [58, 0], fore: [2, 0], legR: [46, 12], legL: [34, 12], shin: 72, axe: [-34, 0], braid: [40, 0, 0] }, "in"], [1.2, { tor: [-28, 0, 0], hd: [28, 0, 0], arm: [56, 0], fore: [4, 0], legR: [46, 12], legL: [34, 12], shin: 72, axe: [-34, 0] }], [1.5, R0]], { jump: [.15, 1.05, 24] }),
    stun: O(1.6, a => ({ ...KN, tor: [-12 + S(a) * 3, 0, S(a) * 5], hd: [-14 + S(a * 2) * 4, S(a) * 24, S(a) * 12], arm: [14 + S(a) * 4, 16], fore: [10, 0], axe: [24, 0], braid: [S(a * 2) * 10, 0, 0] })),
    death: K(1.8, [[0, { ...KN, tor: [-12, 0, 0], arm: [14, 16], fore: [10, 0], axe: [24, 0] }], [.08, { ...KN, tor: [-60, 0, 0], hd: [-20, 0, 0], arm: [80, 60], axe: [40, 0] }, "in"], [.3, FLAT], [1, FLAT], [1.8, { ...FLAT, air: -30 }, "in"]], { fall: true }),
  }; }, { fist: fores }),

  // 비탄의 거인: pound on tick 12 of 20; the face gun charges for 10 ticks, then 12 shots 3 ticks apart
  hive_ogre: mob({ shin: shins, fore: ["st_of1", "st_of-1"] }, { jaw: "jaw", coffin: "st_coffin" }, ({ K, O, G }) => { const AIM = { tor: [2, 0, 0], hd: [22, 0, 0], arm: [24, 22], fore: [16, 0], legR: [30, 10], legL: [-16, 10], shinR: 44, shinL: 24 }; return {
    idle: O(3.4, a => ({ tor: [S(a) * 2.4, 0, S(a) * 2], hd: [-S(a) * 3, C(a) * 8, 0], arm: [S(a) * 3 + 4, 3 + S(a) * 2], fore: [C(a) * 5, 0], leg: [6, 4], shin: 14, jaw: [-pos(S(a)) * 8, 0, 0], coffin: [0, 0, S(a) * 2] })),
    walk: G(1.3, 28, 22, -4, { tw: 8, roll: 7, f: (a, w) => ({ coffin: [S(a * 2) * 3, 0, w * 4], jaw: [-4, 0, 0] }) }),
    slam: K(1.05, [[0, R0], [.35, { tor: [34, 0, 0], hd: [10, 0, 0], arm: [156, 16], fore: [20, 0], leg: [2, 7], shin: 10, jaw: [-26, 0, 0], coffin: [-8, 0, 0] }], [.5, { tor: [38, 0, 0], hd: [8, 0, 0], arm: [166, 14], fore: [26, 0], leg: [0, 7], shin: 8, jaw: [-30, 0, 0], coffin: [-10, 0, 0], air: 2 }], [.6, { tor: [-16, 0, 0], hd: [28, 0, 0], arm: [62, -2], fore: [-6, 0], legR: [40, 10], legL: [22, 10], shinR: 56, shinL: 52, jaw: [-34, 0, 0], coffin: [14, 0, 0] }, "in"], [.8, { tor: [-14, 0, 0], hd: [26, 0, 0], arm: [60, -2], fore: [-4, 0], legR: [38, 10], legL: [22, 10], shinR: 54, shinL: 50, jaw: [-14, 0, 0] }], [1.05, R0]]),
    beam: K(2.6, [[0, R0], [.3, { tor: [20, 0, 0], hd: [16, 0, 0], arm: [-20, 26], fore: [30, 0], legR: [18, 8], legL: [-12, 8], shinR: 26, shinL: 16, jaw: [-10, 0, 0], throat: 1.15 }], [.46, { tor: [24, 0, 0], hd: [18, 0, 0], arm: [-24, 30], fore: [34, 0], legR: [20, 8], legL: [-14, 8], shinR: 28, shinL: 16, jaw: [-6, 0, 0], throat: 1.3 }], [.55, { ...AIM, jaw: [-44, 0, 0], throat: 1.1 }, "in"], [2.3, { ...AIM, jaw: [-40, 0, 0], throat: 1.05 }], [2.6, R0]], { add: (p, t) => { // one kick per shot
      if (t < .5 || t > 2.3) return p; const k = Math.exp(-((t - .5) / .15 % 1) * 4), q = { ...p }; for (const [b, v] of [["head", 9], ["body", 3], ["jaw", -12]]) { const r = q[b]?.r ?? [0, 0, 0]; q[b] = { ...q[b], r: [r[0] + k * v, r[1] + (b === "head" ? S(t * 5) * 5 : 0), r[2]] }; } return q; } }),
    death: K(2.4, [[0, R0], [.3, { tor: [36, 0, 8], hd: [26, 0, 10], arm: [40, 50], fore: [40, 0], legR: [20, 8], legL: [-10, 8], shin: 26, jaw: [-44, 0, 0] }, "out"], [.95, { tor: [8, 0, 0], hd: [-6, 0, 0], arm: [20, 18], fore: [10, 0], leg: [8, 12], shin: 96, jaw: [-20, 0, 0], coffin: [0, 0, 8] }, "in"], [1.4, { tor: [2, 0, 0], hd: [-14, 0, 8], arm: [16, 16], fore: [10, 0], leg: [8, 12], shin: 96, jaw: [-14, 0, 0], coffin: [0, 0, 10] }], [2, { tor: [-58, 0, 6], hd: [24, 20, 0], armR: [150, 26], armL: [20, 34], legR: [-84, 12], legL: [-76, 12], shin: 16, jaw: [-26, 0, 0], coffin: [8, 0, 18] }, "in"], [2.4, { tor: [-57, 0, 6], hd: [20, 24, 0], armR: [148, 28], armL: [20, 36], legR: [-84, 12], legL: [-76, 12], shin: 16, jaw: [-20, 0, 0], coffin: [8, 0, 20] }]], { fall: true }),
  }; }, { size: { throat: ["sacs_glow", 1] }, fist: ["st_of1", "st_of-1"] }),
};
// 영혼 촉수: no limbs, a travelling wave through its five joints
{
  const Q = [0, 1, 2, 3, 4], rig = { one: Object.fromEntries(Q.map(q => ["s" + q, "s" + q])), two: {}, size: { orb: ["orb_glow", 1] }, hover: true, extra: (o, add) => { for (let q = 0; q < 4; q++) { add("st_d" + q, "r", [o.open ?? 0, 0, 0]); add("st_e" + q, "r", [(o.open ?? 0) * -.4, 0, 0]); } if (o.sink) add("s0", "t", [0, -o.sink, 0]); } }, P = poser(rig), K = keys(P), O = loop(P);
  const wave = (a, A, B, lag = .8) => Object.fromEntries(Q.map(q => ["s" + q, [S(a - q * lag) * A * (.5 + q * .18), 0, C(a - q * lag) * B * (.5 + q * .18)]])), curl = v => Object.fromEntries(v.map((x, q) => ["s" + q, [x, 0, 0]])), W = wave(0, 11, 9);
  MOBS.hive_tentacle = { rig, moves: {
    idle: O(4, a => ({ ...wave(a, 11, 9), open: S(a) * -5, orb: 1 + S(a * 2) * .08 })),
    rise: K(1.7, [[0, { ...curl([-6, -30, -40, -44, -40]), sink: 78, open: 30, orb: .3 }], [.6, { ...curl([6, 14, 16, 20, 20]), sink: 14, open: 30, orb: .5 }, "out"], [.95, { ...curl([14, 22, 24, 26, 22]), sink: 0, open: -46, orb: .8 }], [1.25, { ...curl([-8, -14, -16, -14, -10]), open: 14, orb: 1.3 }], [1.7, W]]),
    // drinking souls for the lord's gem: stretched up, claws open, the soul beating
    drain: O(2, a => { const b = pos(S(a)) ** 2; return { s0: [-9, 0, S(a) * 3], s1: [-5, 0, S(a - .7) * 6], s2: [12, 0, S(a - 1.4) * 7], s3: [18, 0, S(a - 2.1) * 8], s4: [22, 0, S(a - 2.8) * 8], open: -34 - b * 14, orb: 1.1 + b * .4 }; }),
    hurt: K(.6, [[0, W], [.08, { ...curl([16, 20, 22, 20, 16]), open: -50, orb: .6 }, "out"], [.28, { ...curl([-6, -12, -16, -16, -12]), open: 16, orb: 1.2 }], [.6, W]]),
    death: K(1.9, [[0, W], [.2, { ...curl([20, 26, 26, 22, 18]), open: -60, orb: 2.2 }, "out"], [.5, { s0: [12, 0, 18], s1: [14, 0, 22], s2: [10, 0, 24], s3: [6, 0, 24], s4: [4, 0, 22], open: 20, orb: .4 }], [1.1, { s0: [-18, 0, 30], s1: [-26, 0, 34], s2: [-30, 0, 30], s3: [-34, 0, 26], s4: [-36, 0, 22], open: 34, orb: .001 }, "in"], [1.9, { s0: [-20, 0, 34], s1: [-34, 0, 38], s2: [-38, 0, 34], s3: [-40, 0, 28], s4: [-40, 0, 24], sink: 70, open: 34, orb: .001 }, "in"]]),
  } };
}
