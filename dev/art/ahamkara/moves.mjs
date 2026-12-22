// 아함카라: one motion per raid pattern (dev/plans/ahamkara-raid.md). Engine: sorrow/motion.mjs. + = leaning back for the trunk, forward for arms.
// Planted hands stay where they are while the body moves (small solver below). Which eyes are lit is NOT part of a motion: the server
// chooses them, so previews pass them in as `lit` and the saved file keeps every eye shut.
import { S, C, PI, EASE, poser, keys, loop, shake } from "../sorrow/motion.mjs";
import { clamp, lerp } from "../lib-blocks.mjs";
import { mP } from "../lib-hires.mjs";
export const IDS = ["l", "r"].flatMap(s => [1, 2, 3, 4, 5].map(q => s + q)), FAN = q => 11 + q * 24.5;
const rig = {
  hover: true, one: { bd: "body", ch: "chest", nk: "neck", hd: "head", coil: "coil" }, two: { arm: ["arm_r", "arm_l"], fore: ["fore_r", "fore_l"], hand: ["hand_r", "hand_l"], horn: ["horn_r", "horn_l"], wh: ["whisk_r", "whisk_l"] },
  size: { maw: ["maw_glow", .75], jewel: ["jewel_glow", 1], eyes: [IDS.map(i => "eye_" + i + "_glow"), .001] },
  // jaw = degrees open; fan 1 open .. 0 folded; droop = plumes hanging; wave = ripple; feR/feL = [base, bend] forward lean of the whips; silk = cloths blown back/up; sore = pulse
  extra: (o, add) => {
    if (o.jaw) add("jaw", "r", [-o.jaw, 0, 0]);
    IDS.forEach((id, i) => { const q = i % 5, s = i < 5 ? 1 : -1, f = o.fan ?? 1, w = o.wave ?? 0; add("plume_" + id, "r", [(1 - f) * -26 + S(w - q * .8) * 2.2 * (o.waveA ?? 1) + (o.lay ?? 0), 0, s * (FAN(q) * (1 - f) * .93 - (o.droop ?? 0) * (6 + q * 5) + S(w + q) * 1.2 * (o.waveA ?? 1))]); });
    for (const n of ["r", "l"]) { const v = o[n === "r" ? "feR" : "feL"] ?? o.fe ?? [0, 0, 0], s = n === "r" ? 1 : -1; [0, 1, 2, 3].forEach(q => add("feeler_" + n + (q || ""), "r", [q ? -v[1] : -v[0], 0, s * (v[2] ?? 0) * (q ? .6 : 1)])); if (o.sink) add("feeler_" + n, "t", [0, -o.sink, 0]); }
    for (let q = 0; q < 5; q++) add("silk" + q, "r", [-(o.silk ?? 0) + S((o.wave ?? 0) * 1 + q) * 3, 0, 0]);
    for (let q = 0; q < 6; q++) { const v = (o.sore ?? 1) * (1 + S((o.wave ?? 0) * 2 + q) * .07); add("sore" + q + "_glow", "s", [v, v, v]); }
    add("__plant", "t", [o.plantR ?? o.plant ?? 1, o.plantL ?? o.plant ?? 1, 0]);
  },
};
const P = poser(rig), K = keys(P), O = loop(P), sh = (a, f, t) => shake(["chest", "neck", "head"], a, f, t);
const REST = {}, UP = { bd: [10, 0, 0], ch: [10, 0, 0], nk: [10, 0, 0], hd: [6, 0, 0] };
const DOWN = { bd: [-34, 0, 0], ch: [-30, 0, 0], nk: [-32, 0, 0], hd: [58, 0, 10], jaw: 26, maw: 1.1, droop: 1, lay: 78, fe: [-6, -4, -10], silk: -50, sore: .8 };
const FLOP = { arm: [30, 34], fore: [30, 0], hand: [10, 0], plant: .0 };

