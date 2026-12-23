// 착용 장신구 3D 파츠 (목걸이·귀걸이·팔찌 x 기본·깊은 어둠·통곡의 왕좌·비탄의 군주):  node dev/art/make-accessories-3d.mjs [--apply]
// 아이템 아이콘(make-item-icons.mjs)과 같은 모양. --apply 가 없으면 dev/art/preview/accessories3d 에만 만든다.
// 좌표: 마네킹 전체(발 0 ~ 머리 32, 가운데 x=8, 앞=+z). 이름 끝 _head/_rarm 이 뼈를 고르고, glow 가 들어가면 어두운 곳에서도 빛난다.
// "_armored" 는 갑옷 위로 1칸 나온 버전. (예전 make-accessories.py 의 착용 파츠를 대신함)
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Kit } from "./pets/kit.mjs";
import { writePng } from "./class-icons/pngio.mjs";
import { render, sheet, mannequin, worn, cam } from "./lib-render3d.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), APPLY = process.argv.includes("--apply");
const PV = path.join(here, "preview/accessories3d"), ROOT = APPLY ? path.join(here, "../pipi-travel/assets/pipitravel") : path.join(PV, "assets");
const PARTS = path.join(ROOT, "armor_parts"), TEX = path.join(ROOT, "textures/models/armor/parts");
for (const d of [PV, PARTS, TEX]) fs.mkdirSync(d, { recursive: true });

// ---------------------------------------------------------------- 색 (아이콘과 같은 계열, [어두움 … 밝음] 5색)
const GOLD = ["#8a4a0a", "#c07c14", "#eeb02a", "#fdd850", "#fff6b0"], SILVER = ["#5d5c80", "#8786a8", "#b1b1cc", "#d9d9ec", "#ffffff"], IRON = ["#5e5e64", "#85858c", "#adadb4", "#dadade", "#ffffff"];
const AMBER = ["#a04a08", "#cf700f", "#ee9a22", "#fdc24b", "#ffeb9f"], AME = ["#43177a", "#5f27a8", "#8040d0", "#a76cec", "#dcbcff"], SCULK = ["#0a1c26", "#10303c", "#184654", "#22606e", "#3a8a94"], SOUL = ["#0b7a86", "#14a8b0", "#2cd6d6", "#86f6ee", "#e6fffb"];
const TEAR = ["#2c57b4", "#4583e0", "#6fb0fa", "#b0dcff", "#ffffff"], GHOST = ["#8584b0", "#b0b2d4", "#d4d6ec", "#eceef9", "#ffffff"], ROYAL = ["#3a1466", "#56209a", "#7a36cc", "#a466ee", "#dab4ff"], BONE = ["#8a8296", "#b9aec8", "#dcd4e2", "#f2eef6", "#ffffff"];
/** 작은 금속·보석 면: 왼쪽 위 밝게, 오른쪽 아래 어둡게 */
const m = (r) => (x, y, z, f, i, j, w, h) => {
  let v = f === "up" ? 3 : f === "down" ? 0 : 2 - .8 * (j / Math.max(1, h - 1)) + (w < 3 ? .6 : 0);
  if (w > 1 && i === 0) v += 1; if (h > 1 && j === 0) v += 1; if (w > 2 && i === w - 1) v -= 1; if (h > 2 && j === h - 1) v -= .8; if (w > 4 && (i + j) % 7 === 3) v += .8;
  return r[Math.max(0, Math.min(4, Math.round(v)))];
};
/** 글자 그림을 한 면에 그대로(정면에서 본 왼쪽부터), 나머지 면은 base */
const pic = (rows, pal, face, base) => (x, y, z, f, i, j, w, h) => {
  if (f !== face) return base(x, y, z, f, i, j, w, h);
  return pal[rows[Math.min(rows.length - 1, Math.floor(j * rows.length / h))][Math.min(rows[0].length - 1, Math.floor(i * rows[0].length / w))]] ?? base(x, y, z, f, i, j, w, h);
};
const MASK = ["wwwwwwwwwwww", "wwwwwwwwwwww", "wwwddwwddwww", "wwdddwwdddww", "wdddwwwwdddw", "wdddwwwwdddw", "wwttwwwwttww", "wwttwddwttww", "wwttddddttww", "wwttddddttws", "wsttwddwttss", "ssswwwwwwsss"];
const MASKP = { w: GHOST[3], s: GHOST[1], d: "#2a0d4c", t: TEAR[2] };
const SKULL = ["wwwwwwwwww", "wwwwwwwwww", "wEEEwwEEEw", "wEvEwwEvEw", "wEEEwwEEEw", "wwwwEEwwws", "swwwwwwwss", "xwdwdwdwxx", "xwdwdwdwxx"], SKULLP = { w: BONE[3], s: BONE[1], E: "#2a0d4c", v: "#e2a8ff", d: "#5a4a70", x: "#2a0d4c" };
const EYE = ["sswwwwwwss", "swwvvvvwws", "wwvvddvvww", "wwvvddvvww", "swwvvvvwws", "sswwwwwwss"], EYEP = { w: GHOST[4], s: SILVER[0], v: ROYAL[3], d: "#1c0836" };
const RIB = ["kkkkkkkkkkkk", "kbbkkggkkbbk", "kkkkgGGgkkkk", "kbbkGWWGkbbk", "kkkkGWWGkkkk", "kbbkgGGgkbbk", "kkkkkggkkkkk", "kkbbkkkkbbkk", "kkkkkkkkkkkk"], RIBP = { b: BONE[2], g: SOUL[0], G: SOUL[2], W: SOUL[4] };

