package dev.pipi.life;

import java.util.List;
import java.util.random.RandomGenerator;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How the two fighting cocks move, tick by tick, without touching the world: each is a body of its own that walks, circles the other, runs in for its own blows
 * (whenever its own attack speed says so, CockFight.Blow.tick), is knocked back by the other's and falls when it is beaten. Casino shows the poses with six item
 * displays a cock. Space: blocks from the middle of the ring, y from the sand. Seen locally a cock looks towards +z, its left wing is on +x.
 */
final class CockBrawl {
    static final String[] PARTS = {"body", "head", "leg", "leg", "wingl", "wingr"};
    static final float SIZE = .92f;
    private static final float PX = .875f / 16 * SIZE;
    /** pivots of the parts in blocks, same numbers as dev/art/make-npc-models.mjs (COCK_PIVOT) */
    private static final Vector3f[] PIVOT = {at(4, 9, 2), at(4, 12.5f, -2), at(2.1f, 6.4f, 2.1f), at(5.9f, 6.4f, 2.1f), at(0, 12, 2), at(8, 12, 2)};
    private static Vector3f at(float x, float y, float z) { return new Vector3f(-(x - 4) * PX, y * PX, -(z - 2) * PX); }
    static final int WINDUP = 5, INTRO = 24, OUTRO = 44;
    private static final double REACH = 1.02, SPACE = 1.5, EDGE = 3.2;

    static final class Cock {
        double x, z, vx, vz, yaw, walk, home, fallen, crow, flash, lean;
        int hurt, attack = -100, next; boolean heavy, kick, down;
        double height;
    }
    final Cock[] cocks = {new Cock(), new Cock()};
    private final RandomGenerator r;
    private List<CockFight.Blow> blows = List.of();
    private int tick = -1, winner = -1, clock, circle = 1;

    CockBrawl(RandomGenerator r) {
        this.r = r;
        for (int i = 0; i < 2; i++) { cocks[i].home = i == 0 ? -2.5 : 2.5; cocks[i].x = cocks[i].home; cocks[i].yaw = i == 0 ? Math.PI / 2 : -Math.PI / 2; }
    }
    /** A new fight; the first blow of the log falls INTRO ticks from now. Returns how long all of it takes. */
    int start(List<CockFight.Blow> log, int winner) {
        blows = log; this.winner = winner; tick = 0;
        for (Cock c : cocks) { c.attack = -100; c.next = 0; }
        for (int i = 0; i < 2; i++) cocks[i].next = following(i, -1);
        return INTRO + log.getLast().tick() + OUTRO;
    }
    /** Back to the corners, both on their feet. */
    void rest() { tick = -1; winner = -1; blows = List.of(); for (Cock c : cocks) c.down = false; }
    private int following(int side, int after) { for (int k = after + 1; k < blows.size(); k++) if (blows.get(k).by() == side) return k; return -1; }

    /** One tick; the blows that land in it are returned (both cocks can hit at once). */
    List<CockFight.Blow> step() {
        clock++;
        List<CockFight.Blow> now = List.of();
        boolean over = false;
        if (tick >= 0) {
            tick++;
            int t = tick - INTRO;
            now = blows.stream().filter(b -> b.tick() == t).toList();
            over = t > blows.getLast().tick();
            if (clock % 50 == 0 && r.nextInt(3) == 0) circle = -circle;
        }
        for (int i = 0; i < 2; i++) move(i, cocks[i], cocks[1 - i], over);
        for (var b : now) land(b);
        for (Cock c : cocks) {
            c.x += c.vx; c.z += c.vz;
            c.vx *= .8; c.vz *= .8;
            double far = Math.hypot(c.x, c.z);
            if (far > EDGE) { c.x *= EDGE / far; c.z *= EDGE / far; }
            c.walk += Math.min(.9, Math.hypot(c.vx, c.vz) * 9);
            c.hurt = Math.max(0, c.hurt - 1);
            c.height = Math.max(0, c.height - .07);
            c.fallen += ((c.down ? 1 : 0) - c.fallen) * .22;
            c.crow += ((over && !c.down ? 1 : 0) - c.crow) * .15;
        }
        Cock a = cocks[0], b = cocks[1];
        double dx = b.x - a.x, dz = b.z - a.z, d = Math.max(.01, Math.hypot(dx, dz)), push = (.9 - d) / 2;
        if (push > 0) { a.x -= dx / d * push; a.z -= dz / d * push; b.x += dx / d * push; b.z += dz / d * push; }
        return now;
    }
    private void move(int side, Cock c, Cock o, boolean over) {
        double dx = o.x - c.x, dz = o.z - c.z, d = Math.max(.01, Math.hypot(dx, dz));
        dx /= d; dz /= d;
        if (c.down) return;
        double turn = Math.atan2(dx, dz);
        if (tick < 0 || over) {                                        // strolling about the own corner / the winner's lap
            double wx = over ? 0 : c.home + .35 * Math.sin(clock * .031 + side * 2), wz = over ? 0 : .8 * Math.sin(clock * .023 + side * 3);
            double hx = wx - c.x, hz = wz - c.z, far = Math.hypot(hx, hz);
            c.vx += hx * .012; c.vz += hz * .012;
            if (far > .7) turn = Math.atan2(hx, hz);
        } else {
            int land = c.next < 0 ? Integer.MAX_VALUE : blows.get(c.next).tick() + INTRO, left = land - tick;
            if (left <= WINDUP && left >= 0) {                         // running in: there exactly when the blow lands
                if (left == WINDUP || c.attack != land) { c.attack = land; c.heavy = blows.get(c.next).kind() == CockFight.CRIT; c.kick = c.heavy || r.nextInt(5) < 2; }
                double gap = d - REACH;
                if (gap > 0) { c.x += dx * gap / (left + 1); c.z += dz * gap / (left + 1); c.walk += .5; }
                if (left == 0) c.next = following(side, c.next);
            } else {                                                   // circling, keeping a little apart
                double want = (d - SPACE) * (tick < INTRO ? .012 : .03);
                c.vx += dx * want - dz * .011 * circle - c.x * .005;
                c.vz += dz * want + dx * .011 * circle - c.z * .005;
            }
        }
        double by = Math.IEEEremainder(turn - c.yaw, Math.PI * 2);
        c.yaw += Math.clamp(by, -.35, .35);
    }
    private void land(CockFight.Blow b) {
        Cock c = cocks[b.by()], o = cocks[1 - b.by()];
        double dx = o.x - c.x, dz = o.z - c.z, d = Math.max(.01, Math.hypot(dx, dz)), hard = b.left() == 0 ? .3 : b.kind() == CockFight.CRIT ? .24 : .1;
        o.vx += dx / d * hard; o.vz += dz / d * hard;
        c.vx -= dx / d * .05; c.vz -= dz / d * .05;
        o.hurt = 7;
        if (b.kind() == CockFight.CRIT) o.height = .32;
        if (b.left() == 0) o.down = true;
    }

