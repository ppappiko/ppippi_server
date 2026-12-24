package dev.pipi.life;

import java.util.*;
import java.util.function.Consumer;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/**
 * 세 번째 레이드 아함카라 3관문 「심장런」. 규칙은 2026-12-22 영상을 재서 맞췄다.
 *  - 심장이 밖에 있는 사람 중 무작위 한 명을 고른다. 그 사람만 심장을 들 수 있고 (웅크리기), 처음 20초를 받는다.
 *  - 운반자 둘레의 보호막 밖에 있으면 다가오는 어둠이 1초에 1씩 쌓여 10이면 사망. 보호막에 들어가면 바로 사라진다.
 *  - 시간이 다 되면 운반자와 보호막 안에 있던 사람이 심장 속으로 끌려간다. 운반마다 한 번, 운반자의 시간이 10초 남으면 심장 속 무작위 자리에 시간의 구슬이 갇힌 사람 수만큼 나타나고, 갇힌 사람이 먹으면 15초로 돌아간다. 한 운반에 한 사람이 하나만 먹을 수 있다.
 *  - 적은 관문이 아니라 방해꾼이다. 길은 언제나 열려 있고, 심장 속에서는 구슬을 먹지 못하게 계속 솟아난다.
 *  - 제단의 고리에 심장을 들고 올라서면 0초라도 성공. 밖에 아무도 없으면 전멸.
 * 수치는 config.yml 의 raid.ahamkara.heart.* 에 있다. 관리자 테스트: /pipilife raid test ahamkara heart [party|stop].
 */
final class AhamkaraHeart implements Listener {
    private static final String P = "raid.ahamkara.heart.", FX = "pipi_ahamkara_heart_fx", NAME = "§c[심장런] §f";
    private static final NamespacedKey SLOW = NamespacedKey.fromString("pipilife:ahamkara_heart_carry");
    // ---- dev/art/ahamkara/map-marks.json (maw + 400 z, within - 400 z). y = feet
    static final double[][] RUN = {{0, 63, 424}, {6, 63, 446}, {26, 65, 462}, {52, 67, 458}, {74, 69, 466}, {92, 69, 466}, {132, 69, 466}, {150, 69, 466}, {186, 69, 466}, {200, 69, 466},
        {208, 71, 478}, {208, 85, 506}, {208, 85, 513}, {199, 85, 522}, {186, 85, 522}, {134, 85, 522}, {130, 89, 522}, {100, 89, 522}};
    /** x, y, z, servants, archers, captain, spread in tenths */
    static final int[][] AMBUSH = {{44, 66, 459, 3, 0, 0, 16}, {80, 69, 466, 2, 1, 0, 24}, {114, 69, 466, 2, 1, 0, 14}, {151, 69, 466, 1, 1, 1, 34}, {184, 69, 466, 2, 1, 0, 20}, {204, 85, 520, 3, 1, 0, 30}, {164, 85, 522, 2, 1, 0, 22}, {142, 85, 522, 2, 1, 0, 22}, {116, 89, 522, 3, 2, 0, 30}},
        FIRES = {{179, 85, 519}, {172, 85, 525}, {165, 85, 519}, {158, 85, 525}, {151, 85, 519}, {144, 85, 525}},
        ARRIVE = {{3, 63, -404}, {5, 63, -398}, {0, 63, -395}, {-5, 63, -398}, {-3, 63, -404}}, 
        ORBS = {{7, 63, -397}, {3, 63, -393}, {-3, 63, -393}, {-7, 63, -397}, {-7, 63, -403}, {-3, 63, -407}, {3, 63, -407}, {7, 63, -403}, {10, 63, -393}, {5, 63, -389}, {-1, 63, -388}, {-7, 63, -390}, {-11, 63, -395}, {-12, 63, -401}, {-10, 63, -407}, {-5, 63, -411}, {1, 63, -412}, {7, 63, -410}, {11, 63, -405}, {12, 63, -399}, {11, 63, -388}, {-1, 63, -384}, {-12, 63, -389}, {-15, 63, -395}, {-14, 63, -407}, {-5, 63, -415}, {1, 63, -416}, {15, 63, -405}, {14, 63, -393}},
        SPAWNS = {{19, 63, -389}, {0, 63, -378}, {-19, 63, -389}, {-19, 63, -411}, {0, 63, -422}, {19, 63, -411}},
        PROGRESS = {{-8, 75, -418}, {-7, 75, -419}, {-5, 75, -419}, {-4, 75, -420}, {-3, 75, -420}, {-1, 75, -420}, {0, 75, -420}, {1, 75, -420}, {3, 75, -420}, {4, 75, -420}, {5, 75, -419}, {7, 75, -419}, {8, 75, -418}};
    static final double[] ALTAR = {100.5, 89, 522.5}, START = {.5, 63, 419.5};
    private static final double WALK = 4.317;      // blocks per second at the vanilla speed .1
    private static final int PULL = 16;            // ticks the claws need to close
    private static final Set<UUID> IN = new HashSet<>(), CARRIERS = new HashSet<>();

    enum Phase { WAIT, CARRY, PULL, WON, WIPE }

    private final PipiLife plugin;
    private AhamkaraRewards rewards;
    void rewards(AhamkaraRewards x) { rewards = x; }
    private final AhamkaraMap map;
    private final AhamkaraMobs mobs;
    private final Random rnd = new Random();
    private Run run;

    private static final class Orb { Location at; WardenFx.Piece ball, glow, beam; }

