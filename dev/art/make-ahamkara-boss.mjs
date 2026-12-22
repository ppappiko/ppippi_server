// 소원을 삼킨 용 아함카라, third raid boss (2026-12-21): a crimson wish dragon rising out of a pit. Bone face, gold antlers and a wish jewel
// (same face as the soul stone icon), a sacred straw rope with five-colour wish cloths round the neck, and a peacock fan of ten plumes,
// each with one "wish eye" (the call-out targets: eye_l1..l5 / eye_r1..r5, top to bottom, l = left as the PLAYER sees it).
// Own bones for every mechanic: plume_*, jaw + maw_glow, arm/fore, feeler_l/r (side tentacles), sore0..5, and heart() for the relay gate.
//   OUT=<dir> node dev/art/make-ahamkara-boss.mjs views|face|state|heart   -> pictures        node ... save -> preview/ahamkara/*.bbmodel
import fs from "node:fs"; import path from "node:path"; import { fileURLToPath } from "node:url";
import { Blocks, mat, tone, pic, cloth, RAMP, fbm, h2, clamp, render } from "./lib-blocks.mjs";
import { sheet } from "./lib-hires.mjs";
const DST = path.join(path.dirname(fileURLToPath(import.meta.url)), "preview/ahamkara");
Object.assign(RAMP, {
  scale: ["#2a0612", "#520d1c", "#851a25", "#b92f2c", "#df5638", "#f58a55"], scaleD: ["#1c0510", "#3a0a1a", "#5c1222", "#821e2a", "#a83431"],
  belly: ["#5b3a34", "#94694f", "#c89f74", "#e8cda0", "#f9ecd0"], fan: ["#2b0720", "#570f33", "#8d1c3c", "#c43a3c", "#ec7440", "#ffb45c"],
  ivory: ["#6a4a3a", "#a57e58", "#d6b382", "#f2dcae", "#fff4d6"], amber: ["#c8420c", "#ff7d14", "#ffb52e", "#ffe37a", "#fffbe0"], jewel: ["#b01f6c", "#ee4a96", "#ff8cbd", "#ffd0e4", "#ffffff"],
  straw: ["#5b431f", "#8c6c33", "#bd9a50", "#e0c67c", "#f6e8b4"], dull: ["#1d1016", "#33202a", "#523743", "#77545c"],
  cblue: ["#12284f", "#1f4a8e", "#3a78c8", "#72aee6"], cred: ["#4d0d18", "#8e1c28", "#cb3a3c", "#ee7462"], cyel: ["#6d4310", "#b67c1c", "#edb93a", "#ffe384"], cwht: ["#777388", "#aeacbd", "#dfdee6", "#ffffff"], cblk: ["#0d0d15", "#1d1d2a", "#323345", "#50526a"],
});
/** overlapping scales: light top edge, dark gap under every scale */
const scales = (r = "scale", t = 0) => mat(r, { t, k: .7, fn: (x, y, z, f, i, j) => { const row = Math.floor(j / 5), q = (i + (row & 1) * 3) % 6, v = j % 5; return v === 4 || (v === 3 && (q === 0 || q === 5)) ? -.2 : v === 0 && q > 0 && q < 5 ? .13 : 0; } });
const sc = scales(), scL = scales("scale", .1), scD = scales("scaleD"), gold = mat("gold"), goldD = mat("gold", { t: -.16 }), bone = mat("ivory", { t: .1, k: .7 }), boneD = mat("ivory", { t: -.12 }), claw = mat("ivory", { t: .02, k: .5 }), ink = () => [22, 6, 14];
const belly = mat("belly", { fn: (x, y, z, f, i, j) => j % 7 === 6 ? -.3 : j % 7 === 0 ? .1 : 0 }), amber = mat("amber", { k: .5, t: .06 }), jewel = mat("jewel", { k: .5, t: .1 });
const straw = mat("straw", { fn: (x, y, z, f, i, j) => (i + j) % 6 < 2 ? -.24 : 0 }), SILK = ["cblue", "cred", "cyel", "cwht", "cblk"];
const plumeP = (x, y, z, f, i, j, w, h) => { const v = j / h, e = Math.min(i, w - 1 - i), barb = (j + Math.abs(i - w / 2) | 0) % 5 === 0; if ((f === "north" || f === "south") && e < 1 && h2(j >> 1, 3) > .62) return null; return tone(RAMP.fan, .72 - v * .55 + (barb ? -.16 : 0) + (e < 2 ? .16 : 0), i, j); };

