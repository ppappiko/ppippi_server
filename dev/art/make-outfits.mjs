// 치장 옷 (concepts): one outfit for every mount skin, worn by a plain player figure (32 units tall, facing -z).
//   node dev/art/make-outfits.mjs -> preview/outfits/<pet>.bbmodel (standing) and <pet>_ride.bbmodel (riding its mount skin)
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Kit, W, mix, shade, hash, pelt, plume, curl, hard, wood, cloth, glow, flat, faces } from "./pets/kit.mjs";
import { SKINS } from "./make-mount-skins.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), OUT = path.join(here, "preview/outfits"), MOUNTS = path.join(here, "preview/mount-skins");
const soft = c => pelt(c, { a: .06 });
const inn = (out, c) => faces({ north: (x, y, z, f, i, j, w, h, D) => i > 0 && i < w - 1 && j > 0 ? c : out(x, y, z, f, i, j, w, h, D) }, out);
const G = "#f2c65a", gold = hard(G);
const petals = (k, n, x, y, z, c, r = 1) => [0, 1, 2, 3, 4].map(i => { const a = i * 1.2566 + .3; return k.c(n + i, [x + Math.sin(a) * r - r * .55, y + Math.cos(a) * r - r * .55, z - .3], [x + Math.sin(a) * r + r * .55, y + Math.cos(a) * r + r * .55, z + .2], soft(c), [0, 0, -a * 57.3]); }).concat(k.c(n + "m", [x - r * .4, y - r * .4, z - .6], [x + r * .4, y + r * .4, z], flat("#ffe27a")));

/** the figure: skin, face and hair; the outfit paints body / sleeves / legs and adds parts. pose = rotations of arms and legs */
function person(k, o, pose = {}) {
  const sk = soft("#ffdcc4"), hair = pelt(o.hair, { a: .12 }), E = o.eye;
  const face = (x, y, z, f, i, j, w, h, D) => {
    if (f !== "north") return sk(x, y, z, f, i, j, w, h, D);
    const a = Math.abs(x), yy = y - 24;
    if (a > 1 && a < 3 && yy > 2 && yy < 5) return yy > 4.5 ? "#2a2028" : a < 1.5 ? (yy > 3.5 ? W : E) : a > 2.5 ? "#2a2028" : yy > 3 ? "#2a2028" : mix(E, W, .35);
    if (a > 2.5 && a < 4 && yy > 1 && yy < 2) return "#ffab9e";
    if (a < .5 && yy > 1 && yy < 1.5) return "#c96a68";
    return sk(x, y, z, f, i, j, w, h, D);
  };
  const head = [k.c("p_face", [-4, 24, -4], [4, 32, 4], face), k.c("p_hair", [-4.4, 30.4, -4.4], [4.4, 32.5, 4.5], hair), k.c("p_hairb", [-4.4, 24.4, 1.4], [4.4, 31, 4.5], hair), k.s("p_side", [3.7, 26, -3.4], [4.5, 31, 2], hair), k.c("p_bang", [-4.3, 29.6, -4.5], [1.2, 31.4, -3.7], hair, [0, 0, -5]), k.c("p_bang2", [.8, 29.8, -4.5], [4.3, 31.4, -3.7], hair, [0, 0, 8]), ...(o.long ? [k.c("p_long", [-3.9, 17, 2.3], [3.9, 25, 4.3], hair)] : []), o.head(k, hair)];
  const arm = s => k.G(s < 0 ? "p_arm_l" : "p_arm_r", [5 * s, 22, 0], [k.side(s, "p_arm", [4, 14, -2], [8, 24, 2], o.sleeve), k.side(s, "p_hand", [4.1, 12, -1.9], [7.9, 14.2, 1.9], o.glove ?? sk), ...(o.arm ? [o.arm(k, s)] : [])], pose.arm ? pose.arm(s) : [0, 0, 4 * s]);
  const leg = s => k.G(s < 0 ? "p_leg_l" : "p_leg_r", [2 * s, 12, 0], [k.side(s, "p_leg", [.05, 3, -2], [4, 12, 2], o.legs), k.side(s, "p_shoe", [-.1, 0, -2.6], [4.2, 3.4, 2.3], o.shoe), ...(o.leg ? [o.leg(k, s)] : [])], pose.leg ? pose.leg(s) : [0, 0, 0]);
  return k.G("person", [0, 0, 0], [k.G("p_body", [0, 12, 0], [k.c("p_torso", [-4, 12, -2], [4, 24, 2], o.torso), o.body(k), k.G("p_head", [0, 24, 0], head, [pose.look ?? 0, 0, 0]), arm(-1), arm(1)]), leg(-1), leg(1)]);
}

