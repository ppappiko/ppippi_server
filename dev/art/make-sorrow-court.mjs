// 통곡의 왕좌 remake (2026-12-20): the lord and his mourning court in the house style (pets/kit.mjs, painted pixel textures).
// One theme for all nine: a court that never stopped grieving - ash-lilac skin, ivory bone, black-violet mourning cloth with
// tarnished gold, porcelain weeping masks, and soul-green tears / glow (the fight's weak-point colour stays green).
//   node dev/art/make-sorrow-court.mjs            -> dev/art/preview/sorrow-court/<id>.bbmodel  (preview only)
//   OUT_DIR=... node dev/art/preview-pets.mjs sheet ...   with PET_DIR=dev/art/preview/sorrow-court
// Bones keep the names and pivots of make-hive-mobs.mjs (hive_*) so its animations fit; the lord keeps boss_ogre's layout
// (feet y 0, hands hand_-1_* / hand_1_* around (+-14.6, 20.75, -4.5), mask forehead near (0, 32.2, -9.8)) and only uses
// single-axis rotations of 22.5 / 45 degrees so make-fx-sorrow.mjs can export it as item models.
// Facing -z. hive_* naming: *_l = +x, *_r = -x (the gun / cannon sit in arm_r at -x).
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import crypto from "node:crypto";
import { Kit, K, W, save, mix, shade, hash, side, pelt, plume, hard, wood, cloth, glow, flat, faces, scale, eyes, leg } from "./pets/kit.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.join(here, "preview/sorrow-court"); fs.mkdirSync(OUT, { recursive: true });

// ---------------------------------------------------------------- palette
const ASH = "#8f8a9c", ASH_L = "#b2adbd", ASH_D = "#5b5668", ASH_DD = "#3a3644",
  BONE = "#e4d9bf", BONE_D = "#a89878", BONE_DD = "#6d5f48",
  MOURN = "#2c2338", MOURN_L = "#4a3d5e", MOURN_D = "#18121f",
  GOLD = "#d0a449", GOLD_D = "#86601f", GOLD_L = "#f2d48a",
  PORC = "#eef0f2", PORC_D = "#b9bcc6",
  SOUL = "#7dff9a", SOUL_C = "#e6fff0", SOUL_D = "#2fbf5a",
  STEEL = "#7c8396", STEEL_D = "#4a5062", STEEL_L = "#b4bccc",
  AME = "#9a5ce0", AME_L = "#d2a8ff", AME_D = "#5a2c96",
  EMBER = "#ff9a3a", EMBER_C = "#fff0b0", BLUE = "#46b4ff", BLUE_C = "#e0f6ff", CLAW = "#24202a";

const n3 = (x, y, z, s = 0, k = 2) => hash(Math.floor(x * k) + s * 31, Math.floor(y * k), Math.floor(z * k) + s);
const lit = (c, f, j, h) => f === "up" ? shade(c, .1) : f === "down" ? shade(c, -.3) : shade(c, .04 - .2 * j / Math.max(1, h - 1) - (f === "east" || f === "west" ? .04 : 0));

// ---------------------------------------------------------------- painters
/** dead skin: mottled ash with sunken dark veins and pale knuckle highlights */
const flesh = (c = ASH, lo = ASH_D, hi = ASH_L) => (x, y, z, f, i, j, w, h) => {
  let k = c; const n = n3(x, y, z, 1, 1.5), v = n3(x * .5 + y, y, z * .5 - y, 4, 1.2);
  if (v < .06) k = mix(c, lo, .55); else if (n > .86) k = mix(c, hi, .4); else if (n < .2) k = mix(c, lo, .2);
  if (i === 0 && w > 3) k = mix(k, hi, .2);
  return lit(k, f, j, h);
};
/** ribs: dark gaps every other row on the sides / front */
const ribs = (c = ASH, lo = ASH_DD) => (x, y, z, f, i, j, w, h) => f !== "up" && f !== "down" && Math.floor(y * 1.6) % 3 === 0 && Math.abs(x) > .5 ? mix(c, lo, .55) : flesh(c)(x, y, z, f, i, j, w, h);
/** ivory bone with hairline cracks */
const bone = (c = BONE) => (x, y, z, f, i, j, w, h) => {
  let k = mix(c, BONE_D, n3(x, y, z, 3) * .35);
  if (hash(Math.floor(x * 1.5 + y), Math.floor(z * 1.5 - y * .7), 9) < .05) k = mix(k, BONE_DD, .6);
  if (w > 2 && h > 2 && (j === 0 || i === 0)) k = shade(k, .06);
  return lit(k, f, j, h);
};
/** mourning cloth: weave, faint damask diamonds, gold hem on the lowest rows, frayed ragged bottom (holes) */
const mourn = ({ hem = GOLD, rag = true, c = MOURN, hemRows = 2 } = {}) => (x, y, z, f, i, j, w, h) => {
  const flatF = f === "up" || f === "down";
  if (rag && !flatF && j >= h - 2 && hash(i >> 1, 7, Math.floor(z * 3 + x * 3)) < .45) return null;
  if (hem && !flatF && j >= h - 2 - hemRows && j < h - 2) return (i % 4 === 0) ? GOLD_D : hem;
  let k = c; const dm = (Math.abs(((i + j * 2) % 8) - 4) + Math.abs(((i - j * 2) % 8 + 8) % 8 - 4));
  if (!flatF && dm === 1) k = mix(c, MOURN_L, .5);
  k = shade(k, ((i + j) & 1 ? -.03 : .03) + (n3(x, y, z, 2) - .5) * .08);
  return lit(k, f, j, h);
};
/** porcelain mask face: shine top-left, craquelure; tears = glowing green streaks running down from the eyes at x = +-ex */
const porcelain = (ex = 1.4, ey = 99) => (x, y, z, f, i, j, w, h) => {
  if (f === "north" && y < ey && Math.abs(Math.abs(x) - ex) < .28) return y > ey - 1.2 ? SOUL_C : SOUL;
  let k = mix(PORC, PORC_D, n3(x, y, z, 5) * .25);
  if (hash(Math.floor(x * 2 + y * 1.3), Math.floor(y * 2 - x), 11) < .04) k = mix(k, "#7c7f8c", .6);
  if (f === "north" && i < w * .35 && j < h * .35) k = shade(k, .05);
  return lit(k, f, j, h * 1.6);
};
const metal = (c = STEEL, rivet = null) => hard(c, { a: .2, rivet, grain: .08 });
const gold = hard(GOLD, { a: .22, grain: .1 });
const soul = glow(SOUL, SOUL_C), soulD = glow(SOUL_D, SOUL), ember = glow(EMBER, EMBER_C), blue = glow(BLUE, BLUE_C), ame = hard(AME, { a: .25 });
const claw = hard(CLAW, { a: .25 });

const G = (k, name, o, ...kids) => k.G(name, o, kids);
/** a hanging limb segment from (x, top) down `len`, square w x d, front at z0 */
const seg = (k, name, x, top, len, w, d, z0, paint, rot, piv) => k.c(name, [x - w / 2, top - len, z0], [x + w / 2, top, z0 + d], paint, rot, piv);

// ---------------------------------------------------------------- house-style helpers (2026-12-20 v2: pets / void dragon look)
// right-side coordinates (+x), mirrored for s = -1
const S = (k, s, name, a, b, p, rot, piv) => k.side(s, name, a, b, p, rot, piv);
/** glowing eyes: thin blocks in front of the face, dark rim, green iris, bright highlight */
const glowEyes = (k, x, y, z, o = {}) => eyes(k, x, y, z, { iris: SOUL, hi: SOUL_C, rim: "#0d0b12", pupil: "#1d6a36", depth: .5, ...o });
/** scalloped cloth tier (petal-cut hem), a = top colour, b = hem colour */
const petal = (a, b, hem = GOLD) => (x, y, z, f, i, j, w, h) => {
  if (f === "up" || f === "down") return f === "up" ? shade(a, .08) : shade(a, -.3);
  const q = i % 5, cut = q === 0 || q === 4 ? 2 : q === 2 ? 0 : 1; if (j >= h - cut) return null;
  if (j === h - cut - 1) return hem;
  return lit(shade(mix(a, b, .1 + .6 * j / h), ((i + j) & 1 ? -.03 : .03) + (q === 1 ? .06 : 0)), f, j, h);
};
/** see-through mourning lace: a hole every third texel, floral dots */
const lace = (c = MOURN_D) => (x, y, z, f, i, j, w, h) => {
  if (f !== "up" && f !== "down" && i % 3 === 1 && j % 3 === 1) return null;
  return lit((i + 2 * j) % 6 === 0 ? MOURN_L : c, f, j, h);
};
const chainP = (x, y, z, f, i, j) => (i + j) % 3 === 0 ? GOLD_D : (i % 3 === 1 ? GOLD_L : GOLD);
const tearMark = (cx, y0, y1, wmax, col = GOLD, colD = GOLD_D) => (x, y) => { const t = (y1 - y) / (y1 - y0); return t > 0 && t < 1 && Math.abs(x - cx) < .25 + wmax * Math.pow(Math.sin(Math.PI * Math.min(1, t * .95)), 1.3) * t ? (t > .72 ? colD : col) : null; };
const withMark = (mark, base) => (x, y, z, f, ...r) => (f === "north" && mark(x, y)) || base(x, y, z, f, ...r);
const beardP = pelt((x, y) => y < 17 ? "#8c949f" : y < 22 ? "#b2bac4" : "#d6dce3", { a: .18, len: 4 });

const MODELS = {};

