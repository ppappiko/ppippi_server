// 말랑 친구들: our own small round pets (concept models, preview only until approved)
//   node dev/art/make-buddy-pets.mjs   -> preview/buddies/*.bbmodel, then preview-pets.mjs with PET_DIR / OUT_DIR = preview/buddies
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Kit, K, W, mix, shade, hash, cloth, hard, faces, side } from "./pets/kit.mjs";
const OUT = path.join(path.dirname(fileURLToPath(import.meta.url)), "preview/buddies");
/** plush skin: soft light from above, faint speckles, no hard rims */
const soft = (col, { a = .035 } = {}) => (x, y, z, f, i, j, w, h) => {
  let c = typeof col === "function" ? col(x, y, z, f) : col; if (!c) return null;
  const v = f === "up" ? .07 : f === "down" ? -.2 : .05 - .13 * j / Math.max(1, h - 1);
  return shade(c, v + (hash(i >> 1, j >> 1, f.length + w) - .5) * a);
};
/** rounded lump: three boxes, each full size along one axis only */
const blob = (k, n, [x, y, z], [a, b, c], p, q = .74) => [[1, q, q], [q, 1, q], [q, q, 1], [.88, .88, .88]].map((m, i) => k.c(n + i, [x - a * m[0], y - b * m[1], z - c * m[2]], [x + a * m[0], y + b * m[1], z + c * m[2]], p));
/** sprite block on the front of the face, '.' = see-through */
const sprite = (k, n, x, y, z, rows, pal, u = .5, depth = .35) => { const w = rows[0].length * u, h = rows.length * u;
  return k.c(n, [x - w / 2, y - h / 2, z - depth], [x + w / 2, y + h / 2, z], (px, py, pz, f, i, j) => f === "north" ? pal[rows[Math.min(rows.length - 1, j)][rows[0].length - 1 - Math.min(rows[0].length - 1, i)]] ?? null : null); };
const flip = r => r.map(s => [...s].reverse().join(""));

