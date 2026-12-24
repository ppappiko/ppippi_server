package dev.pipi.life;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.util.Vector;

/**
 * The husks of the third raid (아함카라): 심연의 종복, 비늘 사수, 비늘 수문장. Every gate uses the same ones through a Field.
 * They only get in the way. No gate may wait for their death. PipiFacilities RaidMobs walks and draws them, this class fights.
 */
final class AhamkaraMobs implements Listener {
    private static final String P = "raid.ahamkara.heart.", MOB = "pipi_ahamkara_mob";   // the numbers stay where they were in config.yml

    /** The place the foes fight in. */
    interface Field {
        World world();
        WardenFx fx();
        /** Players this foe may hit, and who may hit it. */
        List<Player> targets(Foe f);
        int party();
        /** Below this height the foe is gone. */
        double floor(Foe f);
        /** A player killed this foe. */
        default void killed(Foe f, Player by) { }
    }

    static final class Foe { LivingEntity e; double hp, max, damage, hit; String kind, name; Field field; int zone; Player target; int age, cd = 26, atk = -1, act; }
    private static final class Bolt { Foe from; Location at; Vector v; WardenFx.Piece piece; int life; }

    private final PipiLife plugin;
    private final DamageNumbers numbers;
    private final Random rnd = new Random();
    private final Map<UUID, Foe> foes = new HashMap<>();
    private final List<Bolt> bolts = new ArrayList<>();

    AhamkaraMobs(PipiLife plugin, DamageNumbers numbers) {
        this.plugin = plugin;
        this.numbers = numbers;
        var c = plugin.getConfig();
        c.addDefault(P + "mob.servant.hp", 3000); c.addDefault(P + "mob.servant.damage", 180);   // 기준 전투력 400: 일반 공격 약 7대
        c.addDefault(P + "mob.archer.hp", 3600); c.addDefault(P + "mob.archer.damage", 200);   // 약 9대
        c.addDefault(P + "mob.captain.hp", 30000); c.addDefault(P + "mob.captain.damage", 420); // 2~3명이 10~15초
        c.addDefault(P + "mob.hp-per-extra-player-pct", 15);
    }

    private double cd(String k) { return plugin.getConfig().getDouble(P + k); }