// ================================================================ 굶주린 구울 (runner): a starved mourner turned ghoul - hunched over on
// digitigrade legs, hooded in a torn funeral shroud, sunken cheeks, hanging jaw full of teeth, small glowing eyes weeping green,
// a ribcage under taut ash skin, and long arms ending in four hooked black claws that drag on the ground.
MODELS.hive_runner = (k) => {
  const skin = flesh(), dk = flesh(ASH_D, ASH_DD, ASH), rib = ribs(), bn = bone(), hood = mourn({ hem: null });
  const L = s => leg(k, s > 0 ? "leg_l" : "leg_r", [1.9 * s, 10, .4], { w: 2.4, fur: skin, low: skin, paw: dk, claw, knee: 5.4, top: 11, lean: 16, pawL: 2.2, thigh: 1.05 });
  const arm = s => k.G(s > 0 ? "arm_l" : "arm_r", [4.4 * s, 17.8, 0], [
    S(k, s, "sh", [3.1, 16.2, -1.7], [5.5, 19, 1.3], skin, [0, 0, -10]),
    S(k, s, "knob", [4.6, 18.4, -.6], [5.4, 19.8, .6], bn, [0, 0, -18]),
    S(k, s, "up", [3.7, 10.8, -1.1], [5.2, 17, .5], skin, [6, 0, -5], [4.4, 17, 0]),
    S(k, s, "elb", [4.1, 10.2, -.1], [5.5, 11.6, 1.1], bn),
    S(k, s, "fo", [4, 4.2, -1.4], [5.3, 10.8, -.1], skin, [12, 0, 0], [4.6, 10.8, -.4]),
    S(k, s, "wrist", [3.9, 3.4, -3], [5.4, 4.8, -1.2], dk),
    S(k, s, "palm", [3.6, 2.2, -4], [5.6, 3.8, -1.6], skin),
    [0, 1, 2].map(q => [S(k, s, "fin" + q, [3.7 + q * .66, .9, -4.9], [4.2 + q * .66, 3, -3.9], skin, [20, 0, 0]), S(k, s, "hook" + q, [3.75 + q * .66, -.2, -5.7], [4.15 + q * .66, 1.4, -4.8], claw, [34, 0, 0])]),
    S(k, s, "thumb", [3, 2.4, -3.4], [3.7, 3.6, -1.8], skin, [0, 20, 0])]);
  const jaw = [0, 17.9, -3.6];
  const head = k.G("head", [0, 18, -.6], [
    k.c("neck", [-1.1, 16.6, -4], [1.1, 19, -1.4], dk, [-20, 0, 0]),
    k.c("skull", [-2.5, 18.2, -7.2], [2.5, 22.2, -2.6], skin), k.c("crown", [-2.1, 22, -6.4], [2.1, 23, -3.2], skin), k.c("occiput", [-2, 18.8, -2.8], [2, 21.8, -1.6], skin),
    k.c("brow", [-2.7, 20.9, -7.7], [2.7, 21.7, -6.6], dk, [-8, 0, 0]), k.s("cheek", [1.3, 18.3, -7.4], [2.7, 19.5, -5.6], dk, [0, 0, 8]),
    k.c("nose", [-.6, 19.3, -7.5], [.6, 20.3, -7.1], flat("#1a161f")),
    k.c("teeth", [-1.8, 17.9, -7.45], [1.8, 18.6, -7.1], (x, y, z, f, i) => i % 2 ? BONE : BONE_D),
    k.c("jaw", [-1.9, 16.2, -7.2], [1.9, 17.9, -3.6], skin, [-14, 0, 0], jaw), k.c("teeth2", [-1.6, 17.6, -7], [1.6, 18.1, -6.6], bn, [-14, 0, 0], jaw),
    k.c("tongue", [-.8, 16.9, -6.4], [.8, 17.4, -4.4], flat("#4a2c3c"), [-14, 0, 0], jaw),
    k.s("ear", [2.3, 19.4, -5.2], [3.8, 21.4, -4.3], skin, [0, -24, -20]),
    k.c("hood", [-2.9, 20.6, -6.1], [2.9, 23.9, -1.2], hood), k.s("hoodside", [2.5, 18.6, -5.6], [3.1, 21.2, -1.6], hood),
    k.G("hood_b", [0, 21, -1.4], [k.c("hood_tail", [-2.6, 15.4, -2.2], [2.6, 21, -1], hood, [14, 0, 0], [0, 21, -1.6])]),
    k.G("eyes_glow", [0, 20.2, -7.5], [glowEyes(k, 2.3, 20.2, -7.6, { w: 1.6, h: 1.3 }), k.s("tear", [1.2, 18.2, -7.75], [1.6, 19.6, -7.55], soul)])]);
  const spine = [0, 1, 2, 3].map(q => { const y = 12.4 + q * 1.6; return k.c("spine" + q, [-.45, y, 1.3 - Math.max(0, y - 13) * .29], [.45, y + .9, 2.1 - Math.max(0, y - 13) * .29], bn); });
  const body = k.G("body", [0, 10, 0], [
    k.c("pelvis", [-2.5, 8.6, -1.3], [2.5, 11.6, 1.9], skin), k.c("waist", [-1.8, 11.2, -1.2], [1.8, 13.8, 1.5], dk),
    k.c("chest", [-3.4, 13.2, -3.6], [3.4, 18.6, .9], rib, [-16, 0, 0], [0, 13, 0]), k.c("sternum", [-.6, 13.8, -4.1], [.6, 17.8, -3.5], bn, [-16, 0, 0], [0, 13, 0]),
    k.s("clav", [.5, 17.4, -3.9], [3.8, 18.1, -2.9], bn, [-16, 0, -6], [0, 13, 0]), k.s("blade", [.9, 15.2, .4], [3.2, 18.4, 1.5], skin, [-16, 0, 0], [0, 13, 0]), spine,
    k.c("belt", [-2.7, 10.6, -1.5], [2.7, 11.4, 2.1], hard("#4a3a2a", { grain: .2 })), k.c("knot", [1.2, 9.6, -1.9], [2.4, 11.2, -1.3], hard("#4a3a2a")),
    k.G("loin_b", [0, 10.8, -1.5], [k.c("loin", [-2.2, 6.4, -1.8], [2.2, 10.8, -1.3], mourn({ hem: GOLD }))]),
    k.G("rag_b", [0, 10.8, 2], [k.c("rag", [-2.4, 7.2, 1.9], [2.4, 10.8, 2.4], mourn({ hem: null }))]),
    k.G("cape_b", [0, 18, 1], [k.c("cape", [-2.8, 11.6, 1.3], [2.8, 18.2, 2.1], mourn({ hem: GOLD }), [-12, 0, 0], [0, 18, 1])]),
    head, arm(1), arm(-1)]);
  return [k.G("root", [0, 0, 0], [L(1), L(-1), body])];
};

// ================================================================ 부패 구울 (bomber): a ghoul that drank its own tears until it swelled - a huge
// stitched belly mottled with green veins and glowing tear blisters, a tiny bald head sunk into the shoulders under a lace mourning cap,
// drooling green, short pudgy arms and stubby clawed legs.
MODELS.hive_bomber = (k) => {
  const SKN = "#8d8a96", skin = flesh(SKN, "#55525f", "#b0adb8"), dk = flesh("#5f5c6a", "#3c3a46", SKN);
  const belly = (x, y, z, f, i, j, w, h) => {
    if (f === "north" && Math.abs(x) < .3) return j % 2 ? K : BONE;
    if (f !== "up" && f !== "down" && hash(Math.floor(x * 1.5 + y * .7), Math.floor(y * 1.2), Math.floor(z * 1.5) + 3) < .07) return mix(SKN, SOUL_D, .55);
    return skin(x, y, z, f, i, j, w, h);
  };
  const L = s => leg(k, s > 0 ? "leg_l" : "leg_r", [2.6 * s, 12.4, 0], { w: 3.6, fur: skin, low: skin, paw: dk, claw, knee: 6, top: 13.4, lean: 6, pawL: 1.6 });
  const arm = s => k.G(s > 0 ? "arm_l" : "arm_r", [4.3 * s, 25, 0], [
    S(k, s, "sh", [3.4, 22.8, -2.1], [6.6, 26.4, 2.1], skin, [0, 0, -12]),
    S(k, s, "up", [5, 17.6, -1.5], [7.3, 23.8, 1.3], skin, [0, 0, -14], [5.6, 23.8, 0]),
    S(k, s, "elb", [6, 16.6, -1.3], [8, 18.6, 1.4], dk),
    S(k, s, "fo", [6.2, 12.6, -1.8], [8.3, 17.4, .8], skin),
    S(k, s, "hand", [5.9, 10.6, -2.7], [8.7, 12.9, 1], dk),
    [0, 1, 2].map(q => S(k, s, "claw" + q, [6.2 + q * .85, 9.3, -3.3], [6.6 + q * .85, 11, -2.5], claw, [24, 0, 0]))]);
  const blister = (x, y, z, r, n) => [k.c("blister" + n, [x - r, y - r, z - r * .7], [x + r, y + r, z + r * .7], soulD), k.c("shine" + n, [x - r * .5, y, z - r * .7 - .15], [x, y + r * .55, z - r * .7], flat(SOUL_C))];
  const B = [[-3.4, 19.6, -6.9, 1.3], [2.8, 21.5, -6.5, 1.05], [3.6, 16.2, -6.8, 1.45], [-2.2, 14.6, -7, 1.15], [.6, 23.4, -5.4, .9], [6.5, 19, -2.4, 1.15], [-6.6, 17.4, -1.8, 1.35], [-5.2, 22.4, 3.4, 1.05], [5.4, 15.2, 3.8, 1.25], [0, 18, 6.7, 1.4], [-1.8, 25, 3.8, .95], [4.4, 24, -2, .8]];
  const head = k.G("head", [0, 25, -1.4], [
    k.c("skull", [-2.5, 25, -6], [2.5, 29.4, -1.8], skin), k.c("chins", [-3, 23.6, -5.6], [3, 25.4, -1.4], skin), k.c("chin2", [-2.4, 22.9, -5.4], [2.4, 24, -2.6], dk),
    k.c("brow", [-2.6, 27.6, -6.4], [2.6, 28.4, -5.6], dk), k.s("cheek", [1.5, 24.9, -6.3], [3, 26.7, -4.6], skin, [0, 0, 6]),
    k.c("mouth", [-1.3, 25.2, -6.15], [1.3, 26, -5.9], flat("#1a1016")), k.c("teeth", [-1.1, 25.8, -6.2], [1.1, 26.1, -6], (x, y, z, f, i) => i % 2 ? BONE : BONE_D),
    k.c("nose", [-.5, 26.2, -6.3], [.5, 27.1, -5.9], skin),
    k.c("cap", [-2.3, 28.9, -5], [2.3, 30.2, -2], mourn({ hem: null, rag: false })), k.c("capb", [-1.6, 30, -4.4], [1.6, 30.8, -2.6], gold),
    k.G("veil_b", [0, 29.6, -1.8], [k.c("veil", [-2.5, 23.6, -1.9], [2.5, 29.8, -1.3], lace(), [12, 0, 0], [0, 29.6, -1.6])]),
    k.s("strand", [.9, 28.8, -4.2], [1.5, 30.8, -3.6], pelt("#2a2630"), [0, 0, -22]),
    k.G("tears_glow", [0, 27, -6.2], [glowEyes(k, 2.1, 27, -6.25, { w: 1.3, h: 1.1 }), k.s("tear", [1.25, 25.3, -6.3], [1.55, 26.4, -6.15], soul), k.c("drool", [-.3, 23.2, -6.3], [.3, 25.3, -6], soul)])]);
  const body = k.G("body", [0, 12.4, 0], [
    k.c("hips", [-4.4, 10.6, -3.2], [4.4, 14, 3.2], skin),
    k.c("belly", [-6.2, 13, -6], [6.2, 24.2, 5.6], belly), k.c("belly_f", [-5, 14.2, -7.2], [5, 22.6, -5.8], belly), k.c("belly_low", [-5.4, 12.2, -5.6], [5.4, 14, 4.4], skin),
    k.s("flank", [5.8, 14.6, -4.4], [7, 22.4, 3.8], belly), k.c("back", [-5, 15, 5.4], [5, 23, 6.6], belly), k.c("shoulders", [-5.2, 23.6, -4.6], [5.2, 26.6, 4], skin),
    k.c("navel", [-.5, 16.4, -7.3], [.5, 17.2, -7.15], flat(K)),
    k.c("chain", [-6.4, 18.8, -7.4], [6.4, 19.4, -7.15], chainP), k.s("chain_s", [6.1, 18.8, -6.2], [6.4, 19.4, 5], chainP),
    k.c("stitch2", [-4.2, 21, -7.3], [-1.2, 21.4, -7.15], (x, y, z, f, i) => i % 2 ? K : BONE),
    k.G("loin_b", [0, 12.6, -5.8], [k.c("loin", [-4.4, 8.8, -6], [4.4, 12.8, -5.4], mourn({ hem: GOLD }))]),
    k.G("rag_b", [0, 12.6, 4.6], [k.c("rag", [-3.8, 9.4, 4.4], [3.8, 12.8, 5], mourn({ hem: null }))]),
    k.G("pustules_glow", [0, 18, 0], B.map((b, n) => blister(...b, n))),
    head, arm(1), arm(-1)]);
  return [k.G("root", [0, 0, 0], [L(1), L(-1), body])];
};