/** whip strike: rears back, comes down at 1.05 s, stays on the floor as a target until 2.2 s */
const whip = h => { const n = h > 0 ? "R" : "L", m = h > 0 ? "L" : "R", d = -h; return K(3, [[0, REST],
  [.75, { bd: [5, 5 * d, 0], ch: [6, 8 * d, 0], nk: [6, 6 * d, 0], hd: [4, 8 * d, 8 * d], jaw: 12, ["fe" + n]: [-30, -13, -6], ["fe" + m]: [4, 2] }], [.92, { bd: [7, 6 * d, 0], ch: [8, 9 * d, 0], nk: [8, 6 * d, 0], hd: [4, 8 * d, 10 * d], jaw: 16, ["fe" + n]: [-36, -16, -8] }],
  [1.05, { bd: [-5, -4 * d, 0], ch: [-6, -6 * d, 0], nk: [-10, 0, 0], hd: [-2, -8 * d, 0], jaw: 22, ["fe" + n]: [80, 9, 0] }, "in"], [1.18, { bd: [-4, -4 * d, 0], ch: [-5, -5 * d, 0], nk: [-8, 0, 0], hd: [-2, -8 * d, 0], jaw: 18, ["fe" + n]: [74, 5, 0] }], [1.3, { bd: [-4, -4 * d, 0], ch: [-5, -5 * d, 0], nk: [-8, 0, 0], jaw: 14, ["fe" + n]: [80, 9, 0] }],
  [2.2, { bd: [-2, -3 * d, 0], ch: [-3, -4 * d, 0], nk: [-4, 0, 0], hd: [-2, -6 * d, 0], jaw: 6, ["fe" + n]: [80, 9, 2] }], [3, REST]], { add: sh(1, 1.05, 1.3) }); };
/** claw: one hand lifts, rakes across the front at .75 s, the other stays planted */
const claw = h => { const n = h > 0 ? "R" : "L", d = -h; return K(1.7, [[0, REST], [.55, { bd: [6, -8 * d, 0], ch: [8, -14 * d, 0], nk: [2, 8 * d, 0], hd: [0, 10 * d, 0], jaw: 10, ["arm" + n]: [2, 74], ["fore" + n]: [12, 0], ["hand" + n]: [30, 0], ["plant" + n]: 0 }],
  [.75, { bd: [-9, 8 * d, 0], ch: [-10, 18 * d, 0], nk: [-4, -8 * d, 0], hd: [6, -10 * d, 0], jaw: 24, ["arm" + n]: [44, 10, 10], ["fore" + n]: [0, 0], ["hand" + n]: [16, 0], ["plant" + n]: 0 }, "in"], [.98, { bd: [-9, 10 * d, 0], ch: [-9, 22 * d, 0], nk: [-4, -10 * d, 0], hd: [6, -12 * d, 0], jaw: 16, ["arm" + n]: [38, 0, 52], ["fore" + n]: [8, 0], ["hand" + n]: [6, 0], ["plant" + n]: 0 }, "out"], [1.7, REST]]); };

/** 촉수 유인 (user 2026-12-22): the feeler comes up in front and waits (riseX holds its end), sways for 3 s and slams at 3.0 s, stays down
 *  (swayX holds its end) while it glows, then liftX takes it back; lowerX puts a raised feeler away when nobody came in front of it. */
const UPW = (n, d) => ({ bd: [5, 5 * d, 0], ch: [6, 8 * d, 0], nk: [6, 6 * d, 0], hd: [4, 8 * d, 8 * d], jaw: 12, ["fe" + n]: [-8, 24, -4] });
const DNW = (n, d) => ({ bd: [-4, -4 * d, 0], ch: [-5, -5 * d, 0], nk: [-8, 0, 0], hd: [-2, -8 * d, 0], jaw: 14, ["fe" + n]: [80, 9, 0] });
const sideOf = h => [h > 0 ? "R" : "L", -h];
const rise = h => { const [n, d] = sideOf(h); return K(.8, [[0, REST], [.8, UPW(n, d), "out"]]); };
const sway = h => { const [n, d] = sideOf(h), u = UPW(n, d), w = (a, b) => ({ ...u, ["fe" + n]: [-8 + a, 24 + b, -4 + a * .6] });
  return K(3.3, [[0, u], [.4, w(-6, 5)], [.8, w(5, -4)], [1.2, w(-7, 6)], [1.6, w(6, -5)], [2, w(-8, 6)], [2.4, w(6, -4)], [2.75, { ...u, bd: [7, 6 * d, 0], ch: [8, 9 * d, 0], nk: [8, 6 * d, 0], jaw: 16, ["fe" + n]: [-16, 32, -6] }],
    [3, DNW(n, d), "in"], [3.12, { ...DNW(n, d), ["fe" + n]: [74, 5, 0] }], [3.3, DNW(n, d)]], { add: sh(1, 3, 3.25) }); };