    private final class Run implements AhamkaraMobs.Field {
        World w; WardenFx fx; Phase phase = Phase.WAIT; Consumer<Boolean> done;
        final Set<UUID> outside = new LinkedHashSet<>(), inside = new LinkedHashSet<>(), taken = new LinkedHashSet<>();   // inside keeps the order of being pulled in
        final Map<UUID, Integer> dark = new HashMap<>();
        final Set<UUID> eaten = new HashSet<>();           // took their orb during this carry
        boolean risen;                                     // the orbs of this carry came up
        final Map<UUID, Location> safe = new HashMap<>();
        final List<Orb> orbs = new ArrayList<>();
        final boolean[] sprung = new boolean[AMBUSH.length];
        final Map<UUID, String> why = new HashMap<>();     // the rule that killed a player: vanilla would blame the last foe that hit
        UUID chosen;                                       // chosen = carrier while phase is CARRY
        Location heart;
        WardenFx.Piece ball, crown, dome, ring, glow;
        int t, left, carries, spawnIn, over, beat, lit = -1;
        final ArrayDeque<int[]> toLoad = new ArrayDeque<>(); final List<int[]> held = new ArrayList<>();   // chunks kept loaded during the run
        boolean solo, ghost; int help; double ghostAt;   // solo test: the friends are played by the plugin
        public World world() { return w; }
        public WardenFx fx() { return fx; }
        public List<Player> targets(AhamkaraMobs.Foe f) { return players(this, f.zone == 1 ? inside : outside); }   // zone 1 = inside the heart
        public int party() { return outside.size() + inside.size(); }
        public double floor(AhamkaraMobs.Foe f) { return 58; }
    }

    AhamkaraHeart(PipiLife plugin, AhamkaraMap map, AhamkaraMobs mobs) {
        this.plugin = plugin; this.map = map; this.mobs = mobs;
        var c = plugin.getConfig();
        c.addDefault(P + "first-seconds", 20);         // 심장을 처음 들었을 때
        c.addDefault(P + "orb-seconds", 15);           // 구슬을 먹으면 이 시간으로 돌아간다
        c.addDefault(P + "orb-at", 10);               // 남은 시간이 이만큼일 때 심장 속에 구슬이 나타난다
        c.addDefault(P + "dark-stacks", 10);           // 어둠이 이만큼 쌓이면 사망 (1초에 1)
        c.addDefault(P + "shield-radius", 5.0);
        c.addDefault(P + "carry-speed", 3.2);          // 심장을 든 사람의 초당 칸 수 (걷기 4.3)
        c.addDefault(P + "fire-damage-pct", 8.0);      // 흰 불: 0.5초마다 최대 체력 비율
    }

    private double cd(String k) { return plugin.getConfig().getDouble(P + k); }
    private int ci(String k) { return plugin.getConfig().getInt(P + k); }

    // ------------------------------------------------------------------ rules (pure, checked by HeartTest)
    /** Ticks left after an orb: back to orbTicks, never less than what is left. */
    static int extended(int left, int orbTicks) { return Math.max(left, orbTicks); }
    /** Stacks of darkness one second later. */
    static int darker(int stacks, boolean shielded) { return shielded ? 0 : stacks + 1; }
    /** Random places for n orbs, 6 blocks from each other. */
    static List<int[]> orbPlaces(Random rnd, int n) {
        List<int[]> all = new ArrayList<>(Arrays.asList(ORBS)), out = new ArrayList<>();
        Collections.shuffle(all, rnd);
        for (double gap : new double[]{6, 4.3}) for (int[] a : all) {
            if (out.size() >= n) return out;
            if (out.stream().allMatch(b -> Math.hypot(a[0] - b[0], a[2] - b[2]) >= gap)) out.add(a);
        }
        return out;
    }
    static double length() { double s = 0; for (int i = 1; i < RUN.length; i++) s += Math.hypot(RUN[i][0] - RUN[i - 1][0], RUN[i][2] - RUN[i - 1][2]); return s; }
    /** Point of the way at distance d. */
    static double[] along(double d) {
        for (int i = 1; i < RUN.length; i++) {
            double[] a = RUN[i - 1], b = RUN[i];
            double n = Math.hypot(b[0] - a[0], b[2] - a[2]);
            if (d <= n || i == RUN.length - 1) {
                double f = Math.max(0, Math.min(1, d / n));
                return new double[]{a[0] + (b[0] - a[0]) * f + .5, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f + .5};
            }
            d -= n;
        }
        return RUN[0];
    }
    /** Distance along the way of the point of it that is nearest to x, y, z. */
    static double progress(double x, double y, double z) {
        double best = 1e9, at = 0, s = 0;
        for (int i = 1; i < RUN.length; i++) {
            double[] a = RUN[i - 1], b = RUN[i];
            double dx = b[0] - a[0], dz = b[2] - a[2], n = Math.hypot(dx, dz), f = Math.max(0, Math.min(1, ((x - .5 - a[0]) * dx + (z - .5 - a[2]) * dz) / n / n));
            double q = Math.hypot(x - .5 - a[0] - dx * f, z - .5 - a[2] - dz * f) + Math.abs(y - a[1] - (b[1] - a[1]) * f);
            if (q < best) { best = q; at = s + n * f; }
            s += n;
        }
        return at;
    }
    private static double progress(Location l) { return progress(l.getX(), l.getY(), l.getZ()); }

    static boolean carrying(Player p) { return CARRIERS.contains(p.getUniqueId()); }
    /** 아함카라 관문을 진행 중인 사람 (귀환석 · 긴급 탈출 · 펫 탑승 금지). */
    static boolean busy(Player p) { return IN.contains(p.getUniqueId()) || AhamkaraRift.sealed(p) || AhamkaraGate.in(p) || AhamkaraEntry.member(p); }