// ================================================================ 군체 사도 (acolyte): a mourning priest of the court - a tall layered hood over a
// porcelain mask with glowing eyes and tear lines, a gold-trimmed mantle, a long tabard with a gold tear, a bone rosary and a chained book,
// bone hands, and a brass bell-mouthed censer gun that spits soul fire (gun_glow = only the muzzle flame / chamber, it swells when firing).
MODELS.hive_acolyte = (k) => {
  const robe = mourn({ hem: GOLD }), robeD = mourn({ hem: null, rag: false, c: MOURN_D }), hood = mourn({ hem: null, rag: false }), bn = bone(), wd = hard("#5a3a22", { a: .2, grain: .2 });
  const L = s => leg(k, s > 0 ? "leg_l" : "leg_r", [2.2 * s, 13, 0], { w: 2.8, fur: robe, low: metal(STEEL_D), paw: metal(STEEL_D), knee: 6.6, top: 13.6, lean: 6, pawL: 1.6 });
  const arm = s => [
    S(k, s, "pad", [3.8, 21, -2], [6.9, 23.8, 2], metal(STEEL, GOLD), [0, 0, -10]), S(k, s, "pad2", [4, 23.4, -1.6], [6.4, 24.4, 1.6], gold, [0, 0, -10]),
    S(k, s, "sl", [4.4, 15.6, -1.4], [6.8, 21.6, 1.4], robeD), S(k, s, "bell", [4.1, 13.2, -1.9], [7.2, 16.4, 1.9], petal(MOURN, MOURN_L)),
    S(k, s, "hand", [4.8, 11.2, -1], [6.4, 13.4, 1], bn), S(k, s, "fing", [4.9, 10.2, -1.1], [6.3, 11.4, -.4], bn)];
  const gun = [
    k.c("stock", [-6.3, 10, -.6], [-4.9, 12.2, 3.4], wd), k.c("grip", [-6, 8.6, -.8], [-5.2, 10.4, .4], wd),
    k.c("receiver", [-6.5, 10.8, -3.6], [-4.7, 12.6, -.4], hard(GOLD, { rivet: GOLD_D })), k.c("barrel", [-6.2, 11.2, -9.2], [-5, 12.4, -3.4], hard(GOLD_D)),
    [-5, -7.4].map((z, q) => k.c("ring" + q, [-6.5, 10.9, z - .3], [-4.7, 12.7, z + .3], gold)),
    k.c("bell_mouth", [-7, 10.4, -11.2], [-4.2, 13.2, -9.2], hard(GOLD_L)), k.c("bell_lip", [-7.3, 10.1, -11.6], [-3.9, 13.5, -11.1], gold),
    k.c("censer_chain", [-5.8, 7.6, -4.4], [-5.4, 10.8, -4], flat(GOLD_D)), k.c("censer", [-6.5, 6, -5.1], [-4.7, 7.8, -3.3], hard(GOLD, { rivet: GOLD_D }))];
  const gunGlow = k.G("gun_glow", [-5.6, 11.8, -11.4], [k.c("flame", [-6.5, 10.9, -11.7], [-4.7, 12.7, -11.3], ember), k.c("chamber", [-6.6, 11.2, -2.9], [-6.45, 12.2, -1.1], ember), k.c("coal", [-6.2, 6.5, -5.2], [-5, 7.3, -5.05], ember)]);
  const tab = withMark(tearMark(0, 16, 20.8, 1.3), mourn({ hem: GOLD, c: "#3a2c4a" }));
  const head = k.G("head", [0, 24, 0], [
    k.c("hood", [-3.4, 24.2, -3.2], [3.4, 30, 3.2], hood), k.s("hoodside", [2.4, 24, -3.9], [3.6, 30, -2.8], hood), k.c("hoodtop", [-3.6, 29.2, -3.9], [3.6, 30.4, -2.8], hood),
    k.c("hood2", [-2.5, 29.6, -2.6], [2.5, 32.4, 2.4], hood, [12, 0, 0], [0, 30, 0]), k.c("hood3", [-1.4, 31.8, -1], [1.4, 34.4, 1.6], hood, [26, 0, 0], [0, 32, 0]),
    k.c("shade", [-2.6, 24.6, -3.3], [2.6, 29.4, -3.1], flat("#0c0910")),
    k.c("mask", [-2.2, 24.8, -3.6], [2.2, 28.8, -3.25], porcelain(99, -99)), k.c("ridge", [-.4, 25.8, -3.8], [.4, 27.6, -3.55], porcelain(99, -99)),
    k.c("crest", [-.5, 28.6, -3.95], [.5, 30.2, -3.5], gold), k.s("crest2", [.5, 28.9, -3.9], [1.6, 29.5, -3.5], gold, [0, 0, -20]),
    k.c("veil", [-2.6, 22.9, -3.95], [2.6, 25.6, -3.5], petal(MOURN_D, MOURN)),
    k.G("eyes_glow", [0, 26.9, -3.6], [glowEyes(k, 2, 27.1, -3.85, { w: 1.4, h: 1 }), k.s("tear", [1.1, 25.5, -3.8], [1.4, 26.6, -3.65], soul)])]);
  const body = k.G("body", [0, 13, 0], [
    k.c("hips", [-3.6, 12, -2.3], [3.6, 15.2, 2.3], robe), k.c("torso", [-3.7, 15, -2.5], [3.7, 22.8, 2.5], robeD),
    k.c("breast", [-3.1, 18.4, -2.95], [3.1, 22.6, -2.45], hard(MOURN_L, { rivet: GOLD })),
    k.s("mantle", [1.2, 20.4, -3.1], [4.4, 23.8, 3.1], mourn({ hem: GOLD, rag: false, c: MOURN_L }), [0, 0, -14]),
    k.c("collar", [-3.2, 22.6, -3.1], [3.2, 24.4, 3.1], gold), k.c("belt", [-3.9, 14.6, -2.8], [3.9, 15.6, 2.8], gold), k.c("buckle", [-.9, 14.3, -3.1], [.9, 15.9, -2.7], soul),
    [0, 1, 2, 3, 4].map(q => k.c("bead" + q, [-2.3 + q * .25, 13.9 - q * .9, -3.05], [-1.7 + q * .25, 14.5 - q * .9, -2.7], bn)), k.c("rosary", [-1.6, 9.6, -3.1], [-.6, 10.9, -2.8], gold),
    k.c("book", [3.6, 12, -1.6], [4.7, 15, 1.4], hard("#5a2030", { rivet: GOLD })), k.c("pages", [3.7, 12.2, -1.4], [4.6, 14.8, 1.2], bn), k.c("bookchain", [3.7, 14.8, -.3], [4.1, 15.4, .1], flat(GOLD_D)),
    k.c("skirt", [-3.9, 8.2, -2.8], [3.9, 12.4, 2.8], petal(MOURN, MOURN_L)),
    k.G("tabard_b", [0, 15, -2.8], [k.c("tabard", [-2.2, 5.6, -3.15], [2.2, 15, -2.65], tab)]),
    k.G("cloak_b", [0, 23, 2.6], [k.c("cloak", [-3.6, 5, 2.4], [3.6, 23, 3.2], mourn({ hem: GOLD }), [6, 0, 0], [0, 23, 2.6])]),
    head, k.G("arm_l", [5.4, 22.4, 0], arm(1)), k.G("arm_r", [-5.4, 22.4, 0], [arm(-1), gun, gunGlow])]);
  return [k.G("root", [0, 0, 0], [L(1), L(-1), body])];
};