const lift = h => { const [n, d] = sideOf(h); return K(.9, [[0, DNW(n, d)], [.9, REST]]); };
const lower = h => { const [n, d] = sideOf(h); return K(.8, [[0, UPW(n, d)], [.8, REST]]); };
const HANG1 = { bd: [-14, 0, 0], ch: [-14, 0, 0], nk: [-20, 0, 0], hd: [10, 0, 6], jaw: 34, maw: 2, droop: .5, lay: 34 }, HANG2 = { bd: [-12, 0, 0], ch: [-12, 0, 0], nk: [-18, 0, 0], hd: [12, 0, 4], jaw: 32, maw: 1.75, droop: .5, lay: 34 };

export const MOVES = {
  idle: O(4, a => ({ bd: [S(a) * 1.5, S(a) * 1.2, 0], ch: [S(a + .5) * 1.8, 0, 0], nk: [S(a + 1) * 2.4, C(a) * 3, 0], hd: [-S(a + 1) * 2.5, C(a) * 4, S(a) * 2.5], jaw: 2 + S(a * 2) * 2, wave: a, waveA: 1.4, feR: [S(a) * 5, S(a - .9) * 4, C(a) * 3], feL: [S(a + 2) * 5, S(a + 1.1) * 4, C(a + 2) * 3], jewel: 1 + S(a * 2) * .06 })),
  // out of the pit with the fan shut, whips first, then the fan snaps open on the roar (2.0 s)
  appear: K(3.6, [[0, { air: -142, fan: 0, plant: 0, arm: [20, 0], sink: 0, silk: -20 }], [.35, { air: -112, fan: 0, plant: 0, arm: [10, 20], fore: [20, 0], silk: -20 }, "in"], [1.15, { air: 5, fan: 0, bd: [8, 0, 0], ch: [8, 0, 0], nk: [-10, 0, 0], hd: [-16, 0, 0], plant: 0, arm: [4, 46], fore: [6, 0], silk: -34 }, "out"], [1.45, { fan: 0, bd: [-9, 0, 0], ch: [-10, 0, 0], nk: [-14, 0, 0], hd: [-8, 0, 0], silk: 12 }, "in"],
    [1.8, { fan: .1, bd: [-11, 0, 0], ch: [-12, 0, 0], nk: [-16, 0, 0], hd: [-10, 0, 0] }], [2.05, { ...UP, fan: 1.1, hd: [14, 0, 0], jaw: 34, maw: 1.4, jewel: 1.5, silk: -16, fe: [-12, -6, -10] }, "back"], [3, { ...UP, fan: 1.05, hd: [12, 0, 0], jaw: 30, maw: 1.3, jewel: 1.2, silk: -12, fe: [-10, -5, -8] }], [3.6, REST]], { add: sh(1.3, 2.05, 2.95) }),
  clawR: claw(1), clawL: claw(-1), whipR: whip(1), whipL: whip(-1),
  riseR: rise(1), riseL: rise(-1), swayR: sway(1), swayL: sway(-1), liftR: lift(1), liftL: lift(-1), lowerR: lower(1), lowerL: lower(-1),
  // breath (user 2026-12-22): the mouth glows blue while it breathes in (0 - 1.5 s), sprays 1.55 - 3.15 s, hangs open glowing red 3.15 - 6.15 s
  blast: K(6.8, [[0, REST], [1.3, { ...UP, nk: [14, 0, 0], hd: [-4, 0, 0], jaw: 6, maw: 1.3, fan: 1.05, lay: -6 }], [1.55, { bd: [-12, 8, 0], ch: [-10, 10, 0], nk: [-18, 16, 0], hd: [8, 14, 0], jaw: 30, maw: 1.6, lay: 30, silk: 20 }, "in"],
    [3.15, { bd: [-12, -8, 0], ch: [-10, -10, 0], nk: [-18, -16, 0], hd: [8, -14, 0], jaw: 32, maw: 1.6, lay: 30, silk: 20 }], [3.5, HANG1], [4, HANG2], [4.5, HANG1], [5, HANG2], [5.5, HANG1], [6.1, HANG2], [6.8, REST]], { add: sh(.7, 1.55, 3.15) }),
  // the black orb (user 2026-12-22): leans over the room with the fan spread and the mouth wide open, and holds it while the orb grows
  orb: K(1.6, [[0, REST], [.7, { bd: [-10, 0, 0], ch: [-14, 0, 0], nk: [-14, 0, 0], hd: [-16, 0, 0], fan: .3 }], [1.6, { bd: [-8, 0, 0], ch: [-8, 0, 0], nk: [-12, 0, 0], hd: [2, 0, 0], jaw: 40, maw: 2.1, fan: 1.1, jewel: 1.8, silk: 10, fe: [-16, -8, -14] }, "back"]]),
  // inhales, sprays .95-2.55 s from one side to the other, then hangs open-mouthed with a glowing throat (the weak moment) until 4.0 s
  breath: K(4.4, [[0, REST], [.8, { ...UP, nk: [14, 0, 0], hd: [-4, 0, 0], jaw: 4, maw: 1.1, fan: 1.05, lay: -6 }], [.95, { bd: [-12, 8, 0], ch: [-10, 10, 0], nk: [-18, 16, 0], hd: [8, 14, 0], jaw: 30, maw: 1.6, lay: 30, silk: 20 }, "in"], [2.55, { bd: [-12, -8, 0], ch: [-10, -10, 0], nk: [-18, -16, 0], hd: [8, -14, 0], jaw: 32, maw: 1.6, lay: 30, silk: 20 }],
    [2.9, { bd: [-14, 0, 0], ch: [-14, 0, 0], nk: [-20, 0, 0], hd: [10, 0, 6], jaw: 34, maw: 2, droop: .5, lay: 34 }], [3.4, { bd: [-12, 0, 0], ch: [-12, 0, 0], nk: [-18, 0, 0], hd: [12, 0, 4], jaw: 32, maw: 1.75, droop: .5, lay: 34 }], [3.9, { bd: [-14, 0, 0], ch: [-14, 0, 0], nk: [-20, 0, 0], hd: [10, 0, 6], jaw: 34, maw: 2, droop: .5, lay: 34 }], [4.4, REST]], { add: sh(.7, .95, 2.55) }),
  // staggered: thrown back, then dazed with the fan spread flat to the front so the lit eyes can be read (1.0 - 4.0 s)
  stagger: K(4.4, [[0, { bd: [-12, 0, 0], ch: [-12, 0, 0], nk: [-14, 0, 0], jaw: 20 }], [.16, { bd: [12, 0, 0], ch: [14, 0, 0], nk: [18, 6, 0], hd: [18, 0, 14], jaw: 32, fan: .8, lay: -10, silk: -30, fe: [-22, -10, -16] }, "out"], [.7, { bd: [5, 0, 0], ch: [4, 0, 0], nk: [2, -8, 0], hd: [-10, 0, -12], jaw: 14, fan: 1.05 }], [1.6, { bd: [1, 0, 0], ch: [0, 0, 0], nk: [-8, 8, 0], hd: [-16, 0, 12], jaw: 12, fan: 1.05 }], [2.6, { bd: [2, 0, 0], ch: [1, 0, 0], nk: [-7, -8, 0], hd: [-16, 0, -12], jaw: 14, fan: 1.05 }], [3.6, { bd: [1, 0, 0], ch: [0, 0, 0], nk: [-8, 6, 0], hd: [-14, 0, 8], jaw: 10, fan: 1.05 }], [4.4, REST]]),
  // one wish eye burst
  eyehit: K(.8, [[0, REST], [.1, { bd: [6, 0, 0], ch: [8, -8, 0], nk: [12, -10, 0], hd: [10, -12, -12], jaw: 26, fan: .82, silk: -14, fe: [-12, -5, -6] }, "out"], [.35, { bd: [2, 0, 0], ch: [3, -4, 0], nk: [4, -6, 0], hd: [2, -6, -8], jaw: 12, fan: .92 }], [.8, REST]], { add: sh(1.6, .05, .4) }),
  // back into the pit: the change of rooms
  retreat: K(1.7, [[0, REST], [.4, { ...UP, jaw: 16, fan: .9, fe: [-14, -6, -8] }], [.75, { bd: [-6, 0, 0], ch: [-8, 0, 0], nk: [-10, 0, 0], hd: [-10, 0, 0], fan: 0, fe: [6, 10, 0] }], [.95, { air: 7, bd: [4, 0, 0], fan: 0, plant: 0, arm: [16, 10], silk: 10 }], [1.55, { air: -146, fan: 0, plant: 0, arm: [90, 20], fore: [30, 0], silk: -60 }, "in"], [1.7, { air: -146, fan: 0, plant: 0, arm: [90, 20], fore: [30, 0], silk: -60 }]]),
  // the falling phase: on its back in the shaft, arms and fan thrown wide, sores swollen
  fall: O(3, a => ({ all: [12 + S(a) * 3, S(a) * 7, C(a) * 5], air: S(a * 2) * 2, bd: [10 + S(a) * 3, 0, 0], ch: [14 + S(a + .6) * 4, 0, 0], nk: [10 + S(a + 1.2) * 5, 0, C(a) * 4], hd: [8 + S(a * 2) * 4, C(a) * 10, S(a) * 8], jaw: 22 + S(a * 3) * 8, maw: 1.2, plant: 0, armR: [-26 + S(a * 2) * 12, 62 + C(a) * 10], armL: [-26 - S(a * 2) * 12, 62 - C(a) * 10], fore: [-6 + S(a * 2 + 1) * 10, 0], hand: [30, 0], fan: 1.02, waveA: 3, wave: a * 2, lay: 14, silk: -120 + S(a * 3) * 8, sore: 1.5, coil: [-8 + S(a) * 5, 0, C(a) * 6], fe: [-10 + S(a * 2) * 8, S(a * 2 - 1) * 12, -14] })),
  // the last wish: every eye opens, jewel swells, comes down with both fists at 2.6 s
  wipe: K(3.8, [[0, REST], [.6, { bd: [-10, 0, 0], ch: [-14, 0, 0], nk: [-14, 0, 0], hd: [-16, 0, 0], fan: .15, eyes: .001 }], [1.1, { ...UP, bd: [13, 0, 0], ch: [14, 0, 0], hd: [10, 0, 0], jaw: 20, fan: 1.1, jewel: 1.8, eyes: .9, plant: 0, arm: [84, -44], fore: [4, 0], hand: [30, 0], silk: -14, fe: [-16, -8, -14] }, "back"], [2.45, { ...UP, bd: [16, 0, 0], ch: [17, 0, 0], hd: [14, 0, 0], jaw: 34, maw: 1.6, fan: 1.12, jewel: 2.4, eyes: 1.25, plant: 0, arm: [108, -58], fore: [-4, 0], hand: [30, 0], silk: -18, fe: [-22, -11, -18] }],
    [2.6, { bd: [-13, 0, 0], ch: [-14, 0, 0], nk: [-10, 0, 0], hd: [12, 0, 0], jaw: 36, maw: 2, fan: 1.05, lay: 24, jewel: 2.6, eyes: 1.3, silk: 26, fe: [22, 8, 0] }, "in"], [3.1, { bd: [-12, 0, 0], ch: [-13, 0, 0], nk: [-10, 0, 0], hd: [10, 0, 0], jaw: 30, maw: 1.7, fan: 1, lay: 22, jewel: 1.8, eyes: 1.1, silk: 6, fe: [14, 6, 0] }], [3.8, { eyes: .001 }]], { add: (p, t) => sh(1.5, 2.6, 3)(sh(.8, 1.3, 2.45)(p, t), t) }),
  // defeated: rears, folds forward, the head lands with the mouth open (the way in to the heart) and stays there
  death: K(4.2, [[0, { bd: [-8, 0, 0], ch: [-8, 0, 0], nk: [-10, 0, 0] }], [.25, { ...UP, ch: [16, 8, 0], hd: [20, 0, 10], jaw: 34, maw: 1.8, fan: .9, silk: -24, fe: [-24, -12, -18] }, "out"], [.9, { ...UP, ch: [14, -8, 0], hd: [16, 0, -10], jaw: 28, maw: 1.5, fan: .95, fe: [-18, -10, -14] }], [1.5, { ...UP, ch: [15, 6, 0], hd: [20, 0, 8], jaw: 36, maw: 1.9, fan: 1, jewel: 1.6, fe: [-26, -12, -18] }],
    [2.25, { ...DOWN, ...FLOP, fe: [20, 14, 0], droop: .4 }, "in"], [2.42, { ...DOWN, ...FLOP, bd: [-30, 0, 0], nk: [-27, 0, 0], hd: [55, 0, 6], fe: [40, 20, 0], jewel: .6, maw: 1.3 }], [2.62, { ...DOWN, ...FLOP, fe: [62, 14, 0], jewel: .4 }], [3.3, { ...DOWN, ...FLOP, jaw: 32, droop: 1.5, fe: [80, 9, 4], jewel: .05, sore: .3 }], [4.2, { ...DOWN, ...FLOP, jaw: 34, droop: 1.6, fe: [80, 9, 4], jewel: .05, sore: .05 }]], { add: (p, t) => sh(1.4, 2.25, 2.6)(sh(1, .2, 1.4)(p, t), t) }),
};

