package dev.pipi.facilities;

import java.util.List;
import java.util.Map;

/**
 * 탈것 치장이 달릴 때 남기는 이펙트의 움직임 (dev/art/make-mount-trails.mjs 의 TRAILS 와 같은 수식). No Minecraft classes here, so it can be compared with the design script.
 * A piece is born every "gap" blocks; p = blocks from the spot where it was born (front = -z), r = degrees (applied y, x, z).
 */
final class TrailMoves {
    private TrailMoves() {}
    /** p, r, then scale (s) and the extra stretch along x / y / z. */
    static final class Pose { double x, y, z, rx, ry, rz, s, wide, tall, len; 
        void set(double x, double y, double z, double rx, double ry, double rz, double s) { this.x = x; this.y = y; this.z = z; this.rx = rx; this.ry = ry; this.rz = rz; this.s = s; wide = tall = len = 1; } }
    /** t = age in seconds, u = 0..1 of its life, k = running number, d = blocks travelled when it was born. */
    interface Move { void at(double t, double u, int k, double d, Pose o); }
    /** ground: only while the mount runs on the ground. bright: shines in the dark. */
    record Part(double gap, double life, boolean ground, boolean bright, Move move, String... models) {
        String model(int k) { return models[Math.floorMod(k, models.length)]; }
    }