export const OUTFITS = {
  // 솜사탕 잠옷: bunny hood, pompom buttons, cotton candy bag
  redpanda: (() => {
    const P = "#ffc2dc", B = "#b4d8ff", mixc = (x, y, z) => Math.sin(x * .5 + z * .45 + y * .3) > 0 ? P : B, fl = curl(mixc, (x, y, z) => mixc(x, y, z) === P ? "#ee9cc0" : "#8cb8ec"), cl = cloth(P, { hem: W });
    return { name: "솜사탕 잠옷", hair: "#8a5a48", eye: "#a0508a", torso: cloth(P), sleeve: cloth(P), legs: cloth(B), shoe: pelt(W, { a: .08 }), glove: soft(W),
      head: k => [k.c("h1", [-5, 30.8, -4.8], [5, 33.6, 5.1], fl), k.c("h2", [-5, 24, 2.4], [5, 32, 5.3], fl), k.s("h3", [4.3, 24, -4.2], [5.2, 31.4, 3.4], fl), k.c("h4", [-3.6, 33.2, -3.4], [3.6, 34.4, 3.8], fl), k.s("e1", [1.4, 33.6, -1], [4, 39, .6], inn(fl, "#ff9fc0"), [0, 0, -8]), k.s("e2", [2.2, 38.4, -1], [4.6, 43, .5], inn(fl, "#ff9fc0"), [12, 0, -30], [3, 38.6, 0])],
      body: k => [k.c("t", [-4.6, 11, -2.6], [4.6, 19, 2.7], cl), k.c("col", [-4.5, 22.4, -2.7], [4.5, 24.3, 2.8], fl), ...[20.6, 17.6, 14.6].map((y, i) => k.c("pom" + i, [-.8, y - .8, -3.4], [.8, y + .8, -2.2], curl(W, "#e4d4e8"))), k.c("tail", [-1.8, 11.4, 2.4], [1.8, 14.8, 5.4], fl), k.c("bag", [-2.8, 16.4, 2.4], [2.8, 21.6, 5], cloth("#fff0a8", { hem: "#ffb8d2" })), k.c("cot", [-3.3, 21.2, 2.2], [3.3, 25, 6], fl), k.c("cot2", [-2.3, 24.6, 2.8], [2.3, 26.8, 5.6], fl)],
      arm: (k, s) => k.side(s, "cf", [3.7, 13.6, -2.4], [8.3, 15.6, 2.4], fl), leg: (k, s) => [k.side(s, "cf2", [-.3, 3, -2.5], [4.3, 4.8, 2.5], fl), k.side(s, "ear", [1, 3, -2.4], [1.8, 4.8, -1.6], flat("#ff9fc0"))] };
  })(),
  // 수박 멜빵: watermelon beret, seed dungarees, slice on the back
  thundersheep: (() => {
    const R = "#ff6b74", GR = "#3f9e4d", GD = "#1f6a38", GL = "#a8dc78", seed = (c) => (x, y, z, f, i, j, w, h, D) => (i % 6 === 2 && j % 6 < 2 && ((j / 6 | 0) + (i / 6 | 0)) % 2 === 0) ? "#3a2228" : cloth(c)(x, y, z, f, i, j, w, h, D), rind = (x, y, z, f, i, j, w, h) => shade([GR, GD, GR, GL][Math.floor((i + (j >> 2) % 2) / 2) % 4], f === "down" ? -.2 : .04 - .12 * j / h);
    return { name: "수박 멜빵바지", hair: "#5a3a2a", eye: "#4a7a3a", torso: cloth("#fff6e0", { stripe: [GL, 6] }), sleeve: cloth("#fff6e0", { stripe: [GL, 6] }), legs: seed(R), shoe: hard(GR),
      head: k => [k.c("b1", [-5.4, 31.8, -5.2], [5.4, 34.2, 5.4], rind, [0, 0, -7]), k.c("b2", [-4.2, 33.8, -4], [4.2, 35.6, 4.2], rind, [0, 0, -7]), k.c("rim", [-5, 31.2, -4.9], [5, 32.2, 5], flat("#f4ffd8"), [0, 0, -5]), k.c("st", [-.4, 35.4, -.4], [.4, 38, .4], wood("#7a9a44"), [0, 0, 16]), k.c("lf", [.4, 36, -1.2], [3.6, 36.6, 1.4], soft("#6cc45a"), [0, 0, -12])],
      body: k => [k.c("bib", [-3.4, 14, -2.7], [3.4, 20.6, -1.9], seed(R)), k.c("pants", [-4.4, 11, -2.5], [4.4, 15.6, 2.5], seed(R)), k.c("belt", [-4.6, 14.9, -2.8], [4.6, 16, 2.8], flat("#f4ffd8")), k.s("str", [1.9, 15, -2.6], [3.3, 24.3, 2.6], cloth(GR)), k.s("btn", [2, 19.4, -3.1], [3.2, 20.6, -2.5], gold),
        ...[[5.4, 1.6, "rind"], [4.5, 1.2, "w"], [3.9, 6.2, "r"]].flatMap(([r, hh, q], i) => q === "rind" ? [k.c("sl0", [-5.4, 14, 2.5], [5.4, 15.8, 4.6], rind)] : q === "w" ? [k.c("sl1", [-5, 15.6, 2.5], [5, 16.6, 4.6], flat("#f4ffd8"))] : [k.c("sl2", [-4.4, 16.4, 2.6], [4.4, 18.6, 4.5], seed(R)), k.c("sl3", [-3.2, 18.4, 2.6], [3.2, 20.6, 4.5], seed(R)), k.c("sl4", [-1.8, 20.4, 2.6], [1.8, 22.4, 4.5], seed(R)), k.c("sl5", [-.8, 22.2, 2.6], [.8, 23.6, 4.5], seed(R))])],
      leg: (k, s) => k.side(s, "cu", [-.2, 3.2, -2.5], [4.3, 4.4, 2.5], flat("#f4ffd8")) };
  })(),
  // 홍학 발레복
  ostrich: (() => {
    const P = "#ff9fbe", PL = "#ffd9e6", PD = "#ea5f8c", tu = c => cloth(c, { hem: W }), fe = plume(P);
    const layer = (k, n, y, r, c) => [k.c(n + "a", [-r, y, -r * .72], [r, y + .7, r * .72], tu(c)), k.c(n + "b", [-r * .72, y + .05, -r], [r * .72, y + .75, r], tu(c)), k.c(n + "c", [-r * .74, y + .02, -r * .74], [r * .74, y + .72, r * .74], tu(c), [0, 45, 0])];
    return { name: "홍학 발레복", hair: "#6a3a30", eye: "#8a4ab0", long: false, torso: cloth(P), sleeve: (x, y, z, ...r) => y > 21 ? cloth(PL)(x, y, z, ...r) : soft("#ffdcc4")(x, y, z, ...r), legs: cloth("#fff0f4"), shoe: cloth("#ff7fa6"),
      head: (k, hair) => [k.c("bun", [-2.2, 32, .4], [2.2, 35.6, 4.6], hair), k.c("bunr", [-2.5, 32, .1], [2.5, 33, 4.9], cloth(PD)), k.c("ti", [-4.7, 31.2, -4.9], [4.7, 32.2, -3.8], gold), k.c("t1", [-.8, 32, -4.8], [.8, 34.6, -4], gold), k.s("t2", [1.8, 32, -4.8], [3, 33.6, -4], gold), k.c("tj", [-.5, 32.8, -5.1], [.5, 34, -4.7], flat("#8fe8ff")), k.s("fea", [4.3, 29, -1], [5, 35, 1.4], fe, [16, 0, -16], [4.6, 29.4, 0])],
      body: k => [k.c("bod", [-4.3, 15, -2.4], [4.3, 21.6, 2.4], cloth(P)), k.c("lace", [-4.4, 21, -2.6], [4.4, 22, 2.6], flat(W)), layer(k, "u1", 14.4, 7, "#fff2f7"), layer(k, "u2", 13.6, 8, PL), layer(k, "u3", 12.6, 8.8, "#ffeaf2"), k.c("gem", [-.8, 18.6, -2.9], [.8, 20.4, -2.3], hard("#8fe8ff")), [-1, 1].map(s => [0, 1, 2].map(i => k.side(s, "wi" + i, [.6, 16 + i * 1.6, 2.4 + i * .1], [6.6 - i, 19 + i * 1.6, 3 + i * .1], plume(i === 1 ? PD : P), [0, -18, 14 + i * 24], [.8, 18, 2.6])))],
      arm: (k, s) => k.side(s, "puff", [3.7, 21, -2.5], [8.4, 24.5, 2.5], cloth(PL, { hem: W })), leg: (k, s) => [5.2, 7.4].map((y, i) => k.side(s, "rb" + i, [-.15, y, -2.2], [4.2, y + .7, 2.2], cloth(PD), [0, 0, i ? 12 : -12])) };
  })(),
  // 눈썰매 파카
  penguin: (() => {
    const RD = "#d8434c", kn = cloth(RD, { stripe: [W, 8] }), fur = pelt("#f4f7ff", { a: .16 }), BL = "#4f9ccc";
    return { name: "눈썰매 파카", hair: "#3a3448", eye: "#3a6ab0", torso: cloth("#eef4fc"), sleeve: cloth("#eef4fc", { stripe: [BL, 12] }), legs: cloth("#3c5a84"), shoe: pelt("#c89a6a", { a: .12 }), glove: cloth(RD),
      head: k => [k.c("c1", [-4.9, 31, -4.8], [4.9, 34.4, 5], kn), k.c("c2", [-3.8, 34, -3.6], [3.8, 36, 3.8], kn), k.c("cb", [-5.2, 30.2, -5.1], [5.2, 32, 5.2], fur), k.c("pom", [-1.8, 35.6, -1.6], [1.8, 38.8, 1.8], curl(W, "#cdd9ea")), k.s("flap", [4.2, 25.4, -2], [5.3, 30.8, 2], kn), k.s("pl", [4.4, 21.6, -.6], [5.2, 25.6, .4], fur)],
      body: k => [k.c("pk", [-4.8, 9.6, -2.8], [4.8, 23, 2.8], cloth("#eef4fc", { hem: BL })), k.c("hem", [-5, 9, -3], [5, 10.8, 3], fur), k.c("zip", [-.4, 10.6, -3.05], [.4, 22, -2.6], flat(BL)), ...[20, 17, 14].map((y, i) => k.c("tg" + i, [-1.6, y - .4, -3.3], [1.6, y + .4, -2.7], wood("#b07a48"))), k.s("pocket", [1.6, 11.2, -3.2], [4.4, 13.8, -2.6], cloth(BL)), k.c("sc", [-4.9, 22, -3.3], [4.9, 24.6, 3.3], kn), k.c("sc2", [1.4, 14.6, -3.9], [3.8, 22.6, -3], kn, [0, 0, 6]),
        k.c("sled", [-3.4, 11, 3.6], [3.4, 24, 4.6], wood("#d89a58")), k.s("run", [2.2, 9.6, 4.6], [3, 25.4, 5.5], hard(RD)), k.c("sled2", [-3.8, 22, 3.4], [3.8, 23.2, 4.9], hard(RD))],
      arm: (k, s) => k.side(s, "cf", [3.7, 13.4, -2.5], [8.3, 15.2, 2.5], fur), leg: (k, s) => k.side(s, "bf", [-.4, 2.8, -2.9], [4.4, 4.8, 2.7], fur) };
  })(),
  // 꼬마 기관사
  rhino: (() => {
    const N = "#2f6a5c", R = "#c23a34", BK = "#2b2c36", st = (x, y, z, f, i, j, w, h) => shade(i % 4 < 2 ? "#e8ecf4" : "#5a78a8", f === "down" ? -.2 : .04 - .12 * j / h);
    return { name: "꼬마 기관사", hair: "#a86a34", eye: "#3a7a6a", torso: cloth(W), sleeve: cloth("#f4efe4"), legs: st, shoe: hard("#5a3a28"), glove: hard("#8a5a34"),
      head: k => [k.c("cp", [-4.8, 31, -4.8], [4.8, 33.8, 4.9], st), k.c("cp2", [-5.2, 33.2, -5.2], [5.2, 35, 5.2], st), k.c("br", [-4.2, 30.6, -7.4], [4.2, 31.4, -4.4], hard(BK), [8, 0, 0]), k.c("bd", [-4.95, 30.9, -4.95], [4.95, 31.8, 5.05], gold), k.c("bg", [-1.1, 31.8, -5.4], [1.1, 34, -4.7], gold), k.s("gg", [.4, 32.2, -6], [3.4, 34.6, -4.9], faces({ north: glow(G, "#8fe0f0") }, gold)) ],
      body: k => [k.c("ve", [-4.5, 13, -2.5], [4.5, 24.2, 2.6], (x, y, z, f, ...r) => f === "north" && Math.abs(x) < 1 + (y - 19) * .3 ? null : hard(N)(x, y, z, f, ...r)), k.s("vb", [1.2, 14.6, -3], [2, 15.4, -2.4], gold), k.s("vb2", [1.2, 17.2, -3], [2, 18, -2.4], gold), k.c("tie", [-1.6, 22, -3.1], [1.6, 23.8, -2.3], cloth(R)), k.c("tie2", [-.8, 18.6, -2.8], [.8, 22.4, -2.2], cloth(R)), k.c("belt", [-4.6, 12, -2.6], [4.6, 13.6, 2.7], hard("#5a3a28")), k.c("bk", [-1, 11.8, -3], [1, 13.8, -2.5], gold), k.c("wt", [2.2, 14, -3], [2.6, 16.4, -2.7], gold, [0, 0, 40]),
        k.c("bo", [-3, 13, 2.8], [3, 22.4, 7], hard(N, { rivet: G })), k.c("bo2", [-3.5, 14, 3.4], [3.5, 21.4, 6.4], hard(N, { rivet: G })), k.c("ba", [-3.7, 17, 2.7], [3.7, 18.2, 7.2], gold), k.c("ch", [-1.1, 22, 3.8], [1.1, 28, 6], hard(BK)), k.c("ch2", [-1.7, 27.6, 3.2], [1.7, 29, 6.6], gold), k.c("sm", [-1.4, 30, 3.6], [1.6, 32.6, 6.4], curl(W, "#c8d2e0")), k.c("sm2", [-.2, 33, 4.4], [3, 36, 7.4], curl(W, "#c8d2e0")), k.c("ga", [-1.3, 14, 6.9], [1.3, 16.6, 7.4], glow(G, "#fff6d0"))],
      arm: (k, s) => k.side(s, "bn", [3.8, 18, -2.3], [8.2, 19.2, 2.3], cloth(R)), leg: (k, s) => k.side(s, "pt", [.8, 6.6, -2.4], [3.4, 9, -1.8], cloth(R)) };
  })(),
  // 벚꽃 한복
  fairy: (() => {
    const PK = "#ffb3cc", PD = "#f0779f", MT = "#9fe0c8", sk = (x, y, z, f, i, j, w, h) => f !== "up" && f !== "down" && j >= h - 2 ? G : shade(hash(i >> 1, j >> 1, 7) > .95 ? W : i % 6 === 0 ? PD : PK, f === "down" ? -.2 : .06 - .1 * j / h), pe = (x, y, z, f, i, j, w, h) => mix("#ffe3ec", PD, Math.max(0, 1 - Math.min(i, w - 1 - i, j, h - 1 - j) / 3) * .6);
    return { name: "벚꽃 한복", hair: "#3e2830", eye: "#b0487a", long: true, torso: cloth(MT), sleeve: cloth(MT, { hem: G }), legs: cloth(W), shoe: cloth("#ff8fb0"),
      head: (k, hair) => [k.s("bn", [3, 31.4, 0], [6, 34.8, 3.4], hair), k.s("rb", [4.6, 25.4, 1], [5.6, 32, 2.4], cloth(PD, { hem: G })), petals(k, "fl", 3.2, 31.8, -4.9, "#ffd3e2", 1.5), petals(k, "fs", 5.2, 29.8, -4.5, PK, 1), k.c("jk", [-1.7, 32.3, -2.6], [1.7, 34, .6], cloth("#3a3050")), k.c("jg", [-.6, 33.8, -1.6], [.6, 35, -.4], hard("#ff7fa8"))],
      body: k => [k.c("jg1", [-4.4, 18, -2.5], [4.4, 24.2, 2.6], cloth(MT)), k.c("dj", [-4.5, 23, -2.7], [4.5, 24.4, 2.7], flat(W)), k.c("dg", [-.4, 20, -2.8], [.8, 24, -2.4], flat(W), [0, 0, 22]), k.c("go", [-1.9, 18.8, -3.2], [2.2, 20.4, -2.4], cloth(PD)), k.c("go2", [-.6, 10, -4.6], [.8, 19.4, -4], cloth(PD, { hem: G }), [-8, 0, 0], [0, 19, -3]), k.c("s1", [-4.8, 14, -3.2], [4.8, 18.6, 3.2], sk), k.c("s2", [-5.8, 9.4, -4.4], [5.8, 14.4, 4.4], sk), k.c("s3", [-6.6, 4.6, -5.2], [6.6, 9.8, 5.2], sk), k.c("no", [2.6, 12, -4.9], [3.8, 17, -4.2], cloth("#ffe08a", { hem: PD })),
        [-1, 1].map(s => [k.side(s, "w1", [1, 19, 3.2], [8, 26.6, 3.7], pe, [0, 0, -26], [1, 19, 3.4]), k.side(s, "w2", [1, 12.6, 3.3], [7, 18.6, 3.8], pe, [0, 0, 20], [1, 18, 3.4])])],
      arm: (k, s) => [k.side(s, "slv", [3.6, 13.6, -2.8], [8.6, 18, 2.8], cloth(MT, { hem: G })), k.side(s, "slw", [3.7, 13, -2.6], [8.4, 14, 2.6], flat(W))] };
  })(),
  // 별지기 로브
  tortoise: (() => {
    const N = "#2c3270", V = "#7a5ad0", star = (x, y, z, f, i, j, w, h, D) => { const q = hash(Math.floor(x * 2), Math.floor(y * 2), Math.floor(z * 2)); return q > .972 ? "#fff2b0" : q > .955 ? "#a8d8ff" : cloth((a, b) => mix(V, N, Math.min(1, Math.max(0, (b - 4) / 12))), { hem: G })(x, y, z, f, i, j, w, h, D); };
    const st5 = (k, n, x, y, z, r) => [0, 60, 120].map((a, i) => k.c(n + i, [x - r * .32, y - r, z - .25 - i * .02], [x + r * .32, y + r, z + .25 + i * .02], flat("#fff0a0"), [0, 0, a]));
    return { name: "별지기 로브", hair: "#d8d4ee", eye: "#6a4ae0", long: true, torso: star, sleeve: star, legs: cloth("#22264e"), shoe: hard("#4a3a78"),
      head: k => [k.c("br", [-7, 31.2, -7], [7, 32.2, 7], star), k.c("br2", [-5.8, 31.1, -8], [5.8, 32.1, 8], star), k.c("c1", [-4.6, 32, -4.6], [4.6, 35.4, 4.6], star), k.c("bd", [-4.8, 32, -4.8], [4.8, 33.2, 4.8], gold), k.c("c2", [-3.3, 35, -3], [3.3, 38.4, 3.6], star, [-8, 0, 4]), k.c("c3", [-2, 38, -1], [2, 41.4, 3], star, [-18, 0, 10]), k.c("c4", [-1.1, 40.8, 1], [1.1, 44, 3.2], star, [-40, 0, 18]), st5(k, "tip", -1, 43.6, 4.4, 1.9), k.c("mo", [-1.4, 32.4, -5.5], [1.4, 33.2, -4.8], flat("#fff0a0")), k.s("mo2", [1, 32.8, -5.5], [1.8, 34.8, -4.8], flat("#fff0a0"), [0, 0, 12])],
      body: k => [k.c("ro", [-4.6, 12, -2.6], [4.6, 24, 2.7], star), k.c("ro2", [-5.2, 5.4, -3.4], [5.2, 13, 3.4], star), k.c("be", [-4.8, 13, -2.9], [4.8, 14.4, 2.9], gold), k.c("cl", [-5.2, 21.6, -3.2], [5.2, 24.5, 3.4], cloth("#fff2d0", { hem: G })), st5(k, "br", 0, 21.6, -3.6, 1.5), k.c("ca1", [-5.4, 13, 3.1], [5.4, 23, 3.9], star, [-4, 0, 0], [0, 23, 3.4]), k.c("ca2", [-6.6, 3.4, 3.7], [6.6, 13.6, 4.5], star, [-8, 0, 0], [0, 13, 4]), st5(k, "bk", 0, 14.4, 4.9, 3)],
      arm: (k, s) => k.side(s, "bell", [3.4, 13.4, -2.9], [8.8, 17.6, 2.9], star) };
  })(),
  // 눈꽃 왕자
  deer: (() => {
    const BL = "#4f78c4", BD = "#3a5fa8", IC = "#8fe0ff", fur = curl(W, "#bcd6f2"), sno = (x, y, z, f, i, j, w, h, D) => ((i % 10 === 4 || i % 10 === 6) && j % 10 === 5) || (i % 10 === 5 && [4, 5, 6].includes(j % 10)) ? "#dff4ff" : cloth(BL, { hem: W })(x, y, z, f, i, j, w, h, D), ice = (x, y, z, f, i, j) => shade(mix("#4aa8e0", "#e8fcff", Math.min(1, Math.max(0, (y - 30) / 6))), i === 0 || j === 0 ? .14 : 0);
    return { name: "눈꽃 왕실복", hair: "#e6ecf8", eye: "#3a88d0", torso: cloth("#eaf4ff"), sleeve: cloth("#c4e0f8"), legs: cloth("#eaf4ff"), shoe: hard(BD), glove: soft(W),
      head: k => [k.c("cr", [-4.8, 31, -4.9], [4.8, 32.4, 5], hard("#dfe8f4")), ...[[-3.6, 2.6], [-1.8, 3.6], [0, 5.4], [1.8, 3.6], [3.6, 2.6]].map(([x, h], i) => k.c("sp" + i, [x - .7, 32, -5], [x + .7, 32 + h, -4], ice)), ...[-2.4, 1.6].map((z, i) => k.s("ss" + i, [4, 32, z], [5, 34.6, z + 1.2], ice)), k.c("ge", [-.7, 32.2, -5.4], [.7, 33.6, -4.8], flat("#ff9fd0"), [0, 0, 45]), k.s("er", [4.4, 25.6, -.4], [4.9, 27.4, .4], ice)],
      body: k => [k.c("co", [-4.5, 12, -2.5], [4.5, 24, 2.6], (x, y, z, f, ...r) => f === "north" && Math.abs(x) < 1.6 ? null : sno(x, y, z, f, ...r)), k.s("ct", [1, 6.6, -2.8], [4.8, 12.6, 2.9], sno), ...[21, 18.4, 15.8].map((y, i) => k.s("bt" + i, [1.7, y - .4, -3], [2.5, y + .4, -2.4], gold)), k.c("fc", [-5.4, 21.8, -3.6], [5.4, 25, 3.8], fur), k.c("br", [-.8, 21, -4.3], [.8, 22.8, -3.5], hard(IC), [0, 0, 45]), k.c("bl", [-4.7, 12.6, -2.8], [4.7, 13.8, 2.8], hard("#dfe8f4")), k.c("c1", [-5.6, 12, 3], [5.6, 23, 3.9], cloth(BD), [-4, 0, 0], [0, 23, 3.4]), k.c("c2", [-6.6, 3.6, 3.6], [6.6, 12.6, 4.5], cloth(BD), [-8, 0, 0], [0, 12, 4]), k.c("c3", [-6.9, 2, 3.4], [6.9, 4.2, 4.9], fur, [-8, 0, 0], [0, 12, 4]),
        ...[0, 60, 120].map((a, i) => k.c("fl" + i, [-.45, 10.4, 4.5 + i * .02], [.45, 18.4, 5 + i * .02], flat("#dff4ff"), [0, 0, a]))],
      arm: (k, s) => [k.side(s, "cf", [3.6, 13.6, -2.5], [8.4, 15.6, 2.5], fur), k.side(s, "ep", [4, 23, -2.6], [8.6, 24.6, 2.6], hard("#dfe8f4"))], leg: (k, s) => k.side(s, "bf", [-.3, 3, -2.7], [4.4, 4.6, 2.5], fur) };
  })(),
};