export function ahamkara({ floor = false } = {}) {
  const k = new Blocks("boss_ahamkara", { T: 1024, D: 1.6 });
  if (floor) { k.Dc = .4; k.c("floor", [-84, -2, -60], [84, 0, 56], (x, y, z, f) => { if (f !== "up") return [20, 14, 22]; const bx = Math.floor(x / 12), bz = Math.floor((z + (bx & 1) * 6) / 12), e = x - bx * 12 < 2.5 || z + (bx & 1) * 6 - bz * 12 < 2.5, t = e ? .1 : .3 + h2(bx, bz, 4) * .35 + (fbm(x * .06 + 9, z * .06 + 9, 6, 3) - .5) * .3; return tone(["#17121c", "#251d2b", "#362c3c", "#4a3f4f", "#625667"], t, x | 0, z | 0); }); k.Dc = undefined; }
  k.bone("all", [0, 0, 0], [0, 0, 0], () => {
    // ---- coil lying round the pit: heavy ring of body, tail tip with a gold blade
    k.bone("coil", [0, 0, 14], [0, 0, 0], () => {
      for (let q = 0; q < 11; q++) { const a = (-62 + q * 26) * Math.PI / 180, r = 27 + q * .5, w = 8.6 - q * .5, x = Math.cos(a) * r, z = 12 + Math.sin(a) * r * .8, yaw = -(-62 + q * 26);
        k.c("co" + q, [x - w, -1, z - 7.6], [x + w, w * 1.75, z + 7.6], q & 1 ? sc : scD, [0, yaw, 0]); k.c("cor" + q, [x - 2.2, w * 1.7, z - 5], [x + 2.2, w * 1.7 + 3.4, z + 5], goldD, [0, yaw, 0]); }
    });
    // ---- rising body, S-curve: hips, belly, chest
    k.c("base", [-13, -1, -1], [13, 14, 23], sc, [-8, 0, 0]); k.c("basef", [-9, 0, -3.4], [9, 14, 0], belly, [-8, 0, 0]);
    k.bone("body", [0, 12, 11], [-14, 0, 0], () => {
      k.c("gut", [-12, 10, 1], [12, 28, 21], sc); k.c("gutf", [-8.6, 10, -1.6], [8.6, 28, 2], belly); k.s("gutr", [10.6, 12, 4], [14, 27, 18], scD, [0, 0, -4]);
      [0, 1].forEach(q => k.c("bk" + q, [-2, 12 + q * 8, 20], [2, 19 + q * 8, 25 - q], gold, [18, 0, 0]));
      k.bone("chest", [0, 27, 11], [16, 0, 0], () => {
        k.c("ribs", [-15, 25, -1], [15, 45, 21], sc); k.c("ribsf", [-10.4, 25.4, -4], [10.4, 44, 0], belly); k.s("pect", [5.6, 32, -4.6], [15.4, 44, 3], scL, [0, 12, -8]); k.s("flank", [13, 27, 2], [18, 42, 18], scD, [0, 0, -6]);
        k.s("yoke", [6, 41, 0], [19, 48, 17], scL, [0, 0, -16]); [0, 1, 2].forEach(q => k.c("bc" + q, [-2.2, 27 + q * 7, 20], [2.2, 34 + q * 7, 26 - q], gold, [20, 0, 0]));
        // wish sores: amber boils between the belly plates, the targets of the falling phase
        [[-6, 39.5, -4.6, 4.4], [6.4, 34, -4.6, 5], [-4.6, 28.6, -4.4, 4], [15.6, 36, 1, 4.6], [-16, 32, 2, 5], [3.4, 27, -4.4, 3.4]].forEach(([x, y, z, r], q) => k.bone("sore" + q, [x, y, z], [0, 0, 0], () => { k.c("sr" + q, [x - r * .75, y - r * .75, z - 1], [x + r * .75, y + r * .75, z + 1.6], scD, [0, 0, 45]); k.bone("sore" + q + "_glow", [x, y, z], [0, 0, 0], () => k.c("sg" + q, [x - r / 2, y - r / 2, z - 2.2], [x + r / 2, y + r / 2, z + 1], amber, [0, 0, 20])); }));
        // ---- arms: shoulder guard of scales, long forearm, hand planted in front of the pit
        for (const s of [-1, 1]) { const n = s > 0 ? "r" : "l"; k.bone("arm_" + n, [17 * s, 41, 7], [34, 0, 30 * s], () => {
          k.side(s, "delt", [13, 32, 0], [25, 46, 14], scL); k.side(s, "dg1", [14, 43, -1.4], [26.6, 47.4, 15.4], gold, [0, 0, -10]); k.side(s, "dg2", [20, 38, -1], [27, 43.6, 15], goldD, [0, 0, -16]); k.side(s, "dsp", [22, 46, 4], [25.4, 55, 8.4], gold, [0, 0, -30]);
          k.side(s, "upper", [14.6, 20, 2], [23.4, 34, 12], sc); k.side(s, "uin", [15.6, 21, .6], [22, 33, 2.6], belly);
          k.bone("fore_" + n, [19 * s, 21, 7], [22, 0, -24 * s], () => {
            k.side(s, "elb", [14.6, 17, 3], [23.4, 25, 14], scL); k.side(s, "elsp", [17.4, 19, 12], [20.6, 23, 20], gold, [-24, 0, 0]); k.side(s, "fore", [13.6, 2, 1.4], [24.4, 19, 12.4], sc); k.side(s, "fpl", [13, 6, .2], [25, 16, 3], scL); k.side(s, "ring", [12.8, 2.4, .4], [25.2, 5.4, 13.4], gold);
            k.side(s, "rib", [22.6, -7, 4], [24.4, 4, 9], cloth(s > 0 ? "cyel" : "cblue", { rag: 3, s: 4 }), [0, 0, 8]);
            k.bone("hand_" + n, [19 * s, 2, 7], [-46, 0, 0], () => { k.side(s, "palm", [12.6, -5, 0], [25.4, 3, 13], scL); [0, 1, 2, 3].forEach(q => { const x = 12.2 + q * 3.5; k.side(s, "fi" + q, [x, -7, -4], [x + 3, -.6, 3], sc, [q & 1 ? 6 : 12, 0, 0]); k.side(s, "cl" + q, [x + .5, -8.4, -10], [x + 2.5, -4.6, -3], claw, [16, 0, 0]); }); k.side(s, "thu", [9.4, -5.6, 4], [13.4, -.6, 9], sc, [0, 0, 18]); k.side(s, "thc", [8.4, -8, 1], [10.8, -4.4, 6], claw, [14, 0, 14]); });
          });
        }); }
        // ---- neck with sacred rope and wish cloths
        k.bone("neck", [0, 45, 9], [-4, 0, 0], () => {
          k.c("nk", [-8.6, 42, 0], [8.6, 73, 17], sc); k.c("nkf", [-6, 43, -2], [6, 72, 1], belly); k.s("nks", [7.6, 54, 2], [10.4, 71, 14], scD, [0, 0, -3]); k.c("nkb", [-1.8, 46, 16], [1.8, 60, 20], gold);
          k.c("rope1", [-11, 46.6, -3.4], [11, 50.8, 19], straw, [6, 0, 3]); k.c("rope2", [-10.6, 50, -3], [10.6, 52.8, 18.6], mat("straw", { t: -.12, fn: (x, y, z, f, i, j) => (i - j + 60) % 6 < 2 ? -.24 : 0 }), [6, 0, -4]); k.c("knot", [-3.6, 45.4, -5.6], [3.6, 53, -2.6], straw, [0, 0, 45]);
          [-9.4, -6, 6, 9.4].forEach((x, q) => k.bone("silk" + q, [x, 48, -3.6], [4, 0, q < 2 ? -4 : 4], () => k.c("sk" + q, [x - 1.6, 32 + (q % 3) * 2.4, -5.2 - (q & 1) * .5], [x + 1.6, 48.4, -4.4 - (q & 1) * .5], cloth(SILK[q], { rag: 2.5, s: 3 + q }))));
          k.bone("silk4", [0, 46, -5], [4, 0, 0], () => { k.c("tasA", [-1.4, 40, -6.2], [1.4, 46.6, -4.6], gold); k.c("tasB", [-2.2, 30, -6.6], [2.2, 40.6, -4.2], cloth("cred", { rag: 3, s: 8, f: 3 })); });
          k.s("silkS", [10.6, 33, 3], [11.8, 48, 7], cloth("cblk", { rag: 3, s: 12 }), [0, 0, 6]); k.s("silkS2", [10.8, 35, 9], [12, 48, 13], cloth("cwht", { rag: 3, s: 15 }), [0, 0, 8]);
          k.dy += 11;
          // ---- the fan: five plumes a side, one wish eye each. Player's left = +x (the dragon faces the player)
          for (const s of [-1, 1]) for (let q = 0; q < 5; q++) { const id = (s > 0 ? "l" : "r") + (q + 1), A = 11 + q * 24.5, L = [47, 47, 46, 44, 41][q], X = 5 * s, Y = 57, Z = 12 + (q & 1) * 1.8;
            k.bone("plume_" + id, [X, Y, Z], [6, -8 * s, -A * s], () => {
              k.c("pm0", [X - 3.4, Y + 3, Z - .5], [X + 3.4, Y + 21, Z + .5], plumeP); k.c("pm1", [X - 7, Y + 18, Z - .7], [X + 7, Y + L - 2, Z + .7], plumeP); k.c("pm2", [X - 4, Y + L - 6, Z - .6], [X + 4, Y + L + 3.4, Z + .6], plumeP, [0, 0, 45], [X, Y + L - 3, Z]);
              k.c("quill", [X - 1.2, Y, Z - 1.8], [X + 1.2, Y + L - 14, Z + 1.6], gold); k.c("tip", [X - 1, Y + L + 1, Z - 1.2], [X + 1, Y + L + 7, Z + 1.2], gold);
              const ey = Y + L - 9; k.c("rim", [X - 4.6, ey - 4.6, Z - 2.4], [X + 4.6, ey + 4.6, Z + 1], gold, [0, 0, 45]); k.c("sock", [X - 3.7, ey - 3.7, Z - 3], [X + 3.7, ey + 3.7, Z - 2], mat("dull", { k: .5 }), [0, 0, 45]); k.c("lid", [X - .7, ey - 3.4, Z - 3.3], [X + .7, ey + 3.4, Z - 2.8], ink);
              k.bone("eye_" + id + "_glow", [X, ey, Z - 3], [0, 0, 0], () => { k.c("iris", [X - 3.5, ey - 3.5, Z - 4], [X + 3.5, ey + 3.5, Z - 2.9], mat("amber", { k: .4 }), [0, 0, 45]); k.c("pup", [X - .9, ey - 3.6, Z - 4.4], [X + .9, ey + 3.6, Z - 3.8], ink); });
            }); }
          // ---- head: bone mask over crimson, long snout, antlers, wish jewel
          k.bone("head", [0, 60, 6], [10, 0, 0], () => {
            k.c("skull", [-9, 57, -8], [9, 71, 11], sc); k.c("mask", [-8, 62, -11], [8, 72.4, 2], bone, [-6, 0, 0]); k.c("snout", [-6, 59.4, -26], [6, 66.4, -8], bone, [5, 0, 0]); k.c("ridge", [-2, 65, -24], [2, 69, -8], gold, [12, 0, 0]); k.c("nose", [-5, 60.6, -28.6], [5, 66, -25], boneD, [5, 0, 0]);
            k.s("nost", [1.6, 63.4, -29], [3.8, 65, -28], ink); k.s("cheek", [7, 57.6, -9], [11, 66, 3], scL, [0, -10, -8]); k.s("cheekb", [6.4, 60, -14], [9, 64.4, -4], bone, [0, 14, 0]); [0, 1, 2].forEach(q => k.s("chsp" + q, [9.6, 57 + q * 3.6, 0], [12, 59.6 + q * 3.6, 9 - q], gold, [0, 34, 0]));
            k.s("browb", [2.4, 67.6, -14.4], [9.8, 71, -6], bone, [0, 16, 16]); k.s("esock", [3, 64.4, -12.4], [8.2, 68, -10], ink, [0, 14, 8]); k.bone("face_glow", [0, 66, -12], [0, 0, 0], () => k.s("eg", [3.8, 65, -13], [7.6, 66.8, -11.4], amber, [0, 14, 14]));
            for (const x of [-4.8, -2, 2, 4.8]) k.c("tu", [x - .9, 55.6, -25 + Math.abs(x) * .3], [x + .9, 60.6, -22.8 + Math.abs(x) * .3], claw, [6, 0, 0]); k.s("tus", [4.8, 57, -20], [6.2, 60.6, -18], claw); k.s("tus2", [5, 57.4, -15.6], [6.4, 60.6, -13.8], claw);
            k.c("palate", [-4.8, 58, -22], [4.8, 59.8, -6], ink); k.bone("maw_glow", [0, 57, -9], [0, 0, 0], () => k.c("mg", [-3.6, 54.6, -11], [3.6, 60, -6], amber, [0, 0, 45]));
            k.bone("jaw", [0, 58, -5], [-17, 0, 0], () => { k.c("jw", [-5.6, 53.4, -23], [5.6, 57, -3], bone); k.c("jwb", [-7.6, 53, -8], [7.6, 60, 2], sc); k.c("tong", [-2.6, 56.6, -20], [2.6, 57.8, -6], mat("cred", { t: .1 })); k.s("tl", [3.4, 56, -22.4], [5, 60.4, -20.6], claw); k.s("tl2", [4, 56.4, -16.6], [5.4, 59.4, -15], claw); k.c("beard", [-3, 44.6, -19], [3, 53.6, -16], cloth("cwht", { rag: 4, s: 9, f: 2.4 }), [-8, 0, 0]); k.s("beards", [3, 47, -15], [5.6, 54, -11], cloth("cwht", { rag: 3, s: 11, f: 2.4 }), [0, 0, 8]); });
            k.c("jrim", [-3.6, 69.4, -12.4], [3.6, 76.6, -9.6], gold, [-12, 0, 45]); k.bone("jewel_glow", [0, 73, -12], [0, 0, 0], () => k.c("jw0", [-2.5, 70.4, -13.6], [2.5, 75.4, -11], jewel, [-12, 0, 45]));
            for (const s of [-1, 1]) k.bone(s > 0 ? "horn_r" : "horn_l", [6 * s, 70, 0], [-14, 0, -30 * s], () => { k.side(s, "h0", [3.6, 68, -3], [8.8, 77, 2.6], claw); k.side(s, "h0r", [3.2, 70, -3.4], [9.2, 72, 3], goldD); k.side(s, "h1", [4.4, 75.6, -2.4], [8, 90, 1.4], claw, [0, 0, -30], [6, 76, 0]); k.side(s, "ht1", [6.6, 72, -2], [9, 81, .8], claw, [0, 0, -72], [7.6, 73, 0]); k.side(s, "ht2", [5, 76, -1.8], [7, 83, .6], claw, [0, 0, 12], [6, 76, 0]);
              k.side(s, "hs", [12.6, 63.6, -1.4], [15, 73, -.6], cloth(s > 0 ? "cred" : "cblue", { rag: 2.5, s: 20 + s })); });
            for (const s of [-1, 1]) k.bone(s > 0 ? "whisk_r" : "whisk_l", [5 * s, 62, -25], [0, 0, 0], () => { k.side(s, "w0", [5, 61, -27], [15, 62.6, -25.4], gold, [0, 26, 14], [5, 62, -26]); k.side(s, "w1", [13.6, 52, -31.4], [15, 65.4, -30], goldD, [0, 0, -14]); });
          }); k.dy -= 11;
        });
      });
    });
    // ---- feelers: two whip tentacles bursting out of the floor beside the pit
    for (const s of [-1, 1]) { const n = s > 0 ? "r" : "l", X = 63 * s, seg = (q, y) => { const w = 6.6 - q * .85; k.bone("feeler_" + n + (q || ""), [X, y, -8], [q ? 9 : -10, 0, (q ? [0, 3, 8, 15, 24][q] : -7) * s], () => {
      k.c("fl" + q, [X - w, y - 1, -8 - w], [X + w, y + 12, -8 + w], q & 1 ? scD : sc); k.c("flb" + q, [X - w * .6, y, -9 - w], [X + w * .6, y + 11, -7.4 - w], belly); k.c("flr" + q, [X - w - .7, y + 9, -8.7 - w], [X + w + .7, y + 11, -7.3 + w], goldD);
      if (q < 3) seg(q + 1, y + 11); else { k.c("flt", [X - 4.6, y + 10, -12.6], [X + 4.6, y + 18, -3.4], scL); [-1, 0, 1].forEach(e => k.c("flc" + e, [X + e * 3.4 - 1.1, y + 16, -10], [X + e * 3.4 + 1.1, y + 27, -7], claw, [e ? 0 : 16, 0, -e * 24], [X + e * 3.4, y + 16, -8.5])); } }); }; seg(0, 0); }
  });
  return k.finish({ cell: .9, lo: [-88, -4, -64], N: [196, 168, 136] });
}