// ---- planted hands
const D3 = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
function solve3(A, b) { const m = A.map((r, i) => [...r, b[i]]); for (let c = 0; c < 3; c++) { let p = c; for (let r = c + 1; r < 3; r++) if (Math.abs(m[r][c]) > Math.abs(m[p][c])) p = r; [m[c], m[p]] = [m[p], m[c]]; for (let r = 0; r < 3; r++) if (r !== c) { const f = m[r][c] / m[c][c]; for (let q = c; q < 4; q++) m[r][q] -= f * m[c][q]; } } return m.map((r, i) => r[3] / r[i]); }
const palm = (k, M, n) => { const s = n === "r" ? 1 : -1; return mP(M.get(k.bones.find(b => b.name === "hand_" + n)), [19 * s, -4, 4]); };
function plant(k, p) {
  k.palms ??= Object.fromEntries(["r", "l"].map(n => { const q = palm(k, k.mats(), n), lo = Math.min(...k.cubes.filter(c => c.bone.name === "hand_" + n).flatMap(c => { const m = k.cm(c, k.mats()); return [0, 1, 2, 3, 4, 5, 6, 7].map(i => mP(m, [c[i & 1 ? "b" : "a"][0], c[i & 2 ? "b" : "a"][1], c[i & 4 ? "b" : "a"][2]])[1]); })); return [n, [q[0], q[1] - lo, q[2] - 3]]; }));
  const w = p.__plant?.t ?? [0, 0, 0];
  ["r", "l"].forEach((n, i) => {
    if (w[i] <= .001) return; const A = "arm_" + n, F = "fore_" + n, H = "hand_" + n, a0 = p[A]?.r ?? [0, 0, 0], f0 = p[F]?.r ?? [0, 0, 0], h0 = p[H]?.r ?? [0, 0, 0]; let x = [a0[0], a0[2], f0[0]];
    const put = (v, u = 1) => { p[A] = { ...p[A], r: [lerp(a0[0], v[0], u), a0[1], lerp(a0[2], v[1], u)] }; p[F] = { ...p[F], r: [lerp(f0[0], v[2], u), f0[1], f0[2]] }; }, err = v => { put(v); return D3(palm(k, k.mats(p), n), k.palms[n]); };
    for (let it = 0; it < 9; it++) { const e = err(x); if (Math.hypot(...e) < .05) break; const J = [0, 1, 2].map(c => D3(err(x.map((v, j) => v + (j === c ? .5 : 0))), e).map(v => v / .5)), N = [0, 1, 2].map(r => [0, 1, 2].map(c => J[r][0] * J[c][0] + J[r][1] * J[c][1] + J[r][2] * J[c][2] + (r === c ? .004 : 0))), g = [0, 1, 2].map(r => -(J[r][0] * e[0] + J[r][1] * e[1] + J[r][2] * e[2])), d = solve3(N, g); x = x.map((v, j) => v + clamp(d[j], -20, 20)); }
    put(x, w[i]); const T = b => (p[b]?.r?.[0] ?? 0); // palm stays level: undo every x-turn above it
    p[H] = { ...p[H], r: [h0[0] - w[i] * (T("body") + T("chest") + T(A) + T(F)), h0[1], h0[2]] };
  });
  delete p.__plant; return p;
}
/** D for sorrow/motion.mjs animations(): motions bound to a built model */
export const bind = k => ({ rig, moves: Object.fromEntries(Object.entries(MOVES).map(([n, m]) => [n, { ...m, at: t => plant(k, m.at(t)) }])) });
