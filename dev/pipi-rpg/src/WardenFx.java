package dev.pipi.life;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Model effects of the warden raid: the fx_w_* pieces of PipiFacilities (dev/art/make-fx-warden-game.mjs) as ItemDisplays.
 * Round pieces have radius 1 at scale 1, so a scale is a radius in blocks; forward = the display's yaw. tick() runs at the START of a fight tick,
 * so a piece made during a tick gets its first key one tick later and the client has something to interpolate from.
 */
final class WardenFx {
    private record Key(int at, int ticks, float sx, float sy, float sz, float y) {}

    final class Piece {
        final ItemDisplay d;
        final String group;
        final int life;
        private final List<Key> keys = new ArrayList<>();
        private int age, nextSpin = 1;
        private float sx, sy, sz, y, angle, spin;
        private boolean beat;
        private Quaternionf tilt = new Quaternionf();

        private Piece(ItemDisplay d, String group, int life, double sx, double sy, double sz) {
            this.d = d; this.group = group; this.life = life; this.sx = (float) sx; this.sy = (float) sy; this.sz = (float) sz;
        }
        /** At age at: move to this scale / height offset within ticks. */
        Piece key(int at, int ticks, double sx, double sy, double sz, double y) { keys.add(new Key(at, ticks, (float) sx, (float) sy, (float) sz, (float) y)); return this; }
        Piece key(int at, int ticks, double scale, double y) { return key(at, ticks, scale, scale, scale, y); }
        Piece key(int at, int ticks, double scale) { return key(at, ticks, scale, 0); }
        /** Degrees per tick around the own (tilted) axis. */
        Piece spin(double deg) { spin = (float) deg; return this; }
        Piece tilt(double x, double z) { tilt = new Quaternionf().rotateZ((float) Math.toRadians(z)).rotateX((float) Math.toRadians(x)); apply(0); return this; }
        Piece beat() { beat = true; return this; }
        Piece billboard() { d.setBillboard(Display.Billboard.CENTER); return this; }
        Piece follow(int ticks) { d.setTeleportDuration(ticks); return this; }
        void at(double x, double y, double z, double yaw) { if (d.isValid()) d.teleport(new Location(w, x, y, z, (float) yaw, 0)); }
        void size(double sx, double sy, double sz, int ticks) { this.sx = (float) sx; this.sy = (float) sy; this.sz = (float) sz; apply(ticks); }

        private void apply(int ticks) {
            if (ticks > 0) { d.setInterpolationDelay(0); d.setInterpolationDuration(ticks); }
            d.setTransformation(new Transformation(new Vector3f(0, y, 0), new Quaternionf(tilt).rotateY((float) Math.toRadians(angle)), new Vector3f(sx, sy, sz), new Quaternionf()));
        }

        /** false = finished. */
        private boolean step() {
            if (d.isDead()) return false;      // not isValid(): that is also false for a while in a chunk that is still loading, and the piece would be lost
            age++;
            if (life > 0 && age > life) { d.remove(); return false; }
            for (Key k : keys) if (k.at == age) {
                sx = k.sx; sy = k.sy; sz = k.sz; y = k.y;
                int t = Math.max(1, k.ticks);
                angle = (angle + spin * t) % 360;
                nextSpin = age + t;
                apply(t);
                return true;
            }
            if (spin != 0 && age >= nextSpin) { angle = (angle + spin * SPIN) % 360; nextSpin = age + SPIN; apply(SPIN); }
            if (beat && age % 40 == 2) size(sx * 1.12, sy * 1.08, sz * 1.12, 5);
            if (beat && age % 40 == 9) size(sx / 1.12, sy / 1.08, sz / 1.12, 14);
            return true;
        }
    }

    private static final int SPIN = 10;
    private final World w;
    private final String tag;
    private final List<Piece> pieces = new ArrayList<>();
    /** false when the PipiFacilities on this server has no fx_w_ models: the raid then keeps its plain red plates. */
    final boolean on = RaidSorrow.fxMaterial("w_ring_echo") != null;