// ================================================================ 통곡 기사 (knight): a towering knight of the court in tarnished plate - layered
// pauldrons with spikes, a ridged breastplate (the front armour) bearing a gold tear, a great helm with a visor slit that weeps green, a
// crown of spikes and a mourning plume, a long tabard and cape, and a forked siege cannon with a blue core (cannon_glow = core and coil).
MODELS.hive_knight = (k) => {
  const P = metal(STEEL), PD = metal(STEEL_D), PL = metal(STEEL_L);
  const kleg = s => { const x = 3.4 * s, n = s > 0 ? "leg_l" : "leg_r"; return k.G(n, [x, 18, 0], [
    k.c(n + "_thigh", [x - 2.2, 9.4, -2.3], [x + 2.2, 18.8, 2.3], PD, [4, 0, 0], [x, 18, 0]), k.c(n + "_tasset", [x - 2.6, 13.4, -2.9], [x + 2.6, 17.8, -1.8], metal(STEEL, GOLD), [-6, 0, 0]),
    k.G(n + "_low", [x, 9.6, 0], [k.c(n + "_cop", [x - 2, 8.2, -3.1], [x + 2, 11, -1.6], gold), k.c(n + "_cop2", [x - 1.2, 8.8, -3.5], [x + 1.2, 10.4, -2.9], PL),
      k.c(n + "_greave", [x - 2, 1.6, -2.4], [x + 2, 9.6, 2], P), k.c(n + "_shin", [x - 1.5, 2.4, -2.75], [x + 1.5, 8.4, -2.3], PL),
      k.c(n + "_sabaton", [x - 2.4, -2, -4.6], [x + 2.4, 1.8, 2.4], PD), k.c(n + "_toe", [x - 2, -2, -6.2], [x + 2, .4, -4.4], P)])]); };
  const breast = withMark(tearMark(0, 23.4, 29.6, 2), metal(STEEL_L));
  const visor = (x, y, z, f, i, j, w, h) => {
    if (f === "north") { if (Math.abs(y - 36.6) < .45 && Math.abs(x) < 2.7) return K; if (y < 36.1 && Math.abs(Math.abs(x) - 1.6) < .28) return y > 34.8 ? SOUL : SOUL_D; if (y < 35.4 && Math.abs(x) < 1 && (i % 2 === 0)) return "#2a2e3a"; }
    return PL(x, y, z, f, i, j, w, h);
  };
  const paul = s => [
    S(k, s, "paul", [5.6, 30.4, -3.7], [12.4, 35, 3.7], P, [0, 0, -12]), S(k, s, "paul2", [6.4, 28.4, -3.5], [12.8, 31, 3.5], PD, [0, 0, -16]),
    S(k, s, "paul3", [7.2, 26.4, -3.3], [12.9, 29, 3.3], P, [0, 0, -20]), S(k, s, "paulrim", [5.4, 34.6, -3.9], [12, 35.6, 3.9], gold, [0, 0, -12]),
    [0, 1].map(q => S(k, s, "spike" + q, [8 + q * 2 - .5, 34.8, -.5], [8 + q * 2 + .5, 38.6 - q * .8, .5], PL, [0, 0, -18 - q * 10])),
    S(k, s, "up", [7.6, 21.6, -1.9], [11, 28.6, 1.9], (x, y, z, f, i, j) => (i + j) % 2 ? STEEL_D : STEEL),
    S(k, s, "elb", [7.4, 19.6, -2.7], [11.2, 22.4, 1.6], gold), S(k, s, "fo", [7.4, 13.8, -2.1], [11.4, 20, 2.1], P)];
  const fistL = [S(k, 1, "fist", [7.4, 10.6, -2.5], [11.6, 14.2, 2.5], PD), S(k, 1, "knuck", [7.6, 10.8, -2.95], [11.4, 12.4, -2.4], gold)];
  const cannon = [
    k.c("can_body", [-12.2, 8.6, -7], [-5.8, 15, 3], metal(STEEL_D, GOLD)), k.c("can_band", [-12.5, 8.3, -4.6], [-5.5, 15.3, -3.6], gold),
    [-1, 1].map(q => [k.c("can_prong" + q, [-9 + q * 2.4 - 1, 9.4, -17], [-9 + q * 2.4 + 1, 14.4, -7], PD), k.c("can_plate" + q, [-9 + q * 2.4 - .7, 9.1, -15], [-9 + q * 2.4 + .7, 14.7, -8], PL),
      k.c("can_tip" + q, [-9 + q * 2.4 - 1.3, 9, -18.6], [-9 + q * 2.4 + 1.3, 14.8, -16.8], gold)]),
    [-12.6, -5.4].map((x, q) => k.c("vent" + q, [x, 10, -5], [x + .4, 13.6, 1], (px, py, pz, f, i, j) => j % 2 ? K : STEEL_D)),
    k.c("can_back", [-11.6, 9.2, 3], [-6.4, 14.4, 5.8], P), k.c("can_cap", [-10.6, 10.2, 5.6], [-7.4, 13.4, 6.4], gold)];
  const cannonGlow = k.G("cannon_glow", [-9, 11.8, -8], [k.c("can_core", [-11, 9.8, -8.4], [-7, 13.8, -6.8], blue), k.c("can_coil", [-9.6, 10.8, -16], [-8.4, 12.8, -8], blue)]);
  const head = k.G("head", [0, 34, -1], [
    k.c("helm", [-3.4, 33.4, -5], [3.4, 40.4, 2], PL), k.c("visor", [-3.1, 34, -5.5], [3.1, 39, -4.9], visor),
    k.s("guard", [2.6, 33, -5.4], [3.9, 37.4, -1.6], P, [0, -10, 0]), k.c("ridge", [-.5, 40.2, -5.3], [.5, 41.2, 2.1], gold),
    k.c("crownband", [-3.7, 39.6, -5.3], [3.7, 40.8, 2.2], gold),
    [-2.6, -1.3, 0, 1.3, 2.6].map((x, q) => k.c("crown" + q, [x - .5, 40.6, -5.2], [x + .5, 42.2 + [0, 1.4, 2.4, 1.4, 0][q], -4.2], gold, [0, 0, -x * 5])),
    k.G("plume_b", [0, 40.8, 0], [k.c("plume", [-.7, 40.4, -.8], [.7, 44.8, 4.6], pelt(MOURN_L, { a: .2, len: 4 }), [24, 0, 0], [0, 40.8, 0])]),
    k.G("eyes_glow", [0, 36.6, -5.2], [glowEyes(k, 2.4, 36.6, -5.65, { w: 1.6, h: .8, depth: .3 })])]);
  const body = k.G("body", [0, 18, 0], [
    k.c("faulds", [-6, 16.2, -3.7], [6, 20.4, 3.7], PD), k.c("mail", [-6.4, 12, -3.4], [6.4, 16.6, 3.4], (x, y, z, f, i, j) => lit((i + j) % 2 ? STEEL_D : STEEL, f, j, 9)),
    k.G("tabard_b", [0, 19.6, -4.1], [k.c("tabard", [-2.6, 8.2, -4.4], [2.6, 19.6, -3.9], mourn({ hem: GOLD }))]),
    k.c("torso", [-6.6, 20, -4.2], [6.6, 32.4, 4.2], P), k.c("breast", [-5.6, 21.6, -5.4], [5.6, 31.4, -4], breast), k.c("keel", [-.5, 22.4, -5.8], [.5, 31, -5.3], PL),
    k.s("breast_s", [4.6, 22, -5], [6.4, 30.6, -3.6], P, [0, -14, 0]), k.c("back", [-5.8, 21, 4], [5.8, 31.6, 5], PD),
    k.c("belt", [-6.9, 19.6, -4.5], [6.9, 21, 4.5], gold), k.c("buckle", [-1.2, 19.3, -4.95], [1.2, 21.3, -4.4], soul),
    k.c("gorget", [-4.4, 31.4, -4.4], [4.4, 33.8, 3.4], PD), k.c("gorget_r", [-4.6, 32.4, -4.6], [4.6, 33, 3.6], gold),
    k.G("cape_b", [0, 32, 5.2], [k.c("cape", [-6.2, 5, 5], [6.2, 32.2, 6], mourn({ hem: GOLD }), [6, 0, 0], [0, 32, 5.4])]),
    head, k.G("arm_l", [9, 31.6, 0], [paul(1), fistL]), k.G("arm_r", [-9, 31.6, 0], [paul(-1), cannon, cannonGlow])]);
  return [k.G("root", [0, 0, 0], [kleg(1), kleg(-1), body])];
};

