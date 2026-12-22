// Shared sculpted parts of the mourning court (used by lord.mjs and mobs.mjs).
import { place, mT, mR, mS, mm, add, sub, mulS, norm, lerp, lerp3, clamp, smooth, bump, TAU, rad, h2, fbm, spline } from "../lib-hires.mjs";
export * from "../lib-hires.mjs";

/** weeping face. centre c, half width w, half height h, depth d. o: mat, nu, nv, tears, eyes, sad, open (mouth), glowBone */
export function face(M, c, w, h, d, o = {}) {
  const sad = o.sad ?? .22, open = o.open ?? 0, rel = o.relief ?? 1;
  const surf = (X, Y) => {
    const ax = Math.abs(X), hw = w * (Y < 0 ? 1 - .46 * Math.pow(-Y, 2.1) : 1 - .24 * Y ** 4), br = .4 - sad * ax + .06;
    const top = Y > .4 ? ((Y - .4) / .6) ** 2 : 0; let z = d * Math.sqrt(Math.max(0, 1 - ax ** 2.4 * .96)) * (1 - .16 * Y * Y) * (o.mat === "skin" ? Math.sqrt(1 - top * .97) : 1 - top * .35);
    const f = bump(X, 0, .1 + .07 * smooth(.3, -.2, Y)) * smooth(.5, -.14, Y) * smooth(-.31, -.2, Y) * .95 + bump(ax, .5, .32) * bump(Y, br, .085) * .5
      - bump(ax, .43, .2) * bump(Y, .2 - (ax - .43) * sad * 1.6, .13) * 1.05 + bump(ax, .62, .2) * bump(Y, -.08, .15) * .42 - bump(ax, .5, .14) * bump(Y, -.42, .16) * .3
      + bump(X, 0, .26) * (bump(Y, -.43, .045) + bump(Y, -.6 - open * .14, .055)) * .32 - bump(X, 0, .24 + open * .06) * bump(Y, -.51 - sad * .25 * ax - open * .05, .028 + open * .1) * (.35 + open * 1.3) + bump(X, 0, .2) * bump(Y, -.86, .12) * .42;
    return [c[0] + X * hw, c[1] + Y * h, c[2] - z - f * d * .34 * rel];
  };
  M.grid(o.nu ?? 34, o.nv ?? 40, (u, v) => surf(u * 2 - 1, 1 - v * 2), { mat: o.mat ?? "porcelain", out: [0, 0, -1], ru: 1.4, rv: 1.4, col: (u, v) => { const X = Math.abs(u * 2 - 1), Y = 1 - v * 2; return 1 - .82 * bump(X, .43, .17) * bump(Y, .2 - (X - .43) * sad * 1.6, .1) - (.55 + open * .4) * bump(X, 0, .25) * bump(Y, -.51 - open * .05, .035 + open * .1) - .25 * bump(X, .5, .14) * bump(Y, -.42, .16); } });
  for (const s of [-1, 1]) {
    if (o.eyes !== false) { const e = surf(s * .43, .19); M.ball([e[0], e[1], e[2] - .17 * d * rel], [w * .24, h * .068, d * .15 * rel], { mat: o.glow ?? "glow", sides: 8, seg: 5 }); }
    if (o.tears !== false) for (const [X, y1, r] of [[.4, -.95, .03], [.5, -.5, .02]]) M.tube([.1, -.1, -.3, -.6, 1].map((q, i) => { const Y = i === 4 ? y1 : Math.max(q, y1 + .02 * (4 - i)), p = surf(s * (X + .05 * Math.sin(i * 1.7)), Y); return [p[0], p[1], p[2] - .03 * d]; }), t => w * r * (1 + .9 * smooth(.7, .95, t)), { mat: o.glow ?? "glow", sides: 5, seg: 9 });
  }
  return surf;
}
/** cloth ring with folds and a torn hem. rows [y, rx, rz, cx, cz]; ang from..to (deg, 0 = front) */
export function drape(M, rows, o = {}) {
  const a0 = rad(o.from ?? 0), a1 = rad(o.to ?? 360), nf = o.folds ?? 11, amp = o.amp ?? .1, tear = o.tear ?? 2, sd = o.seed ?? 1, nu = o.nu ?? 60, nv = o.nv ?? 16;
  const P = off => (u, v) => {
    const a = lerp(a0, a1, u), hem = tear * (.55 * h2(Math.floor(u * nf * 2.5), sd) + .6 * Math.abs(Math.sin(a * nf * .5 + sd)) + .25 * Math.sin(a * 23 + sd));
    const [y, rx, rz, cx, cz] = spline(rows, v), f = 1 + amp * Math.pow(v, .7) * (Math.cos(a * nf + sd + v * 1.2) + .45 * Math.cos(a * (nf * 2 + 1) + sd * 2 - v)) - off / Math.max(rx, 1);
    return [cx + Math.sin(a) * rx * f, y + hem * Math.pow(v, 6), cz - Math.cos(a) * rz * f];
  };
  const fold = (u, v) => { const a = lerp(a0, a1, u); return .74 + .26 * Math.cos(a * nf + sd + v * 1.2) * Math.min(1, v * 3) + (o.fade ? -.3 * smooth(.6, 1, v) : 0); }, c = v => { const r = spline(rows, v); return [r[3], r[0], r[4]]; };
  M.grid(nu, nv, P(0), { mat: o.mat ?? "cloth", ru: o.ru ?? 6, rv: o.rv ?? 2, center: c, closeU: !o.to, col: fold });
  if (o.lining) M.grid(Math.ceil(nu / 2), Math.ceil(nv / 2), P(.3), { mat: o.lining, ru: 4, rv: 2, center: c, col: () => .6 });
  if (o.hem) M.tube(Array.from({ length: nu + 1 }, (_, i) => P(-.08)(i / nu, o.hemAt ?? .93)), o.hem, { mat: "gold", sides: 5, seg: nu, cap: false });
  return P(0);
}
/** a hanging pointed strip: from p, drop len, width w, swings outwards; yaw deg */
export function strip(M, p, yaw, len, w, o = {}) {
  const Q = (u, v) => { const x = (u - .5) * w * (1 - .75 * Math.pow(v, 4)) * (1 + .18 * v), wav = Math.sin(v * 5 + (o.seed ?? 0)) * .5 * v; return [x + wav * .5, -len * v + (Math.abs(u - .5) * 2) * len * .1 * v * v, -(o.flare ?? 2) * v * v - Math.cos(u * TAU * 1.5) * .22 * w * .3 * v + wav * .4]; };
  M.at(place(p, [0, -yaw, 0]), () => { M.grid(o.nu ?? 6, o.nv ?? 10, Q, { mat: o.mat ?? "cloth", out: [0, 0, -1], rv: 2, col: (u, v) => .95 - .35 * v }); if (o.trim) { M.tube(Array.from({ length: 9 }, (_, i) => Q(0, i / 8)), o.trim, { sides: 4, seg: 10 }); M.tube(Array.from({ length: 9 }, (_, i) => Q(1, i / 8)), o.trim, { sides: 4, seg: 10 }); } if (o.gem) M.gem(add(Q(.5, 1), [0, -.3, 0]), o.gem, o.gem * 1.8); });
}
/** curved spike from p along dir d with bend b */
export const spike = (M, p, d, len, r, o = {}) => { const b = o.bend ?? [0, 0, 0], q = t => add(add(p, mulS(norm(d), len * t)), mulS(b, t * t)); M.loft([0, .35, .7, 1].map((t, i) => [...q(t), r * [1, .8, .48, .02][i], (o.flat ?? 1) * r * [1, .8, .48, .02][i]]), { mat: "bone", seg: 7, sides: 6, cap: false, ...o }); };
/** layered pauldron: ellipsoid lames, right side (+x) */
export function pauldron(M, c, R, o = {}) {
  const n = o.n ?? 4;
  for (let k = n - 1; k >= 0; k--) { const g = 1 + (n - 1 - k) * .0 + .05 * (n - k), y = -k * R[1] * (o.drop ?? .42), ox = k * R[0] * .14, C = [c[0] + ox, c[1] + y, c[2]];
    const S = (u, v) => { const a = lerp(-1.95, 1.95, u), b = lerp(k ? .55 : .06, 1.42, v), pt = Math.pow(1 - Math.abs(u - .5) * 2, 2) * .16 * v; return [C[0] + Math.cos(a) * Math.sin(b) * R[0] * g * (1 + pt), C[1] + Math.cos(b) * R[1] * g - pt * R[1] * 1.2, C[2] - Math.sin(a) * Math.sin(b) * R[2] * g]; };
    M.shell(o.nu ?? 18, o.nv ?? 6, S, { mat: k % 2 ? "black" : (o.mat ?? "steel"), center: () => C, trim: o.trim ?? .22, edges: "b", th: .3, ru: 2, inner: k === n - 1 }); }
}
/** clawed, armoured finger from p. ang: heading (deg from up, sideways), curl per joint (towards -z), lens */
export function finger(M, p, side, lens, r, curl, o = {}) {
  let q = p, a = o.start ?? 0; const D = () => { const y = Math.cos(rad(a)), z = -Math.sin(rad(a)); return norm([Math.sin(rad(side)) * y, Math.cos(rad(side)) * y, z]); };
  lens.forEach((L, i) => { a += curl[i]; const d = D(), e = add(q, mulS(d, L)), rr = r * (1 - i * .14), last = i === lens.length - 1, back = norm([0, Math.sin(rad(a)), Math.cos(rad(a))]);
    if (last) { M.loft([[...sub(q, mulS(d, L * .08)), rr, rr], [...add(q, mulS(d, L * .35)), rr * .95, rr * .9], [...add(add(q, mulS(d, L * .75)), mulS(back, -.12 * L)), rr * .5, rr * .5], [...add(add(q, mulS(d, L * 1.12)), mulS(back, -.36 * L)), .02, .02]], { mat: o.claw ?? "black", sides: 8, seg: 8 }); M.tube(Array.from({ length: 9 }, (_, k) => add(add(q, mulS(d, L * .12)), add([Math.cos(k / 8 * TAU) * rr * 1.08, 0, 0], mulS(back, Math.sin(k / 8 * TAU) * rr * 1.08)))), rr * .16, { sides: 5, cap: false }); }
    else { M.loft([[...q, rr * .92, rr * .92], [...lerp3(q, e, .5), rr * .78, rr * .8], [...e, rr * .9, rr * .9]], { mat: o.mat ?? "skin", sides: 9, seg: 5, cap: true });
      M.ball(add(e, mulS(back, rr * .28)), [rr * .98, rr * .8, rr * .85], { mat: o.mat ?? "skin", sides: 8, seg: 5 });
      if (o.plate !== false) M.grid(7, 4, (u, v) => { const an = lerp(-1.35, 1.35, u), t = lerp(.08, .92, v), c = lerp3(q, e, t), R = rr * (1.16 + .12 * Math.abs(v - .5) * 2 + .25 * bump(u, .5, .14)); return add(c, add([Math.sin(an) * R, 0, 0], mulS(back, Math.cos(an) * R))); }, { mat: i ? "filigree" : "steel", center: v => lerp3(q, e, lerp(.08, .92, v)) }); }
    q = e; });
}
/** soul flame tongues */
export const flames = (M, c, r, h, n, seed = 0, mat = "glow") => { for (let k = 0; k < n; k++) { const a = k / n * TAU + seed, q = r * (.35 + .65 * h2(k, seed, 1)), H = h * (.55 + .45 * h2(k, seed, 2)), x = c[0] + Math.sin(a) * q, z = c[2] + Math.cos(a) * q; M.loft([[x, c[1], z, r * .22, r * .22], [x + Math.sin(a) * r * .3, c[1] + H * .35, z + Math.cos(a) * r * .3, r * .26, r * .26], [x - Math.cos(a) * r * .15, c[1] + H * .7, z, r * .12, r * .12], [x + Math.sin(a + 1) * r * .3, c[1] + H, z, .01, .01]], { mat, sides: 5, seg: 6, cap: false }); } };
/** a lock of hair / beard through points */
export const lock = (M, pts, w, o = {}) => M.loft(pts.map((p, i) => { const t = i / (pts.length - 1), k = w * (.55 + .6 * Math.sin(Math.PI * Math.min(1, t * .8 + .15))) * (1 - .92 * t ** 3); return [...p, k, k * .42]; }), { mat: "hair", sides: 6, seg: 9, cap: false, rv: 1, col: (a, t) => .78 + .22 * Math.cos(a) - .1 * t, ...o });