// ---------------------------------------------------------------- 크기: 목걸이 장식·귀걸이를 기준점에서 줄인다 (사슬은 길이 그대로 굵기만)
const BRA = { basic: .66, deep: .6, sorrow: .62, lord: .58, ahamkara: .6 }, PEND = { basic: .72, deep: .62, sorrow: .66, lord: .6, ahamkara: .62 }, EAR = { basic: .66, deep: .6, sorrow: .62, lord: .58, ahamkara: .6, warden: .58 }, PENDTOP = 22.1;
function shrink(id, n, from, to, o) {
  const [, slot, set] = id.split("_"), sc = (p, a, s) => p.map((v, i) => a[i] + (v - a[i]) * (Array.isArray(s) ? s[i] : s));
  if (slot === "earring") { const e = 8 + (from[0] < 8 ? -1 : 1) * (4 + o * .95), a = [e, 27.2 + o, 8]; return { from: sc(from, a, EAR[set]), to: sc(to, a, EAR[set]) }; }
  if (slot === "bracelet") {                                                             // 팔에 닿는 안쪽은 그대로, 바깥 두께·높이·장식만 줄인다
    const s = BRA[set], lo = [-o, 0, 6 - o], hi = [4 + o, 0, 10 + o], a = [...from], b = [...to], ring = /^(band|vein|rim|line)/.test(n), side = to[0] <= -.45 - o + .01 && !/^spike/.test(n);
    const out = (v, i) => v < lo[i] ? lo[i] - (lo[i] - v) * s : v > hi[i] ? hi[i] + (v - hi[i]) * s : v;
    for (const i of [0, 2]) {
      if (i === 2 && side && !ring) { a[2] = 8 + (from[2] - 8) * s; b[2] = 8 + (to[2] - 8) * s; }
      else if (!ring && from[i] >= lo[i] && to[i] <= hi[i]) { const c = (from[i] + to[i]) / 2; a[i] = c + (from[i] - c) * s; b[i] = c + (to[i] - c) * s; }
      else { a[i] = out(from[i], i); b[i] = out(to[i], i); }
    }
    a[1] = 13.6 + (from[1] - 13.6) * s; b[1] = 13.6 + (to[1] - 13.6) * s; return { from: a, to: b };
  }
  if (slot !== "necklace" || /^(strap|back)$/.test(n)) return { from, to };
  const f = 10 + o * 1.05, c = from.map((v, i) => (v + to[i]) / 2);
  if (n === "link" || n === "bead") { const s = n === "bead" ? .62 : .8, a = [c[0], c[1], f]; return { from: sc(from, a, [s, n === "bead" ? s : 1, s]), to: sc(to, a, [s, n === "bead" ? s : 1, s]) }; }
  const s = PEND[set], a = [8, PENDTOP, f]; return { from: sc(from, a, s), to: sc(to, a, s) };
}
// ---------------------------------------------------------------- 파츠 쓰기
const out = {};
function part(id, build) {
  for (const armored of [false, true]) {
    const name = id + (armored ? "_armored" : ""), k = new Kit(name, { T: 256, D: 7 });
    const box = (n, from, to, paint, rot) => { ({ from, to } = shrink(id, n, from, to, armored ? 1 : 0)); k.c(n, from, to, typeof paint === "function" ? paint : m(paint)); const e = k.elements.at(-1); delete e.origin; delete e.uuid; delete e.type; delete e.rotation; if (rot) e.rotation = { axis: rot[0], angle: rot[1], origin: rot[2] }; };
    build(box, armored ? 1 : 0);
    const els = k.elements.map((e) => ({ ...e, faces: Object.fromEntries(Object.entries(e.faces).map(([f, v]) => [f, { uv: v.uv.map((n) => n * 16 / k.T), texture: "#0" }])) }));
    fs.writeFileSync(path.join(PARTS, name + ".json"), JSON.stringify({ texture_size: [k.T, k.T], elements: els })); fs.writeFileSync(path.join(TEX, name + ".png"), writePng(k.px, k.T, k.T));
    out[name] = { els, tex: { w: k.T, h: k.T, px: k.px } };
  }
  console.log(id, out[id].els.length + "조각");
}
/** 목줄: 어깨 너머로 넘어가 가슴으로 모이는 사슬. ey = 끝 높이, 구슬 2쌍. f = 가슴 앞면 */
function chain(box, o, r, beads, ey = 21.6, ex = 1.7) {
  ex = beads ? .95 : .6; ey = 21.75;                                                     // 작아진 장식의 윗모서리에 닿게
  const f = 10 + o * 1.05, top = 24 + o;
  for (const s of [-1, 1]) {
    const X = (x) => 8 + s * x, bx = (n, x0, x1, y0, y1, z0, z1, p, rot) => box(n, [Math.min(X(x0), X(x1)), y0, z0], [Math.max(X(x0), X(x1)), y1, z1], p, rot);
    bx("strap", 2.9, 3.6, top, top + .5, 5.8 - o, f + .5, r); bx("back", 2.9, 3.6, top - 1.6, top + .5, 5.5 - o, 6 - o, r);
    const n = 8, y0 = top - .1;
    for (let i = 0; i < n; i++) {                                                       // 사슬 고리: 한 칸은 넓게, 한 칸은 좁게
      const t = (i + .5) / n, x = 3.25 + (ex - 3.25) * t * t, y = y0 + (ey - y0) * t, w = i % 2 ? .24 : .36, h = (y0 - ey) / n / 2 + .06;
      bx("link", x - w, x + w, y - h, y + h, f, f + (i % 2 ? .36 : .5), r);
    }
    if (beads) for (const [t, dz] of [[.42, 0], [.8, .07]]) { const x = 3.25 + (ex - 3.25) * t * t, y = y0 + (ey - y0) * t; bx("bead", x - .5, x + .5, y - .5, y + .5, f + .1, f + 1 + dz, beads); }
  }
  return f;
}
/** 머리 양옆(s = -1 오른쪽 귀, 1 왼쪽 귀). b(이름, 바깥으로 x0~x1, y0~y1, 앞뒤 z0~z1) */
const ears = (box, o, fn) => { for (const s of [-1, 1]) { const e = 4 + o * .95, X = (x) => 8 + s * (e + x); fn((n, x0, x1, y0, y1, z0, z1, p, rot) => box(n + "_head", [Math.min(X(x0), X(x1)), y0 + o, z0], [Math.max(X(x0), X(x1)), y1 + o, z1], p, rot && (rot[0] === "x" ? ["x", rot[1], [8, rot[2][0], rot[2][1]]] : rot))); } };
/** 오른팔 고리 (팔 x 0~4, z 6~10) */
const band = (box, o, y0, y1, r, t = .5, n = "band") => {
  box(n + "_rarm", [-t - o, y0, 10 + o], [4 + t + o, y1, 10 + t + o], r); box(n + "_rarm", [-t - o, y0, 6 - t - o], [4 + t + o, y1, 6 - o], r);
  box(n + "_rarm", [-t - o, y0, 6 - o], [-o, y1, 10 + o], r); box(n + "_rarm", [4 + o, y0, 6 - o], [4 + t + o, y1, 10 + o], r);
};
/** 팔찌 바깥쪽(몸 반대편)에 붙는 장식. u = 앞뒤 위치(8 가운데), d = 튀어나온 두께 */
const outer = (box, o) => (n, u0, u1, y0, y1, d0, d1, p, rot) => box(n + "_rarm", [-.5 - o - d1, y0, u0], [-.5 - o - d0, y1, u1], p, rot);
/** 워든 뿔: 가로 조각 + 위로 솟은 조각 */
const horns = (put, c, y, w) => { for (const s of [-1, 1]) { put(c + s * w, c + s * (w + 1.1), y, y + .5); put(c + s * (w + .7), c + s * (w + 1.2), y + .4, y + 1.8); put(c + s * (w + 1.1), c + s * (w + 1.7), y + .9, y + 1.3); } };
const mm = (a, b) => [Math.min(a, b), Math.max(a, b)];