/** 소원의 심장: carried in the relay gate */
export function heart() {
  const k = new Blocks("ahamkara_heart", { T: 256, D: 3 }), flesh = mat("scale", { t: .06 }), fl2 = mat("scaleD");
  k.bone("heart", [0, 8, 0], [0, 0, -8], () => {
    k.c("h1", [-6.4, 6, -4], [1.4, 14, 4], flesh, [0, 0, 16]); k.c("h2", [-1, 5.4, -4.4], [6.4, 13.4, 3.6], flesh, [0, 0, -14]); k.c("h3", [-4.4, 1.6, -3.6], [4.2, 9, 3.4], fl2, [0, 0, 45]);
    k.c("v1", [-3.6, 13, -1.6], [-.6, 18.6, 1.4], mat("belly"), [0, 0, 14]); k.c("v2", [1, 12.6, -1.2], [4.4, 17, 2], mat("fan", { t: .1 }), [0, 0, -22]); k.c("v3", [4.4, 9, 1.4], [8.4, 11.6, 4], mat("belly"), [0, 0, 26]);
    k.c("rope", [-7.4, 7.4, -5], [7.4, 9.8, 4.8], straw, [0, 0, -12]); k.c("knot", [-1.6, 6.6, -6], [1.8, 10, -4.4], straw, [0, 0, 45]);
    [-4.6, -2, 2.4, 4.8].forEach((x, q) => k.c("ht" + q, [x - .9, .4 + (q & 1), -5.6], [x + .9, 8, -5], cloth(SILK[q], { rag: 1.4, s: q })));
    k.bone("beat_glow", [0, 11, -4], [0, 0, 0], () => { k.c("g1", [-2, 10, -5.2], [2.2, 14.2, -3], amber, [0, 0, 45]); k.c("g2", [-.9, 11.2, -5.7], [1.1, 13.2, -5], jewel, [0, 0, 45]); });
    k.s("crk", [3.2, 5, -4.7], [4, 9, -4.2], amber, [0, 0, 24]);
  });
  return k.finish({ cell: .4, lo: [-14, -2, -14], N: [70, 60, 70] });
}

