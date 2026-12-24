package dev.pipi.life;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 닭 도박 rules without any Bukkit: five stats (1~10) per cock, the fight they lead to, and the honest odds for the two stats people can see.
 * The odds are what the visible stats alone are worth (hidden ones anywhere in 1~10), so they never give the hidden ones away.
 */
final class CockFight {
    static final String[] STATS = {"체력", "공격", "방어", "공격속도", "치명타확률"};
    private static final int LONG = 360;
    static final int HIT = 0, CRIT = 1;
    /** One attack: when (ticks since the first moment), who attacked, what came of it, and what is left of the defender (percent, 0 = down). */
    record Blow(int tick, int by, int kind, int left) {}
    static final int CHANCE = 4, PER_POINT = 5;          // 치명타확률: percent a point
    /** A stat as people read it: 치명타확률 in percent, the others 1~10. */
    static String shown(int stat, int value) { return stat == CHANCE ? value * PER_POINT + "%" : Integer.toString(value); }
    private CockFight() {}

    /** Five stats, the smaller of two throws each: 1 comes up 19 times in 100, 5 11 times, 10 only once. */
    static int[] roll(RandomGenerator r) { int[] s = new int[STATS.length]; for (int i = 0; i < s.length; i++) s[i] = 1 + Math.min(r.nextInt(10), r.nextInt(10)); return s; }

    /** Ticks between two attacks of a cock: 28 at 공격속도 1, about 12 at 10. */
    static double pause(int speed) { return 28 / (1 + .14 * (speed - 1)); }

    /**
     * Fights it out in real time: each cock attacks whenever its own pause is over, whatever the other does. Every blow goes to the log when there is one.
     * After LONG ticks all blows get heavier, so no fight drags on. Returns the winner (0 / 1).
     */
    static int fight(int[] a, int[] b, RandomGenerator r, List<Blow> log) {
        int[][] s = {a, b};
        double[] full = {170 + 19 * a[0], 170 + 19 * b[0]}, hp = full.clone(), next = new double[2];
        for (int i = 0; i < 2; i++) next[i] = 1 + r.nextDouble() * pause(s[i][3]);
        while (true) {
            int by = next[0] < next[1] ? 0 : 1, to = 1 - by;
            double at = next[by];
            next[by] += pause(s[by][3]) * (.85 + .3 * r.nextDouble());                      // 공격속도
            boolean crit = r.nextDouble() * 100 < PER_POINT * s[by][CHANCE];                // 치명타확률: double damage
            hp[to] -= (15 + 2 * s[by][1]) * (1 - .045 * s[to][2]) * (.8 + .4 * r.nextDouble()) * (crit ? 2 : 1) * (at > LONG ? 1 + (at - LONG) / 60 : 1);
            if (log != null) log.add(new Blow((int) at, by, crit ? CRIT : HIT, percent(hp[to], full[to])));
            if (hp[to] <= 0) return by;
        }
    }
    private static int percent(double hp, double full) { return hp <= 0 ? 0 : Math.max(1, (int) Math.round(hp * 100 / full)); }

    /** Chance of the first cock when only the two stats x and y of both are known. */
    static double chance(int[] a, int[] b, int x, int y, RandomGenerator r, int samples) {
        int wins = 0;
        for (int i = 0; i < samples; i++) {
            int[] p = roll(r), q = roll(r);
            p[x] = a[x]; p[y] = a[y]; q[x] = b[x]; q[y] = b[y];
            if (fight(p, q, r, null) == 0) wins++;
        }
        return (double) wins / samples;
    }
    /** Pay in hundredths (150 = 1.5배) for a chance; rounded down, never under 1.01. */
    static int pay(double chance) { return (int) Math.max(101, Math.min(5000, Math.floor(100 / Math.max(.001, chance)))); }
}