// ---------------------------------------------------------------- 기본
part("acc_necklace_basic", (box, o) => { const f = chain(box, o, GOLD, null, 21.9, 1.1);
  box("set", [6.7, 19.2, f + .1], [9.3, 22.2, f + .7], GOLD); box("gem", [7.1, 19.6, f + .6], [8.9, 21.8, f + 1.3], AMBER); box("hi_glow", [7.3, 21, f + 1.25], [7.7, 21.5, f + 1.35], ["#ffffff", "#ffffff", "#ffffff", "#ffffff", "#ffffff"]); box("tip", [7.6, 18.7, f + .2], [8.4, 19.3, f + .7], GOLD); });
part("acc_earring_basic", (box, o) => ears(box, o, (b) => { b("stud", 0, .5, 27, 27.8, 7.6, 8.4, GOLD); b("hook", .1, .42, 26.2, 27.1, 7.8, 8.2, GOLD); b("cap", 0, .8, 25.9, 26.4, 7.4, 8.6, GOLD); b("gem", -.05, .95, 24.7, 26, 7.3, 8.7, AME); b("gem2", .1, .8, 24.2, 24.8, 7.6, 8.4, AME); }));
part("acc_bracelet_basic", (box, o) => { band(box, o, 13.2, 14.6, IRON); const a = outer(box, o); a("set", 6.9, 9.1, 12.8, 15, 0, .4, IRON); a("gem", 7.3, 8.7, 13.2, 14.6, .3, .9, AME); for (const z of [6.2, 9.2]) a("stud", z, z + .6, 13.6, 14.2, 0, .4, AME); box("front_rarm", [1.6, 13.5, 10.4 + o], [2.4, 14.3, 10.8 + o], AME); });