const PETS = {
  // 새싹이: a sprouting seed. Leaf ears, a flower bud on its stem, still wearing half of its striped seed shell, watering can in hand
  saessak(k) {
    const G = "#c4efb0", GL = "#eefadc", LF = "#7fd06a", LD = "#5fb455", SH = "#a8703f", SD = "#7a4c2a", PK = "#ff9fb4";
    const skin = soft((x, y, z, f) => f === "north" && Math.abs(x) < 3.4 && y > 6.2 && y < 11 ? GL : G);
    const shell = (x, y, z, f, i, j, w, h) => { const c = Math.floor(Math.abs(x) + (f === "east" || f === "west" ? Math.abs(z) : 0)) % 3 === 0 ? SD : SH; return shade(c, (j === 0 ? .2 : .05) - .2 * j / h + (hash(i, j, 3) - .5) * .06); };
    const leaf = (x, y, z, f, i, j, w, h) => { const v = Math.abs((f === "north" || f === "south" ? j / h : j / h) - .5) < .09; return shade(v ? "#d2f0a0" : (i + j) % 5 === 0 ? LD : LF, f === "up" ? .1 : f === "down" ? -.22 : .02); };
    const head = [blob(k, "head", [0, 9, 0], [5.4, 4.2, 4.8], skin), k.c("top", [-2.6, 12.6, -2.4], [2.6, 13.9, 2.4], skin),
      sprite(k, "eye_l", -2.4, 8.9, -4.8, [".kkk.", "kwwkk", "kwkkk", "kkkkk", "kkiik", ".kkk."], { k: "#23301f", w: W, i: "#6fae4a" }, .45), sprite(k, "eye_r", 2.4, 8.9, -4.8, [".kkk.", "kwwkk", "kwkkk", "kkkkk", "kkiik", ".kkk."], { k: "#23301f", w: W, i: "#6fae4a" }, .45),
      k.s("blush", [2.8, 6.7, -4.95], [4.3, 7.5, -4.6], soft(PK)), sprite(k, "mouth", 0, 7.5, -4.8, ["k..k", ".kk."], { k: "#3a4a30" })];
    const ear = s => [k.side(s, "leaf1", [4.4, 9.8, -1.6], [8, 10.7, 1.8], leaf, [0, 0, 24], [4.4, 10.2, 0]), k.side(s, "leaf2", [7, 9.9, -2.1], [11, 10.6, 2.3], leaf, [0, 0, 8], [6.4, 11, 0]), k.side(s, "leaf3", [10.6, 10, -1.2], [12.6, 10.5, 1.4], leaf, [0, 0, 2], [6.4, 11.4, 0])];
    const sprout = [k.c("stem", [-.45, 13.6, -.45], [.45, 17, .45], soft(LF), [0, 0, 6], [0, 13.6, 0]), k.c("bud", [-1.5, 16.4, -1.5], [1.1, 19, 1.1], soft((x, y) => y > 18.2 ? "#ffd0dc" : "#ff9cba"), [0, 45, 6]), k.c("budt", [-.95, 18.8, -.95], [.55, 19.9, .55], soft("#ffe3ea"), [0, 45, 6]),
      ...[-1, 1].map(s => k.c("sepal" + s, [s < 0 ? -2.7 : 0, 16, -.7], [s < 0 ? -.2 : 2.4, 16.7, .7], leaf, [0, 0, s * 24], [-.2, 16.2, 0]))];
    const body = [blob(k, "belly", [0, 4, 0], [3.7, 3.1, 3.3], skin), k.c("shell", [-3.9, 1.1, -3.5], [3.9, 4, 3.5], shell), k.c("shellb", [-3.2, .6, -2.9], [3.2, 1.4, 2.9], shell), ...[-2.6, 0, 2.6].map((x, i) => k.c("tooth" + i, [x - .9, 3.6, -3.6], [x + .9, 4.9, -3.1], shell, [0, 0, 45])),
      k.s("strap", [1.6, 3.8, -3.65], [2.4, 6.4, -3.1], shell), k.s("button", [1.6, 4.1, -3.95], [2.4, 4.9, -3.5], hard("#ffd35a"))];
    const can = [k.c("can", [-6.9, 2.4, -4.9], [-4.1, 4.9, -2.3], hard("#6fb7e6")), k.c("canrim", [-7.1, 4.6, -5.1], [-3.9, 5.2, -2.1], hard("#9ad4f6")), k.c("spout", [-6, 3.2, -7.6], [-5.2, 4, -4.6], hard("#6fb7e6"), [26, 0, 0], [-5.6, 3.4, -4.7]), k.c("rose", [-6.4, 4.4, -8.1], [-4.8, 5.9, -7.3], hard("#9ad4f6"), [26, 0, 0]), k.c("handle", [-5.8, 5, -4], [-5.2, 6.4, -3.2], hard("#4a8fc0"))];
    return [k.G("root", [0, 0, 0], [k.G("body", [0, 4, 0], [body, k.G("head", [0, 6, 0], [head, k.G("ear_l", [-4.4, 10, 0], ear(-1)), k.G("ear_r", [4.4, 10, 0], ear(1)), k.G("sprout", [0, 13.6, 0], sprout)]),
      k.G("arm_l", [-3.4, 5, -1], [k.c("arm_l1", [-5.9, 3.9, -3.4], [-3, 5.6, -1.6], skin, [0, -20, 20]), can]), k.G("arm_r", [3.4, 5, -1], [k.c("arm_r1", [3, 3.6, -2], [5.6, 5.3, -.2], skin, [0, 0, -34], [3.4, 5, -1])]), k.G("tail", [0, 2, 3], [k.c("root1", [-.6, 1.6, 3], [.6, 2.8, 5.4], soft("#e8d6b0"), [-14, 0, 0]), k.c("root2", [-.4, 2.4, 5], [.4, 3.8, 6], soft("#e8d6b0"), [-14, 0, 0])])]),
      k.G("leg_l", [-1.8, 1, 0], [k.c("foot_l", [-3, 0, -2.4], [-.7, 1.4, 1.2], skin)]), k.G("leg_r", [1.8, 1, 0], [k.c("foot_r", [.7, 0, -2.4], [3, 1.4, 1.2], skin)])])];
  },

  // 푸딩이: a wobbly custard pudding. Caramel hair running down, whipped cream and a cherry, ruffled baking cup, spoon on its back
  puding(k) {
    const C = "#ffe08a", CL = "#fff0b8", CA = "#a8581e", CD = "#7c3a12", CR = "#fffaf0";
    const cust = soft((x, y, z, f) => f === "north" && Math.abs(x) < 4 && y > 4 && y < 9 ? mix(C, CL, .55) : C);
    const cara = (x, y, z, f, i, j, w, h) => shade(f === "up" && hash(i >> 1, j >> 1, 5) > .86 ? "#d88a42" : f !== "up" && j === 0 ? "#cf7c36" : CA, f === "up" ? .1 : f === "down" ? -.2 : .02 - .14 * j / h);
    const ruff = (x, y, z, f, i, j, w, h) => shade((i >> 1) % 2 ? "#f7b6c4" : "#fff4ee", f === "down" ? -.2 : j === 0 ? .1 : -.08 * j / h);
    const body = [k.c("b0", [-5.4, 1.4, -4.7], [5.4, 4.6, 4.7], cust), k.c("b0s", [-6, 1.6, -3.7], [6, 4.4, 3.7], cust), k.c("b1", [-5, 4.2, -4.4], [5, 7.6, 4.4], cust), k.c("b1s", [-5.5, 4.2, -3.5], [5.5, 7.4, 3.5], cust), k.c("b2", [-4.5, 7.2, -4], [4.5, 10.4, 4], cust), k.c("b2s", [-4.95, 7.2, -3.2], [4.95, 10.2, 3.2], cust),
      k.c("cup", [-5.7, .8, -5], [5.7, 2.6, 5], ruff), k.c("cups", [-6.3, .8, -4], [6.3, 2.4, 4], ruff)];
    const drips = [[-3.8, 2.6], [-1.6, 1.3], [.9, 1.7], [3.2, 3.2]];
    const head = [k.c("ca0", [-4.75, 9.8, -4.25], [4.75, 11.6, 4.25], cara), k.c("ca0s", [-5.2, 9.9, -3.4], [5.2, 11.4, 3.4], cara), k.c("ca1", [-3.8, 11.4, -3.4], [3.8, 12.3, 3.4], cara),
      ...drips.flatMap(([x, l], i) => [k.c("drip" + i, [x - .9, 10 - l, -4.5], [x + .9, 10.2, -4], cara), k.c("dripb" + i, [-x - .9, 10 - l * .9, 4], [-x + .9, 10.2, 4.5], cara)]), ...[-1.8, 1.4].flatMap((z, i) => k.s("drips" + i, [4.9, 8 - i * 1.4, z - .8], [5.35, 10.2, z + .8], cara)),
      k.c("cr1", [-2.5, 12, -2.5], [2.5, 13.5, 2.5], soft(CR), [0, 10, 0]), k.c("cr2", [-1.9, 13.2, -1.9], [1.9, 14.6, 1.9], soft(CR), [0, 35, 0]), k.c("cr3", [-1.2, 14.4, -1.2], [1.2, 15.5, 1.2], soft(CR), [0, 60, 0]),
      ...[0, 1, 2, 3, 4, 5].map(i => { const a = i * Math.PI / 3; return k.c("puff" + i, [Math.cos(a) * 2.5 - .9, 12, Math.sin(a) * 2.5 - .9], [Math.cos(a) * 2.5 + .9, 13.4, Math.sin(a) * 2.5 + .9], soft(CR), [0, i * 30, 0]); }),
      blob(k, "cherry", [.2, 16.7, 0], [1.5, 1.4, 1.5], soft((x, y, z, f) => f !== "down" && x < -.2 && y > 17.1 ? "#ff9a9a" : "#e0323c")), k.c("stalk", [.1, 17.9, -.2], [.5, 20.6, .2], soft("#6a8a3a"), [0, 0, -18], [.3, 18, 0]), k.c("cleaf", [1, 19.6, -.7], [3.1, 20.1, .7], soft("#6cb04a"), [0, 0, -12])];
    const face = [sprite(k, "eye_l", -2.5, 6.7, -4.4, [".kkk.", "k...k", "k...k"], { k: "#5a2f1a" }), sprite(k, "eye_r", 2.5, 6.7, -4.4, [".kkk.", "k...k", "k...k"], { k: "#5a2f1a" }), k.s("blush", [3, 4.9, -4.95], [4.7, 5.8, -4.3], soft("#ffa07e")), sprite(k, "mouth", 0, 5.4, -4.4, ["kkkk", "krrk", ".kk."], { k: "#5a2f1a", r: "#f26a6a" })];
    const spoon = [k.c("sp1", [-.5, 2.6, 5.2], [.5, 9.6, 5.9], hard("#d6dce6"), [0, 0, 32]), k.c("sp2", [-1.6, 9, 5], [1.6, 12.6, 6.1], hard("#e8edf4"), [0, 0, 32], [0, 6.1, 5.5]), k.c("sp3", [-1.05, 9.6, 6], [1.05, 12, 6.2], hard("#b4bcca"), [0, 0, 32], [0, 6.1, 5.5])];
    return [k.G("root", [0, 0, 0], [k.G("body", [0, 1, 0], [body, spoon, k.G("head", [0, 9, 0], [head]), k.G("face", [0, 6, -4], face),
      k.G("arm_l", [-5, 6, -1], [k.c("arm_l1", [-7.2, 4.4, -2.4], [-4.6, 6.2, -.6], cust, [0, 0, 30], [-5, 6, -1])]), k.G("arm_r", [5, 6, -1], [k.c("arm_r1", [4.6, 5.2, -2.4], [7.4, 7, -.6], cust, [0, 0, 34], [5, 6, -1])])]),
      k.G("leg_l", [-2.4, 1, 0], [k.c("foot_l", [-3.6, 0, -3.4], [-1.2, 1.2, .6], cust)]), k.G("leg_r", [2.4, 1, 0], [k.c("foot_r", [1.2, 0, -3.4], [3.6, 1.2, .6], cust)])])];
  },

  // 별콩이: a star candy. Five soft points, sugar sprinkles, a twisted wrapper bow behind and a tiny star wand
  byeolkong(k) {
    const L = "#c9b2ff", LL = "#e9ddff", TIP = "#ffc4e6", Y = "#ffd84f", MT = "#8fe6da";
    const skin = soft((x, y, z, f) => { const r = Math.hypot(x, y - 7.4); return r > 6.6 ? TIP : r > 5.6 ? mix(L, TIP, .5) : f === "north" && r < 3.6 ? LL : L; });
    const wrap = (x, y, z, f, i, j, w, h) => shade((i + j >> 1) % 3 === 0 ? W : MT, f === "down" ? -.2 : -.1 * j / h);
    const point = (n, a, len, w) => { const R = [0, 0, a], o = [0, 7.4, 0];   // built upwards from the middle, then turned round it
      return [k.c(n + "a", [-w, 9, -2.9], [w, 7.4 + len * .56, 2.9], skin, R, o), k.c(n + "b", [-w * .7, 7.4 + len * .5, -2.4], [w * .7, 7.4 + len * .8, 2.4], skin, R, o), k.c(n + "c", [-w * .38, 7.4 + len * .76, -1.8], [w * .38, 7.4 + len, 1.8], skin, R, o)]; };
    const core = [blob(k, "core", [0, 7.4, 0], [4.7, 4.5, 3.9], skin, .8)];
    const sp = [["#ff7fa8", -3.4, 10.4, 30], ["#ffe066", 3.1, 10.6, -40], ["#7fd8ff", -3.6, 4.6, -30], ["#8fe6a0", 3.4, 4.5, 25], ["#ffb36b", .4, 11.6, 80]].map(([c, x, y, a], i) => k.c("sprk" + i, [x - .75, y - .25, -3.75], [x + .75, y + .25, -3], soft(c), [0, 0, a]));
    const eye = ["kkkk", "kwwk", "kwik", "kiik", "kyyk", ".kk."], pal = { k: "#33264f", w: W, i: "#7a5ad0", y: "#ff9fe0" };
    const face = [sprite(k, "eye_l", -2.1, 8, -3.9, eye, pal), sprite(k, "eye_r", 2.1, 8, -3.9, eye, pal), k.s("blush", [2.6, 5.7, -4.05], [4, 6.4, -3.6], soft("#ff94bd")), sprite(k, "mouth", 0, 6.3, -3.9, ["k.k.k", ".k.k."], { k: "#4a3466" })];
    const bow = s => [k.side(s, "bow1", [.6, 6.4, 3.4], [3.2, 8.8, 5], wrap, [0, -24, 0], [0, 7.6, 4]), k.side(s, "bow2", [2.8, 5.4, 3.6], [5.6, 9.8, 4.8], wrap, [0, -24, 0], [0, 7.6, 4]), k.side(s, "bow3", [5.2, 4.6, 3.8], [6.4, 10.6, 4.6], wrap, [0, -24, 0], [0, 7.6, 4])];
    const S = [[0, 1], [-1.7, 0], [1.7, 0], [-1, -1.7], [1, -1.7]];
    const wand = [k.c("stick", [7.4, 5.4, -3.4], [8, 12, -2.8], hard("#fff0f6")), k.c("star0", [6.3, 12, -3.8], [9.1, 14.6, -2.4], soft(Y)), ...S.map(([x, y], i) => k.c("star" + (i + 1), [7.7 + x - .7, 13.2 + y - .6, -3.6], [7.7 + x + .7, 13.2 + y + (i ? .7 : 1.6), -2.6], soft(i % 2 ? "#ffe88a" : Y)))];
    return [k.G("root", [0, 0, 0], [k.G("body", [0, 7.4, 0], [core, sp, point("top", 0, 9.6, 3), k.G("face", [0, 7, -3.9], face), k.G("tail", [0, 7.6, 4], [k.c("knot", [-1, 6.6, 3.4], [1, 8.6, 5.2], soft(Y)), bow(-1), bow(1)]),
      k.G("arm_l", [-3, 8, 0], point("arml", 74, 8.8, 2.5)), k.G("arm_r", [3, 8, 0], [point("armr", -74, 8.8, 2.5), wand])]), k.G("leg_l", [-2, 5, 0], point("legl", 146, 8.6, 2.6)), k.G("leg_r", [2, 5, 0], point("legr", -146, 8.6, 2.6))])];
  },
};
for (const [n, f] of Object.entries(PETS)) { const k = new Kit(n), tree = f(k); console.log(n, k.write(tree, path.join(OUT, n + ".bbmodel")), "cubes"); }
