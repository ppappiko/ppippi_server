package dev.pipi.life;

import java.util.*;
import java.util.function.Consumer;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * 세 번째 레이드 아함카라의 「소원의 틈」: 보스 체력이 5%가 되면 파티 전원이 끌려가는 바위 길.
 * 제한 시간 안에 길 끝의 구슬을 먹으면 마지막 전투로 돌아가고, 못 먹으면 전멸한다. 그 전까지 보스는 기존 패턴을 반복한다.
 * 남은 시간은 숫자가 아니라 길 끝 하늘에 떠 있는 구슬이 알려 준다: 여섯 단계로 밝아지고 커지며 고동이 빨라지다가, 시간이 다 되면 움츠렸다 터진다.
 * 제한 시간은 들어온 파티의 평균 이동속도로 계산한다 (limitSeconds). 수치는 config.yml 의 raid.ahamkara.rift.* 에 있다.
 */
final class AhamkaraRift implements Listener {
    private static final String P = "raid.ahamkara.rift.", TAG = "pipi_ahamkara_fx", NAME = "§d[소원의 틈] §f";
    /** dev/art/ahamkara/map.mjs rift().mark.rocks, moved by the map offset (+400, 0, 0): x, y (feet), z, radius */
    static final int[][] ROCKS = {{425, 59, 0, 5}, {423, 60, 9, 3}, {418, 61, 16, 3}, {411, 62, 21, 3}, {403, 63, 23, 4}, {395, 64, 22, 3},
        {388, 65, 18, 3}, {383, 66, 13, 3}, {380, 67, 6, 4}, {380, 68, -2, 3}, {382, 69, -8, 3}, {386, 70, -14, 3}, {392, 71, -17, 4},
        {399, 72, -18, 3}, {405, 73, -17, 3}, {411, 74, -14, 3}, {414, 75, -9, 5}};
    /** Foes that climb out on the rocks: rock, servants, archers, captain. They hinder the crossing; nothing waits for their death. */
    static final int[][] FOES = {{4, 1, 1, 0}, {6, 0, 1, 0}, {8, 2, 0, 0}, {10, 0, 1, 0}, {12, 0, 0, 1}, {14, 0, 1, 0}};
    static final int AHEAD = 3, BEHIND = 2;   // they come when somebody is this many rocks before them, and go when everybody is this many past them
    /** dev/art/ahamkara/map.mjs ORB_UP: the orb hangs this high over the last rock, seen from every rock. Stepping into the light under it takes the orb. */
    static final int ORB_UP = 14;
    /** Share of the time at which the shell gets one step brighter (models w_wish_orb_0 .. 5). */
    private static final double[] STEP = {0, .22, .42, .6, .76, .89};
    static final int INHALE = 24, WAVE = 14, AFTER = 40;   // ticks: shrinking before the burst, burst until it kills, burst until the end
    private static final Set<UUID> SEALED = new HashSet<>();

    private final PipiLife plugin;
    private final AhamkaraMap map;
    private final AhamkaraMobs mobs;
    private Run run;

    private final class Run implements AhamkaraMobs.Field {
        final Set<UUID> in = new LinkedHashSet<>();
        final Map<UUID, Integer> rock = new HashMap<>();
        final Map<UUID, Long> held = new HashMap<>();
        World w;
        WardenFx fx;
        WardenFx.Piece orb, claws, glow, rays, beam;
        int t, limit, step = -1, beat, back, boom, got;
        UUID eater;
        boolean over;
        final boolean[] sprung = new boolean[FOES.length];
        Consumer<Boolean> done;
        public World world() { return w; }
        public WardenFx fx() { return fx; }
        public List<Player> targets(AhamkaraMobs.Foe f) { return alive(this); }
        public int party() { return in.size(); }
        public double floor(AhamkaraMobs.Foe f) { return ROCKS[f.zone][1] - 3; }   // zone = its rock; pushed off = gone
    }

