package dev.pipi.life;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;

/**
 * 비탄의 군주의 모습 (PipiFacilities boss_lord, 2026-12-21 디자인). Only the looks: SorrowCrown / SorrowSwarm own the hitboxes and the rules, this class
 * names the motion and the state of the two hands. Side 0 = the hand on the viewer's left = the lord's own right hand.
 */
final class SorrowLord {
    /** same order as RaidMobRenderer.LORD */
    static final int IDLE = 0, APPEAR = 1, THROW = 2, AXE = 4, EXPOSE = 6, STUN = 7, GROGGY = 8, RISE = 9, GATHER = 10, WIPE = 11, VANISH = 12, DEATH = 13;
    /** Where the hands are in model units {out, up, forward}, for side 0 and 1 (measured on the model's motions). */
    static final double[][] REST = {{16.4, 17.3, 11}, {17.3, 14.7, 4.3}}, KNEEL = {{17.6, 13.5, 9.3}, {20.9, 11.7, 3.2}}, UP = {{5.2, 51, -5.8}, {6.3, 52.8, .6}},
        SPREAD = {{25.8, 39.3, 9.6}, {30, 37.2, 4.4}}, FRONT = {{1.8, 34.6, 26.3}, {1.8, 34.6, 26.3}}, CHOP = {{4.7, 18.8, 22.1}, {4.7, 17.5, 22.1}},
        MASK = {{4.9, 39.1, 24.7}, {5.6, 39.1, 25}}, MASK_KNEEL = {{4.9, 28.9, 24.8}, {5.6, 28.9, 25}};
    /** The gem on the brow: {up, forward}, standing and on its knees. */
    static final double[] BROW = {46.3, 21.5}, BROW_KNEEL = {32.4, 24.4};

    final LivingEntity e;
    private final HiveMobs hive;
    private int move = -1, flip, flags = -1;
    private double px, py, pz;
    private float yaw = Float.NaN;

    private SorrowLord(HiveMobs hive, LivingEntity e) { this.hive = hive; this.e = e; }

    /** null = the server has no (or an old) PipiFacilities: the caller falls back to the item displays. */
    static SorrowLord spawn(HiveMobs hive, Location at, double scale) {
        LivingEntity e = hive.spawnLord(at);
        if (e == null) return null;
        e.setPersistent(false);
        e.setRemoveWhenFarAway(false);
        e.addScoreboardTag(RaidSorrow.FX);
        e.setInvulnerable(true);
        e.setSilent(true);
        e.setAI(false);
        var sc = e.getAttribute(Attribute.GENERIC_SCALE);
        if (sc != null) sc.setBaseValue(Math.clamp(scale, .2, 8));
        return new SorrowLord(hive, e);
    }

    boolean valid() { return e.isValid(); }

    void place(Location l, float yaw) {
        if (Math.abs(l.getX() - px) + Math.abs(l.getY() - py) + Math.abs(l.getZ() - pz) < .01 && Math.abs(yaw - this.yaw) < .5) return;
        px = l.getX(); py = l.getY(); pz = l.getZ(); this.yaw = yaw;
        hive.placeLord(e, l, yaw);
    }

    void move(int m) { if (m != move) start(m); }
    /** From the beginning, even when it is the motion already playing. */
    void start(int m) { move = m; flip ^= 1; hive.pose(e, 100 + m * 2 + flip, 1 << 24); }

    /** lift 0..1 = hand to the face; open = 푸르게 열린 손; fire = soul fire in the hand. */
    void hands(double[] lift, boolean[] open, boolean[] fire) {
        int f = 0;
        for (int s = 0; s < 2; s++) f |= (open[s] ? 1 : 0) << s | (fire[s] ? 1 : 0) << 2 + s | (int) Math.round(Math.clamp(lift[s], 0, 1) * 127) << 4 + 7 * s;
        if (f != flags) { flags = f; hive.lordFlags(e, f); }
    }

    void remove() { if (e.isValid()) e.remove(); }
    /** Plays its last motion and is gone. */
    void leave(RaidSorrow raid, int m, int ticks) { start(m); Bukkit.getScheduler().runTaskLater(raid.plugin, this::remove, ticks); }
}