// ---------------------------------------------------------------- 깊은 어둠: 스컬크 + 워든의 뿔과 심장
part("acc_necklace_deep", (box, o) => { const f = chain(box, o, SCULK, SOUL, 21.8);
  box("plate", [6.1, 18.6, f + .1], [9.9, 22.2, f + .9], pic(RIB, RIBP, "south", m(SCULK))); box("low", [6.8, 17.9, f + .1], [9.2, 18.7, f + .7], SCULK); box("heart_glow", [7.4, 19.6, f + .8], [8.6, 21.2, f + 1.3], SOUL);
  horns((x0, x1, y0, y1) => { const [a, b] = mm(x0, x1); box("horn_glow", [a, y0, f + .2], [b, y1, f + .7], SOUL); }, 8, 20.6, 1.9); });
part("acc_earring_deep", (box, o) => ears(box, o, (b) => { b("stud", 0, .6, 27.2, 28, 7.5, 8.5, SCULK); b("cap", 0, .9, 26.4, 27.3, 7.2, 8.8, SCULK);
  for (const s of [-1, 1]) { const [a, c] = mm(8 + s * .8, 8 + s * 1.6), [d, e] = mm(8 + s * 1.3, 8 + s * 1.7); b("horn_glow", .2, .6, 26.7, 27.1, a, c, SOUL); b("horn_glow", .2, .6, 27, 28, d, e, SOUL); }
  b("shard", .05, .85, 25, 26.5, 7.4, 8.6, SCULK); b("shard_glow", .3, 1, 24.9, 26.3, 7.7, 8.2, SOUL); b("tip", .2, .7, 24.2, 25.1, 7.7, 8.3, SOUL); }));