    AhamkaraRift(PipiLife plugin, AhamkaraMap map, AhamkaraMobs mobs) {
        this.plugin = plugin;
        this.map = map;
        this.mobs = mobs;
        var c = plugin.getConfig();
        c.addDefault(P + "boss-hp-pct", 5.0);        // 보스 체력이 이 비율이 되면 열린다
        c.addDefault(P + "limit-seconds", 0);        // 0 = 파티 평균 이동속도로 계산, 0보다 크면 그 시간으로 고정
        c.addDefault(P + "jump-seconds", 13.0);      // 바위 길에서 이동속도와 상관없는 시간 (점프 중)
        c.addDefault(P + "ground-seconds", 10.3);    // 기본 이동속도로 땅을 달리는 시간
        c.addDefault(P + "aim-seconds", 0.5);        // 바위마다 방향을 잡는 시간
        c.addDefault(P + "spare-pct", 15.0);         // 여유
        c.addDefault(P + "fall-seconds", 5.0);       // 한 번 떨어져도 되는 여유
        c.addDefault(P + "mob-seconds", 6.0);        // 바위 위 적의 방해를 받는 시간
        c.addDefault(P + "everyone", false);         // true = 살아 있는 전원이 구슬에 닿아야 한다
    }

    private double cd(String k) { return plugin.getConfig().getDouble(P + k); }

    // ---- rules (pure, checked by RiftTest) ----
    /** Seconds to cross the rocks and take the orb. bonus = average movement bonus of the party (.05 = +5%). */
    static double limitSeconds(double bonus, double jump, double ground, double aim, double sparePct, double fall) {
        double run = jump + ground / Math.max(.3, 1 + bonus) + aim * (ROCKS.length - 1);
        return Math.ceil(run * (1 + sparePct / 100) + fall);
    }

    /** Boss health after a hit: until the rift is done it can not fall below the threshold, so no burst skips the rift. */
    static double bossHealthAfter(double hp, double max, double damage, double pct, boolean riftDone) {
        double left = Math.max(0, hp - Math.max(0, damage));
        return riftDone ? left : Math.min(hp, Math.max(left, max * pct / 100));
    }

    /** True once the boss stands at the threshold: the fight leaves its pattern loop and calls begin(). */
    static boolean opens(double hp, double max, double pct, boolean riftDone) { return !riftDone && hp <= max * pct / 100 + 1e-6; }

    double bossPct() { return cd("boss-hp-pct"); }

    /** Movement bonus from gear and stats only: short buffs must not shorten the time for the whole party. */
    private static double bonus(Player p) {
        var a = p.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        double sum = 0;
        if (a != null) for (AttributeModifier m : a.getModifiers()) if (m.getKey().getKey().equals("smith_derived_movement")) sum += m.getAmount();
        return sum;
    }

    /** 바위 길에서는 궁극기를 쓸 수 없다 (ClassSkills.cast). */
    static boolean sealed(Player p) { return SEALED.contains(p.getUniqueId()); }

    boolean running() { return run != null; }

