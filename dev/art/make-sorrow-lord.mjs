// 비탄의 군주, chunky boss version (2026-12-21): an ape-shouldered mourning king bent under the broken sun he carries on his back.
// Dusk-blue skin, white beard and drooping brows, weeping soul-green eyes, a funeral hood, one iron shoulder with a weeping mask and one
// cloth shoulder, a cracked funeral bell on his belt, and two enormous bandaged fists with soul sigils (weak points; own bones hand_l / hand_r).
//   OUT=<dir> node dev/art/make-sorrow-lord.mjs   -> preview/sorrow-lord/boss_lord.bbmodel + pictures
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Blocks, mat, cloth, wrap, pic, tone, RAMP, h2, render } from "./lib-blocks.mjs";
import { sheet } from "./lib-hires.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), DST = path.join(here, "preview/sorrow-lord"); fs.mkdirSync(DST, { recursive: true });

const skin = mat("skin"), skinL = mat("skin", { t: .12 }), skinD = mat("skinD"), gold = mat("gold"), goldD = mat("gold", { t: -.14 }), iron = mat("iron"), ironD = mat("iron", { t: -.18 }), hair = mat("hair", { t: .14, fn: (x, y, z, f, i) => (i % 3 === 0 ? -.16 : 0) }), leather = mat("leather"), nail = mat("char", { t: .1 }), bone = mat("bone"), band = wrap(), soul = mat("soul", { k: .4, t: .1 }), black = () => [13, 11, 20];
const trim = (r, g = "gold") => (x, y, z, f, i, j, w, h) => f !== "up" && f !== "down" && (j < 2 || j >= h - 2) ? tone(RAMP[g], .62 - (j & 1) * .2, i, j) : mat(r)(x, y, z, f, i, j, w, h);
const cut = (n) => (x, y, z, f, i, j, w, h) => h2(i >> 1, n) * 5 > j + 2 ? null : 0;