    // ------------------------------------------------------------------ start and end
    String begin(List<Player> party, boolean solo, Consumer<Boolean> done) {
        if (run != null) return "심장런이 이미 진행 중입니다.";
        if (map.building()) return "맵을 만드는 중입니다.";
        World w = map.open();
        if (w == null || w.getBlockAt(100, 88, 522).getType() != Material.GOLD_BLOCK || w.getBlockAt(151, 68, 466).getType() != Material.GOLD_BLOCK || w.getBlockAt(7, 64, -410).getType() == Material.GOLD_BLOCK)
            return "심장런 맵이 없거나 예전 맵입니다. /pipilife maps buildahamkara 를 먼저 실행하세요.";
        Run r = new Run();
        r.w = w;
        r.done = done;
        r.solo = solo;
        for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(FX)) e.remove();
        mobs.orphans(w);
        r.fx = new WardenFx(w, FX);
        run = r;
        int i = 0;
        for (Player p : party) {
            double a = Math.PI * 2 * i++ / Math.max(1, party.size());
            if (!move(p, new Location(w, START[0] + Math.cos(a) * 2.2, START[1], START[2] - 3 + Math.sin(a) * 1.4, 0, 0))) continue;
            r.outside.add(p.getUniqueId());
            IN.add(p.getUniqueId());
            p.sendTitle("§c심장런", "§f심장을 들고 소원 제단까지", 5, 60, 15);
        }
        if (r.outside.isEmpty()) { run = null; return "이동하지 못했습니다."; }
        r.toLoad.addAll(chunks());
        light(r, 0);
        r.heart = new Location(w, START[0], START[1], START[2] + 1);
        drop(r);
        choose(r);
        new BukkitRunnable() {
            @Override public void run() {
                if (run != r) { cancel(); return; }
                try { tick(r); } catch (RuntimeException ex) {
                    plugin.getLogger().log(java.util.logging.Level.SEVERE, "심장런", ex);
                    finish(r, false);
                }
            }
        }.runTaskTimer(plugin, 1, 1);
        return null;
    }

    /** Every chunk of the way (one to each side) and of the room in the heart. They stay loaded during the run: a chunk that unloads while
     *  everybody is elsewhere writes its effects and foes to disk (setPersistent(false) does nothing on this server) and nobody can remove them. */
    static List<int[]> chunks() {
        Set<Long> seen = new HashSet<>();
        List<int[]> out = new ArrayList<>();
        for (double d = 0, n = length(); d <= n + 8; d += 8) { double[] a = along(Math.min(d, n)); near(out, seen, (int) Math.floor(a[0]) >> 4, (int) Math.floor(a[2]) >> 4, 1); }
        near(out, seen, 0, -400 >> 4, 2);
        return out;
    }
    private static void near(List<int[]> out, Set<Long> seen, int cx, int cz, int r) {
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) if (seen.add((long) x << 32 | z & 0xFFFFFFFFL)) out.add(new int[]{x, z});
    }
    /** A few chunks per tick; the fires of the last stretch come when all are there. */
    private void load(Run r) {
        for (int i = 0; i < 4 && !r.toLoad.isEmpty(); i++) {
            int[] c = r.toLoad.poll();
            r.w.addPluginChunkTicket(c[0], c[1], plugin);
            r.held.add(c);
        }
        if (r.toLoad.isEmpty()) for (int[] f : FIRES) r.fx.add("fire", "hrun_fire", f[0] + .5, f[1], f[2] + .5, rnd.nextInt(360), 1.7, 1.9, 1.7, 0);
    }

    private static boolean move(Player p, Location to) {
        if (p.isInsideVehicle()) p.leaveVehicle();
        for (Entity e : List.copyOf(p.getPassengers())) p.removePassenger(e);
        p.setGliding(false);
        p.setVelocity(new Vector());
        p.setFallDistance(0);
        return p.teleport(to);
    }

    private void finish(Run r, boolean won) {
        if (run != r) return;
        run = null;
        release(r);
        mobs.clear(r);
        r.fx.clearAll();
        for (int[] c : r.held) r.w.removePluginChunkTicket(c[0], c[1], plugin);
        r.held.clear();
        IN.removeAll(r.outside);
        IN.removeAll(r.inside);
        r.done.accept(won);
    }

    void shutdown() { if (run != null) finish(run, false); }
    boolean running() { return run != null; }

    private List<Player> players(Run r, Collection<UUID> ids) {
        List<Player> out = new ArrayList<>();
        for (UUID id : ids) { Player p = Bukkit.getPlayer(id); if (p != null && p.isOnline() && !p.isDead() && p.getWorld() == r.w && !RaidDeepDark.ghost(p)) out.add(p); }
        return out;
    }
    private List<Player> all(Run r) { List<Player> l = players(r, r.outside); l.addAll(players(r, r.inside)); return l; }
    private void say(Run r, String text) { for (Player p : all(r)) p.sendMessage(text); }
    private void sound(Run r, Sound s, float v, float pitch) { for (Player p : all(r)) p.playSound(p.getLocation(), s, v, pitch); }
    // ------------------------------------------------------------------ the heart
    /** The heart lies on the floor at r.heart, shining for everybody. */
    private void drop(Run r) {
        r.fx.clear("carry");
        r.fx.clear("heart");
        double x = r.heart.getX(), y = r.heart.getY(), z = r.heart.getZ();
        r.ball = r.fx.add("heart", "hrun_heart", x, y + .95, z, 0, .75, 0).spin(1.2);
        r.glow = r.fx.add("heart", "hrun_flash", x, y + .95, z, 0, 2.6, 0).billboard().tilt(90, 0);
        r.fx.add("heart", "wish_beam", x, y, z, 0, .35, 7, .35, 0);
        AhamkaraMobs.flash(r.fx, r.heart, 1, 11, 18);
        r.w.playSound(r.heart, Sound.BLOCK_BEACON_POWER_SELECT, 1.2f, .7f);
    }

    /** The heart picks one of the players outside. */
    private void choose(Run r) {
        r.phase = Phase.WAIT;
        List<Player> out = players(r, r.outside);
        if (out.isEmpty()) return;
        Player p = out.get(rnd.nextInt(out.size()));
        r.chosen = p.getUniqueId();
        say(r, "§d아함카라의 심장이 §f" + p.getName() + "§d 님을 선택합니다.");
        for (Player q : all(r)) if (q != p) { q.sendTitle("§d다음 운반자: §f" + p.getName(), "", 3, 40, 10); q.playSound(q.getLocation(), Sound.BLOCK_BELL_RESONATE, .6f, 1f); }
        p.sendTitle("§d선택받은 자", "§f심장 앞에서 웅크리면(Shift) 들 수 있습니다", 3, 40, 10);
        p.playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 1.2f);
    }

    /** p = null: the solo test's friend carries. */
    private void take(Run r, Player p) {
        r.phase = Phase.CARRY;
        r.carries++;
        r.left = 20 * ci("first-seconds");
        r.help = r.solo ? Math.min(4, r.carries / 2) : 0;       // solo: every second carry is the player's, with one more trapped friend each time
        r.ghost = p == null;
        r.eaten.clear();
        r.risen = false;
        r.fx.clear("heart");
        double rad = cd("shield-radius");
        Location l = p != null ? p.getLocation() : r.heart;
        if (p != null) {
            CARRIERS.add(p.getUniqueId());
            r.dark.remove(p.getUniqueId());
            r.ball = r.fx.add("carry", "hrun_heart", l.getX(), l.getY() + 2.4, l.getZ(), 0, .42, 0).spin(1);
            r.crown = r.fx.add("carry", "hrun_crown", l.getX(), l.getY() + 2, l.getZ(), 0, .38, 0).spin(1.6);
            r.ball.key(1, 1, .42, .95);
            r.crown.key(1, 1, .38, .18);
            p.addPassenger(r.ball.d);
            p.addPassenger(r.crown.d);     // PipiFacilities (HeartCamera) turns to the third person while the crown sits on the player
            p.sendTitle("", "§d심장을 들었습니다 §8· §f공격과 스킬은 쓸 수 없습니다", 0, 40, 10);
        }
        r.dome = r.fx.add("carry", "hrun_dome", l.getX(), l.getY() + 1, l.getZ(), 0, .5, 0).billboard().tilt(90, 0).follow(2);
        r.ring = r.fx.add("carry", "hrun_ring", l.getX(), l.getY() + .06, l.getZ(), 0, .5, 0).spin(.6).follow(2);
        r.dome.size(rad, rad, rad, 8);
        r.ring.size(rad, 1, rad, 8);
        AhamkaraMobs.ripple(r.fx, l, rad + 1);
        r.w.playSound(l, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 1.2f, .7f);
    }

    private void release(Run r) {
        for (UUID id : List.copyOf(CARRIERS)) {
            CARRIERS.remove(id);
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            for (Entity e : List.copyOf(p.getPassengers())) if (e.getScoreboardTags().contains(FX)) p.removePassenger(e);
            var a = p.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
            if (a != null) unslow(a);
        }
        r.fx.clear("carry");
    }

    /** Everybody carries at the same speed: gear, buffs and sprinting are evened out. */
    private void pace(Player p) {
        var a = p.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        if (a == null) return;
        double now = 0;
        for (AttributeModifier m : a.getModifiers()) if (SLOW.equals(m.getKey())) now = m.getAmount();
        double want = carryModifier(a.getValue(), now, cd("carry-speed"));
        if (Math.abs(want - now) < .004) return;
        unslow(a);
        a.addModifier(new AttributeModifier(SLOW, want, AttributeModifier.Operation.MULTIPLY_SCALAR_1, org.bukkit.inventory.EquipmentSlotGroup.ANY));
    }
    private static void unslow(org.bukkit.attribute.AttributeInstance a) { for (AttributeModifier m : List.copyOf(a.getModifiers())) if (SLOW.equals(m.getKey())) a.removeModifier(m); }
    /** value = attribute now, with our modifier in it. */
    static double carryModifier(double value, double ours, double blocksPerSecond) { return Math.max(-.9, .1 * blocksPerSecond / WALK / Math.max(.001, value / Math.max(.01, 1 + ours)) - 1); }

    // ------------------------------------------------------------------ tick
    private void tick(Run r) {
        r.fx.tick();
        r.t++;
        if (!r.toLoad.isEmpty()) load(r);
        if (r.phase == Phase.WON || r.phase == Phase.WIPE) { ending(r); return; }
        List<Player> out = players(r, r.outside), in = players(r, r.inside);
        if (out.isEmpty() && in.isEmpty()) { finish(r, false); return; }
        if (out.isEmpty() && !r.ghost && r.phase != Phase.PULL) { wipe(r); return; }
        Player carrier = r.phase == Phase.CARRY && !r.ghost ? Bukkit.getPlayer(r.chosen) : null;
        if (r.phase == Phase.CARRY && !r.ghost && (carrier == null || !out.contains(carrier))) {   // died or left with the heart
            carrier = null;
            release(r);
            say(r, "§5심장 박동이 빨라집니다…");
            for (Orb o : r.orbs) remove(o);
            r.orbs.clear();
            drop(r);
            choose(r);
        }
        if (r.phase == Phase.WAIT) waiting(r, out);
        else if (r.phase == Phase.CARRY) carry(r, carrier, out);
        else if (++r.over > PULL) pulled(r);
        if (run != r || r.phase == Phase.WON || r.phase == Phase.WIPE) return;
        out = players(r, r.outside);
        in = players(r, r.inside);
        if (r.phase != Phase.CARRY || r.ghost) carrier = null;
        for (Player p : out) keepOnPath(r, p);
        if (r.t % 20 == 0) darkness(r, carrier, out);
        if (r.t % 10 == 0) fires(out);
        if (r.t % 5 == 0 && !r.ghost) ambush(r, out);
        fightInside(r, in);
        mobs.tick(r, r.t);
        if (r.t % 5 == 0) hud(r, out, in, carrier);
    }

    private void waiting(Run r, List<Player> out) {
        Player p = Bukkit.getPlayer(r.chosen);
        if (p == null || !out.contains(p)) { choose(r); return; }
        if (r.t % 24 == 0) { r.ball.size(.86, .86, .86, 3); r.glow.size(3.6, 3.6, 3.6, 3); r.w.playSound(r.heart, Sound.ENTITY_WARDEN_HEARTBEAT, 1.4f, .9f); }
        if (r.t % 24 == 4) { r.ball.size(.75, .75, .75, 12); r.glow.size(2.6, 2.6, 2.6, 12); }
        if (r.t % 4 == 0) p.spawnParticle(Particle.END_ROD, r.heart.clone().add(0, 1, 0), 3, .4, .6, .4, .02);
    }

    private void carry(Run r, Player carrier, List<Player> out) {
        double d;
        if (r.ghost) {
            r.ghostAt += cd("carry-speed") / 20;
            double[] a = along(d = Math.min(r.ghostAt, length()));
            r.heart = new Location(r.w, a[0], a[1], a[2]);
        } else {
            pace(carrier);
            r.heart = carrier.getLocation();
            d = progress(r.heart);
        }
        Location l = r.heart;
        r.dome.at(l.getX(), l.getY() + 1, l.getZ(), 0);
        r.ring.at(l.getX(), l.getY() + .06, l.getZ(), 0);
        light(r, (int) Math.floor(d / length() * PROGRESS.length + .02));
        if (Math.hypot(l.getX() - ALTAR[0], l.getZ() - ALTAR[2]) < 4.4 && Math.abs(l.getY() - ALTAR[1]) < 2.5) { won(r); return; }   // before the clock: 0 seconds on the ring still counts
        if (--r.left <= 0) { pull(r, carrier, out); return; }
        if (!r.risen && r.left <= 20 * ci("orb-at") && !players(r, r.inside).isEmpty()) orb(r);
        if (r.solo && !r.ghost && r.help > 0 && r.left == 60) { r.help--; extend(r, "동료"); }
        double hurry = 1 - Math.min(1, r.left / 200.);
        if (--r.beat <= 0) {
            r.beat = (int) (24 - 14 * hurry);
            sound(r, Sound.ENTITY_WARDEN_HEARTBEAT, .6f, (float) (.8 + .6 * hurry));
            if (carrier != null) r.ball.size(.5, .5, .5, 2);
        } else if (carrier != null && r.beat == 6) r.ball.size(.42, .42, .42, 5);
        if (carrier != null && r.t % 3 == 0) r.w.spawnParticle(Particle.DUST, l.clone().add(0, 2.5, 0), 3, .25, .3, .25, 0, new Particle.DustOptions(Color.fromRGB(150, 24, 40), 1.4f), true);
        if (r.left < 60 && r.t % 2 == 0) r.w.spawnParticle(Particle.SQUID_INK, l.clone().add(0, .4, 0), 4, .5, .3, .5, .02, null, true);
    }

    private void extend(Run r, String who) {
        r.left = extended(r.left, 20 * ci("orb-seconds"));
        say(r, "§b" + who + "§7 님이 시간의 구슬을 삼켰습니다. §f심장 박동이 느려집니다…");
        sound(r, Sound.BLOCK_BEACON_ACTIVATE, .8f, 1.5f);
        AhamkaraMobs.flash(r.fx, r.heart, 1.4, 6, 15);
        AhamkaraMobs.ripple(r.fx, r.heart, cd("shield-radius"));
    }

    // ------------------------------------------------------------------ pulled into the heart
    /** The clock is out: black claws close over the carrier and everybody in the shield. */
    private void pull(Run r, Player carrier, List<Player> out) {
        r.phase = Phase.PULL;
        r.over = 0;
        r.taken.clear();
        double rad = cd("shield-radius");
        if (carrier != null) for (Player p : out) if (p == carrier || p.getLocation().distanceSquared(r.heart) <= rad * rad) r.taken.add(p.getUniqueId());
        release(r);
        for (UUID id : r.taken) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            Location l = p.getLocation();
            r.fx.add("", "hrun_claws", l.getX(), l.getY() - 2.4, l.getZ(), rnd.nextInt(360), 1.9, PULL + 14).key(1, 7, 1.7, 2.3).key(9, 6, .9, 1.7, .9, 2.2).key(PULL, 10, .7, .5, .7, -.6);
            p.sendTitle("", "§5심장 속으로 끌려갑니다", 2, 14, 10);
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, PULL + 20, 0, false, false, false));
        }
        AhamkaraMobs.shards(r.fx, r.heart, 4, 24);
        sound(r, Sound.ENTITY_WARDEN_SONIC_CHARGE, .7f, .7f);
        r.w.playSound(r.heart, Sound.ENTITY_WITHER_BREAK_BLOCK, .7f, .6f);
        for (Orb o : r.orbs) remove(o);
        r.orbs.clear();
    }

    private void pulled(Run r) {
        int i = r.inside.size();
        boolean back = r.ghost;
        r.ghost = false;
        for (UUID id : r.taken) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || p.isDead() || !r.outside.remove(id)) continue;
            int[] a = ARRIVE[i++ % ARRIVE.length];
            Location to = new Location(r.w, a[0] + .5, a[1], a[2] + .5);
            to.setDirection(new Vector(-a[0], 0, -400 - a[2]));
            move(p, to);
            r.inside.add(id);
            r.dark.remove(id);
            AhamkaraMobs.flash(r.fx, to, 1, 4, 14);
            p.sendTitle("§5심장 속", "", 0, 60, 15);
        }
        r.taken.clear();
        if (r.solo && back) {     // solo: the friend was pulled in, the player is outside again
            for (UUID id : List.copyOf(r.inside)) {
                r.inside.remove(id);
                r.outside.add(id);
                Player p = Bukkit.getPlayer(id);
                if (p != null) { move(p, r.heart.clone()); p.sendMessage(NAME + "§e[혼자 테스트] §7동료가 끌려가고 다시 밖입니다."); }
            }
            clearInside(r);
        }
        drop(r);
        if (r.solo && !back) {    // solo: a friend picks the heart up
            r.ghostAt = progress(r.heart);
            say(r, NAME + "§e[혼자 테스트] §7동료가 심장을 듭니다. 구슬로 시간을 한 번 늘릴 수 있습니다.");
            take(r, null);
            return;
        }
        if (players(r, r.outside).isEmpty()) { wipe(r); return; }
        choose(r);
    }

    // ------------------------------------------------------------------ outside
    private void darkness(Run r, Player carrier, List<Player> out) {
        if (r.carries == 0) return;      // not before the heart was lifted once
        double rad = cd("shield-radius");
        int max = ci("dark-stacks");
        for (Player p : out) {
            if (r.taken.contains(p.getUniqueId())) continue;
            boolean safe = carrier != null && p.getLocation().distanceSquared(carrier.getLocation()) <= rad * rad;
            int n = darker(r.dark.getOrDefault(p.getUniqueId(), 0), safe);
            r.dark.put(p.getUniqueId(), n);
            if (n == 0) continue;
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_NEARBY_CLOSER, .4f + n * .06f, .8f + n * .06f);
            p.spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 1, 0), 3 * n, .5, .7, .5, .02);
            if (n >= max - 3 && n < max) p.sendTitle("", "§4어둠이 삼키려 합니다 §c" + n + " / " + max, 0, 24, 4);
            if (n >= max) { AhamkaraMobs.shards(r.fx, p.getLocation(), 3, 20); kill(r, p, "보호막 밖의 어둠에 삼켜졌습니다"); }
        }
    }

    private void fires(List<Player> out) {
        for (Player p : out) for (int[] f : FIRES) {
            Location l = p.getLocation();
            if (Math.hypot(l.getX() - f[0] - .5, l.getZ() - f[2] - .5) >= 1.8 || Math.abs(l.getY() - f[1]) >= 2) continue;
            p.damage(p.getMaxHealth() * cd("fire-damage-pct") / 100);
            p.playSound(l, Sound.ENTITY_PLAYER_HURT_ON_FIRE, .7f, 1.3f);
            break;
        }
    }

    /** A fall from the bridge ends on the last floor stood on. */
    private void keepOnPath(Run r, Player p) {
        Location l = p.getLocation();
        if (l.getY() >= 61.5 && p.isOnGround()) r.safe.put(p.getUniqueId(), l.clone());
        if (l.getY() >= 59) return;
        Location to = r.safe.getOrDefault(p.getUniqueId(), new Location(r.w, START[0], START[1], START[2]));
        double[] mid = along(Math.max(0, progress(to) - 1));
        Location back = new Location(r.w, mid[0], mid[1] + .1, mid[2], l.getYaw(), l.getPitch());
        boolean heart = carrying(p);
        move(p, back);
        if (heart) { p.addPassenger(r.ball.d); p.addPassenger(r.crown.d); }
        p.playSound(back, Sound.ENTITY_ENDERMAN_TELEPORT, .6f, .7f);
    }

    /** Enemies climb out of the floor ahead of the party. They get in the way; nothing waits for their death. */
    private void ambush(Run r, List<Player> out) {
        if (r.carries == 0 || out.isEmpty()) return;
        double far = 0, back = progress(r.heart);
        for (Player p : out) { double d = progress(p.getLocation()); far = Math.max(far, d); back = Math.min(back, d); }
        for (int i = 0; i < AMBUSH.length; i++) {
            int[] a = AMBUSH[i];
            if (r.sprung[i] || far < progress(a[0] + .5, a[1], a[2] + .5) - 20) continue;
            r.sprung[i] = true;
            if (a[5] > 0) mobs.spawn(r, "captain", a, .5, 0);
            for (int q = 0; q < a[3] + (out.size() - 1) / 2; q++) mobs.spawn(r, "servant", a, a[6] / 10., 0);
            for (int q = 0; q < a[4] + (out.size() - 1) / 3; q++) mobs.spawn(r, "archer", a, a[6] / 10., 0);
        }
        for (AhamkaraMobs.Foe f : mobs.of(r)) if (f.zone == 0 && progress(f.e.getLocation()) < back - 26) mobs.remove(f);   // left behind
    }

    // ------------------------------------------------------------------ inside the heart
    private void clearInside(Run r) {
        for (AhamkaraMobs.Foe f : mobs.of(r)) if (f.zone == 1) mobs.remove(f);
    }

    /** Once per carry, when its clock reaches 10 seconds: as many orbs as trapped players, one for each (사용자 지시 2026-12-22). */
    private void orb(Run r) {
        r.risen = true;
        List<Player> in = players(r, r.inside);
        for (int[] a : orbPlaces(rnd, in.size())) {
            Orb o = new Orb();
            o.at = new Location(r.w, a[0] + .5, a[1] + 1.2, a[2] + .5);
            o.ball = r.fx.add("orb", "hrun_orb", o.at.getX(), o.at.getY(), o.at.getZ(), 0, .1, 0).spin(2.4).key(1, 8, .8);
            o.glow = r.fx.add("orb", "hrun_flash", o.at.getX(), o.at.getY(), o.at.getZ(), 0, 2.4, 0).billboard().tilt(90, 0);
            o.beam = r.fx.add("orb", "wish_beam", o.at.getX(), a[1], o.at.getZ(), 0, .3, 12, .3, 0);
            r.orbs.add(o);
        }
        for (Player q : in) {
            q.playSound(q.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.4f, 1.3f);
            q.sendMessage("§b시간의 구슬 " + r.orbs.size() + "개가 나타났습니다.");
        }
    }

    private void kill(Run r, Player p, String why) { r.why.put(p.getUniqueId(), why); p.setHealth(0); }

    private static void remove(Orb o) { o.ball.d.remove(); o.glow.d.remove(); o.beam.d.remove(); }

    private void fightInside(Run r, List<Player> in) {
        if (in.isEmpty()) return;
        long here = mobs.of(r).stream().filter(f -> f.zone == 1).count();
        if (--r.spawnIn <= 0 && here < 3 + 2L * in.size()) {
            r.spawnIn = Math.max(14, 34 - 5 * in.size());
            mobs.spawn(r, rnd.nextInt(4) == 0 ? "archer" : "servant", SPAWNS[rnd.nextInt(SPAWNS.length)], 1, 1);
        }
        if (r.phase != Phase.CARRY) return;
        for (Player p : in) if (!r.eaten.contains(p.getUniqueId())) for (Orb o : List.copyOf(r.orbs)) {
            Location l = p.getLocation();
            if (Math.hypot(l.getX() - o.at.getX(), l.getZ() - o.at.getZ()) > 2.1 || Math.abs(l.getY() - o.at.getY()) > 3.6) continue;
            r.orbs.remove(o);
            remove(o);
            r.eaten.add(p.getUniqueId());
            AhamkaraMobs.flash(r.fx, o.at, 0, 7, 14);
            extend(r, p.getName());
            p.sendMessage("§7지금은 구슬을 더 먹을 수 없습니다.");
            break;
        }
    }

    /** The wall in the heart shows how far the heart outside is. */
    private void light(Run r, int n) {
        n = Math.max(0, Math.min(PROGRESS.length, n));
        if (n == r.lit) return;
        r.lit = n;
        for (int q = 0; q < PROGRESS.length; q++) for (int y = -1; y <= 1; y++) {
            Material m = q < n ? Material.OCHRE_FROGLIGHT : Material.BLACK_CONCRETE;
            Block b = r.w.getBlockAt(PROGRESS[q][0], PROGRESS[q][1] + y, PROGRESS[q][2]);
            if (b.getType() != m) b.setType(m, false);
        }
    }

    // ------------------------------------------------------------------ screens
    private void hud(Run r, List<Player> out, List<Player> in, Player carrier) {
        String clock = r.phase == Phase.CARRY ? "0:" + String.format(Locale.ROOT, "%02d", (r.left + 19) / 20) : "0:00";
        int max = ci("dark-stacks");
        Player nextUp = r.chosen == null ? null : Bukkit.getPlayer(r.chosen);
        String next = nextUp == null ? "" : nextUp.getName();
        for (Player p : out) {
            int n = r.dark.getOrDefault(p.getUniqueId(), 0);
            String dark = n > 0 ? "  §8|  §c▼ 다가오는 어둠 x" + n + " §8/ " + max : "", far = (int) p.getLocation().distance(r.heart) + "m";
            if (p == carrier) AhamkaraRift.bar(p, "§d▲ 선택받은 자 " + (r.left < 100 ? "§c" : "§f") + clock);
            else if (r.phase == Phase.WAIT && p.getUniqueId().equals(r.chosen)) AhamkaraRift.bar(p, "§d◆ 심장 " + far + " §f웅크리기(Shift)로 심장을 드세요" + dark);
            else AhamkaraRift.bar(p, "§f◆ 심장 " + far + (r.phase == Phase.WAIT ? "  §8|  §d다음 운반자 §f" + next : "") + dark);
        }
        Player c = r.chosen == null ? null : Bukkit.getPlayer(r.chosen);
        String who = r.ghost ? "동료" : c == null ? "" : c.getName();
        if (r.phase != Phase.PULL) for (Player p : in) {
            if (r.phase == Phase.CARRY && r.t % 10 == 0) p.sendTitle((r.left <= 80 ? "§c" : "§f") + clock, "§7운반자 " + who, 0, 16, 4);
            String s;
            if (r.phase != Phase.CARRY) s = "§7다음 운반자 §f" + next + " §7를 기다리는 중";
            else if (!r.risen) s = "§7구슬까지 §f" + Math.max(0, (r.left - 20 * ci("orb-at") + 19) / 20) + "초";
            else if (r.eaten.contains(p.getUniqueId())) s = "§b구슬을 먹었습니다" + (r.orbs.isEmpty() ? "" : " §7· 남은 구슬 " + r.orbs.size() + "개는 동료 몫");
            else if (!r.orbs.isEmpty()) s = "§b◆ 시간의 구슬 " + r.orbs.size() + "개 §7· 가까운 것 §f" + (int) r.orbs.stream().mapToDouble(o -> p.getLocation().distance(o.at)).min().orElse(0) + "m";
            else s = "§7남은 구슬이 없습니다";
            AhamkaraRift.bar(p, s);
        }
    }

    // ------------------------------------------------------------------ endings
    private void won(Run r) {
        r.phase = Phase.WON;
        r.over = 0;
        release(r);
        clearInside(r);
        for (Orb o : r.orbs) remove(o);
        r.orbs.clear();
        int i = 0;
        for (Player p : players(r, r.inside)) move(p, new Location(r.w, ALTAR[0] + 10, ALTAR[1], ALTAR[2] - 4 + 2 * i++, 90, 0));
        double x = ALTAR[0], y = ALTAR[1], z = ALTAR[2];
        r.fx.add("end", "hrun_heart", x, y + 1.4, z, 0, .5, 0).spin(3).key(1, 30, 1.5, 4.5);
        AhamkaraMobs.flash(r.fx, new Location(r.w, x, y, z), 1.4, 22, 48);
        for (int q = 0; q < 3; q++) r.fx.add("", "wish_wave", x, y + .5, z, 0, 1, 34).key(1 + q * 7, 18, 19);
        r.fx.add("end", "wish_beam", x, y, z, 0, .2, 24, .2, 0).key(1, 20, 2, 24, 2, 0);
        for (Player p : all(r)) { p.sendTitle("§6소원이 끝났습니다", "§f심장이 제단에 놓였습니다", 5, 70, 20); p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, .8f); }
        if (rewards != null) rewards.cleared(all(r), 2, r.solo);   // 2구간 보상 (심장런)
    }

    private void wipe(Run r) {
        r.phase = Phase.WIPE;
        r.over = 0;
        release(r);
        for (Player p : all(r)) {
            p.sendTitle("§4전멸", "§7심장을 들 사람이 남지 않았습니다", 0, 60, 20);
            r.fx.add("", "hrun_shards", p.getLocation().getX(), p.getLocation().getY() + 1, p.getLocation().getZ(), 0, 5, 24).key(1, 14, .4).key(15, 6, 6);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, .6f, .6f);
        }
    }

    private void ending(Run r) {
        r.over++;
        if (r.phase == Phase.WIPE && r.over == 16) for (Player p : all(r)) p.setHealth(0);
        if (r.over >= (r.phase == Phase.WON ? 100 : 44)) finish(r, r.phase == Phase.WON);
    }

    // ------------------------------------------------------------------ 관리자 테스트
    void test(Player player, String[] args) {
        if (!player.isOp()) { player.sendMessage("§c관리자 전용 명령어입니다."); return; }
        String mode = args.length > 4 ? args[4].toLowerCase(Locale.ROOT) : "";
        if (mode.equals("stop")) { if (run == null) player.sendMessage(NAME + "진행 중이 아닙니다."); else finish(run, false); return; }
        if (player.isDead()) return;
        List<Player> team = new ArrayList<>(List.of(player));
        if (mode.equals("party")) for (Player p : player.getWorld().getPlayers())
            if (p != player && !p.isDead() && !RaidDeepDark.ghost(p) && p.getLocation().distanceSquared(player.getLocation()) < 256 && team.size() < 6) team.add(p);
        Map<UUID, Location> back = new HashMap<>();
        for (Player p : team) back.put(p.getUniqueId(), p.getLocation());
        String error = begin(team, team.size() == 1, won -> back.forEach((id, l) -> {
            Player p = Bukkit.getPlayer(id);
            if (p == null) return;
            p.sendMessage(NAME + (won ? "§a성공." : "§c실패."));
            if (!p.isDead() && p.getWorld().getName().equals(AhamkaraMap.WORLD)) move(p, l);
        }));
        player.sendMessage(error != null ? "§c" + error : NAME + (team.size() == 1 ? "§e[혼자 테스트] §f끌려가면 동료 역할을 서버가 대신합니다." : "§e[" + team.size() + "명 테스트]") + " §7그만두기: /pipilife raid test ahamkara heart stop");
    }

    // ------------------------------------------------------------------ listeners
    private boolean in(Player p) { return run != null && (run.outside.contains(p.getUniqueId()) || run.inside.contains(p.getUniqueId())); }

    @EventHandler
    public void sneak(PlayerToggleSneakEvent e) {
        Run r = run;
        Player p = e.getPlayer();
        if (r == null || !e.isSneaking() || r.phase != Phase.WAIT || !p.getUniqueId().equals(r.chosen) || p.isDead() || p.getWorld() != r.w || p.getLocation().distanceSquared(r.heart) > 7.3) return;
        take(r, p);
    }

    private void leave(Player p) {
        Run r = run;
        UUID id = p.getUniqueId();
        if (r == null || !IN.remove(id)) return;
        if (CARRIERS.contains(id)) {      // the heart stays where the carrier was; tick() picks the next one
            Location l = p.getWorld() == r.w ? p.getLocation() : r.heart;
            if (l.getY() > 59) r.heart = l;
            release(r);
        }
        r.outside.remove(id);
        r.inside.remove(id);
    }
    /** A crash during a carry would leave the slow step in the player data. */
    @EventHandler public void join(PlayerJoinEvent e) { var a = e.getPlayer().getAttribute(Attribute.GENERIC_MOVEMENT_SPEED); if (a != null) unslow(a); }
    @EventHandler(priority = EventPriority.LOWEST) public void quit(PlayerQuitEvent e) { leave(e.getPlayer()); }
    @EventHandler public void death(PlayerDeathEvent e) {
        if (!in(e.getEntity())) return;
        String why = run.why.remove(e.getEntity().getUniqueId());
        if (why != null) e.setDeathMessage(e.getEntity().getName() + " 님이 " + why);
        if (run.phase != Phase.WIPE && why == null) say(run, "§7" + e.getEntity().getName() + " 님이 쓰러졌습니다.");
        leave(e.getEntity());
    }
    @EventHandler public void changedWorld(PlayerChangedWorldEvent e) { if (in(e.getPlayer()) && e.getPlayer().getWorld() != run.w) leave(e.getPlayer()); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void shortcut(PlayerTeleportEvent e) {
        if (in(e.getPlayer()) && (e.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL || e.getCause() == PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void glide(EntityToggleGlideEvent e) { if (e.isGliding() && e.getEntity() instanceof Player p && in(p)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void fall(EntityDamageEvent e) { if (e.getEntity() instanceof Player p && in(p) && e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true); }


    /** The carrier can not attack. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void hits(EntityDamageByEntityEvent e) {
        Entity from = AhamkaraMobs.source(e.getDamager());
        if (from instanceof Player p && carrying(p)) { e.setCancelled(true); return; }
    }

}