part("acc_bracelet_deep", (box, o) => { band(box, o, 12.8, 14.8, SCULK); band(box, o, 13.6, 14, SOUL, .6, "vein_glow"); const a = outer(box, o);
  a("plate", 6.2, 9.8, 12.1, 15.4, 0, .7, pic(RIB, RIBP, "west", m(SCULK))); a("heart_glow", 7.4, 8.6, 13.1, 14.6, .6, 1.1, SOUL); horns((x0, x1, y0, y1) => { const [p, q] = mm(x0, x1); a("horn_glow", p, q, y0, y1, .1, .6, SOUL); }, 8, 14.4, 1.7); });

// ---------------------------------------------------------------- 통곡의 왕좌: 우는 가면, 초승달과 눈물, 우는 눈
const tearD = (put, c, top, s = 1) => { put("tear", c - .25 * s, c + .25 * s, top - .5 * s, top); put("tear", c - .5 * s, c + .5 * s, top - 1.5 * s, top - .45 * s); };
part("acc_necklace_sorrow", (box, o) => { const f = chain(box, o, SILVER, TEAR, 22);
  box("mask", [6.3, 18.7, f + .1], [9.7, 22.3, f + 1], pic(MASK, MASKP, "south", m(GHOST))); box("chin", [7, 18.1, f + .2], [9, 18.8, f + .9], GHOST); for (const x of [6.9, 8.5]) { box("brow", [x - .2, 21.5, f + .9], [x + .8, 21.8, f + 1.2], GHOST); box("cry_glow", [x + .05, 18.9, f + .95], [x + .5, 20.6, f + 1.15], TEAR); }
  tearD((n, x0, x1, y0, y1) => box(n + "_glow", [x0, y0, f + .3], [x1, y1, f + 1], TEAR), 8, 18.2); });
part("acc_earring_sorrow", (box, o) => ears(box, o, (b) => { b("stud", 0, .5, 27.5, 28.2, 7.6, 8.4, SILVER); b("drop", .1, .42, 26.2, 27.6, 7.8, 8.2, SILVER); b("jewel", 0, .75, 26.6, 27.2, 7.7, 8.3, AME);
  b("moon", .05, .65, 25.7, 26.3, 7.1, 8.9, SILVER); for (const z of [6.7, 8.8]) b("moon", .1, .7, 26, 27.2, z, z + .5, SILVER); for (const z of [6.75, 8.85]) b("drop_glow", .15, .55, 25, 25.9, z, z + .4, TEAR); tearD((n, z0, z1, y0, y1) => b(n + "_glow", 0, .9, y0, y1, z0, z1, TEAR), 8, 25.7, .95); }));
part("acc_bracelet_sorrow", (box, o) => { band(box, o, 13.2, 14.4, SILVER); band(box, o, 14.3, 14.7, GHOST, .62, "rim"); const a = outer(box, o);
  a("eye", 6.3, 9.7, 12.9, 14.9, 0, .6, pic(EYE, EYEP, "west", m(SILVER))); a("ball", 7.4, 8.6, 13.3, 14.5, .5, .9, pic(["vvvv", "vddv", "vdWv", "vvvv"], { v: ROYAL[3], d: "#1c0836", W: "#ffffff" }, "west", m(ROYAL))); tearD((n, u0, u1, y0, y1) => a(n + "_glow", u0, u1, y0, y1, .1, .9, TEAR), 8, 13);
  for (const z of [6.1, 9.4]) a("fall_glow", z, z + .5, 12, 13.2, .05, .5, TEAR); for (const x of [.3, 1.8, 3.3]) { box("fall_glow_rarm", [x, 12 + (x === 1.8 ? -.4 : 0), 10.1 + o], [x + .5, 13.3, 10.6 + o], TEAR); box("fall_glow_rarm", [x, 12 + (x === 1.8 ? -.4 : 0), 5.4 - o], [x + .5, 13.3, 5.9 - o], TEAR); } });