// ================================================================ 군체 주술사 (wizard): a floating mourning priestess - a pale porcelain face with
// glowing eyes and tears, long black hair under a see-through lace veil, a crown of three candles with green flames, a white lace ruff,
// petal-cut tiers of lilac robes, a black cape and bell sleeves; her hands burn with soul fire (hand_*_glow = hand + flames).
MODELS.hive_wizard = (k) => {
  const LIL = "#8a7aa0", LIL_D = "#5e4f74", hair = pelt("#262030", { a: .22, len: 7 }), porc = porcelain(99, -99);
  const arm = (s, gname) => k.G(s > 0 ? "arm_l" : "arm_r", [5.2 * s, 27.6, 0], [
    S(k, s, "puff", [3.6, 25, -1.9], [6.8, 28.6, 1.9], petal(LIL, LIL_D, GOLD_L), [0, 0, -10]),
    S(k, s, "sl", [4.4, 19.4, -1.3], [6.6, 25.6, 1.3], hard(LIL_D, { a: .12 })), S(k, s, "bell", [3.9, 15.2, -1.9], [7.3, 19.8, 1.9], petal(LIL_D, MOURN, GOLD)),
    S(k, s, "lace", [4, 14, -1.8], [7.2, 15.6, 1.8], lace()),
    k.G(gname, [5.4 * s, 13.6, 0], [S(k, s, "hand", [4.8, 12.6, -.9], [6.2, 15, .9], soul),
      S(k, s, "flame", [4.9, 10.6, -.7], [6.1, 12.8, .7], soul, [0, 0, 8]), S(k, s, "flame2", [5.2, 9, -.45], [5.8, 10.8, .45], flat(SOUL_C), [0, 0, -10]),
      S(k, s, "wisp", [6.2, 11.2, -.3], [6.8, 12.4, .3], soul)])]);
  const head = k.G("head", [0, 29, -.5], [
    k.c("face", [-2.5, 28.6, -2.9], [2.5, 33.4, 2.3], porc), k.c("chin", [-1.6, 28.1, -2.7], [1.6, 28.8, -1], porc),
    k.c("mouth", [-.6, 29.2, -2.98], [.6, 29.55, -2.85], flat("#4a3a52")), k.c("nose", [-.3, 30, -3.1], [.3, 30.9, -2.85], porc),
    k.c("hairtop", [-3, 32.6, -3.1], [3, 34.4, 2.8], hair), k.c("bangs", [-2.6, 32.4, -3.3], [.6, 33.4, -2.8], hair, [0, 0, 8]),
    k.s("lock", [2.3, 26, -2.6], [3.3, 33, -.6], hair), k.G("hair_b", [0, 33, 2.3], [k.c("hair", [-2.8, 20, 2.1], [2.8, 33.4, 3.5], hair, [6, 0, 0], [0, 33, 2.4])]),
    k.G("veil_b", [0, 34.6, 2], [k.c("veil", [-3.4, 22, 2.8], [3.4, 34.8, 3.9], lace(), [8, 0, 0], [0, 34.6, 2.8]), k.s("veil_s", [3.1, 24, -2.4], [3.6, 34.6, 3], lace())]),
    k.c("circlet", [-3.1, 33.6, -3.2], [3.1, 34.5, 3], gold), k.c("gem", [-.5, 33.5, -3.45], [.5, 34.6, -3.15], soul),
    [-2.1, 0, 2.1].map((x, q) => [k.c("candle" + q, [x - .5, 34.4, -2.4], [x + .5, 36.2 + (q === 1 ? 1 : 0), -1.4], bone()), k.c("drip" + q, [x - .6, 34.4, -2.5], [x + .6, 35.1, -1.3], bone(PORC))]),
    k.G("flames_glow", [0, 37, -1.9], [-2.1, 0, 2.1].map((x, q) => [k.c("fl" + q, [x - .4, 36.2 + (q === 1 ? 1 : 0), -2.3], [x + .4, 37.8 + (q === 1 ? 1 : 0), -1.5], soul), k.c("flc" + q, [x - .2, 36.4 + (q === 1 ? 1 : 0), -2.35], [x + .2, 37 + (q === 1 ? 1 : 0), -1.45], flat(SOUL_C))])),
    k.G("eyes_glow", [0, 31.4, -3.1], [glowEyes(k, 2.1, 31.4, -3.1, { w: 1.5, h: 1.3, lid: "#2a2236" }), k.s("tear", [1.05, 29.2, -3.05], [1.35, 30.7, -2.9], soul)])]);
  const robe = k.G("robe", [0, 16.4, 0], [
    k.c("skirt1", [-4.4, 10, -3.4], [4.4, 17.6, 3.4], petal(LIL, LIL_D, GOLD_L)), k.c("skirt2", [-5.4, 6, -4.2], [5.4, 11.6, 4.2], petal(LIL_D, MOURN, GOLD)),
    k.c("skirt3", [-6.2, 2.4, -4.9], [6.2, 7.2, 4.9], petal(MOURN_L, MOURN_D, GOLD)), k.c("front", [-1.8, 3.4, -5.2], [1.8, 17, -4.4], withMark(tearMark(0, 11, 15.6, .9), hard(PORC_D, { a: .1 }))),
    k.G("train_b", [0, 7, 4.6], [k.c("train", [-4.4, 1, 4.4], [4.4, 7.4, 6.4], petal(MOURN_L, MOURN_D, GOLD), [14, 0, 0], [0, 7, 4.6])])]);
  const body = k.G("body", [0, 18, 0], [
    k.c("torso", [-3.4, 17.6, -2.3], [3.4, 27.4, 2.3], hard(LIL, { a: .12 })), k.c("bodice", [-2.7, 18.2, -2.75], [2.7, 26, -2.25], (x, y, z, f, i, j) => f === "north" && (j % 3 === 0 ? Math.abs(x) < 1.6 : Math.abs(x) < .4) ? GOLD : lit(LIL_D, f, j, 16)),
    k.c("girdle", [-3.7, 17, -2.6], [3.7, 18.4, 2.6], gold), k.c("pendant", [-.5, 15.6, -2.9], [.5, 17.2, -2.6], soul),
    k.c("ruff", [-4.3, 26.4, -3.1], [4.3, 28.4, 3.1], petal(PORC, PORC_D, PORC_D)),
    k.G("cape_b", [0, 27.6, 2.8], [k.c("cape", [-4.8, 4, 2.4], [4.8, 27.6, 3.4], mourn({ hem: GOLD, c: MOURN_D }), [4, 0, 0], [0, 27.6, 2.8])]),
    robe, head, arm(1, "hand_l_glow"), arm(-1, "hand_r_glow")]);
  return [k.G("root", [0, 0, 0], [body])];
};

// ================================================================ the crowned weeping mask (lord + 문지기): a porcelain face plate with glowing eyes
// and tear lines, a heavy gold brow and a broken crown set with green soul shards. Axis-aligned or one 22.5 deg turn (item export).
function crownMask(k, { cx = 0, cy, cz, s = 1, pre = "mask", glowName = "mask_glow" }) {
  const P = (n, a, b, paint, rot, piv) => k.c(pre + "_" + n, [cx + a[0] * s, cy + a[1] * s, cz + a[2] * s], [cx + b[0] * s, cy + b[1] * s, cz + b[2] * s], paint, rot, piv && [cx + piv[0] * s, cy + piv[1] * s, cz + piv[2] * s]);
  const face = (x, y, z, f, ...r) => f === "north" && Math.abs((y - cy) / s + 2.3) < .2 && Math.abs((x - cx) / s) < 1 ? "#7c7f8c" : porcelain(99, -99)(x, y, z, f, ...r);
  const crown = [[-2.8, 2.4, 0], [-1.4, 3.6, 1], [0, 4.8, 0], [1.4, 3.6, 1], [2.8, 2.4, 0]];
  return [
    P("face", [-3, -3.4, 0], [3, 2, .9], face), P("nose", [-.45, -1.6, -.3], [.45, .4, .1], porcelain(99, -99)),
    P("side_l", [-3.4, -2.6, .6], [-2.6, 1.8, 3], porcelain(99, -99)), P("side_r", [2.6, -2.6, .6], [3.4, 1.8, 3], porcelain(99, -99)),
    P("brow", [-3.3, 1.5, -.35], [3.3, 2.7, 1.2], gold), P("band", [-3.5, 2.6, .2], [3.5, 3.6, 3.2], hard(GOLD, { rivet: SOUL })),
    crown.map(([x, hgt, g], q) => g ? null : P("spike" + q, [x - .5, 3.4, .4], [x + .5, 3.4 + hgt, 1.4], gold, q === 0 || q === 4 ? [0, 0, x < 0 ? 22.5 : -22.5] : null, [x, 3.4, .9])),
    k.G(glowName, [cx, cy, cz], [
      eyes(k, cx + 2.4 * s, cy, cz - .1, { w: 1.8 * s, h: 1.25 * s, iris: SOUL, hi: SOUL_C, rim: "#0d0b12", pupil: "#1d6a36", depth: .3, name: pre + "_eye" }),
      k.s(pre + "_tear", [cx + 1.35 * s, cy - 3 * s, cz - .15], [cx + 1.75 * s, cy - .5 * s, cz + .05], soul),
      crown.map(([x, hgt, g], q) => g ? P("shard" + q, [x - .55, 3.4, .4], [x + .55, 3.4 + hgt, 1.4], soul, [0, 0, x < 0 ? 22.5 : -22.5], [x, 3.4, .9]) : null),
      P("gem", [-.6, .6, -.4], [.6, 1.7, 0], soul)])];
}

// ================================================================ 문지기 (keeper): the lord's squat bodyguard - shadow skin, a fur mantle, the crowned
// weeping mask over a great ghost-white beard with gold rings, an iron belly plate on leather straps, a mourning sash, iron bracers and a
// crescent axe in each fist with a glowing green rune.
MODELS.hive_keeper = (k) => {
  const SK = "#3a3542", skin = flesh(SK, "#221f28", "#58516a"), fur = pelt((x, y) => y > 28 ? "#6a6474" : "#4a4452", { a: .2, len: 4 }), strap = hard("#4a3426", { grain: .2 }), sash = mourn({ hem: GOLD, c: "#5a1e2a" });
  const kleg = s => { const x = 3.6 * s, n = s > 0 ? "leg_l" : "leg_r"; return k.G(n, [x, 10.5, 0], [
    k.c(n + "_thigh", [x - 2.7, 5, -2.7], [x + 2.7, 11.2, 2.7], skin),
    k.G(n + "_low", [x, 5.4, 0], [k.c(n + "_boot", [x - 2.8, 0, -3.8], [x + 2.8, 5, 2.8], metal(STEEL_D)), k.c(n + "_toe", [x - 2.4, 0, -4.8], [x + 2.4, 2, -3.6], metal(STEEL)),
      k.c(n + "_cuff", [x - 3.1, 4.4, -3.1], [x + 3.1, 6.2, 3.1], pelt("#6a6474", { a: .2, len: 3 })), k.c(n + "_band", [x - 2.95, 2.2, -3.95], [x + 2.95, 2.9, 2.95], gold)])]); };
  const axe = s => { const x = 9.3 * s, n = s > 0 ? "axe_l" : "axe_r"; return k.G(n, [x, 9.2, -.2], [
    k.c(n + "_haft", [x - .6, 3, -.6], [x + .6, 16.4, .6], wood("#4a3626")), k.c(n + "_wrap", [x - .75, 10, -.75], [x + .75, 13, .75], strap),
    k.c(n + "_head", [x - .55, 3, -6.6], [x + .55, 8.4, -.4], metal(STEEL_L)), k.c(n + "_edge", [x - .35, 1.6, -8.4], [x + .35, 9.8, -6.4], metal("#dfe4ee")),
    k.c(n + "_hornT", [x - .35, 8.6, -8.4], [x + .35, 11.4, -7.2], metal("#dfe4ee"), [26, 0, 0], [x, 9.4, -7.6]), k.c(n + "_hornB", [x - .35, -.6, -8.4], [x + .35, 2.2, -7.2], metal("#dfe4ee"), [-26, 0, 0], [x, 1.6, -7.6]),
    k.c(n + "_spike", [x - .45, 4.8, .5], [x + .45, 6.4, 3.4], metal(STEEL), [0, 0, 0]), k.c(n + "_cap", [x - .85, 16, -.85], [x + .85, 17.4, .85], gold),
    k.G(n + "_rune_glow", [x, 5.6, -4], [k.c(n + "_rune", [x - .6, 4.4, -5.4], [x + .6, 6.8, -2.6], soul), k.c(n + "_rune2", [x - .6, 5.2, -4.4], [x + .6, 6, -3.6], flat(SOUL_C))])]); };
  const arm = s => k.G(s > 0 ? "arm_l" : "arm_r", [8.8 * s, 26.4, 0], [
    S(k, s, "sh", [5.4, 22.6, -3.4], [12.2, 28.6, 3.4], skin, [0, 0, -8]), S(k, s, "shfur", [5.6, 26.6, -3.8], [11.8, 29.8, 3.8], fur, [0, 0, -14]),
    S(k, s, "up", [7, 17.4, -2.2], [11.4, 23.4, 2.2], skin), S(k, s, "brace", [6.8, 12.4, -2.5], [11.8, 17.6, 2.5], metal(STEEL, GOLD)),
    [0, 1].map(q => S(k, s, "bband" + q, [6.6, 12.8 + q * 3.6, -2.7], [12, 13.6 + q * 3.6, 2.7], gold)),
    S(k, s, "fist", [6.9, 8.8, -2.4], [11.7, 12.8, 2.4], skin), S(k, s, "knuck", [7.1, 9, -2.85], [11.5, 10.6, -2.3], metal(STEEL_D)),
    axe(s)]);
  const head = k.G("head", [0, 27, -3], [
    k.c("skull", [-4.4, 26, -7.4], [4.4, 33.4, .6], skin), k.c("hood", [-4.7, 29.4, -6.8], [4.7, 34.2, 1], mourn({ hem: null, rag: false, c: MOURN_D })),
    crownMask(k, { cy: 30.2, cz: -8.6, s: 1.15, glowName: "mask_glow" }),
    k.c("beard", [-4.2, 18.6, -9.3], [4.2, 26.6, -6.6], beardP), k.c("beard2", [-3.2, 14.6, -9], [3.2, 19, -7], beardP, [-6, 0, 0]),
    k.c("beard3", [-1.8, 11.4, -8.4], [1.8, 15, -6.9], beardP, [-10, 0, 0]), k.c("bring", [-2, 15.6, -9.3], [2, 16.6, -6.8], gold, [-6, 0, 0]),
    k.s("whisk", [3.4, 19.6, -8.6], [5.4, 26.4, -5.4], beardP, [0, 0, -8]), k.s("braid", [2.6, 13.6, -8.6], [3.6, 19.6, -7.4], pelt("#b2bac4", { a: .2, len: 2 }), [0, 0, 8]),
    k.s("bring2", [2.5, 14.2, -8.75], [3.7, 14.9, -7.25], gold, [0, 0, 8])]);
  const body = k.G("body", [0, 10.5, 0], [
    k.c("belly", [-7, 9.4, -7], [7, 22, 5.6], skin), k.c("chest", [-7.8, 20, -6], [7.8, 28.6, 5], skin), k.c("hump", [-6, 26, -2], [6, 31, 5.2], skin),
    k.c("mantle", [-8.6, 26.2, -6], [8.6, 29.8, 5.8], fur), k.c("plate", [-4.6, 12, -7.8], [4.6, 19.4, -6.9], metal(STEEL, GOLD)),
    k.c("plate_tear", [-.8, 13.2, -8], [.8, 17.6, -7.75], soul),
    k.c("strap1", [-1.2, 11, -7.5], [1.2, 27, -7], strap, [0, 0, 32], [0, 19, -7.2]), k.c("strap2", [-1.2, 11, -7.5], [1.2, 27, -7], strap, [0, 0, -32], [0, 19, -7.2]),
    k.c("sash", [-7.4, 9, -7.4], [7.4, 12.4, 6], sash), k.c("buckle", [-1.6, 9.3, -7.95], [1.6, 12.1, -7.3], gold),
    k.G("sash_b", [4.6, 9.6, -7.4], [k.c("sash_end", [3.6, 3.6, -7.7], [5.6, 9.8, -7.2], sash)]),
    k.G("rag_b", [0, 9.6, 5.6], [k.c("rag", [-5.6, 4.6, 5.4], [5.6, 9.8, 6], mourn({ hem: GOLD }))]),
    head, arm(1), arm(-1)]);
  return [k.G("root", [0, 0, 0], [kleg(1), kleg(-1), body])];
};

