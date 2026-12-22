// 레디 · 검은고양이 · 밤눈 · 젖소
import { K, W, mix, hash, side, pelt, plume, hard, wood, cloth, glow, flat, faces, eyes, legs } from "./kit.mjs";
/** inner ear on the front face, outer fur elsewhere */
export const ear = (out, inn, deep) => faces({ north: (x, y, z, f, i, j, w, h, D) => i > 0 && i < w - 1 && j > 0 ? mix(inn, deep, j / h) : out(x, y, z, f, i, j, w, h, D) }, out);

export const A = {
  // 레디 — 사막의 광부 여우: lean desert fox, huge ears, white ruff, miner goggles, ember-tipped brush
  fox(k) {
    const O = "#e07a30", OD = "#a84a1c", OL = "#f4a85c", WH = "#fff2e0", D = "#4a2a20", EM = "#ffc94e", RD = "#e2492d";
    const coat = pelt((x, y) => y < 4.6 ? WH : y > 8 ? mix(O, OD, .18) : O), white = pelt(WH), sock = pelt(D);
    const mask = pelt((x, y) => y < 8.6 && (Math.abs(x) > 1.6 || y < 7.4) ? WH : Math.abs(x) < .8 && y > 10 ? OD : O);
    const body = [k.c("chest", [-3, 3.6, -3.8], [3, 9, .6], coat), k.c("loin", [-2.7, 4, 0], [2.7, 8.7, 4], coat), k.c("rump", [-2.9, 4.2, 2], [2.9, 8.9, 4.2], coat),
      k.c("ruff", [-2.6, 3.4, -4.9], [2.6, 8, -2.6], white, [14, 0, 0]), k.s("ruffs", [1.4, 4.2, -4.4], [3.5, 8.4, -2], white, [10, 14, 8]),
      k.c("strap", [-3.2, 3.4, .9], [3.2, 9.2, 1.9], hard("#6b4a2e")), k.s("pouch", [2.9, 5, .4], [4.1, 7.4, 2.8], hard("#8a5e36", { rivet: "#e0b050" }))];
    const head = [k.c("skull", [-3.9, 7, -8.6], [3.9, 12.6, -3], mask), k.c("snout", [-1.7, 6.9, -11], [1.7, 9.4, -8.2], pelt((x, y) => y > 8.6 ? O : WH)), k.c("nose", [-.75, 8.6, -11.5], [.75, 9.6, -10.6], hard("#2a1c1c")),
      k.c("chin", [-1.3, 6.3, -10.2], [1.3, 7, -8], white), k.s("cheek", [3.1, 6.6, -7.8], [4.9, 10, -5], white, [0, 24, 16]), k.s("cheekb", [3.5, 6.4, -6.2], [5.2, 8.8, -3.8], pelt(O), [0, 24, 22]),
      eyes(k, 3.55, 10, -8.85, { h: 2.4, iris: "#b8651a", hi: "#ffc860" }), k.s("brow", [1.4, 11.2, -8.95], [3.8, 11.7, -7.9], pelt(OD), [0, 0, 6]),
      k.c("strapg", [-4.1, 11.5, -8.8], [4.1, 12.4, -2.9], hard("#5a3c26")), k.s("goggle", [.35, 11.6, -9.7], [3.35, 14, -8.5], faces({ north: glow("#8a5a2a", "#ffc24a") }, hard("#b07a34")), [14, 0, 0]), k.c("bridge", [-.5, 12.4, -9.4], [.5, 13.1, -8.7], hard("#8a5a2a"))];
    const E = s => [k.side(s, "ear", [1.5, 12.2, -6.8], [4.5, 16.6, -5.4], ear(pelt(O), "#f7c98a", "#d98a5a"), [4, -10, -14], [3, 12.4, -6]),
      k.side(s, "ear2", [1.9, 16.2, -6.7], [4, 18.6, -5.5], pelt((x, y) => y > 17 ? D : O), [4, -10, -14], [3, 12.4, -6]), k.side(s, "ear3", [2.5, 18.3, -6.5], [3.5, 19.7, -5.7], sock, [4, -10, -14], [3, 12.4, -6])];
    const tip = pelt((x, y, z) => z > 17.5 ? "#fff0b0" : z > 15.3 ? EM : z > 13.4 ? RD : O, { a: .2 });
    const tail = k.G("tail", [0, 8, 3.5], [k.c("t1", [-1.2, 7, 3], [1.2, 9.2, 6.6], pelt(O)), k.G("tail_b", [0, 8, 6.4], [k.c("t2", [-1.9, 6.3, 6], [1.9, 10, 10.6], pelt((x, y) => y < 7.2 ? OL : O), [-8, 0, 0], [0, 8, 6.4]),
      k.G("tail_c", [0, 8.6, 10.2], [k.c("t3", [-2.2, 6.6, 9.8], [2.2, 10.9, 15.4], tip, [-14, 0, 0], [0, 8.6, 10.2]), k.c("t4", [-1.4, 7.4, 15], [1.4, 10.2, 18], tip, [-22, 0, 0], [0, 8.6, 10.2]), k.c("t5", [-.7, 8.2, 17.6], [.7, 9.6, 19.4], tip, [-26, 0, 0], [0, 8.6, 10.2])])])], [-28, 0, 0]);
    return [k.G("root", [0, 0, 0], [k.G("body", [0, 8, 0], [body, k.G("head", [0, 9, -4], [head, k.G("ear_l", [-3, 14, -6.5], E(-1)), k.G("ear_r", [3, 14, -6.5], E(1))]), tail]),
      legs(k, [1.8, 4, -2.2], [1.8, 4, 2.4], { w: 2, fur: pelt(O), low: sock, top: 6.6 })])];
  },
  // 검은고양이 — 벌목꾼 고양이: sleek black panther-like cat, slit lime eyes, red plaid neckerchief, hatchet on the back, white-tipped tail
  cat(k) {
    const B = "#2b2834", BL = "#4a4560", RD = "#c8383a", WH = "#f4f0ea", PK = "#e0909f", PL = { plaid: "#7a1c20" }, coat = pelt((x, y) => y > 9.3 ? mix(B, BL, .45) : B, { a: .16 }), dark = pelt("#23202b");
    const body = [k.c("chest", [-2.9, 4.8, -5.6], [2.9, 10, -.6], coat), k.c("loin", [-2.5, 5.2, -1], [2.5, 9.5, 3], coat), k.c("rump", [-2.9, 4.8, 1.6], [2.9, 9.9, 5.4], coat), k.s("shoulder", [2.2, 6, -4.8], [3.4, 9.6, -1.6], coat, [0, 0, 6]),
      k.c("scarf", [-3.2, 8, -6.4], [3.2, 10.2, -3.6], cloth(RD, PL), [16, 0, 0]), k.c("knot", [-1.9, 5.4, -6.9], [1.9, 8.8, -6.1], cloth(RD, PL), [8, 0, 0]), k.c("bib", [-1.1, 4.4, -6.7], [1.1, 6, -6.1], cloth(RD, PL), [8, 0, 0]),
      k.c("haft", [-.5, 9.6, -2.6], [.5, 10.5, 4.6], wood("#9a6a3a"), [0, 12, 0], [0, 10, 1]), k.c("blade", [-1.9, 9.5, -3.4], [1.1, 10.7, -1.2], hard("#b8bec8"), [0, 12, 0], [0, 10, 1])];
    const head = [k.c("skull", [-3.8, 8.6, -9.8], [3.8, 14, -4.4], coat), k.c("crown", [-2.8, 13.6, -8.8], [2.8, 14.7, -5], coat), k.s("cheek", [2.8, 8.2, -8.8], [4.7, 11, -5.8], coat, [0, 20, 14]),
      k.s("muzzle", [.05, 8.6, -10.7], [1.9, 10.2, -9.4], pelt("#3a3546")), k.c("chin", [-1, 8, -10.2], [1, 8.8, -9], dark), k.c("nose", [-.6, 9.9, -10.9], [.6, 10.6, -10], hard(PK)),
      eyes(k, 3.5, 11.6, -10, { w: 2.5, h: 2, iris: "#b9e03a", hi: "#eeff9a", slit: true }), k.s("brow", [1, 12.6, -10.1], [3.7, 13.2, -9], dark, [0, 0, 10]),
      k.s("whisker", [1.8, 9.5, -10.3], [5.4, 9.7, -10.2], flat("#e8e4f0"), [0, -14, 8]), k.s("whisker2", [1.8, 8.9, -10.3], [5, 9.1, -10.2], flat("#e8e4f0"), [0, -14, -6])];
    const E = s => [k.side(s, "ear", [1.3, 13.6, -7.9], [4.1, 16.2, -6.3], ear(coat, PK, "#8a4a5c"), [4, -8, -12], [2.7, 13.8, -7]),
      k.side(s, "ear2", [1.8, 15.9, -7.8], [3.5, 17.5, -6.5], ear(coat, PK, PK), [4, -8, -12], [2.7, 13.8, -7]), k.side(s, "ear3", [2.3, 17.2, -7.5], [3, 18.3, -6.8], dark, [4, -8, -12], [2.7, 13.8, -7])];
    const tail = k.G("tail", [0, 9, 6], [k.c("t1", [-.8, 8.2, 4.8], [.8, 9.8, 9], coat), k.c("t2", [-.75, 8.4, 8.6], [.75, 9.9, 13], coat, [-6, 0, 0], [0, 9, 8.8]),
      k.G("tail_tip", [0, 9.5, 13], [k.c("t3", [-.8, 9.2, 12], [.8, 13.4, 13.6], coat, [14, 0, 0], [0, 9.5, 13]), k.c("t4", [-.95, 13, 12.2], [.95, 16, 14.2], pelt(WH), [4, 0, 0], [0, 9.5, 13])])]);
    return [k.G("root", [0, 0, 0], [k.G("body", [0, 8, 0], [body, k.G("head", [0, 10, -5], [head, k.G("ear_l", [-2, 14, -7.5], E(-1)), k.G("ear_r", [2, 14, -7.5], E(1))]), tail]),
      legs(k, [1.9, 5, -2.8], [1.9, 5, 3.8], { w: 2, fur: coat, low: dark, paw: pelt("#302c3a"), claw: hard("#d8d4e0"), top: 7.4 })])];
  },
  // 밤눈 — 학자 부엉이: horned owl, deep facial discs with glowing amber eyes, round spectacles, mortarboard
  owl(k) {
    const B = "#6a4c32", BD = "#3e2b1c", CR = "#e8d4ae", Y = "#ffb52a", back = plume((x, y, z) => hash(Math.floor(x), Math.floor(y / 1.5), Math.floor(z)) > .84 ? CR : y > 8 ? B : mix(B, BD, .25));
    const breast = plume((x, y) => Math.floor(y * 1.4 + Math.abs(x) * .6) % 3 === 0 ? "#9a7248" : CR, { a: .12 });
    const body = [k.c("torso", [-3.8, 1.4, -2.8], [3.8, 10, 3], back), k.c("breast", [-3, 1.6, -3.7], [3, 9.4, -2.4], breast), k.c("belly", [-2.6, .8, -3], [2.6, 2, 2], breast), k.c("mantle", [-3.2, 6.4, 2], [3.2, 10, 3.9], back, [-8, 0, 0]),
      k.c("tail1", [-2, .8, 2.6], [2, 2, 6.2], plume(BD), [14, 0, 0], [0, 2, 3]), k.c("tail2", [-1.3, .5, 3], [1.3, 1.4, 7.2], plume(B), [14, 0, 0], [0, 2, 3])];
    const head = [k.c("skull", [-4.4, 9.2, -3.8], [4.4, 15.8, 3.4], back), k.c("crown", [-3.4, 15.4, -3], [3.4, 16.6, 2.6], back), k.s("disc", [.2, 10, -4.7], [4.6, 15, -3.4], plume((x, y) => Math.hypot(Math.abs(x) - 2.3, y - 12.6) > 2.1 ? "#9a7248" : CR, { a: .08 }), [0, -8, 0]),
      k.c("beak", [-.75, 11.2, -5.9], [.75, 12.6, -4.3], hard("#e0a23a")), k.c("beak2", [-.5, 10.2, -5.7], [.5, 11.5, -4.6], hard("#b87a24")), k.s("browf", [.4, 14.6, -5.4], [5, 15.8, -3.8], plume(BD), [0, 0, 14], [.4, 15, -4.5]),
      k.s("tuft", [3.2, 15.2, -2.8], [5, 18.2, -1.4], plume(BD), [8, 0, -24], [3.8, 15.4, -2]), k.s("tuft2", [3.6, 17.8, -2.6], [4.5, 19.6, -1.7], plume(B), [8, 0, -24], [3.8, 15.4, -2]),
      k.c("capb", [-2.6, 16.2, -2.4], [2.6, 17.4, 2.2], cloth("#2a2c44")), k.c("board", [-4.2, 17.3, -4], [4.2, 17.9, 3.8], cloth("#34375a", { hem: "#1c1e30" }), [0, 45, 0]), k.c("button", [-.5, 17.8, -.6], [.5, 18.3, .4], hard("#e8c33a")),
      k.c("tass", [-5.2, 17.8, -.35], [0, 18.1, .05], flat("#e8c33a")), k.c("tassel", [-5.5, 14.9, -.6], [-4.8, 18, .3], cloth("#e8c33a", { hem: "#a67b1f" }))];
    const lens = (x, y, z, f, i, j, w, h) => { if (f !== "north") return "#c98a20"; const r = Math.hypot(i - (w - 1) / 2, j - (h - 1) / 2); return r > w / 2 + .3 ? null : r > w / 2 - .9 ? "#c98a20" : r < 1.7 ? K : i + j < w * .62 ? "#fff2b8" : Y; };
    const glowing = k.G("eyes_glow", [0, 14, -4.2], [k.s("lens", [.7, 11, -5.05], [4.1, 14.4, -4.5], lens, [0, -8, 0]), k.c("bridge", [-.9, 12.9, -5.05], [.9, 13.3, -4.8], flat("#c98a20"))]);
    const wing = s => [k.side(s, "w1", [3.6, 5, -2.6], [5, 9.8, 3], back), k.side(s, "w2", [3.8, 2.6, -1.8], [4.8, 5.6, 4], plume((x, y) => Math.floor(y) % 2 ? CR : B)), k.side(s, "w3", [3.9, 1.2, .4], [4.6, 3.4, 5], plume(BD))];
    const L = s => [k.side(s, "shank", [1, .6, -1.9], [2.8, 2, -.2], plume(CR)), ...[0, 1].map(q => k.side(s, "toe" + q, [.8 + q * 1.1, 0, -3.5], [1.7 + q * 1.1, .8, -1], hard("#d8a344"))), ...[0, 1].map(q => k.side(s, "talon" + q, [.95 + q * 1.1, 0, -4.1], [1.55 + q * 1.1, .5, -3.4], hard("#2a2226")))];
    return [k.G("root", [0, 6, 0], [k.G("body", [0, 6, 0], [body, k.G("head", [0, 10, 0], [head, glowing]), k.G("wing_l", [-4, 9, 0], wing(-1)), k.G("wing_r", [4, 9, 0], wing(1))]), k.G("leg_l", [-1.8, 1, -1], L(-1)), k.G("leg_r", [1.8, 1, -1], L(1))])];
  },
  // 젖소 — 방울 젖소: sturdy dairy cow, broad pink muzzle, curved horns, hay-and-daisy crown, golden bell
  cow(k) {
    const WH = "#f6f1e6", BK = "#2c2930", PK = "#eda4ac", PD = "#c77684", HN = "#e8d4a0", G = "#f2c14e", GD = "#b57d1c";
    const pat = (x, y, z) => Math.sin(x * .55 + 1.3) + Math.sin(y * .7 + z * .35) + Math.sin(z * .62 - x * .2 + 2.2) > .3 ? BK : WH, coat = pelt(pat, { a: .1 }), wh = pelt(WH, { a: .1 });
    const body = [k.c("chest", [-4.6, 5.4, -6.2], [4.6, 13.2, -.4], coat), k.c("barrel", [-5, 4.8, -1.6], [5, 13, 4.2], coat), k.c("rump", [-4.5, 5.4, 3.4], [4.5, 13.3, 7], coat), k.c("withers", [-2.6, 12.8, -5.6], [2.6, 13.8, -1], coat),
      k.c("brisket", [-2.8, 4.4, -6.6], [2.8, 9, -4], wh, [8, 0, 0]), k.s("hipb", [2.6, 11, 4.6], [4.9, 13.5, 6.8], coat, [0, 0, -10])];
    const udder = [k.c("bag", [-2.4, 3.2, 1.4], [2.4, 5.2, 5], pelt(PK, { a: .06 })), ...[-1, 1].flatMap(s => [2.2, 4].map((z, q) => k.c("teat" + s + q, [s * 1.2 - .4, 2.2, z - .4], [s * 1.2 + .4, 3.4, z + .4], hard(PD))))];
    const head = [k.c("neck", [-3, 8.4, -7.6], [3, 14.4, -4.4], coat, [18, 0, 0]), k.c("skull", [-3.8, 10, -11.6], [3.8, 16.6, -6], pelt((x, y) => Math.abs(x) < 1.3 || y < 11 ? WH : BK, { a: .1 })), k.c("bridge", [-2.1, 9.8, -13.2], [2.1, 13.4, -11], wh), k.c("muzzle", [-2.9, 8.6, -14.6], [2.9, 11.8, -12], pelt(PK, { a: .07 })),
      k.s("nostril", [.9, 10.2, -14.75], [2, 11.2, -14.4], flat("#8a4552")), k.c("lip", [-2.3, 7.8, -14.1], [2.3, 8.8, -11.6], pelt(PD, { a: .07 })), eyes(k, 4.1, 14, -11.85, { w: 2, h: 2.5, iris: "#5a3418", hi: "#b8784a" }), k.s("lash", [2, 15.2, -12], [4.4, 15.8, -10.6], pelt(BK), [0, 0, -8]),
      k.s("horn", [3, 15.8, -8.8], [5.2, 17.2, -7.4], hard(HN), [0, 0, 14]), k.s("horn2", [4.5, 16.4, -8.7], [5.7, 18.8, -7.5], hard("#d2b87c"), [0, 0, 8]), k.s("horn3", [4.6, 18.4, -8.5], [5.3, 19.8, -7.8], hard("#8a6a42"), [0, 0, 22]),
      k.c("hay", [-3.4, 16.2, -11.4], [3.4, 17.4, -6.6], wood("#e8c04a")), k.c("hay2", [-2.6, 17, -10.4], [2.6, 18, -7.4], wood("#f2d468"), [0, 8, 4]), k.c("tuft", [-1.2, 15, -12], [1.2, 17, -11.2], pelt(BK), [8, 0, 0]),
      ...[[-2.4, 17.4, -11.5], [2, 17.6, -11.6]].flatMap(([x, y, z], q) => [k.c("pet" + q, [x - .9, y - .9, z - .3], [x + .9, y + .9, z + .1], flat(W), [0, 0, 45 * q]), k.c("eyef" + q, [x - .4, y - .4, z - .5], [x + .4, y + .4, z], flat("#ffc928"))])];
    const E = s => [k.side(s, "ear", [3.4, 13.8, -9.2], [7, 15.4, -8], ear(pelt(BK), PK, PD), [0, 0, -16], [3.6, 14.6, -8.6]), k.side(s, "ear2", [6.6, 14, -9], [8, 15.1, -8.2], pelt(BK), [0, 0, -16], [3.6, 14.6, -8.6])];
    const bell = [k.c("collar", [-3.4, 8.8, -7.4], [3.4, 10.2, -4.4], hard("#b8322e"), [18, 0, 0]), k.c("bell", [-1.5, 5.6, -8.4], [1.5, 8.2, -5.8], hard(G, { a: .24 })), k.c("bellrim", [-1.8, 5.1, -8.7], [1.8, 5.9, -5.5], hard(GD)), k.c("clap", [-.5, 4.4, -7.6], [.5, 5.2, -6.6], hard("#7a5414")), k.c("ring", [-.5, 8, -7.6], [.5, 9, -6.7], hard(GD))];
    const tail = [k.c("t1", [-.6, 8, 6.4], [.6, 13, 7.6], coat), k.G("tail_b", [0, 8.2, 7], [k.c("t2", [-.5, 5.4, 6.5], [.5, 8.4, 7.5], wh), k.c("t3", [-1, 3.2, 6], [1, 6, 8], pelt(BK, { a: .22 }))])];
    return [k.G("root", [0, 5.5, 0], [k.G("body", [0, 9, 0], [body, k.G("udder", [0, 4.5, 3], udder), k.G("tail", [0, 12.5, 7], tail, [12, 0, 0]), k.G("head", [0, 12, -5.5], [head, k.G("ear_l", [-5, 14.2, -9.3], E(-1)), k.G("ear_r", [5, 14.2, -9.3], E(1)), k.G("bell", [0, 9, -6], bell),
      k.G("grass_eat", [0, 9, -15], [k.c("g1", [-2.6, 7.6, -15.2], [2.6, 8.4, -14.2], flat("#7cc35a")), k.c("g2", [-1.4, 6.8, -15.4], [1.8, 7.8, -14.6], flat("#5aa03e"), [0, 0, 14])])])]),
      legs(k, [3, 5.5, -3.5], [3, 5.5, 4], { w: 2.9, fur: coat, low: wh, paw: hard("#4a3c34"), hoof: true, top: 8.4, lean: 4 }, { lean: -8 })])];
  },
};