// ---------------------------------------------------------------- 비탄의 군주(보스 전용): 왕관 쓴 해골
/** 왕관: put(이름, 좌우0, 좌우1, y0, y1, 색, 튀어나옴) */
const crown = (put, c, y, w, h = 1) => { put("crown", c - w, c + w, y, y + .7 * h, GOLD, 0); for (const s of [-1, 0, 1]) { const x = c + s * (w - .3 * h); put("crown", x - .3 * h, x + .3 * h, y + .6 * h, y + (s ? 1.3 : 1.7) * h, GOLD, .06); put("pip_glow", x - .22 * h, x + .22 * h, y + (s ? 1.25 : 1.65) * h, y + (s ? 1.7 : 2.1) * h, ROYAL, .1); } put("jewel_glow", c - .3 * h, c + .3 * h, y + .1 * h, y + .6 * h, ROYAL, .15); };
part("acc_necklace_lord", (box, o) => { const f = chain(box, o, GOLD, ROYAL, 22.2, 2);
  box("medal", [5.9, 17.9, f + .1], [10.1, 22.1, f + .5], ROYAL); box("medal", [5.5, 18.7, f + .1], [10.5, 21.3, f + .45], ROYAL); box("rim", [6.5, 17.5, f + .1], [9.5, 18, f + .7], GOLD);
  box("skull", [6.6, 18.2, f + .4], [9.4, 21.2, f + 1.3], pic(SKULL, SKULLP, "south", m(BONE))); for (const x of [7, 8.4]) box("eye_glow", [x + .1, 19.75, f + 1.25], [x + .5, 20.15, f + 1.36], ROYAL);
  crown((n, x0, x1, y0, y1, p, d) => box(n, [x0, y0, f + .4 + d], [x1, y1, f + 1.45 + d], p), 8, 21, 1.6); });
part("acc_earring_lord", (box, o) => ears(box, o, (b) => { b("stud", 0, .5, 28, 28.6, 7.6, 8.4, GOLD); crown((n, z0, z1, y0, y1, p, d) => b(n, d, 1 + d, y0, y1, z0, z1, p), 8, 26.3, 1, .85);
  b("gem_glow", .05, 1, 25.1, 26.4, 7.2, 8.8, ROYAL); b("gem_glow", .15, .85, 24.5, 25.2, 7.5, 8.5, ROYAL); b("gem_glow", .3, .7, 24.1, 24.6, 7.75, 8.25, ROYAL); }));
part("acc_bracelet_lord", (box, o) => { band(box, o, 12.8, 14.2, GOLD, .55); band(box, o, 13.3, 13.7, ROYAL, .65, "line");
  const lo = -.55 - o, hi = 4 + o, zl = 5.45 - o, zh = 10 + o;                                                                                                    // 왕관처럼 솟은 톱니
  for (const x of [lo, 1.7, hi]) for (const z of [zl, zh]) { box("spike_rarm", [x, 14.1, z], [x + .55, 15.4, z + .55], GOLD); box("spiketip_glow_rarm", [x + .08, 15.35, z + .08], [x + .47, 15.75, z + .47], ROYAL); }
  const a = outer(box, o); a("skull", 6.6, 9.4, 11.4, 14.2, 0, .9, pic(SKULL, SKULLP, "west", m(BONE))); crown((n, z0, z1, y0, y1, p, d) => a(n, z0, z1, y0, y1, d, 1.05 + d, p), 8, 14, 1.6); });

// ---------------------------------------------------------------- 아함카라 (3티어): 붉은 깃털 부채 + 금 줄기 + 마름모 눈 (보스 모델 make-ahamkara-boss.mjs 와 같은 색)
const CRIM = ["#520d1c", "#851a25", "#b92f2c", "#df5638", "#f58a55"], IVORY = ["#6a4a3a", "#a57e58", "#d6b382", "#f2dcae", "#fff4d6"], PINK = ["#b01f6c", "#ee4a96", "#ff8cbd", "#ffd0e4", "#ffffff"];
const LIT = ["#c8420c", "#ff7d14", "#ffb52e", "#ffe37a", "#fffbe0"], DULL = ["#1d1016", "#1d1016", "#33202a", "#523743", "#77545c"], SLIT = ["#0a0508", "#0a0508", "#0a0508", "#0a0508", "#0a0508"];
/** 금 테두리 마름모 눈을 그린 글자 그림 (w x h, 가운데 cx,cy, 반지름 c). 바깥은 bg(x, y) */
const dia = (w, h, cx, cy, c, bg) => Array.from({ length: h }, (_, y) => Array.from({ length: w }, (_, x) => { const d = Math.abs(x - cx) + Math.abs(y - cy);
  return d > c ? bg(x, y) : d === c ? "G" : d === c - 1 ? "g" : x === cx && d < c - 2 ? "k" : "d"; }).join(""));