// ================================================================ 영혼 촉수 (tentacle): a pillar of grief - a ribbed lilac tentacle armoured with
// scales on the back, bone suckers and thorns, green veins and gold funeral bands trailing ribbons, rising from a grave mound of bones,
// cloth, a cracked headstone and green-flamed candles; its tip curls round a soul orb.
MODELS.hive_tentacle = (k) => {
  const meat = flesh("#7a6a92", "#4a3e5e", "#a493bc"), back = scale("#4e4266", { a: .22 }), bn = bone();
  const segm = (n, y0, y1, r) => k.G("s" + n, [0, y0, 0], [
    k.c(`s${n}_core`, [-r, y0, -r], [r, y1 + .6, r], meat), k.c(`s${n}_back`, [-r * .8, y0 + .6, r - .2], [r * .8, y1, r + .7], back),
    k.c(`s${n}_front`, [-r * .55, y0 + .4, -r - .5], [r * .55, y1, -r + .1], (x, y, z, f, i, j, w, h) => f === "north" && i % 3 !== 2 && j % 4 !== 3 ? (j % 4 === 0 ? BONE_D : BONE) : meat(x, y, z, f, i, j, w, h)),
    k.c(`s${n}_band`, [-r - .4, y0 + 1, -r - .6], [r + .4, y0 + 2.1, r + .4], hard(GOLD, { rivet: GOLD_D })),
    n % 2 ? k.G(`s${n}_rib_b`, [r, y0 + 1.5, 0], [k.c(`s${n}_ribbon`, [r + .2, y0 - 3.4, -.7], [r + .6, y0 + 1.6, .7], mourn({ hem: GOLD, c: MOURN_L }), [0, 0, 8], [r, y0 + 1.5, 0])]) : null,
    k.s(`s${n}_thorn`, [r - .3, y0 + 5, -.5], [r + 1.9, y0 + 6, .5], bn, [0, 0, 24 - n * 3]),
    k.G(`veins${n}_glow`, [0, y0, 0], [k.c(`s${n}_v1`, [r - .15, y0 + 2.4, -.8], [r + .25, y1, -.3], soulD), k.c(`s${n}_v2`, [-r - .25, y0 + 3, .2], [-r + .15, y1 - .4, .7], soulD),
      k.c(`s${n}_v3`, [-.4, y0 + 2.4, -r - .65], [.4, y0 + 3, -r - .45], soul)])]);
  const R = [6.4, 5.4, 4.5, 3.7, 2.9];
  const tip = k.G("tip", [0, 60, 0], [
    k.c("tip1", [-2.2, 60, -2.1], [2.2, 63.6, 2.2], meat, [-14, 0, 0], [0, 60, 0]), k.c("tip2", [-1.6, 63, -4.8], [1.6, 66.2, -1.6], meat, [-40, 0, 0], [0, 63.4, -2]),
    k.c("tip3", [-1.1, 61.6, -8.2], [1.1, 64.4, -6], meat, [-70, 0, 0], [0, 63.4, -6.4]), k.c("tip_hook", [-.5, 60, -8.6], [.5, 61.8, -7.6], claw),
    k.G("orb_glow", [0, 63.4, -2.6], [k.c("orb", [-2, 59.8, -6], [2, 63.8, -2], soul), k.c("orb_c", [-1, 60.8, -6.4], [1, 62.8, -5.9], flat("#ffffff")),
      [[2.6, 64.4, -3], [-2.8, 61, -4.6], [1.6, 59, -6.6]].map(([x, y, z], q) => k.c("mote" + q, [x - .35, y - .35, z - .35], [x + .35, y + .35, z + .35], flat(SOUL_C)))])]);
  let child = tip;
  for (let n = 4; n >= 0; n--) { const g = segm(n, 5 + n * 11, 16 + n * 11, R[n]); g.children.push(child); child = g; }
  const stone = (x, y, z, f, i, j, w, h) => f === "north" && i > 1 && i < w - 2 && Math.abs(j - h * .45) < .6 ? "#3a3a44" : hard("#7c7c88", { a: .2, grain: .25 })(x, y, z, f, i, j, w, h);
  const base = k.G("base", [0, 0, 0], [
    k.c("mound", [-8.4, -2, -8.4], [8.4, 2.6, 8.4], mourn({ hem: GOLD, c: MOURN, rag: false })), k.c("mound2", [-6.8, 2, -6.8], [6.8, 5.4, 6.8], flesh("#5e5070", "#3a3048")),
    [0, 1, 2, 3, 4].map(q => { const a = (q * 72 + 20) * Math.PI / 180, x = Math.sin(a) * 7.2, z = Math.cos(a) * 7.2; return k.c("rib" + q, [x - .6, 0, z - .6], [x + .6, 7, z + .6], bn, [x * 3, 0, -x * 3]); }),
    k.c("skull", [4.6, 2, -7.6], [7.6, 4.8, -4.8], bn), k.c("sk_eye", [5.1, 3.2, -7.7], [7.1, 3.9, -7.55], flat(K)),
    k.c("stone", [-7.8, 1.6, 3.6], [-3.4, 9.4, 4.8], stone, [-12, 0, 8]), k.c("stone_top", [-7.2, 9, 3.7], [-4, 9.8, 4.7], hard("#8a8a96"), [-12, 0, 8], [-5.6, 5.5, 4.2]),
    [[-6.8, -5.4], [6.4, 4.4]].map(([x, z], q) => k.c("candle" + q, [x - .5, 2.4, z - .5], [x + .5, 5.2, z + .5], bone(PORC))),
    k.G("base_glow", [0, 6, 0], [[[-6.8, -5.4], [6.4, 4.4]].map(([x, z], q) => k.c("cflame" + q, [x - .35, 5.2, z - .35], [x + .35, 6.6, z + .35], soul))])]);
  return [k.G("root", [0, 0, 0], [base, child])];
};