export function lord() {
  const k = new Blocks("boss_lord", { T: 768, D: 2 });
  // ---------------------------------------------------------------- legs: short, thick, wrapped
  for (const s of [-1, 1]) k.bone(s > 0 ? "leg_r" : "leg_l", [5 * s, 20, 1], [s > 0 ? 7 : -7, -10 * s, 4 * s], () => {
    k.side(s, "thigh", [1.4, 10, -3.2], [8.6, 21, 4.2], skin, [4, 0, 2]); k.side(s, "knee", [2.3, 8.6, -4.4], [7.9, 12.6, -1.4], skinL, [-6, 0, 0]);
    k.bone(s > 0 ? "shin_r" : "shin_l", [5 * s, 10.6, .4], [0, 0, 0], () => { k.side(s, "shin", [2.1, 1.4, -2.9], [8.1, 11, 3.2], band); k.side(s, "calf", [2.7, 4.4, 2.2], [7.6, 10.4, 4.6], band); k.side(s, "greave", [2.7, 3.4, -4.1], [7.5, 9, -2.5], trim("iron"), [-3, 0, 0]); k.side(s, "anklet", [1.5, 2.3, -3.4], [8.8, 4, 4.1], goldD);
    k.side(s, "foot", [1.8, 0, -5], [8.5, 2.8, 3.8], skin); [0, 1, 2].forEach(q => { k.side(s, "toe" + q, [1.8 + q * 2.25, 0, -7.2], [3.85 + q * 2.25, 2.2 - q * .15, -4.4], skinL); k.side(s, "nail" + q, [2.3 + q * 2.25, .5, -7.8], [3.4 + q * 2.25, 1.6, -7], nail); }); });
  });
  k.dy = 6;
  k.bone("body", [0, 13, 1], [0, 0, 0], () => {
    // ---- hips, torn skirt, crimson sash
    k.c("pelvis", [-7.6, 11.4, -3.6], [7.6, 17, 5], skinD); k.c("belt", [-8.4, 14.6, -4.8], [8.4, 17.4, 5.8], mat("leather", { fn: (x, y, z, f, i, j) => j === 0 ? .15 : 0 })); k.c("beltrim", [-8.6, 16.9, -5], [8.6, 17.7, 6], goldD);
    k.c("buckle", [-2.6, 13.6, -6.1], [2.6, 18.2, -4.6], pic(["GGGGGGGG", "GDDDDDDG", "GDDSSDDG", "GDSSSSDG", "GDSSSSDG", "GDDSSDDG", "GDDDDDDG", "GGGGGGGG"], { G: gold, D: ironD, S: ironD }, gold)); k.bone("buckle_glow", [0, 15.8, -6], [0, 0, 0], () => k.c("bgem", [-1, 14.8, -6.7], [1, 16.8, -6], soul, [0, 0, 45]));
    k.s("skirtf", [2.4, 4, -5.6], [8.9, 15.4, -4.2], cloth("char", { rag: 4, s: 2 }), [7, 0, 3], [5, 15, -5]); k.s("skirts", [8, 4.4, -4.6], [9.4, 15.6, 5.6], cloth("char", { rag: 4.5, s: 5 }), [0, 0, 7], [8.6, 15, 0]); k.c("skirtb", [-9, 3.2, 5], [9, 15.6, 6.4], cloth("char", { rag: 5, s: 8 }), [-7, 0, 0], [0, 15, 5.6]);
    k.c("sash", [-2.7, 2.6, -6.4], [2.7, 14.4, -5.4], cloth("crim", { rag: 2.5, s: 4, f: 2 }), [4, 0, 0], [0, 14, -6]); k.c("sash2", [1.4, 5.6, -6.9], [4.6, 14.2, -6], cloth("crim", { rag: 3, s: 9, t: -.1 }), [4, 0, 9], [2.6, 14, -6]);
    // funeral bell on a chain at the hip
    k.bone("bell", [-8.8, 14.4, -4.4], [4, 0, -5], () => { [0, 1, 2].forEach(q => k.c("link" + q, [-9.6 + (q & 1) * .4, 12.6 - q * 1.6, -5.4], [-8 - (q & 1) * .4, 14.4 - q * 1.6, -4.6 + (q & 1) * .2], gold, [0, q & 1 ? 90 : 0, 0])); k.c("bellcap", [-10.2, 8.4, -6.4], [-7.4, 9.8, -3.6], goldD); k.c("bell1", [-11, 5.6, -7.2], [-6.6, 8.8, -2.8], mat("gold", { t: -.05 })); k.c("bell2", [-11.6, 3.6, -7.8], [-6, 6, -2.2], mat("gold", { fn: (x, y, z, f, i, j) => f === "north" && Math.abs(i - 5 - (j >> 1)) < 1 ? "#2a1410" : -.05 })); k.c("clap", [-9.6, 2.6, -5.8], [-8, 4, -4.2], ironD); });
    // ---- torso bent forward: narrow gut, huge ribcage
    k.c("gut", [-7.2, 16.6, -4.2], [7.2, 22.6, 5], skin); [0, 1].forEach(r => k.s("abs" + r, [.25, 17.8 + r * 2.7, -4.9], [3.5, 20.2 + r * 2.7, -3.9], skinL)); k.s("oblique", [5.4, 17.4, -3.6], [8.6, 23.4, 4.2], skin, [0, 0, -13]);
    k.bone("chest", [0, 20, 1.5], [-17, 0, 0], () => {
      k.c("ribcage", [-10.6, 20.6, -4.6], [10.6, 32, 7.4], skin); k.s("pec", [.3, 25, -6.8], [9.6, 31.4, -3.4], skinL, [4, 7, -4]); k.s("ribs", [3.4, 21.6, -5.3], [9.8, 25.4, -3.8], mat("skin", { fn: (x, y, z, f, i, j) => f === "north" && j % 4 === 3 ? -.34 : 0 }), [0, 6, 6]);
      k.s("lat", [8.8, 20.2, -2.8], [12.6, 29.6, 6], skin, [0, 0, -11]); k.s("trap", [2, 30.4, -3], [10.4, 34.6, 6.6], skin, [0, 0, -15]); k.c("hump", [-7.6, 30, 1.6], [7.6, 36, 8.6], skin, [8, 0, 0]); k.c("scar", [-7.4, 26, -7.35], [-2, 26.8, -6.8], mat("skinD", { t: -.1 }), [0, -7, 24]);
      // ---- mantle: crossed funeral shawl, gold clasp, fur of white wool on the neck
      k.c("shawl", [-11.4, 30, -5.4], [11.4, 33.4, 8], cloth("char", { rag: 1.6, s: 3 }), [3, 0, 0]); k.s("shawls", [3, 25.6, -7.4], [12.2, 33.6, -5.2], cloth("char", { rag: 3, s: 12, hem: null }), [-4, 6, 26], [8, 33, -6]); k.c("neckroll", [-8.2, 32.4, -6.6], [8.2, 36, 4.6], cloth("char", { f: 1.1, t: .1 }), [-8, 0, 0]); k.c("neckroll2", [-9.2, 31, -7.2], [9.2, 33.6, 3.4], cloth("crim", { f: .9 }), [-6, 0, 0]);
      k.c("clasp", [-2.4, 28.6, -8.9], [2.4, 33.2, -7.4], gold, [0, 0, 45]); k.bone("clasp_glow", [0, 31, -9], [0, 0, 0], () => k.c("cgem", [-1.1, 29.8, -9.5], [1.1, 32, -8.8], soul, [0, 0, 45])); [0, 1, 2, 3].forEach(q => k.s("cchain" + q, [1.8 + q * 1.7, 28.4 - [0, .9, 1.1, .3][q], -8.4 + q * .12], [3.2 + q * 1.7, 29.3 - [0, .9, 1.1, .3][q], -7.6 + q * .12], q & 1 ? goldD : gold, [0, 0, [-28, -12, 6, 26][q]]));
      // ---- cape: three torn layers trailing behind
      k.bone("cape", [0, 33, 8], [5, 0, 0], () => { k.c("cape1", [-10.8, 14, 8], [10.8, 34, 9.2], cloth("char", { t: -.02, s: 21, rag: 3 })); k.s("cape1s", [8.6, 12, 6.4], [14.2, 33.4, 7.8], cloth("char", { rag: 5, s: 31 }), [0, 22, -5], [9, 33, 7]); k.bone("cape_b", [0, 16, 8.6], [-6, 0, 0], () => { k.c("cape2", [-11.6, 1, 8.4], [11.6, 17.4, 9.4], cloth("char", { rag: 8, s: 44, t: -.04 })); k.c("cape3", [-7, 3.6, 9.4], [7, 24, 10.2], cloth("crim", { rag: 6, s: 51, t: -.12 })); }); });
      // ---- the broken sun on his back: thick gold segments, spikes, one piece missing, one hanging
      k.bone("halo", [0, 37, 9.4], [9, 0, 5], () => { const cy = 38, z = 9.4; for (let q = 0; q < 14; q++) { if (q === 9) continue; const a = -360 / 14 * q, off = q === 10 ? 1.6 : 0; k.bone("sun" + q, [0, cy, z], [0, 0, a + (q === 10 ? -7 : 0)], () => { k.c("seg", [-3, cy + 10.4 + off, z - 1.1], [3, cy + 13.4 + off, z + 1.1], mat("gold", { fn: (x, y, zz, f, i, j, w, h) => (f === "north" || f === "south") && j > 1 && j < h - 2 && (i + j) % 5 === 0 ? -.4 : (i < 1 || i >= w - 1) ? -.18 : 0 })); k.c("lip", [-2.9, cy + 9.7 + off, z - 1.5], [2.9, cy + 10.7 + off, z + 1.5], goldD); if (q % 2 === 0) { const L = q === 0 ? 9 : q === 4 ? 3.4 : 6.4; k.c("ray", [-1.5, cy + 13.2 + off, z - .8], [1.5, cy + 13.4 + L * .6, z + .8], gold); k.c("ray2", [-.95, cy + 13 + L * .5, z - .55], [.95, cy + 13.4 + L, z + .55], mat("gold", { t: .1 }), [0, 0, 0]); } else k.c("stud", [-1.1, cy + 11, z - 1.8], [1.1, cy + 13, z - 1], ironD, [0, 0, 45]); }); } k.c("post", [-1.6, 26, 8.2], [1.6, 29, 10.8], iron); k.s("strut", [1, 27, 8.6], [2.6, 34, 10.2], iron, [0, 0, -42], [1.6, 28, 9]); });
      // ---- head, thrust forward and low
      k.dy += 2; k.bone("head", [0, 32, -5], [13, 0, -4], () => {
        k.c("neck", [-4, 28, -8.6], [4, 34, -2], skinD); k.c("skull", [-4.8, 31, -14.2], [4.8, 40, -5], skin); k.c("crownhead", [-4, 39.4, -13], [4, 41.2, -5.6], skinL);
        k.c("face", [-4.1, 31.6, -14.9], [4.1, 36.2, -13.6], skinL); k.s("sock", [.7, 35.1, -14.75], [4.2, 37.5, -13.9], black); k.c("browr", [-4.9, 37.3, -15.5], [4.9, 39, -13.4], skin); k.s("cheek", [2.4, 32.8, -15.6], [5.3, 35.2, -12.6], skinL, [0, -12, 14]);
        k.c("nose", [-1.15, 33.6, -16.8], [1.15, 37.4, -14.4], skinL, [-9, 0, 0]); k.c("nosetip", [-1.75, 33, -17.2], [1.75, 34.8, -14.8], skinL); k.s("nostril", [.5, 32.95, -17], [1.3, 33.5, -16], mat("skinD", { t: -.3 }));
        k.s("ear", [4.4, 33.4, -10.4], [6, 37, -7.8], skin, [0, 24, -10]); k.s("earring", [5.5, 31.6, -9.8], [6.3, 33.8, -9], gold, [0, 0, -10]);
        k.bone("eyes_glow", [0, 36, -15], [0, 0, 0], () => { k.s("eye", [1.35, 35.5, -15.1], [3.3, 36.9, -14.7], (x, y, z, f, i, j) => j === 0 ? [55, 217, 118] : (i === 1 || i === 2) && j === 1 ? [255, 255, 255] : [160, 255, 184], [0, 0, -8]); k.s("tear", [1.9, 32.3, -15.75], [2.7, 35.3, -15.3], soul); k.s("tear2", [2.05, 29.6, -15.5], [2.6, 32, -15.2], soul); });
        k.s("brow", [.7, 37, -16.4], [5.3, 38.7, -14.6], hair, [0, -8, -19], [1, 38, -15.4]); k.s("browtip", [4.5, 34.9, -15.8], [6.1, 37.3, -14], hair, [0, -8, -16]);
        // mouth pulled down, moustache and layered beard with rings
        k.c("jaw", [-4.4, 28.6, -14.4], [4.4, 32.2, -6.4], skin); k.c("mouth", [-2, 30.6, -15.1], [2, 31.7, -14.2], black); k.c("lip", [-1.9, 29.9, -15.7], [1.9, 30.8, -14.2], mat("skinD", { t: .2 })); k.s("mstch", [.1, 31, -16.9], [4.4, 33, -14.9], hair, [0, -10, -20], [.4, 32.4, -16]); k.s("mstch2", [3.3, 26, -16.4], [5.3, 31.4, -14.4], hair, [0, 0, -5]); k.s("mring", [3.4, 26.4, -16.7], [5.6, 27.5, -14.1], gold, [0, 0, -5]); k.s("mstch3", [3.8, 24.2, -16], [5.2, 26.6, -14.7], hair, [0, 0, 5]);
        k.s("side", [3.6, 26.8, -13.8], [5.7, 34, -8.4], hair, [0, 0, 5]); k.bone("beard", [0, 30, -14], [-8, 0, 0], () => { k.c("beard1", [-4, 24.6, -15.6], [4, 30.4, -9.6], hair); k.s("beardw", [2.4, 22.6, -15], [4.8, 28.6, -10.6], hair, [0, 0, 9]); k.c("beard2", [-3, 21.8, -15.9], [3, 25.4, -11], hair, [3, 0, 0]); k.c("bring", [-2.5, 20.8, -16.1], [2.5, 22.4, -11.4], trim("gold", "gold"), [3, 0, 0]); k.c("beard3", [-1.9, 18, -15.4], [1.9, 21, -12], hair, [5, 0, 0]); });
        // funeral hood with a gold brow band
        k.c("hoodtop", [-5.8, 39.6, -13.6], [5.8, 42.2, -3.6], cloth("char", { t: .06 }), [-5, 0, 0]); k.c("hoodback", [-5.9, 30.4, -6.6], [5.9, 41.4, -2.6], cloth("char")); k.s("hoods", [4.9, 30.6, -11.6], [6.6, 41.6, -3.6], cloth("char", { rag: 1.5, s: 6 }), [0, 0, 2]); k.s("hoodlip", [4.6, 36.4, -14.8], [6.7, 42, -11.2], cloth("char", { t: .1 }), [0, 0, 5]); k.c("hoodpeak", [-3.6, 41.2, -10], [3.6, 43.6, -1.6], cloth("char", { t: .08 }), [16, 0, 0]); k.c("hoodtail", [-2.2, 39.6, -3.6], [2.2, 42.4, 2.4], cloth("char"), [32, 0, 0]);
        k.c("browband", [-5.6, 39.2, -15.3], [5.6, 41.2, -13.2], mat("gold", { fn: (x, y, z, f, i, j) => f === "north" && i % 4 === 1 && j > 0 && j < 3 ? -.42 : 0 }), [-6, 0, 0]); k.c("browplate", [-1.7, 38.4, -16], [1.7, 43.4, -14.4], gold, [-10, 0, 0]); k.s("bandspur", [3.2, 40.8, -15], [4.6, 43.4, -13.6], goldD, [0, 0, -14]);
      }); k.dy -= 2;
      // ---- shoulders: iron with a weeping mask (right), torn cloth and rope (left)
      k.s("delt", [9.6, 24.6, -4.6], [17.6, 33.4, 5], skin, [0, 0, -9]); k.s("deltcap", [12, 23, -5.4], [17.4, 30, 3.4], skinL, [0, 0, -5]);
      k.c("pl1", [9.4, 31, -6], [18.8, 34.6, 6.4], trim("iron"), [0, 0, -14]); k.c("pl2", [12.4, 27.4, -6.8], [20.4, 32.2, 7.2], trim("iron"), [0, 0, -17]); k.c("pl3", [15, 23.8, -6.2], [21, 28.6, 6.6], trim("iron"), [0, 0, -21]); k.c("plspike", [12, 34, -1.6], [15, 38.4, 1.4], ironD, [0, 0, -24]); k.c("plspike2", [13.4, 37.2, -1], [15.4, 41.6, .9], iron, [0, 0, -30]); k.c("plspike3", [16.6, 32.4, -1.2], [19, 36.6, 1.2], iron, [0, 0, -40]);
      k.bone("mask", [15.4, 29.4, -7.4], [0, -8, -9], () => { k.c("mask", [11.8, 25, -8.8], [18.2, 33.2, -6.8], pic([".LLWWWWWWLL.".replace(/\./g, "x"), "LWWWWWWWWWWL", "WWWWWWWWCWWW", "WWBBWWWWCBWW", "WBKKKWWWKKKC", "WWKKKWWKKKWW", "WWWGWWLWWGWW", "WWWGWLLLWGWW", "WWWGWWWWWGWW", "LWWGWKKWWGWL", "LWWGKKKKWGWL", "xLWWKWWKWWLx", "xxLWWWWWWLxx", "xxxLWWWWLxxx"], { x: null, W: mat("porc", { t: .16 }), L: mat("porc", { t: -.22 }), B: "#a3a8b9", K: "#14101c", C: "#5a5870", G: "#37d976" }, mat("porc", { t: -.1 }))); k.c("maskrim", [12.6, 32.6, -8.4], [17.4, 34.2, -6.6], gold); });
      k.c("cl1", [-19.6, 30.4, -6.2], [-9.4, 34.4, 6.6], cloth("char", { t: .1 }), [0, 0, 13]); k.c("cl2", [-20.4, 22.4, -6.6], [-18.6, 32.6, 6.4], cloth("char", { rag: 4, s: 14, t: .05 }), [0, 0, 5]); k.c("cl3", [-19.4, 22.8, -7.2], [-9.8, 32.6, -5.8], cloth("char", { rag: 4.5, s: 17, t: .08 }), [0, 0, 7]); k.c("cl4", [-19.4, 22, 6], [-9.8, 32.6, 7.2], cloth("char", { rag: 5, s: 19 }), [0, 0, 7]); k.c("rope", [-20.3, 30.2, -7.5], [-9, 31.7, 7.6], mat("gold", { t: -.12, fn: (x, y, z, f, i, j) => (i + j) % 3 === 0 ? -.3 : 0 }), [0, 0, 13]); [0, 1, 2].forEach(q => k.c("tassel" + q, [-18.4 + q * 3.2, 25.4 + q * .8, -8], [-17.2 + q * 3.2, 30 + q * .6, -7], mat("gold", { t: -.05 })));
      // ---- arms: upper arm on the body, forearm + fist are their own bones (they fly off in the fight)
      for (const s of [-1, 1]) k.bone(s > 0 ? "arm_r" : "arm_l", [14 * s, 29, 0], [s > 0 ? 26 : 9, 0, 12 * s], () => {
        k.side(s, "upper", [10.8, 19.4, -3.8], [17, 28.4, 3.6], skin); k.side(s, "bicep", [11.4, 20.6, -4.8], [16.2, 26.4, -2.6], skinL); k.side(s, "armband", [10.4, 21, -4.9], [17.4, 23, 4.1], trim("leather")); k.side(s, "elbow", [11.4, 17.4, -2.4], [16.4, 20.4, 4.2], skinD);
        k.bone(s > 0 ? "hand_r" : "hand_l", [14 * s, 18.6, 0], [s > 0 ? 24 : 14, 0, -8 * s], () => {
          k.side(s, "fore", [9.8, 8.8, -4.6], [18.2, 19, 4.4], skin); k.side(s, "forem", [16.8, 11, -3.4], [19.4, 18, 3], skinL, [0, 0, 4]); k.side(s, "wrapA", [9.4, 11.6, -5], [18.7, 16.8, 4.8], band); k.side(s, "wraptail", [17, 7, 4.2], [18.6, 13, 5], cloth("wrap", { rag: 2, s: 4 }), [-14, 0, -8]);
          k.side(s, "bracer", [9, 8, -5.5], [19, 11.4, 5.2], trim("iron")); k.side(s, "brplate", [11, 7.4, -6.5], [17, 17.4, -4.8], pic(["GGGGGGGGGG", "GIIIIIIIIG", "GIIIGGIIIG", "GIIGIIGIIG", "GIGIIIIGIG", "GIGIIIIGIG", "GIIGIIGIIG", "GIIIGGIIIG", "GGIIIIIIGG", "xGGIIIIGGx", "xxGGGGGGxx"], { G: gold, I: iron, x: null }, gold));
          k.side(s, "spurA", [18.6, 9, -1.4], [21.4, 10.8, .8], iron, [0, 0, 18]);
          k.side(s, "hand", [9.6, 1.6, -6], [18.4, 8.6, 3.8], skin); k.side(s, "back", [10.4, 2.4, -7], [17.6, 8, -5.4], skinL);
          // sigil on the back of the fist
          k.bone((s > 0 ? "sigil_r" : "sigil_l") + "_glow", [14 * s, 5, -7], [0, 0, 0], () => k.side(s, "sigil", [11.4, 2.6, -7.35], [16.6, 7.8, -6.9], pic(["xxGGGGGGxx", "xGxxWWxxGx", "GxxxWWxxxG", "GxxWWWWxxG", "GxxWWWWxxG", "GxWWWWWWxG", "GxWWWWWWxG", "GxxWWWWxxG", "xGxxxxxxGx", "xxGGGGGGxx"], { G: "#1b9a55", W: "#7dff9a", x: null }, () => null)));
          [0, 1, 2, 3].forEach(q => { const x = 9.5 + q * 2.3; k.side(s, "knuck" + q, [x, .4, -7.4], [x + 2, 3.2, -4.8], skinL); k.side(s, "fing" + q, [x + .05, -3.2, -6.8], [x + 1.95, 1.2, -4.6], skin, [-7, 0, 0]); k.side(s, "ftip" + q, [x + .15, -4.4, -5.4], [x + 1.85, -2.2, -2.2], skinL); k.side(s, "claw" + q, [x + .5, -4.2, -2.9], [x + 1.5, -3, -1.4], nail); if (q === 1) k.side(s, "ring", [x - .15, -1.6, -7.2], [x + 2.15, -.1, -4.3], gold, [-7, 0, 0]); });
          k.side(s, "thumb", [7.4, 1.6, -6.4], [10.2, 6, -3.2], skin, [0, 0, 16]); k.side(s, "thumb2", [7.2, -1.8, -6.6], [9.4, 2.4, -4], skinL, [0, 0, -4]); k.side(s, "tclaw", [7.6, -2.6, -6.2], [9, -1.4, -4.4], nail);
          // soul axe and soul fire: only there while a motion scales them up (rest scale 0 comes from sorrow/moves.mjs)
          k.bone((s > 0 ? "axe_r" : "axe_l") + "_glow", [14 * s, 1, -3], [0, 0, 0], () => { const dk = mat("soul", { k: .5, t: -.34 }), md = mat("soul", { k: .5, t: -.16 }), li = mat("soul", { k: .4, t: .2 }); k.side(s, "ha", [13.1, .2, -25], [14.9, 2, 9], dk); k.side(s, "hp", [12.6, -.4, 8.4], [15.4, 2.6, 11.4], md, [0, 0, 45]); k.side(s, "hs", [12.4, -.8, -22.6], [15.6, 3, -15.4], md); k.side(s, "b1", [13.1, -5.4, -23.4], [14.9, 0, -14.6], dk); k.side(s, "b2", [13.3, -9.4, -26], [14.7, -4.8, -12], md); k.side(s, "b3", [13.5, -12.2, -28.6], [14.5, -8.8, -9.4], li); k.side(s, "b4", [13.6, -10, -30.4], [14.4, -7.4, -27.8], li, [30, 0, 0]); k.side(s, "b5", [13.6, -10, -10.2], [14.4, -7.4, -7.6], li, [-30, 0, 0]); k.side(s, "bk", [13.4, 2.6, -20.6], [14.6, 7.6, -17.4], md, [-14, 0, 0]); k.side(s, "tp", [13.3, .4, -30], [14.7, 1.8, -24.6], li); });
          // the open hand (푸르게 열린 손): a blue lattice around the fist, only there while the renderer scales it up
          k.bone((s > 0 ? "open_r" : "open_l") + "_glow", [14 * s, 2, -2], [0, 0, 0], () => { const net = (x, y, z, f, i, j) => (i + j) % 3 === 0 ? [214, 244, 255] : (i - j + 99) % 3 === 0 ? [86, 178, 255] : null;
            k.side(s, "op1", [8.9, .9, -8.3], [19.1, 9.2, 4.6], net); k.side(s, "op2", [8.8, -5, -7.9], [18.9, 1.1, -.8], net); });
          k.bone((s > 0 ? "fire_r" : "fire_l") + "_glow", [14 * s, -9, -3], [0, 0, 0], () => { k.side(s, "f1", [11.4, -11.6, -5.6], [16.6, -6.4, -.4], mat("soul", { t: .2 }), [35, 45, 20]); k.side(s, "f2", [11, -12, -6], [17, -6, 0], mat("soul", { t: -.16, fn: (x, y, z, f, i, j) => h2(i >> 1, j >> 1, 9) > .5 ? null : 0 }), [10, 20, 50]); });
        });
      });
    });
  });
  return k.finish();
}
export const POSES = {
  rest: {},
  slam: { chest: { r: [6, 14, 0] }, head: { r: [-8, 14, 0] }, arm_r: { r: [128, 0, 22] }, hand_r: { r: [18, 0, 0] }, arm_l: { r: [-14, 0, -14] }, leg_l: { r: [16, 0, 0] }, leg_r: { r: [-14, 0, 0] }, cape: { r: [14, 0, 4] } },
  mourn: { body: { t: [0, -1, 0] }, chest: { r: [-14, 0, 0] }, head: { r: [-12, 0, 6] }, arm_l: { r: [34, 0, 16] }, arm_r: { r: [34, 0, -16] }, hand_l: { r: [38, 0, 24] }, hand_r: { r: [38, 0, -24] } },
};
if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const k = lord(); k.save(path.join(DST, "boss_lord.bbmodel")); console.log(k.cubes.length, "cubes", k.bones.length, "bones, texture", Math.round(k.top / k.T * 100) + "%");
  const P = process.env.OUT; if (P) {
    const o = { w: 760, h: 860, glowHalo: true, bg: [[96, 84, 92], [30, 25, 34]] }, r = (pose, v, n) => render(k.scene(POSES[pose]), { ...o, ...v, file: path.join(P, `lord_${n}.png`) });
    sheet([r("rest", { yaw: 30, pitch: 5 }, "q"), r("rest", { yaw: 0, pitch: 2 }, "f"), r("rest", { yaw: 205, pitch: 8 }, "b")], 3, path.join(P, "lord_views.png"));
    if (!process.env.FAST) { sheet([r("slam", { yaw: 26, pitch: 4 }, "slam"), r("mourn", { yaw: -28, pitch: 4 }, "mourn"), render(k.scene({}), { ...o, yaw: 22, pitch: 2, zoom: 2.9, center: [-6, 34], file: path.join(P, "lord_face.png") })], 3, path.join(P, "lord_poses.png")); }
  }
}