    private static final java.util.Set<WardenFx> OPEN = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    WardenFx(World w, String tag) { this.w = w; this.tag = tag; OPEN.add(this); }

    /** Is this very entity a piece that some fight still moves? By entity id: a copy read back from the chunk file keeps the uuid but gets a new id. */
    static boolean live(org.bukkit.entity.Entity e) {
        for (WardenFx f : OPEN) for (Piece p : f.pieces) if (p.d.getEntityId() == e.getEntityId()) return true;
        return false;
    }

    /** life in ticks (0 = until its group is cleared). group "" = runs out on its own. */
    Piece add(String group, String id, double x, double y, double z, double yaw, double sx, double sy, double sz, int life) {
        Material m = RaidSorrow.fxMaterial("w_" + id);
        ItemDisplay d = w.spawn(new Location(w, x, y, z, (float) yaw, 0), ItemDisplay.class, e -> {
            e.setItemStack(new ItemStack(m == null ? Material.AIR : m));
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(2f);
            e.setShadowRadius(0);
            e.addScoreboardTag(tag);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) sx, (float) sy, (float) sz), new Quaternionf()));
        });
        Piece p = new Piece(d, group, life, sx, sy, sz);
        pieces.add(p);
        return p;
    }
    Piece add(String group, String id, double x, double y, double z, double yaw, double scale, int life) { return add(group, id, x, y, z, yaw, scale, scale, scale, life); }

    void tick() { pieces.removeIf(p -> !p.step()); }
    void clear(String group) { pieces.removeIf(p -> { if (!p.group.equals(group)) return false; if (!p.d.isDead()) p.d.remove(); return true; }); }
    void clearAll() { for (Piece p : pieces) if (!p.d.isDead()) p.d.remove(); pieces.clear(); }

    // ------------------------------------------------------------------ building blocks
    /** Dark red area with a white outline, filled from the inside until the hit. shape = disc | cone | box. */
    void telegraph(String group, String shape, double x, double y, double z, double yaw, double r, int ticks) {
        String base = "tele_" + shape, fill = shape.equals("disc") ? "tele_fill" : base + "_fill";
        add(group, base, x, y + .05, z, yaw, r, 0);
        add(group, fill, x, y + .08, z, yaw, .02, 1, .02, 0).key(1, Math.max(1, ticks - 1), r, 1, r, 0);
    }
    /** Flat ring of light running outwards from r0 to r1. */
    void wave(String color, double x, double y, double z, double r0, double r1, double height, int ticks) {
        add("", "wave_" + color, x, y, z, 0, r0, height * 3, r0, ticks + 5).key(1, ticks, r1, height * 3, r1, 0).key(ticks + 1, 4, r1 * 1.05, .02, r1 * 1.05, 0);
    }
    /** Broken floor that stays for a while and then sinks away. */
    void crater(String color, double x, double y, double z, double r, int stay) {
        add("", "crater_" + color, x, y + .03, z, Math.random() * 360, r * .3, r * .3, r * .3, stay + 12).key(1, 3, r).key(stay, 12, r, r, r, -r * .3);
    }
    void chunks(double x, double y, double z, double r) {
        add("", "chunks", x, y, z, Math.random() * 360, r * .15, 14).spin(3).key(1, 6, r).key(7, 7, r * 1.1, r * .6, r * 1.1, -r * .7);
    }
    void boom(String color, double x, double y, double z, double r) {
        add("", "boom_" + color, x, y, z, 0, r * .2, 9).billboard().key(1, 3, r).key(5, 4, r * 1.15, .02, r * 1.15, 0);
    }
    /** Ring that rises while it shrinks or grows. */
    void rising(String group, String color, double x, double y, double z, double r0, double r1, double up, int ticks) {
        add(group, "ring_" + color, x, y, z, 0, r0, ticks + 1).spin(4).key(1, ticks, r1, up);
    }
    void glow(Piece p, int rgb) { p.d.setGlowing(true); p.d.setGlowColorOverride(Color.fromRGB(rgb)); }
}