// ================================================================ 비탄의 거인 (ogre): HALF size (the plugin doubles it). A huge hunched pallbearer -
// ash skin, small sunken glowing eyes under a heavy brow, tusks, a cluster of glowing tear sacs bulging from its forehead (the face beam),
// a black coffin chained to its back with green-flamed candles on top, bone plates on long arms and three-clawed hands, cloven hooves.
MODELS.hive_ogre = (k) => {
  const skin = flesh("#9a93a6", "#5f586c", "#bfb8c8"), dk = flesh("#6f687c", "#45404f", "#9a93a6"), bn = bone(), hoof = hard("#2a2430", { a: .2 });
  const coffin = withMark((x, y) => (Math.abs(x) < .35 && y > 19 && y < 34) || (Math.abs(y - 29.5) < .35 && Math.abs(x) < 2.6) ? GOLD : null, hard("#2a2230", { a: .2, grain: .14 }));
  const oleg = s => { const x = 3.8 * s, n = s > 0 ? "leg_l" : "leg_r"; return k.G(n, [x, 12.5, 0], [
    k.c(n + "_thigh", [x - 2.9, 6.6, -2.9], [x + 2.9, 13.6, 2.9], skin, [16, 0, 0], [x, 12.5, 0]),
    k.G(n + "_low", [x, 7, -1.2], [k.c(n + "_shin", [x - 2.1, 1.4, -.6], [x + 2.1, 8, 3], skin, [-18, 0, 0], [x, 7, 1]), k.c(n + "_wrap", [x - 2.3, 1.6, -1.3], [x + 2.3, 3.2, 2.4], mourn({ hem: null, rag: false })),
      [-1, 1].map(q => k.c(n + "_hoof" + q, [x + q * 1.2 - 1.1, -1, -2.6], [x + q * 1.2 + 1.1, 1.8, 2.4], hoof))])]); };
  const arm = s => k.G(s > 0 ? "arm_l" : "arm_r", [9.2 * s, 26.5, 0], [
    S(k, s, "sh", [5.6, 22.8, -3.7], [12.8, 29.8, 3.7], skin, [0, 0, -10]), S(k, s, "pad", [6.2, 28.4, -3.1], [12.4, 31.2, 3.1], bn, [0, 0, -16]),
    S(k, s, "padspike", [9.2, 30.4, -.5], [10.2, 33.4, .5], bn, [0, 0, -24]),
    S(k, s, "up", [8, 15.6, -2.4], [12.2, 24, 2], skin, [6, 0, -4]), S(k, s, "elb", [8.2, 14.4, -1.6], [12.4, 16.8, 2.2], dk),
    S(k, s, "fo", [8.1, 6.4, -3.1], [12.8, 15.4, 1.7], skin, [10, 0, 0], [10.4, 15.4, 0]), S(k, s, "plate", [7.9, 7.4, -3.9], [13, 14.6, -2.9], bn, [10, 0, 0], [10.4, 15.4, 0]),
    S(k, s, "hand", [7.6, 2.4, -4.8], [13.2, 6.6, .6], dk), S(k, s, "thumb", [6.8, 3, -4.6], [8, 5.6, -2.4], skin, [0, 20, 0]),
    [-1, 0, 1].map(q => [S(k, s, "fin" + q, [10.4 + q * 1.8 - .7, .4, -6.2], [10.4 + q * 1.8 + .7, 3.4, -4.4], skin, [14, 0, 0]), S(k, s, "claw" + q, [10.4 + q * 1.8 - .5, -1.4, -7.2], [10.4 + q * 1.8 + .5, 1.4, -6], claw, [30, 0, 0])])]);
  const sac = (x, y, z, r, n) => [k.c("sac" + n, [x - r, y - r, z - r], [x + r, y + r, z + r], soulD), k.c("sacs" + n, [x - r * .5, y, z - r - .15], [x, y + r * .55, z - r], flat(SOUL_C))];
  const head = k.G("head", [0, 25, -3.5], [
    k.c("skull", [-4.4, 22.4, -12], [4.4, 29.4, -5.6], skin), k.c("nape", [-3.6, 23, -6], [3.6, 28.6, -2.6], skin),
    k.c("brow", [-4.8, 26.6, -12.6], [4.8, 28.2, -10.6], dk, [-8, 0, 0]), k.s("cheek", [2.6, 22.6, -12.3], [4.6, 25.2, -9.4], dk, [0, 0, 10]),
    k.c("nose", [-1, 24.6, -12.6], [1, 26.4, -11.8], dk), k.c("nostrils", [-.8, 24.7, -12.65], [.8, 25.2, -12.55], flat(K)),
    k.c("jaw", [-4, 20.2, -12.6], [4, 22.8, -6.4], dk, [-8, 0, 0], [0, 22.8, -6.4]),
    [-3, -1.5, 0, 1.5, 3].map((x, q) => k.c("tooth" + q, [x - .45, 22.4, -12.9], [x + .45, 23.8, -12.4], bn)),
    k.s("tusk", [2.6, 21.8, -12.9], [3.6, 25.4, -11.9], bn, [-12, 0, -16], [3.1, 22, -12.4]),
    k.G("hood_b", [0, 28.6, -4], [k.c("hood", [-4.8, 22.6, -6.4], [4.8, 30, -2.4], mourn({ hem: GOLD, c: MOURN }), [10, 0, 0], [0, 28.6, -4])]),
    k.G("eyes_glow", [0, 25.8, -12.3], [glowEyes(k, 3.2, 25.9, -12.15, { w: 1.4, h: 1 })]),
    k.G("sacs_glow", [0, 28.2, -7.6], [[[-2, 29.6, -10.6, 1.6], [2.2, 30, -10.2, 1.4], [0, 31, -8.8, 1.3], [-3.6, 28.6, -9, 1], [3.6, 28.8, -8.6, 1.1], [-.6, 28.8, -12, .9]].map((p, n) => sac(...p, n))])]);
  const body = k.G("body", [0, 12.5, 0], [
    k.c("hips", [-5.4, 11, -3.8], [5.4, 16, 3.8], skin), k.c("belly", [-6, 14.6, -5.4], [6, 22, 3.6], ribs("#9a93a6", "#5f586c")),
    k.c("chest", [-7.4, 19.6, -6], [7.4, 27.4, 3.4], skin), k.c("pec", [-6.4, 21.6, -6.6], [6.4, 26.6, -5.6], skin),
    k.c("hump", [-6.4, 25, -2.4], [6.4, 30.4, 4.4], skin), k.s("trap", [2.6, 27.6, -3.4], [7, 30.6, 2.6], skin, [0, 0, -18]),
    k.c("coffin", [-4.6, 17, 4.4], [4.6, 35, 8.4], coffin, [12, 0, 0], [0, 24, 4]), k.c("coffin_w", [-5.4, 26, 4.8], [5.4, 32, 8], hard("#2a2230", { a: .2 }), [12, 0, 0], [0, 24, 4]),
    k.c("coffin_lid", [-3.8, 33.6, 4.8], [3.8, 36, 8], hard(GOLD_D, { rivet: GOLD }), [12, 0, 0], [0, 24, 4]),
    k.s("chainF", [3, 19.4, -6.75], [4, 30.6, -6.1], chainP), k.s("chainT", [3, 30.2, -6.3], [4, 31, 5.4], chainP), k.c("chainX", [-5.6, 24.6, 8.6], [5.6, 25.4, 9.2], chainP, [12, 0, 0], [0, 24, 4]),
    [-2.4, 2.4].map((x, q) => k.c("candle" + q, [x - .5, 35.4, 5.4], [x + .5, 38 - q * .6, 6.4], bone(PORC), [12, 0, 0], [0, 24, 4])),
    k.G("candles_glow", [0, 38, 5], [[-2.4, 2.4].map((x, q) => k.c("cflame" + q, [x - .35, 38 - q * .6, 5.55], [x + .35, 39.4 - q * .6, 6.25], soul, [12, 0, 0], [0, 24, 4]))]),
    k.G("loin_b", [0, 13.4, -4.2], [k.c("loin", [-4.6, 6.4, -4.4], [4.6, 13.4, -3.8], mourn({ hem: GOLD }))]), k.c("belt", [-5.8, 12.6, -4.2], [5.8, 14, 4.2], hard("#4a3426", { grain: .2 })),
    head, arm(1), arm(-1)]);
  return [k.G("root", [0, 0, 0], [oleg(1), oleg(-1), body])];
};
for (const n of ["hive_ogre", "hive_keeper", "hive_tentacle", "hive_knight"]) MODELS[n].opts = { T: 512 };