    private static double sin(double a) { return Math.sin(a); }
    private static double cos(double a) { return Math.cos(a); }
    private static double min(double a, double b) { return Math.min(a, b); }
    private static double max(double a, double b) { return Math.max(a, b); }
    private static int side(int k) { return k % 2 != 0 ? 1 : -1; }
    /** hash of lib-petmodel.mjs */
    static double h(int k, int q) {
        int h = (k * 7 + 3) * 374761393 ^ (q * 13 + 1) * 668265263 ^ 5 * 2147483647;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xffffffffL) / 4294967296d;
    }
    private static double pop(double u, double a, double b) { return u < a ? 1.15 * sin(u / a * Math.PI * .58) : u > b ? max(0, 1 - Math.pow((u - b) / (1 - b), 2)) : 1; }
    /** height of something thrown up with v0, one small bounce on the floor */
    private static double toss(double t, double v0, double y0, double floor) {
        double y = y0 + v0 * t - 9 * t * t / 2;
        if (y < floor) { double q = t - (v0 + Math.sqrt(v0 * v0 + 18 * (y0 - floor))) / 9; y = max(floor, floor + v0 * .4 * q - 9 * q * q / 2); }
        return y;
    }
    private static Part ribbon(int q) {
        return new Part(.17, 1.15, false, false, (t, u, k, d, o) -> {
            double a = d * 2.1 + (q > 0 ? 3.14 : 0), r = .5 + .25 * u, da = 2.1 * r;
            o.set(cos(a) * r, 1.45 + sin(a) * r * .8 - u * .25, .75, Math.atan2(-cos(a) * da * .8, 1) * -57, Math.atan2(-sin(a) * da, 1) * -57, 0, u > .55 ? 1 - (u - .55) * 2.2 : 1); o.len = 1.2;
        }, "ribbon");
    }
    private static Part aurora(int q) {
        return new Part(.5, 1.5, true, true, (t, u, k, d, o) -> {
            o.set(q * .75 + sin(d * 1.25 + q) * .3, .05 + .2 * sin(d * 1.25) + .2, .6, 0, cos(d * 1.25 + q) * .375 * 57, 0, 1); o.tall = min(1, u * 5) * (1 - u * u); o.len = 1.06;
        }, "aurora");
    }

    static final Map<String, List<Part>> SETS = Map.of(
        "redpanda", List.of(   // 솜사탕 토끼
            new Part(.62, 1.5, true, false, (t, u, k, d, o) -> o.set(side(k) * (.22 + .2 * h(k, 1)), .22 + t * .16, .35, 0, h(k, 2) * 360, 0, pop(u, .2, .5) * (.45 + .3 * h(k, 3))), "cotton_blue", "cotton_pink"),
            new Part(1.7, 1.5, true, false, (t, u, k, d, o) -> o.set(side(k) * .85, .6 * min(1, u * 7) - .12 - (u > .8 ? (u - .8) * 4 : 0), .5, 0, 60 + side(k) * 16, sin(t * 9) * 12 * (1 - u), pop(u, .15, .85) * .75), "lollipop"),
            new Part(.95, 1.1, false, false, (t, u, k, d, o) -> o.set(side(k + 1) * (.25 + t * (.5 + h(k, 4) * .6)), toss(t, 3.8, .5, .2), .3 + t * .4, t * 300, h(k, 5) * 360, t * 420, pop(u, .1, .8) * .55), "candy")),
        "thundersheep", List.of(   // 수박 양
            new Part(1, 2, true, false, (t, u, k, d, o) -> o.set(0, .02, .7, 0, 0, 0, pop(u, .14, .8)), "vine"),
            new Part(1.5, 1.8, true, false, (t, u, k, d, o) -> o.set(side(k) * .75, .3 * pop(u, .25, .8), .8, 0, h(k, 1) * 360, sin(t * 8) * 8 * (1 - u), pop(u, .28, .8) * (.8 + .3 * h(k, 2))), "baby_melon"),
            new Part(1.1, 1.2, false, false, (t, u, k, d, o) -> o.set(side(k) * (.35 + t * .9), toss(t, 4.4, .5, .3), .5 + t * .5, 0, 80 + h(k, 3) * 50, side(k) * t * 330, pop(u, .1, .8) * .72), "melon_slice"),
            new Part(.22, .6, true, false, (t, u, k, d, o) -> o.set((h(k, 1) - .5) * (.9 + t * 3), toss(t, 2 + h(k, 2) * 2.4, .15, .08), .7 + t * 1.2, 0, h(k, 4) * 360, 0, pop(u, .1, .5) * (.5 + .5 * h(k, 3))), "juice"),
            new Part(.36, .9, false, false, (t, u, k, d, o) -> o.set((h(k, 5) - .5) * (.8 + t * 3.4), toss(t, 3 + h(k, 6) * 2, .7, .07), .6 + t, t * 500, h(k, 7) * 360, 0, pop(u, .1, .8) * .7), "seed")),
        "ostrich", List.of(   // 발레리나 홍학
            new Part(.8, 1.3, true, false, (t, u, k, d, o) -> o.set(side(k) * .22, .04 + u * .01 + k % 5 * .004, .1, 0, 0, 0, (.15 + 1.1 * Math.sqrt(u)) * (u > .8 ? 1 - (u - .8) * 4.6 : 1)), "ripple"),
            ribbon(-1), ribbon(1),
            new Part(.55, 1.7, false, false, (t, u, k, d, o) -> o.set((h(k, 1) - .5) * 2 + sin(t * 4 + k) * .25, 1.7 + h(k, 2) * .6 - t * .85, .8 + t * .1, 30 + sin(t * 4 + k) * 25, h(k, 3) * 360 + t * 60, 60 + cos(t * 4 + k) * 25, pop(u, .1, .8) * .8), "feather"),
            new Part(1.9, 1.5, true, false, (t, u, k, d, o) -> o.set(side(k) * (1.1 - .25 * min(1, t * 2)), max(.16, 1.5 - t * t * 7), .8, 78, side(k) * 60 + 30, min(1, t * 2) * 200, pop(u, .08, .85)), "rose")),
        "penguin", List.of(   // 눈썰매 물범
            new Part(.7, 2, true, false, (t, u, k, d, o) -> { o.set(0, 0, .5, 0, 0, 0, .7); o.wide = u > .7 ? 1 - (u - .7) * 3.3 : 1; }, "sled_track"),
            new Part(.16, .75, true, false, (t, u, k, d, o) -> o.set(side(k) * (.25 + t * (.8 + h(k, 1) * 1.2)), toss(t, 1.4 + h(k, 2) * 2.4, .1, .05), .3 + t * (.6 + h(k, 5)), t * 200, h(k, 3) * 360, 0, pop(u, .12, .4) * (.3 + .5 * h(k, 4))), "snow_puff"),
            new Part(1.9, 1.7, true, false, (t, u, k, d, o) -> o.set(side(k), 0, .4, 0, 160 + side(k) * 25, sin(t * 11) * 9 * (1 - u), pop(u, .16, .84) * .62), "snowman"),
            new Part(1.35, 1.2, false, false, (t, u, k, d, o) -> o.set(side(k + 1) * (.2 + t * .7), toss(t, 4.2, .4, .15), .4 + t * .5, t * 200, 90, t * 330, pop(u, .1, .8) * .7), "mitten")),
        "rhino", List.of(   // 증기 기관차
            new Part(1, 1.9, true, false, (t, u, k, d, o) -> o.set(0, max(0, .5 - t * 5) - (u > .8 ? (u - .8) * 1.6 : 0), .2, 0, 0, 0, min(1, u * 9) * (u > .85 ? 1 - (u - .85) * 5 : 1)), "rail"),
            new Part(.5, 1.5, false, false, (t, u, k, d, o) -> o.set((h(k, 1) - .5) * .5 * (1 + u), 2.7 + t * 1.1, -.75 + t * .5, h(k, 2) * 40, h(k, 3) * 360 + t * 40, 0, (.5 + u * .95) * (u > .55 ? 1 - (u - .55) * 2.2 : 1)), "steam", "steam", "soot"),
            new Part(.2, .5, true, true, (t, u, k, d, o) -> o.set(side(k) * (.6 + t * (1 + h(k, 1) * 1.4)), toss(t, 1.4 + h(k, 2) * 2.2, .25, .05), .4 + t * 2.4, -30 + t * 160, side(k) * -28, 0, pop(u, .1, .5) * .95), "spark"),
            new Part(3.2, 1.6, true, false, (t, u, k, d, o) -> o.set(side(k) * 1.6, (min(1, u * 7) - 1) * 1.3 - (u > .85 ? (u - .85) * 9 : 0), .8, 0, 115, sin(t * 10) * 6 * (1 - u), 1.05 * pop(u, .1, .92)), "signal")),
        "fairy", List.of(   // 벚꽃 선녀
            new Part(.8, 2, true, false, (t, u, k, d, o) -> o.set(0, .03 + k % 3 * .004, .6, 0, k % 2 * 180, 0, pop(u, .15, .75) * .8), "petal_path"),
            new Part(2.1, 1.75, true, false, (t, u, k, d, o) -> o.set(side(k) * 1.05, 0, .5, 0, h(k, 1) * 360, sin(t * 7) * 5 * (1 - u), pop(u, .22, .85) * .78), "cherry_tree"),
            new Part(.7, 1.5, true, false, (t, u, k, d, o) -> o.set(side(k) * (.35 + .25 * h(k, 2)), .1, .4, h(k, 3) * 24 - 12, h(k, 4) * 360 + t * 20, 0, pop(u, .2, .75) * .6), "sakura"),
            new Part(.12, 1.3, false, false, (t, u, k, d, o) -> { double a = d * 2.4 + t * 2.2, r = .35 + .5 * u + .25 * h(k, 1); o.set(cos(a) * r, .85 + sin(a) * r * .75 - u * .3, .5, t * 220 + k * 40, k * 70, t * 160, pop(u, .12, .7) * (.55 + .35 * h(k, 2))); }, "petal")),
        "tortoise", List.of(   // 별지기 드래곤
            new Part(1, 2.1, true, true, (t, u, k, d, o) -> { o.set(0, .03, .2, 0, 0, 0, 1); o.wide = min(1, u * 8) * (u > .75 ? 1 - (u - .75) * 4 : 1); }, "milkyway"),
            new Part(.9, 1.6, false, true, (t, u, k, d, o) -> o.set(side(k) * (.5 + .4 * h(k, 1)), .55 + sin(u * 3.1) * .8, .8, 0, 60 + t * 200, sin(t * 5) * 14, pop(u, .16, .75) * (.55 + .3 * h(k, 2))), "star"),
            new Part(2.9, 1.7, false, true, (t, u, k, d, o) -> o.set(side(k) * 1.25, .4 + min(1, u * 4) * .9, .8, 0, -65, sin(t * 4) * 12, pop(u, .15, .85) * .95), "crescent"),
            new Part(.24, 1.2, false, true, (t, u, k, d, o) -> o.set((h(k, 1) - .5) * 2.4, .15 + h(k, 2) * 1.7, .6, 0, t * 90, 45 * (k % 2), Math.abs(sin(t * 7 + k)) * (1 - u) * .9), "little_star"),
            new Part(1.6, .9, false, true, (t, u, k, d, o) -> o.set(side(k) * 1.5 - side(k) * u * .3, 2.5 - u * 2.1, 2.2 - u * 1.3, -32, side(k) * -8, 0, pop(u, .15, .7) * .75), "meteor")),
        "deer", List.of(   // 눈꽃 사슴
            new Part(.7, 1.8, true, false, (t, u, k, d, o) -> o.set(side(k) * .28, .03 + k % 3 * .004, .3, 0, h(k, 1) * 60, 0, pop(u, .12, .75) * .8), "frost"),
            new Part(.95, 1.7, true, false, (t, u, k, d, o) -> o.set(side(k) * (.65 + .3 * h(k, 1)), 0, .5, 0, h(k, 2) * 360, side(k) * -14, pop(u, .14, .82) * (.6 + .5 * h(k, 3))), "ice_cluster"),
            new Part(.8, 1.7, false, false, (t, u, k, d, o) -> o.set((h(k, 1) - .5) * 2.4, .7 + h(k, 2) * 1.5 + t * .25, .9, 15, 90 + sin(t * 2 + k) * 50, t * 110, pop(u, .15, .7) * (.4 + .4 * h(k, 3))), "snowflake"),
            aurora(-1), aurora(1)));
}