const FEATHER_EYE = dia(13, 15, 6, 6, 4, (x, y) => (x === 6 ? "G" : (y + Math.abs(x - 6)) % 3 === 0 ? "R" : "r")), EYE_D = dia(11, 11, 5, 5, 5, () => "r");
const FEYEP = { r: CRIM[2], R: CRIM[1], g: GOLD[1], G: GOLD[3], d: "#33202a", k: "#0a0508" };
const MASKA = ["wwwwwwwwww", "wwwwwwwwww", "wEEwwwwEEw", "wEEwwwwEEw", "wwwwwwwwww", "swwwwwwwws", "stwtwtwtws", "swtwtwtwts", "sswwwwwwss"], MASKAP = { w: IVORY[3], s: IVORY[1], E: "#1d1016", t: "#6a4a3a" };
part("acc_necklace_ahamkara", (box, o) => { const f = chain(box, o, GOLD, CRIM, 22);
  box("stem", [7.8, 16.4, f + .1], [8.2, 22.2, f + .5], GOLD);
  box("feather", [6.2, 17.0, f + .1], [9.8, 21.9, f + .8], pic(FEATHER_EYE, FEYEP, "south", m(CRIM))); box("feather_tip", [7.2, 16.4, f + .15], [8.8, 17.1, f + .65], CRIM);
  box("cap", [7.5, 21.8, f + .2], [8.5, 22.4, f + .9], GOLD); });
part("acc_earring_ahamkara", (box, o) => ears(box, o, (b) => { b("stud", 0, .5, 27.5, 28.2, 7.6, 8.4, GOLD); b("drop", .1, .42, 26.5, 27.6, 7.8, 8.2, GOLD);
  b("feather", 0, .7, 24.0, 26.6, 7.3, 8.7, CRIM); b("feather_tip", .1, .6, 23.3, 24.1, 7.55, 8.45, CRIM); b("stem", .6, .8, 23.6, 26.6, 7.9, 8.1, GOLD);
  b("eyeframe", .6, .95, 24.6, 25.9, 7.35, 8.65, GOLD); b("eye", .85, 1.05, 24.85, 25.65, 7.6, 8.4, DULL); b("slit", 1.0, 1.12, 24.8, 25.7, 7.93, 8.07, SLIT); }));
part("acc_bracelet_ahamkara", (box, o) => { band(box, o, 13.0, 14.6, CRIM); band(box, o, 13.6, 14.0, GOLD, .6, "line"); const a = outer(box, o);
  a("eye", 6.8, 9.2, 12.6, 15.0, 0, .55, pic(EYE_D, FEYEP, "west", m(GOLD)));
  for (const z of [6.0, 9.5]) { a("feather", z, z + .5, 14.5, 16.0, 0, .45, CRIM); a("tip", z + .05, z + .45, 15.95, 16.3, .05, .4, GOLD); }
  box("gem_rarm", [1.6, 13.4, 10.4 + o], [2.4, 14.2, 10.8 + o], GOLD); });

// ---------------------------------------------------------------- 보스 장신구 · 워든의 귀걸이 (1티어): 금 고리 + 워든 머리(빛나는 뿔) + 영혼 심장
part("acc_earring_warden", (box, o) => ears(box, o, (b) => { b("stud", 0, .5, 28.0, 28.6, 7.6, 8.4, GOLD); b("hoop", 0, .55, 27.2, 28.1, 7.3, 8.7, GOLD);
  b("head", 0, .95, 25.6, 27.3, 7.15, 8.85, SCULK); b("jaw", .1, .85, 25.2, 25.7, 7.4, 8.6, SCULK);
  for (const s of [-1, 1]) { const [p, q] = mm(8 + s * .85, 8 + s * 1.7), [d, e] = mm(8 + s * 1.35, 8 + s * 1.8); b("horn_glow", .2, .65, 26.6, 27.0, p, q, SOUL); b("horn_glow", .2, .65, 26.9, 28.1, d, e, SOUL); }
  b("link", .15, .45, 24.5, 25.3, 7.85, 8.15, GOLD); b("heart_glow", 0, .9, 23.2, 24.6, 7.35, 8.65, SOUL); b("cage", .05, .85, 23.7, 24.1, 7.2, 8.8, GOLD); }));