// ================================================================ 비탄의 군주 (the lord): a towering mourning king - a deep hood under a broken crown,
// the weeping porcelain mask, a grey beard falling in tiers with gold rings, a fur collar and gold-clasped mantle with a soul medallion,
// stepped gold-rimmed pauldrons with empty drooping sleeves, a long tiered robe with an embroidered front panel, and two huge detached
// hands (jointed fingers, rings, long nails) with glowing green sigil palms - the weak points.
// Item models: every cube axis-aligned or ONE turn of 22.5 / 45 deg about one axis.
MODELS.boss_lord = (k) => {
  const skin = flesh(ASH, ASH_D, ASH_L), fur = pelt((x, y) => y > 28.6 ? "#d6d2dc" : "#a8a2b2", { a: .2, len: 4 }), robe = mourn({ hem: GOLD });
  const panel = withMark(tearMark(0, 6, 12.6, 1.6, SOUL, SOUL_D), (x, y, z, f, i, j, w, h) => f === "north" && (i < 2 || i >= w - 2) ? GOLD : mourn({ hem: GOLD, rag: false, c: "#3a2c4a" })(x, y, z, f, i, j, w, h));
  const body = [
    k.c("robe1", [-10, 0, -7], [10, 8, 7], robe), k.c("robe2", [-9, 7, -6.4], [9, 15, 6.2], petal(MOURN_L, MOURN, GOLD)), k.c("panel", [-3.4, 0, -7.8], [3.4, 15, -6.8], panel),
    [-1, 1].map(s => [k.c("boot" + s, [s * 5 - 2.4, 0, -9.4], [s * 5 + 2.4, 2.2, -6], metal(STEEL_D)), k.c("toe" + s, [s * 5 - 1.6, 0, -10.2], [s * 5 + 1.6, 1.4, -9.2], gold)]),
    k.c("belt", [-9.4, 14, -6.8], [9.4, 16.2, 6.6], hard(GOLD, { rivet: GOLD_D })), k.c("buckle", [-2.2, 13.4, -7.4], [2.2, 16.8, -6.6], glow(GOLD, SOUL)),
    [-1, 1].map(s => k.c("chainD" + s, [s * 6.4 - .3, 8.6, -7.2], [s * 6.4 + .3, 14, -6.9], chainP)),
    k.c("torso", [-8.6, 15.6, -7], [8.6, 28, 6], mourn({ hem: null, rag: false })), k.c("chest", [-7.6, 17.6, -8.4], [7.6, 27.6, -6.8], hard(MOURN_L, { a: .14 })),
    [-1, 1].map(s => k.c("clasp" + s, [s * 5.4 - 1, 24.6, -8.9], [s * 5.4 + 1, 26.6, -8.2], gold)), k.c("clasp_chain", [-4.4, 25.3, -8.8], [4.4, 25.9, -8.5], chainP),
    k.c("medal", [-1.8, 18.6, -8.9], [1.8, 22.2, -8.3], hard(GOLD, { rivet: GOLD_D })), k.c("medal_gem", [-1, 19.4, -9.15], [1, 21.4, -8.85], soul),
    k.c("collar", [-9.4, 26.2, -7.6], [9.4, 30, 6.4], fur), k.c("back", [-9, 26, -2], [9, 31.6, 6.6], robe),
    k.c("cape", [-10.6, 1, 6], [10.6, 30, 8], mourn({ hem: GOLD, c: MOURN_D })), k.c("cape_lace", [-10.8, 1, 7.6], [10.8, 4, 8.3], lace()),
    [-1, 1].map(s => [
      k.c("paul" + s, [s > 0 ? 7 : -15, 27, -2.6], [s > 0 ? 15 : -7, 33, 6], metal(STEEL_D)), k.c("paul2" + s, [s > 0 ? 8 : -16, 25, -2.2], [s > 0 ? 16 : -8, 28, 5.6], metal(STEEL)),
      k.c("paul_top" + s, [s > 0 ? 8 : -14, 32.6, -1.6], [s > 0 ? 14 : -8, 34.4, 5], metal(STEEL_L)), k.c("paul_rim" + s, [s > 0 ? 6.6 : -15.4, 26.4, -3], [s > 0 ? 15.4 : -6.6, 27.6, 6.4], gold),
      k.c("paul_rim2" + s, [s > 0 ? 7.6 : -16.4, 24.4, -2.6], [s > 0 ? 16.4 : -7.6, 25.4, 6], gold),
      k.c("paul_spike" + s, [s * 12 - .8, 33.8, 1], [s * 12 + .8, 38.6, 2.6], gold, [0, 0, -22.5 * s], [s * 12, 34, 1.8]),
      k.c("paul_spike2" + s, [s * 9.4 - .6, 33.8, 2.6], [s * 9.4 + .6, 36.8, 3.8], gold, [0, 0, -22.5 * s], [s * 9.4, 34, 3.2]),
      k.c("sleeve" + s, [s > 0 ? 9 : -15, 10, -1.4], [s > 0 ? 15 : -9, 25, 5.4], mourn({ hem: GOLD, c: MOURN_L })), k.c("sleeve_lace" + s, [s > 0 ? 8.8 : -15.2, 9, -1.6], [s > 0 ? 15.2 : -8.8, 11, 5.6], lace())]),
    k.c("hood", [-6.6, 26.6, -8.4], [6.6, 38.6, 2], mourn({ hem: null, rag: false, c: MOURN_D })), k.c("hood_top", [-4.4, 37.8, -5.6], [4.4, 41.6, 1], mourn({ hem: null, rag: false, c: MOURN_D })),
    k.c("hood_tip", [-2.6, 41, -3.4], [2.6, 44, 1], mourn({ hem: null, rag: false, c: MOURN_D }), [22.5, 0, 0], [0, 41, -1]),
    k.c("hood_rim", [-6.9, 26.4, -8.9], [6.9, 27.4, -7.9], gold), k.c("hood_shade", [-4.4, 26.4, -9], [4.4, 34.6, -8.4], flat("#0c0910")),
    crownMask(k, { cy: 30.6, cz: -11.2, s: 1.3, glowName: "mask_glow" }),
    k.c("beard", [-3.4, 20, -10.6], [3.4, 26.2, -8.6], beardP), k.c("beard2", [-2.6, 15.6, -10.2], [2.6, 20.4, -8.4], beardP), k.c("beard3", [-1.6, 12.2, -9.6], [1.6, 16, -8.2], beardP),
    k.c("bring", [-3, 19.4, -10.6], [3, 20.4, -8.3], gold), k.c("bring2", [-1.8, 15.2, -10.3], [1.8, 16.1, -8.1], gold),
    [-1, 1].map(s => k.c("whisk" + s, [s > 0 ? 3.4 : -5, 20.4, -10], [s > 0 ? 5 : -3.4, 26.4, -8.2], beardP))];
  const hand = s => {
    const x = s * 14.6, y = 20.75, z = -4.5, H = (n, a, b, p, r, pv) => k.c(`hand_${s}_${n}`, [x + a[0], y + a[1], z + a[2]], [x + b[0], y + b[1], z + b[2]], p, r, pv && [x + pv[0], y + pv[1], z + pv[2]]);
    const palm = (px, py, pz, f, i, j, w, h) => {
      if (f === "north") { const u = (i + .5) / w - .5, v = (j + .5) / h - .5, r = Math.hypot(u, v), a = Math.atan2(v, u); if (Math.abs(r - .32) < .05 || (r < .3 && r > .14 && Math.abs(Math.sin(a * 3)) < .18) || r < .08) return r < .1 ? SOUL_C : SOUL; }
      return skin(px, py, pz, f, i, j, w, h);
    };
    const F = [[-3, 4.2, 3.4], [-1, 5.2, 4], [1, 5.2, 4], [3, 4.2, 3]];
    return [H("palm", [-4, -4.5, -1.6], [4, 4.5, 2], palm), H("back", [-3.6, -3.6, 1.9], [3.6, 3.8, 2.6], flesh(ASH_D, ASH_DD, ASH)),
      H("wrist", [-3, -9, -1], [3, -4.3, 2.4], skin), H("cuff", [-3.6, -10.4, -1.6], [3.6, -7.6, 3], mourn({ hem: GOLD, c: MOURN_L, rag: false })), H("cuff_lace", [-3.8, -7.9, -1.8], [3.8, -7, 3.2], lace()),
      H("cuff_band", [-3.7, -10, -1.7], [3.7, -9.3, 3.1], gold),
      F.map(([fx, l1, l2], q) => [H("knuck" + q, [fx - 1, 3.6, -.2], [fx + 1, 5, 2.2], skin), H("finger" + q, [fx - .9, 4.4, -1.2], [fx + .9, 4.4 + l1, 1.4], skin),
        H("tip" + q, [fx - .8, 4.2 + l1, -1.1], [fx + .8, 4.2 + l1 + l2, 1.2], skin, [-22.5, 0, 0], [fx, 4.2 + l1, 1.2]),
        H("nail" + q, [fx - .65, 4.2 + l1 + l2 - .3, -2.6], [fx + .65, 4.2 + l1 + l2 + 1.8, -.4], claw, [-22.5, 0, 0], [fx, 4.2 + l1, 1.2]),
        q === 1 || q === 2 ? H("ring" + q, [fx - 1.1, 6, -1.4], [fx + 1.1, 7, 1.6], q === 1 ? glow(GOLD, SOUL) : gold) : null]),
      H("thumb", [s > 0 ? -6.6 : 4, -2.4, -1], [s > 0 ? -4 : 6.6, 1.4, 1.6], skin, [0, 0, s > 0 ? -22.5 : 22.5], [s > 0 ? -4 : 4, -2, 0]),
      H("thumbtip", [s > 0 ? -7.8 : 5.6, 1, -.9], [s > 0 ? -5.6 : 7.8, 3.2, 1.4], skin, [0, 0, s > 0 ? -45 : 45], [s > 0 ? -5.6 : 5.6, 1, 0])];
  };
  return [k.G("root", [0, 0, 0], [k.G("body", [0, 16, 0], body), k.G("hand_l", [-14.6, 20.75, -4.5], hand(-1)), k.G("hand_r", [14.6, 20.75, -4.5], hand(1))])];
};
MODELS.boss_lord.opts = { T: 512 };

// ---------------------------------------------------------------- write + borrow the live hive animations by bone name, and give the new
// *_low knees / *_b cloth bones keys derived from their parents (same rule as make-pets.mjs)
const LIVE = path.resolve(here, "../pipi-facilities/assets/pipifacilities/pets");
const r3 = v => Math.round(v * 1000) / 1000, TAU = Math.PI * 2;
function joints(m) {
  const par = {}, nm = {};
  const walk = (o, p) => { for (const c of o) if (c.uuid) { par[c.uuid] = p; nm[c.uuid] = c.name; walk(c.children || [], c.uuid); } };
  walk(m.outliner, null);
  for (const a of m.animations) {
    const N = Math.max(8, Math.min(40, Math.round(a.length * 14))), loop = a.loop === "loop";
    const track = id => {
      const ks = a.animators[id]?.keyframes.filter(q => q.channel === "rotation"); if (!ks?.length) return null;
      ks.sort((p, q) => p.time - q.time);
      return t => {
        t = loop ? ((t % a.length) + a.length) % a.length : Math.max(0, Math.min(a.length, t));
        let i = 0; while (i < ks.length - 2 && ks[i + 1].time < t) i++;
        const A = ks[i], B = ks[i + 1] ?? A, f = B.time > A.time ? Math.max(0, Math.min(1, (t - A.time) / (B.time - A.time))) : 0, p = A.data_points[0], q = B.data_points[0];
        return [+p.x + (q.x - p.x) * f, +p.y + (q.y - p.y) * f, +p.z + (q.z - p.z) * f];
      };
    };
    const put = (id, fn) => {
      if (a.animators[id]) return;
      const keys = [];
      for (let i = 0; i <= N; i++) { const t = i / N * a.length, v = fn(t, i / N); keys.push({ channel: "rotation", data_points: [{ x: r3(v[0]), y: r3(v[1]), z: r3(v[2]) }], uuid: crypto.randomUUID(), time: r3(t), color: -1, interpolation: "catmullrom" }); }
      a.animators[id] = { name: nm[id], type: "bone", keyframes: keys };
    };
    for (const [id, name] of Object.entries(nm)) {
      const T = track(par[id]), dt = a.length / 40;
      if (/_low$/.test(name)) {
        if (T) put(id, t => { const v = (T(t + dt)[0] - T(t - dt)[0]) / (2 * dt) * Math.min(1, a.length); return [Math.max(0, Math.min(52, -v * .34)), 0, 0]; });
      } else if (/_[bcd]$/.test(name)) {
        const q = "bcd".indexOf(name.at(-1)) + 1, lag = Math.min(.16, a.length * .12), s = a.name === "idle" ? 1 : .6;
        put(id, (t, p) => { const v = T ? T(t - lag) : [0, 0, 0]; return [Math.max(-8, v[0] * .55) + s * 3 * Math.sin(TAU * (2 * p - .12 * q)), v[1] * .65 + s * 5 * Math.sin(TAU * (p - .14 * q)), v[2] * .5]; });
      }
    }
  }
}
const only = process.argv.slice(2);
for (const [n, fn] of Object.entries(MODELS)) {
  if (only.length && !only.includes(n)) continue;
  const k = new Kit(n, fn.opts), file = path.join(OUT, n + ".bbmodel"), c = k.write(fn(k), file);
  const live = path.join(LIVE, n + ".bbmodel");
  if (fs.existsSync(live)) {
    const m = JSON.parse(fs.readFileSync(file)), old = JSON.parse(fs.readFileSync(live)), ids = {};
    const walk = o => { for (const g of o) if (g.uuid) { ids[g.name] = g.uuid; walk(g.children || []); } }; walk(m.outliner);
    const missing = new Set();
    m.animations = (old.animations || []).map(a => { const an = {}; for (const v of Object.values(a.animators || {})) { if (ids[v.name]) an[ids[v.name]] = v; else missing.add(v.name); } return { ...a, uuid: crypto.randomUUID(), animators: an }; });
    if (missing.size) throw new Error(n + ": bones missing for animations: " + [...missing].join(", "));
    joints(m); save(file, JSON.stringify(m));
  }
  console.log(n.padEnd(13), c, "cubes, texture", k.T, Math.round(k.top / k.T * 100) + "%");
}