    /** One of the foes of a running fight (by entity id, a copy from the chunk file has a new one). */
    boolean live(Entity e) { Foe f = foes.get(e.getUniqueId()); return f != null && f.e.getEntityId() == e.getEntityId(); }
    List<Foe> of(Field r) { List<Foe> l = new ArrayList<>(); for (Foe f : foes.values()) if (f.field == r) l.add(f); return l; }
    void remove(Foe f) { foes.remove(f.e.getUniqueId()); f.e.remove(); }
    /** The field ends: its foes and flying bolts go. */
    void clear(Field r) {
        for (Foe f : of(r)) remove(f);
        for (Bolt b : List.copyOf(bolts)) if (b.from.field == r) { bolts.remove(b); b.piece.d.remove(); }
    }
    /** Left over from a crash or restart. */
    void orphans(World w) { for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(MOB) && !foes.containsKey(e.getUniqueId())) e.remove(); }
    void tick(Field r, int t) {
        for (Foe f : of(r)) if (foes.containsKey(f.e.getUniqueId())) fight(r, f);   // a kill can end the whole field in between
        bolts(r);
        if (t % 20 == 0) for (Foe f : of(r)) aim(r, f);
    }

    /** Light or shards that open and go out on their own. */
    static void flash(WardenFx fx, Location l, double up, double size, int life) {
        fx.add("", "hrun_flash", l.getX(), l.getY() + up, l.getZ(), 0, 1, life).billboard().tilt(90, 0).key(1, life / 3, size).key(life / 3 + 2, life - life / 3 - 3, .1);
    }
    static void ripple(WardenFx fx, Location l, double size) { fx.add("", "ring_vio", l.getX(), l.getY() + .3, l.getZ(), 0, 1, 13).key(1, 9, size).key(10, 2, .01); }
    static void shards(WardenFx fx, Location l, double size, int life) {
        fx.add("", "hrun_shards", l.getX(), l.getY() + 1, l.getZ(), 0, .3, life).spin(5).key(1, life / 3, size).key(life / 3 + 2, life - life / 3 - 3, .1);
    }

    // ------------------------------------------------------------------ foes (own health, so the vanilla cap does not matter)
    /** Climbs out of the floor near at. zone = whatever the field uses to tell its foes apart. */
    void spawn(Field r, String kind, int[] at, double spread, int zone) {
        Location l = new Location(r.world(), at[0] + .5, at[1], at[2] + .5);
        for (int q = 0; q < 8; q++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = spread * (.5 + rnd.nextDouble() / 2);
            Location t = l.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            if (t.getBlock().isPassable() && t.clone().add(0, 1, 0).getBlock().isPassable() && t.clone().add(0, 2, 0).getBlock().isPassable() && t.clone().add(0, -1, 0).getBlock().getType().isSolid()) { l = t; break; }
        }
        LivingEntity e = husk(l, kind);
        if (e == null) return;
        Foe f = new Foe();
        f.e = e;
        f.kind = kind;
        f.name = kind.equals("captain") ? "§6비늘 수문장" : kind.equals("servant") ? "§f심연의 종복" : "§e비늘 사수";
        int party = r.party();
        f.hp = f.max = Math.max(1, cd("mob." + kind + ".hp") * (1 + Math.max(0, party - 1) * cd("mob.hp-per-extra-player-pct") / 100));
        f.damage = cd("mob." + kind + ".damage");
        f.field = r;
        f.zone = zone;
        e.addScoreboardTag(MOB);
        e.setPersistent(false);
        e.setCustomNameVisible(true);
        foes.put(e.getUniqueId(), f);
        name(f);
        act(f, 4, 14);
        aim(r, f);
        double wide = kind.equals("captain") ? 1.7 : .9;
        r.fx().add("", "hrun_cone", l.getX(), l.getY(), l.getZ(), rnd.nextInt(90), wide, wide * 1.5, wide, 22).key(8, 13, .02, wide * 2, .02, 0);
        r.world().playSound(l, Sound.ENTITY_EVOKER_PREPARE_SUMMON, .5f, 1.5f);
    }

    // ---- bridge to PipiFacilities RaidMobs: the mod walks and draws them, this class fights
    private static final String BRIDGE = "dev.pipi.facilities.RaidMobs";
    private boolean warned;
    private static Object handle(Entity e) throws ReflectiveOperationException { return e.getClass().getMethod("getHandle").invoke(e); }
    private LivingEntity husk(Location l, String kind) {
        try {
            Object world = l.getWorld().getClass().getMethod("getHandle").invoke(l.getWorld());
            Object nms = Class.forName(BRIDGE).getMethod("spawn", Object.class, String.class, double.class, double.class, double.class, float.class).invoke(null, world, "husk_" + kind, l.getX(), l.getY(), l.getZ(), rnd.nextFloat() * 360);
            return (LivingEntity) nms.getClass().getMethod("getBukkitEntity").invoke(nms);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            if (!warned) { warned = true; plugin.getLogger().warning("아함카라 몬스터를 만들지 못했습니다. PipiFacilities 서버 버전을 확인하세요: " + ex); }
            return null;
        }
    }
    private static void act(Foe f, int action, int ticks) {
        try { Class.forName(BRIDGE).getMethod("act", Object.class, int.class, int.class).invoke(null, handle(f.e), action, ticks); } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
    }

    /** One tick of a foe: claws, streaks of light, or the captain's cleaver and volley. Ticks match the motions in dev/art/ahamkara/hollow.mjs. */
    private void fight(Field r, Foe f) {
        if (!f.e.isValid() || f.e.getLocation().getY() < r.floor(f)) { remove(f); return; }
        f.age++;
        Player t = f.target;
        if (t != null && (!t.isOnline() || t.isDead() || !r.targets(f).contains(t))) { aim(r, f); t = f.target; }
        if (f.atk >= 0) {
            int k = ++f.atk;
            boolean servant = f.kind.equals("servant"), shoots = f.kind.equals("archer") || f.act == 3;
            if (servant && k == 4) { if (t != null && near(f, t) < 3.1) strike(f, t, 1); r.world().playSound(f.e.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, .5f, .7f); }
            if (shoots && t != null && (f.act == 3 ? k == 10 || k == 14 || k == 18 : k == 9)) shoot(r, f, t);
            if (f.kind.equals("captain") && f.act == 2 && k == 13) slam(r, f);
            if (k >= (servant ? 10 : f.act == 3 || f.kind.equals("captain") ? 26 : 18)) { f.atk = -1; f.cd = servant ? 12 + rnd.nextInt(10) : f.kind.equals("captain") ? 24 + rnd.nextInt(16) : 30 + rnd.nextInt(26); }
            return;
        }
        if (--f.cd > 0 || t == null) return;
        double d = near(f, t);
        if (f.kind.equals("servant")) { if (d < 2.5) attack(f, 2, 10); }
        else if (f.kind.equals("captain") && d < 4) attack(f, 2, 26);
        else if (d < 24 && f.e.hasLineOfSight(t)) attack(f, f.kind.equals("captain") ? 3 : 2, f.kind.equals("captain") ? 26 : 18);
        else f.cd = 6;
    }
    private static void attack(Foe f, int action, int ticks) { f.atk = 0; f.act = action; act(f, action, ticks); }
    private static double near(Foe f, Player p) { return f.e.getLocation().distance(p.getLocation()); }
    private static void strike(Foe f, Player p, double part) { f.hit = f.damage * part; p.damage(f.hit, f.e); }

    private void slam(Field r, Foe f) {
        Location l = f.e.getLocation(), at = l.clone().add(l.getDirection().setY(0).normalize().multiply(2));
        ripple(r.fx(), at, 4);
        r.world().spawnParticle(Particle.BLOCK, at, 60, 1.6, .2, 1.6, 0, Material.BLACKSTONE.createBlockData());
        r.world().playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.2f, .7f);
        for (Player p : r.targets(f)) if (p.getLocation().distanceSquared(at) < 16 && Math.abs(p.getLocation().getY() - at.getY()) < 2.5) {
            strike(f, p, 1);
            Vector v = p.getLocation().toVector().subtract(l.toVector()).setY(0);
            p.setVelocity((v.lengthSquared() < .01 ? new Vector() : v.normalize().multiply(.7)).setY(.38));
        }
    }

    private void shoot(Field r, Foe f, Player t) {
        Bolt b = new Bolt();
        b.from = f;
        Vector to = t.getLocation().add(0, 1, 0).toVector().subtract(f.e.getEyeLocation().toVector());
        if (to.lengthSquared() < .01) return;
        b.v = to.normalize().multiply(.95);
        b.at = f.e.getEyeLocation().add(0, -.3, 0).add(b.v);
        b.piece = r.fx().add("bolt", "hrun_bolt", b.at.getX(), b.at.getY(), b.at.getZ(), Math.toDegrees(Math.atan2(-b.v.getX(), b.v.getZ())), .7, 0).tilt(-Math.toDegrees(Math.asin(b.v.getY() / .95)), 0).follow(1);
        bolts.add(b);
        r.world().playSound(b.at, Sound.ENTITY_BREEZE_SHOOT, .7f, 1.4f);
    }
    private void bolts(Field r) {
        for (Bolt b : List.copyOf(bolts)) {
            if (b.from.field != r || !bolts.contains(b)) continue;
            Player hit = null;
            boolean end = ++b.life > 34;
            for (int half = 0; half < 2 && !end; half++) {
                b.at.add(b.v.clone().multiply(.5));
                if (!b.at.getBlock().isPassable()) end = true;
                else for (Player p : r.targets(b.from)) if (Math.hypot(p.getLocation().getX() - b.at.getX(), p.getLocation().getZ() - b.at.getZ()) < .75 && b.at.getY() > p.getLocation().getY() - .2 && b.at.getY() < p.getLocation().getY() + 2.1) { hit = p; end = true; break; }
            }
            if (!end) { b.piece.at(b.at.getX(), b.at.getY(), b.at.getZ(), Math.toDegrees(Math.atan2(-b.v.getX(), b.v.getZ()))); continue; }
            bolts.remove(b);
            b.piece.d.remove();
            flash(r.fx(), b.at, 0, 1.2, 8);
            if (hit != null) strike(b.from, hit, b.from.kind.equals("captain") ? .4 : 1);
        }
    }
    private static void name(Foe f) { f.e.setCustomName(f.name + " §c" + String.format(Locale.ROOT, "%,d", (long) Math.ceil(f.hp))); }

    private void aim(Field r, Foe f) {
        if (!f.e.isValid()) return;
        Player best = null;
        double d = 1e9;
        for (Player p : r.targets(f)) { double q = p.getLocation().distanceSquared(f.e.getLocation()); if (q < d) { d = q; best = p; } }
        f.target = best;
        try { Class.forName(BRIDGE).getMethod("target", Object.class, Object.class).invoke(null, handle(f.e), best == null ? null : handle(best)); } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
    }

    private void kill(Field r, Foe f) {
        foes.remove(f.e.getUniqueId());
        Location l = f.e.getLocation();
        shards(r.fx(), l, f.max > 5000 ? 4 : 1.6, 15);
        r.world().playSound(l, Sound.ENTITY_WITHER_SKELETON_DEATH, .8f, .7f);
        f.e.remove();
    }

    // ------------------------------------------------------------------ listeners
    static Entity source(Entity d) { return d instanceof Projectile q && q.getShooter() instanceof Entity s ? s : d; }

    /** Foes hit with their own fixed damage (armour still counts). */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void hits(EntityDamageByEntityEvent e) {
        Foe f = e.getEntity() instanceof Player ? foes.get(source(e.getDamager()).getUniqueId()) : null;
        if (f != null) e.setDamage(Math.max(0, f.hit));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void foeHurt(EntityDamageEvent e) {
        if (!e.getEntity().getScoreboardTags().contains(MOB)) return;
        boolean was = e.isCancelled();
        double dmg = e.getFinalDamage();
        e.setCancelled(true);
        Foe f = foes.get(e.getEntity().getUniqueId());
        if (f == null || was || dmg <= 0 || !(e instanceof EntityDamageByEntityEvent by) || !(source(by.getDamager()) instanceof Player p) || !f.field.targets(f).contains(p) || AhamkaraHeart.carrying(p) || AhamkaraGate.holding(p)) return;
        hurt(f, p, dmg);
    }
    /** The damage number over something that is not a foe. */
    void number(LivingEntity e, double dmg) { numbers.show(e, dmg); }
    /** Damage to a foe from a player (also from code, like the essence laser). */
    void hurt(Foe f, Player p, double dmg) {
        if (!foes.containsKey(f.e.getUniqueId()) || dmg <= 0) return;
        numbers.show(f.e, Math.min(dmg, f.hp));
        f.hp -= dmg;
        try { f.e.playHurtAnimation(0); } catch (RuntimeException | LinkageError ignored) { }
        if (f.hp <= 0) { kill(f.field, f); f.field.killed(f, p); } else name(f);
    }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void foeTarget(EntityTargetEvent e) {
        if (!e.getEntity().getScoreboardTags().contains(MOB) || e.getTarget() == null) return;
        Foe f = foes.get(e.getEntity().getUniqueId());
        if (f == null || !(e.getTarget() instanceof Player p) || !f.field.targets(f).contains(p)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void foeDeath(EntityDeathEvent e) { if (e.getEntity().getScoreboardTags().contains(MOB)) { e.getDrops().clear(); e.setDroppedExp(0); } }
}