// ---------------------------------------------------------------- 보스 장신구 · 아함카라의 팔찌 (3티어): 금 띠 위로 솟은 붉은 깃털 + 뼈 가면·상아 뿔·분홍 보석 + 켜진 눈
part("acc_bracelet_ahamkara_boss", (box, o) => { band(box, o, 12.8, 14.2, GOLD, .55); band(box, o, 13.3, 13.7, CRIM, .65, "line");
  const lo = -.55 - o, hi = 4 + o, zl = 5.45 - o, zh = 10 + o;
  for (const x of [lo, 1.7, hi]) for (const z of [zl, zh]) { box("feather_rarm", [x, 14.1, z], [x + .55, 15.7, z + .55], CRIM); box("tip_rarm", [x + .08, 15.65, z + .08], [x + .47, 16.0, z + .47], GOLD); }
  const a = outer(box, o); a("mask", 6.6, 9.4, 11.5, 14.2, 0, .9, pic(MASKA, MASKAP, "west", m(IVORY)));
  horns((x0, x1, y0, y1) => { const [p, q] = mm(x0, x1); a("horn", p, q, y0, y1, .1, .6, IVORY); }, 8, 14.1, 1.5); a("jewel_glow", 7.6, 8.4, 14.2, 15.0, .3, .85, PINK);
  for (const z of [10.1 + o, 5.5 - o]) box("eye_glow_rarm", [1.6, 13.15, z], [2.4, 13.85, z + .4], LIT); });

// ---------------------------------------------------------------- 미리보기
const SETS = ["basic", "deep", "sorrow", "lord", "ahamkara"], SL = ["necklace", "earring", "bracelet"], all = (s, a = "") => SL.flatMap((k) => { const p = out[`acc_${k}_${s}${a}`]; return worn(p.els, p.tex, { arm: 0 }); });
const mid = (yaw) => { const v = cam(-yaw, 8), p = [8, 21.6, 8]; return [0, 1].map((i) => v[i * 4] * p[0] + v[i * 4 + 1] * p[1] + v[i * 4 + 2] * p[2]); };
const body = mannequin(), imgs = [];
for (const yaw of [0, -50]) for (const s of SETS) imgs.push(render([...body, ...all(s)], { view: cam(-yaw, 8), w: 360, h: 420, scale: 18, center: mid(yaw) }));
sheet(path.join(PV, "착용_전체.png"), imgs, 4);
const near = [];
const V = { necklace: [cam(0, 4), 44, [8, 20.9]], earring: [cam(68, 4), 62, null], bracelet: [cam(55, 10), 52, null] };
for (const k of SL) for (const s of SETS) { const p = out[`acc_${k}_${s}`], [v, sc, c] = V[k]; const at = k === "earring" ? [3.8, 26.2, 8] : k === "bracelet" ? [0, 13.6, 8] : null, q = at && [v[0] * at[0] + v[1] * at[1] + v[2] * at[2], v[4] * at[0] + v[5] * at[1] + v[6] * at[2]]; near.push(render([...body, ...worn(p.els, p.tex)], { view: v, w: 360, h: 360, scale: sc, center: c ?? q })); }
sheet(path.join(PV, "착용_가까이.png"), near, 4);
const arm = mannequin({ armor: true }); sheet(path.join(PV, "착용_갑옷.png"), [0, -50].flatMap((yaw) => SETS.map((s) => render([...arm, ...all(s, "_armored")], { view: cam(-yaw, 8), w: 360, h: 420, scale: 18, center: mid(yaw) }))), 4);
const boss = [["earring", "warden"], ["bracelet", "ahamkara_boss"]].map(([k, s]) => { const p = out[`acc_${k}_${s}`], [v, sc] = V[k], at = k === "earring" ? [3.8, 26.2, 8] : [0, 13.6, 8], q = [v[0] * at[0] + v[1] * at[1] + v[2] * at[2], v[4] * at[0] + v[5] * at[1] + v[6] * at[2]]; return render([...body, ...worn(p.els, p.tex)], { view: v, w: 360, h: 360, scale: sc, center: q }); });
sheet(path.join(PV, "착용_보스_가까이.png"), boss, 2);