    // ---- the run ----
    /** Takes the players into the rift. done gets true when the orb was taken, false after a wipe or when nobody is left. */
    String begin(List<Player> party, Consumer<Boolean> done) {
        if (run != null) return "소원의 틈이 이미 진행 중입니다.";
        if (map.building()) return "맵을 만드는 중입니다.";
        World w = map.open();
        int[] end = ROCKS[ROCKS.length - 1], first = ROCKS[0];
        if (w == null || w.getBlockAt(end[0], end[1] - 1, end[2]).getType() != Material.PEARLESCENT_FROGLIGHT
            || !w.getBlockAt(first[0], first[1] - 1, first[2]).getType().isSolid())
            return "소원의 틈 맵이 없습니다. /pipilife maps buildahamkara 를 먼저 실행하세요.";
        double sum = 0;
        for (Player p : party) sum += bonus(p);
        double avg = party.isEmpty() ? 0 : sum / party.size();
        Run r = new Run();
        r.w = w;
        r.done = done;
        double fixed = cd("limit-seconds");
        r.limit = (int) Math.round(20 * (fixed > 0 ? fixed : limitSeconds(avg, cd("jump-seconds"), cd("ground-seconds"), cd("aim-seconds"), cd("spare-pct"), cd("fall-seconds") + cd("mob-seconds"))));
        for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        mobs.orphans(w);
        run = r;
        int i = 0;
        for (Player p : party) {
            double a = Math.PI * 2 * i++ / party.size(), off = party.size() > 1 ? 1.8 : 0;
            if (p.isInsideVehicle()) p.leaveVehicle();
            if (!p.teleport(face(new Location(w, first[0] + .5 + Math.cos(a) * off, first[1], first[2] + .5 + Math.sin(a) * off), 1))) continue;
            p.setFallDistance(0);
            p.setGliding(false);
            r.in.add(p.getUniqueId());
            r.rock.put(p.getUniqueId(), 0);
            SEALED.add(p.getUniqueId());
            p.sendTitle("§d소원의 틈", "§f구슬이 터지기 전에 길 끝의 빛에 닿으세요", 5, 60, 15);
            p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, .5f, 1.5f);
        }
        if (r.in.isEmpty()) { run = null; return "이동하지 못했습니다."; }
        r.fx = new WardenFx(w, TAG);
        Location o = orbAt(w);
        double size = radius(0);
        r.claws = r.fx.add("orb", "wish_claws", o.getX(), o.getY(), o.getZ(), 0, size, 0);
        r.orb = r.fx.add("orb", "wish_orb_0", o.getX(), o.getY(), o.getZ(), 0, size, 0).spin(.8);
        r.glow = r.fx.add("orb", "wish_glow_0", o.getX(), o.getY(), o.getZ(), 0, glow(0), 0).billboard().tilt(90, 0);
        r.beam = r.fx.add("orb", "wish_beam", o.getX(), o.getY() - ORB_UP, o.getZ(), 0, .5, ORB_UP - 3, .5, 0);
        plugin.getLogger().info("[소원의 틈] " + r.in.size() + "명, 평균 이동속도 +" + String.format(Locale.ROOT, "%.1f", avg * 100) + "%, 제한 " + r.limit / 20 + "초");
        new BukkitRunnable() {
            @Override public void run() {
                if (run != r) { cancel(); return; }
                try { tick(r); } catch (RuntimeException ex) {
                    plugin.getLogger().log(java.util.logging.Level.SEVERE, "소원의 틈", ex);
                    finish(r, false);
                }
            }
        }.runTaskTimer(plugin, 1, 1);
        return null;
    }

    private static Location orbAt(World w) { int[] e = ROCKS[ROCKS.length - 1]; return new Location(w, e[0] + .5, e[1] + ORB_UP, e[2] + .5); }
    /** Orb and glow radius in blocks at share f of the time. */
    static double radius(double f) { return 1.8 + 1.8 * f * f; }
    static double glow(double f) { return 4 + 14 * f * f; }
    /** Ticks between two heartbeats. */
    static int beat(double f) { return (int) Math.round(38 - 31 * f); }

    /** Turned toward rock n. */
    private static Location face(Location at, int n) {
        int[] to = ROCKS[Math.min(n, ROCKS.length - 1)];
        return at.setDirection(new org.bukkit.util.Vector(to[0] + .5 - at.getX(), 0, to[2] + .5 - at.getZ()));
    }

    static boolean onPath(Location l) {
        for (int[] k : ROCKS) if (Math.hypot(l.getX() - k[0] - .5, l.getZ() - k[2] - .5) <= k[3] + 1.5 && Math.abs(l.getY() - k[1]) < 1.6) return true;
        return false;
    }

    private List<Player> alive(Run r) {
        List<Player> out = new ArrayList<>();
        for (UUID id : r.in) { Player p = Bukkit.getPlayer(id); if (p != null && p.isOnline() && !p.isDead() && p.getWorld() == r.w && !RaidDeepDark.ghost(p)) out.add(p); }
        return out;
    }

    private void tick(Run r) {
        r.fx.tick();
        if (r.boom > 0) { burst(r); return; }
        if (r.got > 0) { swallow(r); return; }
        List<Player> on = alive(r);
        if (on.isEmpty()) { finish(r, false); return; }
        int left = r.limit - r.t++;
        if (left <= 0) { explode(r, on); return; }
        glowUp(r, on, left);
        if (r.t % 5 == 0) ambush(r, on);
        mobs.tick(r, r.t);
        on.removeIf(Player::isDead);
        if (run != r || on.isEmpty()) return;
        int[] end = ROCKS[ROCKS.length - 1];
        boolean all = plugin.getConfig().getBoolean(P + "everyone");
        int at = 0;
        Player first = null;
        for (Player p : on) {
            UUID id = p.getUniqueId();
            Location l = p.getLocation();
            int mine = r.rock.getOrDefault(id, 0);
            for (int n = ROCKS.length - 1; n > mine; n--) {   // the furthest rock stood on = where a fall returns to
                int[] k = ROCKS[n];
                if (Math.hypot(l.getX() - k[0] - .5, l.getZ() - k[2] - .5) <= k[3] + .8 && Math.abs(l.getY() - k[1]) < .6 && p.isOnGround()) { r.rock.put(id, mine = n); break; }
            }
            int[] k = ROCKS[mine];
            if (l.getY() < k[1] - 7 || l.getY() < k[1] - 2.5 && p.isOnGround() && !onPath(l)) {   // fell, or caught on a loose rock with no way back
                p.setVelocity(new org.bukkit.util.Vector());
                p.setFallDistance(0);
                p.teleport(face(new Location(r.w, k[0] + .5, k[1], k[2] + .5), mine + 1));
                p.setFallDistance(0);
                p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, .6f, .7f);
            }
            if (mine < ROCKS.length - 1 && r.t % 4 == 0) {     // only this player sees the next rock marked
                int[] n = ROCKS[mine + 1];
                p.spawnParticle(Particle.END_ROD, n[0] + .5, n[1] + 1, n[2] + .5, 3, .2, .8, .2, 0);
            }
            Location now = p.getLocation();
            if (Math.hypot(now.getX() - end[0] - .5, now.getZ() - end[2] - .5) < 2.4 && Math.abs(now.getY() - end[1]) < 2.5) { at++; if (first == null) first = p; }
        }
        if (at > 0 && (!all || at == on.size())) taken(r, on, first);
    }

    /** Has the group on rock at to climb out / to go? lead and last = furthest rock of the first and of the last player. */
    static boolean comes(int at, int lead) { return lead >= at - AHEAD; }
    static boolean goes(int at, int last) { return last >= at + BEHIND; }

    private void ambush(Run r, List<Player> on) {
        int lead = 0, last = ROCKS.length;
        for (Player p : on) { int n = r.rock.getOrDefault(p.getUniqueId(), 0); lead = Math.max(lead, n); last = Math.min(last, n); }
        for (int i = 0; i < FOES.length; i++) {
            int[] g = FOES[i], k = ROCKS[g[0]];
            if (r.sprung[i] || !comes(g[0], lead)) continue;
            r.sprung[i] = true;
            double wide = k[3] - 1.2;
            if (g[3] > 0) mobs.spawn(r, "captain", k, .5, g[0]);
            for (int q = 0; q < g[1] + (g[1] > 0 ? (on.size() - 1) / 3 : 0); q++) mobs.spawn(r, "servant", k, wide, g[0]);
            for (int q = 0; q < g[2]; q++) mobs.spawn(r, "archer", k, wide, g[0]);
        }
        for (AhamkaraMobs.Foe f : mobs.of(r)) if (goes(f.zone, last)) mobs.remove(f);
    }

    // ---- the orb = the clock ----
    private void glowUp(Run r, List<Player> on, int left) {
        double f = r.t / (double) r.limit;
        Location o = orbAt(r.w);
        if (left <= INHALE) {   // it draws all its light in, then bursts
            if (left == INHALE) {
                r.orb.spin(14).size(.7, .7, .7, INHALE - 2);
                r.claws.size(.9, .9, .9, INHALE - 2);
                r.glow.size(2, 2, 2, INHALE - 2);
                if (r.rays != null) r.rays.size(1, 1, 1, INHALE - 2);
                r.beam.size(.05, ORB_UP - 3, .05, INHALE - 2);
                for (Player p : on) p.playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, .6f);
            }
            for (int q = 0; q < 6; q++) {
                org.bukkit.util.Vector v = org.bukkit.util.Vector.getRandom().subtract(new org.bukkit.util.Vector(.5, .5, .5)).normalize().multiply(7);
                r.w.spawnParticle(Particle.END_ROD, o.getX() + v.getX(), o.getY() + v.getY(), o.getZ() + v.getZ(), 0, -v.getX(), -v.getY(), -v.getZ(), .1, null, true);
            }
            return;
        }
        int step = 0;
        while (step < STEP.length - 1 && f >= STEP[step + 1]) step++;
        if (step != r.step) {
            boolean up = r.step >= 0;
            r.step = step;
            model(r.orb, "wish_orb_" + step);
            model(r.glow, "wish_glow_" + (step < 2 ? 0 : step < 4 ? 1 : 2));
            r.orb.spin(.8 + step * .9);
            if (step == 3) r.rays = r.fx.add("orb", "wish_rays", o.getX(), o.getY(), o.getZ(), 0, .5, 0).billboard().tilt(90, 0).spin(1);
            if (step > 3) r.rays.spin(step == 4 ? 2.2 : 4);
            if (up) {
                r.fx.add("", "wish_wave", o.getX(), o.getY(), o.getZ(), 0, 1, 12).tilt(20, step * 25).key(1, 10, 6 + step * 2.5).key(11, 1, .01);
                r.w.spawnParticle(Particle.END_ROD, o, 24 + step * 14, 1, 1, 1, .15 + step * .05, null, true);
                for (Player p : on) p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, .7f + step * .22f);
            }
        }
        double size = radius(f), wide = glow(f);
        if (r.beat-- <= 0) {    // heartbeat: faster and stronger toward the end
            r.beat = beat(f);
            r.back = 3;
            double hit = size * (1.1 + .12 * f);
            r.orb.size(hit, hit, hit, 2);
            r.claws.size(size * 1.04, size * 1.04, size * 1.04, 2);
            r.glow.size(wide * 1.25, wide * 1.25, wide * 1.25, 2);
            if (r.rays != null) { double w = 4 + 12 * f; r.rays.size(w * 1.2, w, w * 1.2, 2); }
            for (Player p : on) p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, (float) (.45 + .55 * f), (float) (.8 + .9 * f));
        } else if (r.back > 0 && --r.back == 0) {
            int slow = Math.max(3, r.beat - 1);
            r.orb.size(size, size, size, slow);
            r.claws.size(size, size, size, slow);
            r.glow.size(wide, wide, wide, slow);
            if (r.rays != null) { double w = 4 + 12 * f; r.rays.size(w, w, w, slow); }
            double b = .5 + .7 * f;
            r.beam.size(b, ORB_UP - 3, b, slow);
        }
        if (r.t % 4 == 0) r.w.spawnParticle(Particle.END_ROD, o, 1 + (int) (8 * f), size, size, size, .02 + .06 * f, null, true);
    }

    private static void model(WardenFx.Piece p, String id) {
        Material m = RaidSorrow.fxMaterial("w_" + id);
        if (m != null && p.d.isValid()) p.d.setItemStack(new ItemStack(m));
    }

    private void explode(Run r, List<Player> on) {
        r.boom = 1;
        mobs.clear(r);
        r.over = true;
        Location o = orbAt(r.w);
        double x = o.getX(), y = o.getY(), z = o.getZ();
        r.fx.clear("orb");
        r.fx.add("", "wish_glow_2", x, y, z, 0, 2, AFTER).billboard().tilt(90, 0).key(1, 7, 75).key(18, 16, .1);
        r.fx.add("", "wish_rays", x, y, z, 0, 3, AFTER).billboard().tilt(90, 0).key(1, 8, 60).key(16, 14, .1);
        r.fx.add("", "wish_shards", x, y, z, 0, .8, AFTER).key(1, 16, 32).key(17, 20, 40, -8);
        r.fx.add("", "wish_claws", x, y, z, 0, 2, 14).key(1, 12, 9, 6);
        for (int q = 0; q < 3; q++) r.fx.add("", "wish_wave", x, y, z, 0, 1, 24).tilt(q * 60 - 60, q * 35).key(1 + q * 2, 16, 48);
        r.w.spawnParticle(Particle.FLASH, o, 6, 2, 2, 2, 0, null, true);
        r.w.spawnParticle(Particle.EXPLOSION_EMITTER, o, 8, 3, 3, 3, 0, null, true);
        for (Player p : on) {
            p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, .6f);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, .8f, .6f);
        }
    }

    /** The light wave reaches the rocks: everyone still here dies. */
    private void burst(Run r) {
        int t = r.boom++;
        if (t == WAVE) for (Player p : alive(r)) {
            p.sendTitle("§4전멸", "§7소원의 구슬이 터졌습니다", 0, 60, 20);
            r.w.spawnParticle(Particle.FLASH, p.getLocation().add(0, 1, 0), 1);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_DEATH, .7f, .6f);
            p.setHealth(0);     // 무적과 보호막도 막지 못한다
        }
        if (t >= AFTER) finish(r, false);
    }

    private void taken(Run r, List<Player> on, Player first) {
        r.got = 1;
        mobs.clear(r);
        r.eater = first.getUniqueId();
        for (WardenFx.Piece p : List.of(r.orb, r.glow)) p.follow(10);
        r.claws.size(.05, .05, .05, 8);
        r.beam.size(.05, ORB_UP - 3, .05, 6);
        if (r.rays != null) r.rays.size(.05, .05, .05, 6);
        for (Player p : on) p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_RETURN, 1f, .7f);
    }

    /** The orb falls through the light into the player. */
    private void swallow(Run r) {
        int t = r.got++;
        Player p = Bukkit.getPlayer(r.eater);
        if (t == 1) {
            Location to = p != null ? p.getLocation().add(0, 1.1, 0) : orbAt(r.w).subtract(0, ORB_UP - 1, 0);
            r.orb.at(to.getX(), to.getY(), to.getZ(), 0);
            r.glow.at(to.getX(), to.getY(), to.getZ(), 0);
            r.orb.size(.25, .25, .25, 11);
            r.glow.size(2.5, 2.5, 2.5, 11);
        }
        if (t < 13) return;
        Location c = p != null ? p.getLocation().add(0, 1.1, 0) : orbAt(r.w);
        r.w.spawnParticle(Particle.END_ROD, c, 80, .3, .4, .3, .25);
        for (Player q : alive(r)) {
            q.sendTitle("§b구슬을 삼켰다", "§f소원의 틈이 닫힙니다", 0, 40, 10);
            q.playSound(q.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
        }
        finish(r, true);
    }

    private void finish(Run r, boolean won) {
        if (run != r) return;
        run = null;
        mobs.clear(r);
        if (r.fx != null) r.fx.clearAll();
        SEALED.removeAll(r.in);
        r.done.accept(won);
    }

    // ---- 관리자 혼자 테스트: /pipilife raid test ahamkara [stop] ----
    void test(Player player, String[] args) {
        if (!player.isOp()) { player.sendMessage("§c관리자 전용 명령어입니다."); return; }
        if (args.length > 3 && args[3].equalsIgnoreCase("stop")) {
            if (run == null) player.sendMessage(NAME + "진행 중이 아닙니다."); else finish(run, false);
            return;
        }
        if (player.isDead()) return;
        Location back = player.getLocation();
        String error = begin(List.of(player), won -> {
            player.sendMessage(NAME + (won ? "§a성공. §7실제 레이드에서는 여기서 마지막 전투로 돌아갑니다." : "§c실패."));
            if (player.isOnline() && !player.isDead() && player.getWorld().getName().equals(AhamkaraMap.WORLD)) { player.teleport(back); player.setFallDistance(0); }
        });
        player.sendMessage(error == null ? NAME + "§e[혼자 테스트] §f제한 시간 " + run.limit / 20 + "초. 그만두기: /pipilife raid test ahamkara stop" : "§c" + error);
    }

    void shutdown() { if (run != null) finish(run, false); }

    // ---- listeners ----
    private static boolean here(World w) { return w != null && w.getName().equals(AhamkaraMap.WORLD); }
    private boolean in(Player p) { return run != null && run.in.contains(p.getUniqueId()); }
    private static boolean builder(Player p) { return p.getGameMode() == GameMode.CREATIVE; }

    private void leave(Player p) {
        Run r = run;
        if (r == null || !r.in.remove(p.getUniqueId())) return;
        SEALED.remove(p.getUniqueId());
        if (r.in.isEmpty()) finish(r, false);
    }

    @EventHandler public void quit(PlayerQuitEvent e) { leave(e.getPlayer()); }
    @EventHandler public void death(PlayerDeathEvent e) { if (run != null && !run.over) leave(e.getEntity()); }   // over = killed by the burst, which still plays
    @EventHandler public void changedWorld(PlayerChangedWorldEvent e) { if (in(e.getPlayer()) && !here(e.getPlayer().getWorld())) leave(e.getPlayer()); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void spawnLocation(org.spigotmc.event.player.PlayerSpawnLocationEvent e) {
        if (!here(e.getSpawnLocation().getWorld()) || !plugin.canTravel(e.getPlayer())) return;
        Location home = plugin.homeFor(e.getPlayer());
        if (home != null) e.setSpawnLocation(home);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void fall(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && in(p) && e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true);
    }

    /** No shortcuts over the gaps: no pearls, chorus fruit, gliding or placed blocks. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void pearl(PlayerTeleportEvent e) {
        if (in(e.getPlayer()) && (e.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL || e.getCause() == PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void glide(EntityToggleGlideEvent e) { if (e.isGliding() && e.getEntity() instanceof Player p && in(p)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noBreak(BlockBreakEvent e) { if (here(e.getBlock().getWorld()) && !builder(e.getPlayer())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noPlace(BlockPlaceEvent e) { if (here(e.getBlock().getWorld()) && !builder(e.getPlayer())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noBucket(PlayerBucketEmptyEvent e) { if (here(e.getBlock().getWorld()) && !builder(e.getPlayer())) e.setCancelled(true); }

    static void bar(Player p, String text) { p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(text)); }
}