// ---- poses. Eyes are lit by scaling eye_*_glow up; closed eyes stay as dull sockets.
const IDS = ["l", "r"].flatMap(s => [1, 2, 3, 4, 5].map(q => s + q)), only = lit => Object.fromEntries(IDS.map(id => ["eye_" + id + "_glow", { s: lit.includes(id) ? [1, 1, 1] : [.001, .001, .001] }]));
export const POSES = {
  idle: only([]),
  called: { ...only(["l2", "r4"]), body: { r: [-6, 0, 0] }, head: { r: [-10, 0, 6] }, jaw: { r: [6, 0, 0] } },
  breath: { ...only([]), body: { r: [-9, 0, 0] }, neck: { r: [-12, 0, 0] }, head: { r: [8, 0, 0] }, jaw: { r: [-26, 0, 0] }, arm_l: { r: [16, 0, 0] }, arm_r: { r: [16, 0, 0] }, maw_glow: { s: [1.3, 1.3, 1.3] } },
  feeler: { ...only([]), body: { r: [-4, 12, 0] }, head: { r: [0, 14, 0] }, jaw: { r: [-14, 0, 0] }, feeler_r: { r: [14, 0, 10] }, feeler_r2: { r: [16, 0, 8] }, feeler_l: { r: [-14, 0, 6] }, feeler_l1: { r: [-32, 0, 0] }, feeler_l2: { r: [-34, 0, 4] }, feeler_l3: { r: [-24, 0, 8] } },
};
if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const mode = process.argv[2], P = process.env.OUT ?? ".", bg = [[104, 70, 74], [26, 18, 28]], o = { w: 900, h: 820, halo: .4, bg };
  const count = k => console.log(k.name, k.cubes.length, "cubes", k.bones.length, "bones, texture", Math.round(k.top / k.T * 100) + "%");
  if (mode === "heart") { const k = heart(); count(k); sheet([28, 0, 205].map(yaw => render(k.scene({}), { w: 420, h: 480, bg, yaw, pitch: 8 })), 3, path.join(P, "aham_heart.png")); }
  else if (mode === "save") { fs.mkdirSync(DST, { recursive: true }); /* the boss file is written with its motions by make-ahamkara-moves.mjs save */ heart().save(path.join(DST, "ahamkara_heart.bbmodel")); }
  else { const k = ahamkara({ floor: true }); count(k); const r = (p, v) => render(k.scene(POSES[p]), { ...o, ...v });
    if (mode === "views") sheet([r("idle", { yaw: 28, pitch: 8 }), r("idle", { yaw: 0, pitch: 4 }), r("idle", { yaw: 205, pitch: 10 })], 3, path.join(P, "aham_views.png"));
    if (mode === "face") sheet([r("idle", { yaw: 24, pitch: 2, zoom: 2.5, center: [-6, 80] }), r("called", { yaw: 0, pitch: 2, zoom: 1.35, center: [0, 80] })], 2, path.join(P, "aham_face.png"));
    if (mode === "state") sheet([r("called", { yaw: 14, pitch: 4 }), r("breath", { yaw: 30, pitch: 4 }), r("feeler", { yaw: -20, pitch: 6 })], 3, path.join(P, "aham_state.png")); }
}