    // ------------------------------------------------------------------ pose
    private static float deg(double v) { return (float) Math.toRadians(v); }
    /** Where the six parts of a cock are now. */
    Transformation[] pose(int side) {
        Cock c = cocks[side];
        double speed = Math.min(1, Math.hypot(c.vx, c.vz) * 14), since = tick - c.attack;                       // -WINDUP .. 0 the blow .. after
        boolean on = tick >= 0 && since >= -WINDUP && since <= 5;
        double hit = on ? since <= 0 ? 1 + since / WINDUP : 1 - since / 5 : 0, air = on && c.kick ? Math.sin(Math.PI * (since + WINDUP) / (WINDUP + 5)) : 0, hurt = c.hurt / 7.0;
        if (on && speed < .5) speed = .5;
        double idle = Math.sin(clock * .12 + side * 1.7), nod = tick < 0 ? Math.max(0, Math.sin(clock * .045 + side * 2.6) - .8) * 5 : 0;      // pecks at the sand now and then
        double crow = c.crow, pitch = (c.kick ? -28 * air : 24 * hit) - 22 * hurt - 14 * crow + 14 * nod, head = (c.kick ? 20 * hit : 48 * hit) - 25 * hurt - 18 * crow + 60 * nod + 4 * idle + 7 * speed * Math.sin(c.walk * 2);
        double wings = 5 + 4 * idle * .5 + 75 * air * Math.abs(Math.sin(since * 1.3)) + 14 * hit + 45 * hurt + 50 * crow * Math.abs(Math.sin(clock * .5));
        double swing = 34 * speed * Math.sin(c.walk), kick = c.kick ? 78 * hit : 0;
        Quaternionf all = new Quaternionf().rotationY((float) c.yaw).rotateZ(deg(84 * c.fallen)).rotateX(deg(pitch * (1 - c.fallen)));
        Vector3f foot = new Vector3f((float) c.x, (float) (air * (c.heavy ? .75 : .42) + c.height + crow * .16 * Math.abs(Math.sin(clock * .25)) + .16 * c.fallen + .02 * speed * Math.abs(Math.sin(c.walk))), (float) c.z), hip = new Vector3f(0, 6.4f * PX * (float) (1 - c.fallen), 0);
        Transformation[] out = new Transformation[PARTS.length];
        for (int k = 0; k < out.length; k++) {
            Quaternionf own = new Quaternionf();
            switch (k) {
                case 1 -> own.rotateX(deg(head));
                case 2 -> own.rotateX(deg(swing - kick - 30 * c.fallen));
                case 3 -> own.rotateX(deg(-swing - kick * (c.heavy ? 1 : .35) + 25 * c.fallen));
                case 4 -> own.rotateZ(deg(wings));
                case 5 -> own.rotateZ(deg(-wings));
                default -> {}
            }
            Vector3f where = all.transform(new Vector3f(PIVOT[k]).sub(hip)).add(hip).add(foot);
            out[k] = new Transformation(where, new Quaternionf(all).mul(own), new Vector3f(SIZE), new Quaternionf());
        }
        return out;
    }
}