// how each mount carries its rider: size of the mount in the game, height of the seat (model units), where the figure hangs
const RIDE = { redpanda: [.82, 10.7, "body"], thundersheep: [1.67, 13, "root", 1], ostrich: [1.26, 18.7, "body"], penguin: [.95, 8.2, "root", 1], rhino: [1.6, 17, "body"], fairy: [.75, 0, "hang"], tortoise: [1.24, 11.7, "body"], deer: [1.02, 14.9, "body"] };
const find = (o, n) => { for (const c of o) if (c.uuid) { if (c.name === n) return c; const r = find(c.children, n); if (r) return r; } };
const key = (channel, v) => ["0", "9"].map(time => ({ channel, data_points: [{ x: v[0], y: v[1], z: v[2] }], time: +time, interpolation: "linear" }));
if (process.argv[1] === fileURLToPath(import.meta.url)) for (const [n, o] of Object.entries(OUTFITS)) {
  fs.mkdirSync(OUT, { recursive: true }); const a = new Kit(n); const count = a.write([person(a, o)], path.join(OUT, n + ".bbmodel"));
  const k = new Kit(n + "_ride", { T: 512 }), [size, seat, on, stand] = RIDE[n], q = .9375 / size, tree = SKINS[n](k), file = path.join(OUT, n + "_ride.bbmodel");
  const pose = on === "hang" ? { arm: s => [172, 0, -6 * s], leg: s => [8, 0, 3 * s], look: -14 } : stand ? { arm: s => [0, 0, 62 * s], leg: s => [s * 12, 0, 5 * s] } : { arm: s => [38, 0, -6 * s], leg: s => [74, -20 * s, 0] };
  const p = person(k, o, pose), track = { [p.uuid]: { keyframes: [...key("scale", [q, q, q]), ...key("position", [0, on === "hang" ? 0 : stand ? seat : seat - 10.4 * q, on === "body" ? .8 : 0])] } };
  let out = tree;
  if (on === "hang") { const lift = k.G("lift", [0, 0, 0], tree); track[lift.uuid] = { keyframes: key("position", [0, 31.5 * q, 0]) }; out = [lift, p]; }
  else if (on === "root") out = [...tree, p]; else find(tree, "body").children.push(p);
  k.write(out, file);
  const m = JSON.parse(fs.readFileSync(file)), base = JSON.parse(fs.readFileSync(path.join(MOUNTS, n + ".bbmodel"))), names = {}, walk = (l, fn) => l.forEach(c => c.uuid && (fn(c), walk(c.children, fn)));
  walk(base.outliner, c => names[c.uuid] = c.name); const mine = {}; walk(m.outliner, c => mine[c.name] = c.uuid);
  m.animations = base.animations.filter(x => x.name === "ride").map(x => ({ ...x, animators: { ...Object.fromEntries(Object.entries(x.animators).map(([id, v]) => [mine[names[id]], v])), ...track } }));
  fs.writeFileSync(file, JSON.stringify(m)); console.log(n.padEnd(13), o.name, count, "cubes");
}
