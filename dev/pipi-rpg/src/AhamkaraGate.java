package dev.pipi.life;

import java.util.*;
import java.util.function.Consumer;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * 세 번째 레이드 아함카라의 1관문 「갈라진 소원」 (dev/plans/ahamkara-raid.md).
 * 두 팀이 붉은 방과 푸른 방에 나뉜다. 한 방 창밖에는 용이, 다른 방에는 비늘 수문장이 있다.
 *   용의 방: 촉수가 바닥에 닿아 있을 때나 불을 뿜은 뒤 빛나는 입을 겨눠 때려 기절시킨다. 기절하면 깃의 눈 10개 중 2개가 켜진다.
 *   수문장의 방: 수문장이 쓰러지면 정수가 바닥에 떨어지고, 주운 사람이 든다. 전망대 옆 기둥 위에 올라간 사람만 빛나는 문양이 보인다. 동료가 알려주면 정수를 든 사람이 그 문양에 방출(Q)해 정화한다. 정수를 든 동안 평타는 작은 레이저, 다른 스킬은 막힌다.
 *   둘 다 끝나면 용과 수문장이 방을 바꾼다. 새로 용을 만난 팀은 용을 기절시키고, 옆 방이 알려준 눈 2개를 겨눠 맞힌다. 틀린 눈 = 전멸.
 *   이번에도 둘 다 끝나면 승강기로 2층에 올라가 한 번 더. 2층까지 끝나면 관문 통과.
 * 사람이 없는 방은 서버가 대신 진행한다 (혼자 테스트). 몬스터(AhamkaraMobs)는 두 방 모두에서 계속 나와 방해만 한다.
 * 수치는 config.yml raid.ahamkara.gate1.*.
 */
final class AhamkaraGate implements Listener {
    private static final String P = "raid.ahamkara.gate1.", TAG = "pipi_ahamkara_gate_fx", NAME = "§6[갈라진 소원] §f";
    static final int[] FLOORS = {60, 100};
    static final int TOP = 150;   // 합류 층 (2관문)
    static final String[] SYMBOLS = {"sun", "moon", "star", "cloud", "mountain", "wave", "lotus", "butterfly", "turtle", "gourd", "bell", "key", "fan", "lantern", "pouch"};
    static final String[] SYMBOL_NAMES = {"해", "달", "별", "구름", "산", "파도", "연꽃", "나비", "거북", "호리병", "종", "열쇠", "부채", "등불", "복주머니"};
    /** where adds climb out (blue side x, z) */
    static final int[][] ADDS = {{30, -15}, {30, 15}, {42, -16}, {52, -12}, {36, 0}};

    // ---- the dragon (model blocks at room size, front = -z, from dev/art/make-ahamkara-moves.mjs; checked by GateTest)
    /** eye_l1..l5, eye_r1..r5 in the stagger pose at 2 s. l = the viewer's left. */
    static final double[][] EYES = {{2.26, 19.73, .53}, {5.09, 18.54, .72}, {7.02, 16.04, .56}, {7.52, 13.03, 1.35}, {6.42, 10.29, 1.55},
        {-2.37, 19.71, .72}, {-5.17, 18.52, 1.15}, {-7.09, 16, 1.14}, {-7.51, 12.99, 1.97}, {-6.39, 10.26, 2.08}};
    static final String[] EYE_NAMES = {"왼쪽 1", "왼쪽 2", "왼쪽 3", "왼쪽 4", "왼쪽 5", "오른쪽 1", "오른쪽 2", "오른쪽 3", "오른쪽 4", "오른쪽 5"};
    /** whipR on the floor (1.05 - 2.2 s): feeler_r1, r2, r3. whipL = the same with x turned round. */
    static final double[][] WHIP = {{11.7, -.36, -4.87}, {11.4, -.27, -6.91}, {10.08, .08, -9.99}};
    static final double[] MAW_FIRE = {-.2, 9.68, -6.56}, MAW_WEAK = {-.05, 9.0, -7.05};
    /** blast: the mouth while it breathes in (blue), and the black orb in front of the wide open mouth (orb pose) */
    static final double[] MAW_UP = {0, 13.9, .8}, ORB_AT = {0, 10.2, -8.8};
    /** eye_l1..l5, eye_r1..r5 in the orb pose (fan spread, all eyes lit) */
    static final double[][] ORB_EYES = {{2.35, 18.36, -4.9}, {5.28, 17.29, -4.11}, {7.2, 14.78, -3.17}, {7.52, 12.17, -1.22}, {6.17, 9.66, -.05},
        {-2.35, 18.36, -4.9}, {-5.28, 17.29, -4.11}, {-7.2, 14.78, -3.17}, {-7.52, 12.17, -1.22}, {-6.17, 9.66, -.05}};
    static final double R_EYE = 1.5, R_WHIP = 1.9, R_MAW = 2.4;
    /** animations (PipiFacilities RaidMobRenderer.AHAM, action number). The X_R / X_L pairs: L = R + 1. Every motion holds its last pose. */
    static final int APPEAR = 10, STAGGER = 16, EYEHIT = 17, RETREAT = 18, RISE_R = 22, SWAY_R = 24, LIFT_R = 26, LOWER_R = 28, BLAST = 30, ORB = 31;
    static final Map<Integer, Integer> LENGTH = Map.of(APPEAR, 72, STAGGER, 88, EYEHIT, 16, RETREAT, 34, RISE_R, 16, LIFT_R, 18, LOWER_R, 16, BLAST, 136, ORB, 32);
    /** ticks: the feeler slams 3 s after it starts swaying and stays down glowing blue for 5 s; the blast glows blue while breathing in,
     *  sprays, then the mouth glows red for 3 s; stagger shows the lit eyes */
    static final int SLAM = 60, PIN = 100, CHARGE_B = 30, FIRE_A = 31, FIRE_B = 63, RED_B = 123, EYES_A = 14, EYES_B = 80;
    /** what the dragon is doing */
    static final int P_APPEAR = 0, P_WAIT = 1, P_RISE = 2, P_SWAY = 3, P_BLAST = 4, P_SETTLE = 5, P_STAGGER = 6, P_ORB = 7, P_DONE = 8;
    /** the fixed places of the symbols on the floor of the watcher room (x on the blue side, z); which symbol goes where is shuffled every time */
    static final int[][] SPOTS = {{27, -15}, {27, -9}, {27, 4}, {27, 18}, {33, -17}, {33, 17}, {37, -6}, {37, 6}, {40, 0}, {40, -17}, {40, 17}, {44, -10}, {42, 4}, {51, -17}, {36, 13}};

    enum Step { ROUND1, SWAP, ROUND2, LIFT, TOP, DIVE, RIFT, LAST, HEART, DONE }
    static final int WIPE = 20, DEATH = 21, WIPE_HIT = 52, DEATH_LEN = 84;
    /** the mouth in the orb pose, the target of the last fight */
    static final double[] ORB_MAW = {0, 10.75, -5.45};
    private static final String P2 = "raid.ahamkara.gate2.";
    static final int Y0 = 48, SR = 20, FALL = 19;   // 시작 바닥, 우물 반지름, the falling motion
    /** 2관문, the top: the dragon climbs out of the well on the north side and looks south over the floor */
    static final double[] TOP_BOSS = {.5, 0, -12.5};
    static final float TOP_YAW = 180;
    /** the six wish sores on the belly in the falling pose (sore0..5_glow, model x 3/16) */
    /** fifteen lumps of pus over the body in the falling pose (cube centres pushed out to the skin, model x 3/16) */
    static final double[][] PUS = {{-2.04, 8.07, 3.32}, {2.47, 7.37, 1.28}, {-3.93, 6.2, 3.26}, {2.82, 3.14, -2.16}, {5.19, 2.74, -.93}, {6.87, 1.68, 3.25}, {.35, 2.91, 4.17}, {-3.23, 3, 3.26},
        {3.92, 3, 2.39}, {.73, 1.75, 6.08}, {.65, 5.52, 5.49}, {4.65, 5.46, 4.11}, {-2.48, 6.94, 6.61}, {.89, 4.12, 7.41}, {-6.34, 7.28, 5.96}};
    static final double R_PUS = 1.2;
    /** the teleport circle on the top (south of the well) and the heart in the heart chamber of the mouth map (maw + 400 z) */
    static final double[] CIRCLE = {.5, 0, -30.5}, HEART_AT = {.5, 66.5, 410.5}, MAW_IN = {.5, 71, 364.5};
    static final double R_CIRCLE = 3.2, R_HEART = 2.4;

    private final PipiLife plugin;
    private final AhamkaraMap map;
    private final AhamkaraMobs mobs;
    private final Random rnd = new Random();
    private static final Set<UUID> IN = new HashSet<>(), HOLDERS = new HashSet<>();
    private static final Map<UUID, ItemStack> STASH = new HashMap<>();   // the hotbar item the essence pushed out when the whole bag was full
    private static AhamkaraGate current;
    private Run run;
    private AhamkaraRift rift;
    private AhamkaraHeart heartRun;
    void rift(AhamkaraRift x) { rift = x; }
    void heartRun(AhamkaraHeart x) { heartRun = x; }
    private AhamkaraRewards rewards;
    void rewards(AhamkaraRewards x) { rewards = x; }

    private final class Room {
        final int side;              // -1 red (west), 1 blue (east)
        final Set<UUID> team = new LinkedHashSet<>();
        Room(int side) { this.side = side; }
        String name() { return side < 0 ? "§c붉은 방" : "§9푸른 방"; }
    }

    private final class Run implements AhamkaraMobs.Field {
        World w; WardenFx fx; Consumer<Boolean> done; boolean solo;
        final Room[] rooms = {new Room(-1), new Room(1)};
        final Map<UUID, Integer> stacks = new HashMap<>(), cool = new HashMap<>();
        final Map<UUID, Location> back = new HashMap<>();
        int floor, t, d;            // d = index of the room the dragon looks into
        Step step = Step.ROUND1;
        // dragon
        LivingEntity dragon; int anim = -1, animT, pause = 60, ph, tent; double stun, dealt; boolean revealed, eyesDone; WardenFx.Piece orb;
        double bx, by, bz; float yaw;   // where the dragon stands now
        // 2관문: boss health over the whole fight, the top rounds and the dive
        double hp = -1, max = 1; org.bukkit.boss.BossBar bar; int rounds, loop; final List<Integer> topEyes = new ArrayList<>();
        double[] sore = new double[0]; int diveT, lastT; boolean riftDone, toRift, gathered; final List<WardenFx.Piece> pus = new ArrayList<>(); double heart, heartMax; WardenFx.Piece heartFx;
        int[] shown = new int[0]; final Set<Integer> hit = new HashSet<>(); int autoD = -1, autoW = -1, swapT;
        // watcher room
        WardenFx.Piece fallen; Location fallenAt; int fallenT;   // the essence on the floor, waiting for somebody to take it
        UUID captain, holder; int essence, target = -1, adds; boolean cleansed;
        final List<double[]> spots = new ArrayList<>(); final List<Integer> ids = new ArrayList<>(); final List<WardenFx.Piece> marks = new ArrayList<>(); WardenFx.Piece ref; int captainAt = -1;
        final Set<UUID> lifted = new HashSet<>();
        int laserAt = -99, releaseAt = -99; String essenceHud = "";
        final List<LivingEntity> weak = new ArrayList<>(); int weakKind; final Map<UUID, int[]> weakHit = new HashMap<>();   // unseen bodies on the blue feeler (1) or the red mouth (2)
        int y() { return top() ? TOP : FLOORS[floor]; }
        boolean top() { return step == Step.TOP || step == Step.DIVE; }
        /** the whole party is one team (top, dive, the room after the rift, the heart) */
        boolean one() { return top() || step == Step.LAST || step == Step.HEART; }
        Room dr() { return rooms[d]; }
        Room wr() { return rooms[1 - d]; }
        public World world() { return w; }
        public WardenFx fx() { return fx; }
        public List<Player> targets(AhamkaraMobs.Foe f) { return players(this, rooms[f.zone]); }
        public int party() { return rooms[0].team.size() + rooms[1].team.size(); }
        public double floor(AhamkaraMobs.Foe f) { return y() - 3; }
        public void killed(AhamkaraMobs.Foe f, Player by) { if (f.e.getUniqueId().equals(captain)) captainDown(this, f.e.getLocation()); }
    }

    AhamkaraGate(PipiLife plugin, AhamkaraMap map, AhamkaraMobs mobs) {
        this.plugin = plugin; this.map = map; this.mobs = mobs;
        var c = plugin.getConfig();
        c.addDefault(P + "essence-seconds", 90);       // 정수를 든 사람이 문양을 정화해야 하는 시간
        c.addDefault(P + "fire-damage-pct", 12.0);     // 불: 0.25초마다, 기둥 뒤에 숨으면 0
        c.addDefault(P + "adds-seconds", 8);           // 방마다 몬스터가 솟는 간격
        c.addDefault(P + "auto-seconds", 20);          // 사람이 없는 방을 서버가 끝내는 시간
        c.addDefault(P + "laser-damage", 450.0);       // 정수 평타: 작은 광역 레이저 (몬스터 피해)
        c.addDefault(P + "laser-range", 14.0);
        c.addDefault(P + "laser-width", 1.4);
        c.addDefault(P + "laser-seconds", .5);         // 레이저 간격
        c.addDefault(P + "release-reach", 3.0);
        c.addDefault(P + "slam-damage-pct", 55.0);      // 촉수 내려찍기 (최대 체력 비율)
        c.addDefault(P + "tentacle-wait-seconds", 6);   // 촉수를 들고 앞에 사람이 오기를 기다리는 시간
        c.addDefault(P + "stun-hits-per-player", 6.0);  // 그로기: 기준 전투력 x 방 인원 x 이 값만큼 평타나 스킬 피해를 넣으면 걸린다
        c.addDefault(P + "tentacle-reach", 14.0);      // 촉수가 사람을 알아보는 거리 (찍는 자리에서 방 안쪽으로)
        c.addDefault(P + "tentacle-wide", 7.0);        // 그 옆 폭의 절반
        c.addDefault(P + "orb-seconds", 25);            // 검은 구체가 터지기까지
        c.addDefault(P2 + "ref-power", 400.0);           // 이 레이드의 기준 전투력(1인). 기믹 체력 = 기준 x 인원 x 배수 (0 = 들어온 파티의 실제 전투력)
        c.addDefault(P + "laser-attack-scale", 1.5);      // 정수 레이저 = 든 사람 공격력 x 이 값 (laser-damage 보다 작으면 laser-damage)
        c.addDefault(P2 + "rounds", 3);                  // 맨 위층: 그로기 횟수 (매번 눈 2개, 모두 기억해 구체 때 맞힌다)
        c.addDefault(P2 + "orb-seconds", 35);            // 맨 위층 검은 구체가 터지기까지
        c.addDefault(P2 + "boss-hits-per-player", 300.0); // 보스 체력 = 파티 공격력 합 x 이 값
        c.addDefault(P2 + "orb-damage-scale", .25);      // 구체 타격이 보스에 주는 피해 (공격력 배율)
        c.addDefault(P2 + "pus-hits-per-player", 2.0);   // 고름 하나를 터뜨리는 데 파티 공격력 합 x 이 값
        c.addDefault(P2 + "pus-pop-pct", 1.0);           // 고름 하나가 터질 때 보스 최대 체력 비율 피해 (15개 = 15%)
        c.addDefault(P2 + "dive-speed", .28);            // 낙하 속도 (블록/틱)
        c.addDefault(P2 + "dive-wait-seconds", 2);       // 마법진으로 옮겨진 뒤 용이 떨어지기 시작하기까지
        c.addDefault(P2 + "last-orb-seconds", 25);       // 소원의 틈 뒤 방: 구체가 터지기까지 (그 안에 남은 5%를 깎는다)
        c.addDefault(P2 + "last-orb-scale", 1.0);        // 그 방에서 구체 타격이 주는 피해 (공격력 배율)
        c.addDefault(P2 + "heart-hits-per-player", 20.0); // 입속 심장 체력 = 파티 공격력 합 x 이 값
        c.addDefault(P + "near-sight", 3.0);            // 정수를 든 사람이 문양을 볼 수 있는 거리
        c.addDefault(P + "captain-again-seconds", 4);   // 정수를 잃으면 수문장이 다시 나오기까지
        current = this;
    }

    private double cd(String k) { return plugin.getConfig().getDouble(P + k); }
    private int ci(String k) { return plugin.getConfig().getInt(P + k); }
    private double cd2(String k) { return plugin.getConfig().getDouble(P2 + k); }
    private int ci2(String k) { return plugin.getConfig().getInt(P2 + k); }

    static boolean in(Player p) { return IN.contains(p.getUniqueId()); }
    /** Holds the essence: it is the weapon now. No other weapon or skill works, only the laser (basic attack) and the release (Q). */
    static boolean holding(Player p) { return HOLDERS.contains(p.getUniqueId()); }
    static void noCombatSwitch(Player p) { bar(p, "§b정수를 든 동안에는 전투 모드를 바꿀 수 없습니다"); }
    /** ClassSkills.cast: a skill key of someone with the essence. slot 5 = 평타. */
    static void essenceKey(Player p, int slot) {
        AhamkaraGate g = current;
        if (g == null || g.run == null) return;
        if (slot == 5) g.laser(g.run, p); else bar(p, "§b정수를 든 동안에는 쓸 수 없습니다");
    }

    // ---- the essence item: it becomes the weapon, it stays locked in the hand and leaves only by the release (Q)
    private static final NamespacedKey ESSENCE = new NamespacedKey("pipilife", "wish_essence");
    static boolean isEssence(ItemStack it) { return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(ESSENCE, PersistentDataType.BYTE); }
    private static ItemStack essenceItem() {
        ItemStack it = new ItemStack(Material.HEART_OF_THE_SEA);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName("§b소원의 정수");
        m.setLore(List.of("§7평타: 작은 광역 레이저", "§7Q: 방출 (기둥 아래와 같은 문양 옆에서)", "§c틀린 문양에 방출하면 죽습니다", "§8방출하기 전에는 버릴 수도, 손에서 뗄 수도 없습니다"));
        m.getPersistentDataContainer().set(ESSENCE, PersistentDataType.BYTE, (byte) 1);
        m.setEnchantmentGlintOverride(true);
        it.setItemMeta(m);
        return it;
    }
    /** Puts the essence in the hand. The combat weapon (Armory mark) is never taken out of the bag, so Armory still finds it. */
    private static void hand(Player p) {
        PlayerInventory inv = p.getInventory();
        int slot = -1;
        for (int i = 0; i < 9 && slot < 0; i++) { ItemStack it = inv.getItem(i); if (it == null || it.getType().isAir()) slot = i; }
        if (slot < 0) {
            slot = inv.getHeldItemSlot();
            if (Armory.isCombatWeapon(p, inv.getItem(slot))) slot = slot == 0 ? 1 : 0;
            ItemStack old = inv.getItem(slot);
            int free = inv.firstEmpty();
            if (free >= 0) inv.setItem(free, old); else STASH.put(p.getUniqueId(), old);
        }
        inv.setItem(slot, essenceItem());
        inv.setHeldItemSlot(slot);
    }
    /** Takes every essence out of the bag and gives back what it pushed out. */
    static void unhand(Player p) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) if (isEssence(inv.getItem(i))) inv.setItem(i, null);
        if (isEssence(p.getItemOnCursor())) p.setItemOnCursor(null);
        int weapon = Armory.combatSlot(p);
        if (weapon >= 0) p.getInventory().setHeldItemSlot(weapon);   // still in combat mode: the weapon comes back into the hand
        ItemStack back = STASH.remove(p.getUniqueId());
        if (back != null) for (ItemStack rest : inv.addItem(back).values()) p.getWorld().dropItemNaturally(p.getLocation(), rest);
    }
    /** The holder lets go of the essence (cleansed, died, left, passed on). */
    private void letGo(Run r) {
        if (r.holder == null) return;
        HOLDERS.remove(r.holder);
        r.essenceHud = "";
        Player h = Bukkit.getPlayer(r.holder);
        if (h != null) { unhand(h); h.sendMessage("PIPI_ESSENCE:off"); }
        r.holder = null;
    }
    /** On top of the 정해진 기둥 (the pillar by the platform, top at floor+11, map.mjs room.perch): the only place the lit symbol
     *  shows from. From its front edge all 15 symbols are in view at once. */
    static boolean onPerch(int side, int floor, Location l) {
        int bx = (int) Math.floor(l.getX()) * side, bz = (int) Math.floor(l.getZ());   // the 3x3 pillar blocks: x side*46..side*48, z 10..12
        return bx >= 46 && bx <= 48 && bz >= 10 && bz <= 12 && l.getY() > floor + 11.5 && l.getY() < floor + 16;
    }
    /** A dragon this server run made (one that backs off is still shown after the fight let go of it) or a weak spot of the running fight. */
    boolean live(Entity e) { return DRAGONS.contains(e.getEntityId()) || weakSpot(run, e); }
    private static final Set<Integer> DRAGONS = new HashSet<>();
    private static boolean weakSpot(Run r, Entity e) { if (r != null) for (LivingEntity w : r.weak) if (w.getEntityId() == e.getEntityId()) return true; return false; }

    // ------------------------------------------------------------------ geometry (pure, checked by GateTest)
    /** Where a point of the dragon model is in the world: dragon at bx, by, bz with that yaw (Minecraft degrees). */
    static double[] world(double[] m, double bx, double by, double bz, float yaw, boolean flip) {
        double a = Math.toRadians(180 - yaw), x = flip ? -m[0] : m[0];
        return new double[]{bx + x * Math.cos(a) + m[2] * Math.sin(a), by + m[1], bz - x * Math.sin(a) + m[2] * Math.cos(a)};
    }
    /** Distance along the ray at which it passes within r of the point, or -1. */
    static double aim(double[] eye, double[] dir, double[] p, double r, double far) {
        double vx = p[0] - eye[0], vy = p[1] - eye[1], vz = p[2] - eye[2], t = vx * dir[0] + vy * dir[1] + vz * dir[2];
        if (t < 0 || t > far) return -1;
        double dx = vx - dir[0] * t, dy = vy - dir[1] * t, dz = vz - dir[2] * t;
        return dx * dx + dy * dy + dz * dz <= r * r ? t : -1;
    }
    static double bossX(int side) { return side * 13 + .5; }
    static float bossYaw(int side) { return side > 0 ? -90 : 90; }
    /** The symbol places of the watcher room on that side, centres at floor + 1.6 (no stands: the symbols float over the bare floor). */
    static List<double[]> spotsOf(int side, int floor) {
        List<double[]> out = new ArrayList<>();
        for (int[] s : SPOTS) out.add(new double[]{side * s[0] + .5, floor + 1.6, s[1] + .5});
        return out;
    }
    static boolean inRoom(int side, int floor, Location l) {
        double ax = l.getX() * side;
        return ax > 22.5 && ax < 63.5 && Math.abs(l.getZ() - .5) < 22.5 && l.getY() > floor - .5 && l.getY() < floor + 29;
    }
    static int need(int base, int per, int people) { return base + per * Math.max(1, people); }
    /** two different eyes */
    static int[] pickEyes(Random rnd) { int a = rnd.nextInt(10), b = rnd.nextInt(9); if (b >= a) b++; return new int[]{a, b}; }

    private Location spawnOf(Run r, Room room) { return new Location(r.w, room.side * 50 + .5, r.y() + 1, .5, room.side > 0 ? 90 : -90, 0); }
    private Location liftOf(Run r, Room room, int y) { return new Location(r.w, room.side * 57 + .5, y + 1, .5, room.side > 0 ? 90 : -90, 0); }
    private double[] dragonPoint(Run r, double[] m, boolean flip) { return world(m, r.bx, r.by, r.bz, r.yaw, flip); }
    /** who fights the dragon: its room, on the top everyone */
    private List<Player> crew(Run r) { return r.one() ? all(r) : players(r, r.dr()); }
    /** two eyes that were not lit before on the top */
    static int[] pickNew(Random rnd, Collection<Integer> not) {
        List<Integer> free = new ArrayList<>(); for (int i = 0; i < 10; i++) if (!not.contains(i)) free.add(i);
        Collections.shuffle(free, rnd); return new int[]{free.get(0), free.get(1)};
    }

    // ------------------------------------------------------------------ start and end
    /** Splits the party into the two rooms and starts. done gets true when both floors are through. */
    String begin(List<Player> party, boolean solo, Consumer<Boolean> done) {
        if (run != null) return "1관문이 이미 진행 중입니다.";
        if (map.building()) return "맵을 만드는 중입니다.";
        World w = map.open();
        if (w == null || w.getBlockAt(50, FLOORS[0], 0).getType().isAir()) return "아함카라 맵이 없습니다. /pipilife maps buildahamkara 를 먼저 실행하세요.";
        Run r = new Run();
        r.w = w; r.done = done; r.solo = solo;
        r.fx = new WardenFx(w, TAG);
        for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        mobs.orphans(w);
        run = r;
        for (int i = 0; i < party.size(); i++) {
            Player p = party.get(i);
            Room room = r.rooms[i < (party.size() + 1) / 2 ? 0 : 1];
            r.back.put(p.getUniqueId(), p.getLocation());
            if (p.isInsideVehicle()) p.leaveVehicle();
            if (!p.teleport(spawnOf(r, room))) continue;
            room.team.add(p.getUniqueId());
            IN.add(p.getUniqueId());
            p.setFallDistance(0);
            p.sendTitle("§6갈라진 소원", room.name(), 5, 60, 15);
        }
        if (IN.isEmpty()) { run = null; return "이동하지 못했습니다."; }
        double sum = power(all(r));
        r.max = r.hp = Math.max(1, sum * cd2("boss-hits-per-player"));
        r.bar = Bukkit.createBossBar("§6아함카라", org.bukkit.boss.BarColor.RED, org.bukkit.boss.BarStyle.SEGMENTED_20);
        for (Player p : all(r)) r.bar.addPlayer(p);
        startFloor(r);
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override public void run() {
                if (run != r) { cancel(); return; }
                try { tick(r); } catch (RuntimeException ex) { plugin.getLogger().log(java.util.logging.Level.SEVERE, "아함카라 1관문", ex); finish(r, false); }
            }
        }.runTaskTimer(plugin, 1, 1);
        return null;
    }

    private void startFloor(Run r) {
        r.d = rnd.nextInt(2);
        r.step = Step.ROUND1;
        r.revealed = r.eyesDone = r.cleansed = false;
        r.shown = new int[0];
        r.hit.clear();
        r.lifted.clear();
        r.fx.clear("lift");
        summonDragon(r);
        watcherRoom(r);
    }

    private void finish(Run r, boolean won) {
        if (run != r) return;
        run = null;
        mobs.clear(r);
        if (r.dragon != null) r.dragon.remove();
        letGo(r);
        clearWeak(r);
        r.fx.clearAll();
        if (r.bar != null) r.bar.removeAll();
        for (Room room : r.rooms) { IN.removeAll(room.team); HOLDERS.removeAll(room.team); }
        r.done.accept(won);
    }
    void shutdown() { if (run != null) finish(run, false); }
    boolean running() { return run != null; }
    /** AhamkaraEntry: the whole party (the fallen stand up) when the heart run starts; null for tests. */
    void regroup(java.util.function.UnaryOperator<List<Player>> f) { regroup = f; }
    private java.util.function.UnaryOperator<List<Player>> regroup;

    private List<Player> players(Run r, Room room) {
        List<Player> out = new ArrayList<>();
        for (UUID id : room.team) { Player p = Bukkit.getPlayer(id); if (p != null && p.isOnline() && !p.isDead() && p.getWorld() == r.w && !RaidDeepDark.ghost(p)) out.add(p); }
        return out;
    }
    private List<Player> all(Run r) { List<Player> l = players(r, r.rooms[0]); l.addAll(players(r, r.rooms[1])); return l; }
    private void say(Run r, String text) { for (Player p : all(r)) p.sendMessage(text); }
    private Room roomOf(Run r, Player p) { for (Room room : r.rooms) if (room.team.contains(p.getUniqueId())) return room; return null; }
    private static void bar(Player p, String text) { p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(text)); }

    // ------------------------------------------------------------------ the tick
    private void tick(Run r) {
        r.fx.tick();
        r.t++;
        weakSpots(r);
        if (r.step == Step.RIFT) return;   // AhamkaraRift has the players
        if (r.toRift) { r.toRift = false; goRift(r); return; }
        if (all(r).isEmpty()) { finish(r, false); return; }
        if (r.t % 20 == 0) keepInRooms(r);
        switch (r.step) {
            case ROUND1, ROUND2 -> { dragonTick(r); watcherTick(r); if (r.t % 20 == 0) adds(r); }
            case SWAP -> swapTick(r);
            case LIFT -> liftTick(r);
            case TOP -> { dragonTick(r); if (r.t % 20 == 0) topAdds(r); }
            case DIVE -> diveTick(r);
            case LAST -> lastTick(r);
            case HEART -> heartTick(r);
            default -> { }
        }
        if (run != r) return;
        mobs.tick(r, r.t);
        if (run == r && r.t % 5 == 0) hud(r);
        if (run == r && r.step == Step.ROUND1 && r.revealed && r.cleansed && r.ph != P_STAGGER) swap(r);
        if (run == r && r.step != Step.LIFT && r.step != Step.DONE && floorDone(r)) floorClear(r);
    }

    private void keepInRooms(Run r) {
        if (r.step == Step.DIVE) { if (!r.gathered) for (Player p : all(r)) if (p.getLocation().getY() < TOP - 2) { p.teleport(topSpawn(r)); p.setFallDistance(0); bar(p, "§b아직 내려갈 수 없습니다"); } return; }
        if (r.step == Step.HEART) { for (Player p : all(r)) if (p.getLocation().getY() < 50) { p.teleport(new Location(r.w, MAW_IN[0], MAW_IN[1], MAW_IN[2], 0, 0)); p.setFallDistance(0); } return; }
        if (r.step == Step.LAST) {   // everybody in the red room
            Room room = r.rooms[0];
            for (Player p : all(r)) if (!inRoom(room.side, r.y(), p.getLocation())) { p.teleport(spawnOf(r, room)); p.setFallDistance(0); bar(p, "§c방을 떠날 수 없습니다"); }
            return;
        }
        if (r.step == Step.TOP) {   // nobody goes down the well before the dragon does
            for (Player p : all(r)) if (p.getLocation().getY() < TOP - 2) { p.teleport(topSpawn(r)); p.setFallDistance(0); bar(p, "§c아직 용이 우물 위에 있습니다"); }
            return;
        }
        for (Room room : r.rooms) for (Player p : players(r, room)) {
            if (r.step == Step.LIFT && r.lifted.contains(p.getUniqueId())) continue;
            if (!inRoom(room.side, r.y(), p.getLocation())) { p.teleport(spawnOf(r, room)); p.setFallDistance(0); bar(p, "§c관문이 끝날 때까지 방을 떠날 수 없습니다."); }
        }
    }

    private boolean floorDone(Run r) { return r.step == Step.ROUND2 && r.eyesDone && r.cleansed; }

    // ---- dragon
    private void summonDragon(Run r) {
        if (r.dragon != null) r.dragon.remove();
        r.fx.clear("slam");
        removeOrb(r);
        int s = r.dr().side;
        r.bx = bossX(s); r.by = r.y() + 1; r.bz = .5; r.yaw = bossYaw(s);
        r.dragon = Bridge.spawn(r.w, "ahamkara", r.bx, r.by, r.bz, r.yaw);
        if (r.dragon != null) { r.dragon.addScoreboardTag(TAG); r.dragon.setPersistent(false); r.dragon.setInvulnerable(true); r.dragon.setSilent(true); }
        play(r, APPEAR);
        r.ph = P_APPEAR;
        r.stun = 0;
        r.autoD = r.t + ci("auto-seconds") * 20;
        for (Player p : crew(r)) p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, .7f);
    }

    private void play(Run r, int a) { play(r, a, LENGTH.getOrDefault(a, 40)); }
    private void play(Run r, int a, int ticks) { r.anim = a; r.animT = 0; if (r.dragon != null) Bridge.act(r.dragon, a, ticks); }
    private void eyesLit(Run r, int mask) { if (r.dragon != null) Bridge.eyes(r.dragon, mask); }
    private void removeOrb(Run r) { if (r.orb != null && r.orb.d.isValid()) r.orb.d.remove(); r.orb = null; }
    private void rest(Run r, int ticks) { r.ph = P_WAIT; r.pause = ticks; }

    // The dragon room (user 2026-12-22). Round 1: 3 s after it shows up the dragon either raises a feeler or breathes.
    //  feeler: it comes up in front and waits for someone to stand before it (lure), sways 3 s and slams; then it lies 5 s glowing blue.
    //  blast: the mouth glows blue while it breathes in, it sprays fire (hide behind a pillar), then the mouth glows red for 3 s.
    //  Enough damage on the blue feeler or the red mouth staggers it and two eyes light up: tell them to the other room.
    // Round 2 (the other room): mouth wide open, a black orb grows in it and every eye is lit. Hits on the orb are damage; hitting the
    //  two told eyes once each staggers it and it backs off. The orb bursts when its time runs out: everyone dies.
    private void dragonTick(Run r) {
        List<Player> them = crew(r);
        if (them.isEmpty() && !r.top()) {   // nobody in the dragon room: the server plays that team
            if (r.t >= r.autoD) { if (r.step == Step.ROUND1 && !r.revealed) { r.shown = pickEyes(rnd); r.revealed = true; } else if (r.step == Step.ROUND2 && !r.eyesDone) { r.eyesDone = true; removeOrb(r); eyesLit(r, 0); } }
            return;
        }
        int k = ++r.animT;
        switch (r.ph) {
            case P_APPEAR -> { if (k >= LENGTH.get(APPEAR)) rest(r, 60); }   // "3초 뒤에"
            case P_WAIT -> {
                if (--r.pause > 0) return;
                if (r.step == Step.ROUND2) { if (!r.eyesDone) startOrb(r, them); else r.ph = P_DONE; return; }
                if (r.step == Step.LAST) { if (r.hp > 0) startOrb(r, them); return; }
                if (r.step == Step.TOP && r.rounds >= ci2("rounds")) { r.shown = r.topEyes.stream().mapToInt(Integer::intValue).toArray(); startOrb(r, them); return; }
                if (rnd.nextBoolean()) { r.tent = rnd.nextInt(2); play(r, RISE_R + r.tent, 20 * 60); r.ph = P_RISE; }
                else { play(r, BLAST); r.ph = P_BLAST; for (Player p : them) { p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, .8f, 1.3f); } }
            }
            case P_RISE -> {
                if (k < LENGTH.get(RISE_R)) return;
                boolean lured = false;
                for (Player p : them) lured |= lures(r, p.getLocation(), r.tent == 1);
                if (lured) {
                    play(r, SWAY_R + r.tent, SLAM + PIN + 4);
                    r.ph = P_SWAY;
                    double[] c = tentacleMid(r, r.tent == 1);
                    r.fx.telegraph("slam", "disc", c[0], r.by, c[2], 0, 4.2, SLAM);   // cleared when it hits: these pieces have no life of their own
                    
                } else if (k >= LENGTH.get(RISE_R) + ci("tentacle-wait-seconds") * 20) { play(r, LOWER_R + r.tent); r.ph = P_SETTLE; }
                else if (k % 10 == 0) pulse(r, tentacleUp(r, r.tent == 1), 140, 140, 150, .9);
            }
            case P_SWAY -> {
                if (k == SLAM) { r.fx.clear("slam"); slam(r, them, r.tent == 1); }
                if (k > SLAM && k <= SLAM + PIN && k % 3 == 0) for (double[] m : WHIP) pulse(r, dragonPoint(r, m, r.tent == 1), 60, 150, 255, 1.6);
                if (k >= SLAM + PIN) { play(r, LIFT_R + r.tent); r.ph = P_SETTLE; }
            }
            case P_BLAST -> {
                if (k <= CHARGE_B && k % 2 == 0) pulse(r, dragonPoint(r, MAW_UP, false), 60, 150, 255, 2.2);
                if (k >= FIRE_A && k <= FIRE_B && k % 5 == 0) fire(r, them);
                if (k > FIRE_B && k <= RED_B && k % 2 == 0) pulse(r, dragonPoint(r, MAW_WEAK, false), 255, 40, 30, 2.4);
                if (k >= LENGTH.get(BLAST)) rest(r, 60);
            }
            case P_SETTLE -> { if (k >= LENGTH.getOrDefault(r.anim, 20)) rest(r, 60); }
            case P_STAGGER -> {
                boolean shows = r.step == Step.ROUND1 || r.step == Step.TOP && !r.eyesDone;
                if (shows && k == EYES_A) { int m = 0; for (int e : r.shown) m |= 1 << e; eyesLit(r, m); }
                if (shows && k == EYES_B) eyesLit(r, 0);
                if (k >= LENGTH.get(STAGGER)) {
                    if (r.step == Step.ROUND2) r.ph = P_DONE;
                    else if (r.step == Step.TOP && r.eyesDone) startDive(r);
                    else { if (r.step == Step.TOP) { r.rounds++; r.revealed = false; } rest(r, 60); }
                }
            }
            case P_ORB -> orbTick(r, them, k);
            default -> { }
        }
    }

    /** a glow at a point of the dragon (blue feeler, blue / red mouth) */
    private void pulse(Run r, double[] q, int red, int green, int blue, double spread) {
        r.w.spawnParticle(Particle.DUST, q[0], q[1], q[2], 14, spread * .4, spread * .4, spread * .4, 0, new Particle.DustOptions(Color.fromRGB(red, green, blue), 2.4f), true);
        r.w.spawnParticle(Particle.END_ROD, q[0], q[1], q[2], 1, spread * .3, spread * .3, spread * .3, 0, null, true);
    }
    private double[] tentacleMid(Run r, boolean left) { double[] a = dragonPoint(r, WHIP[0], left), b = dragonPoint(r, WHIP[2], left); return new double[]{(a[0] + b[0]) / 2, r.by, (a[2] + b[2]) / 2}; }
    private double[] tentacleUp(Run r, boolean left) { return dragonPoint(r, new double[]{12.2, 7.4, -5.2}, left); }
    /** standing where the feeler would come down = "in front of it" */
    private boolean inFront(Run r, Location l, boolean left) { double[] c = tentacleMid(r, left); return Math.hypot(l.getX() - c[0], l.getZ() - c[2]) <= 4.2 && l.getY() < r.by + 3; }

    /** Near enough to bring the feeler down: a lane from the place it hits into the room (user 2026-12-23; the place it hits is the same). */
    private boolean lures(Run r, Location l, boolean left) { return inFront(r, l, left) || l.getY() < r.by + 3 && lane(l.getX(), l.getZ(), r.bx, r.bz, r.yaw, left, cd("tentacle-reach"), cd("tentacle-wide")); }
    static boolean lane(double x, double z, double bx, double bz, float yaw, boolean left, double reach, double wide) {
        double[] a = world(WHIP[0], bx, 0, bz, yaw, left), b = world(WHIP[2], bx, 0, bz, yaw, left), o = world(new double[]{0, 0, 0}, bx, 0, bz, yaw, false), f = world(new double[]{0, 0, -1}, bx, 0, bz, yaw, false);
        double fx = f[0] - o[0], fz = f[2] - o[2], dx = x - (a[0] + b[0]) / 2, dz = z - (a[2] + b[2]) / 2, ahead = dx * fx + dz * fz, side = Math.abs(dx * fz - dz * fx);
        return ahead > -2 && ahead <= reach && side <= wide;
    }

    // ---- the weak spots: unseen bodies that basic attacks and skills hit like any foe (user 2026-12-23: no aiming with the crosshair)
    private void weakSpots(Run r) {
        int k = r.animT, want = 0;
        if (r.dragon != null && (r.step == Step.ROUND1 || r.step == Step.TOP) && !r.revealed && !r.eyesDone) {
            if (r.ph == P_SWAY && k >= SLAM && k <= SLAM + PIN) want = 1;
            else if (r.ph == P_BLAST && k > FIRE_B && k <= RED_B) want = 2;
        }
        if (want == r.weakKind) return;
        clearWeak(r);
        r.weakKind = want;
        if (want == 1) for (double[] m : WHIP) weakBody(r, dragonPoint(r, new double[]{m[0], 0, m[2]}, r.tent == 1), 6);
        if (want == 2) {
            weakBody(r, dragonPoint(r, new double[]{MAW_WEAK[0], MAW_WEAK[1] - 2.3, MAW_WEAK[2]}, false), 9);
            for (int i = 0; i < 2; i++) weakBody(r, dragonPoint(r, new double[]{0, 3.1 * i, -9.5}, false), 6);   // below the mouth, for swords
        }
    }
    private void weakBody(Run r, double[] q, int size) {
        r.weak.add(r.w.spawn(new Location(r.w, q[0], q[1], q[2]), Slime.class, e -> {
            e.setSize(size);
            e.setAI(false);
            e.setGravity(false);
            e.setSilent(true);
            e.setInvisible(true);
            e.setCollidable(false);
            e.setPersistent(false);
            e.setRemoveWhenFarAway(false);
            e.addScoreboardTag(TAG);
        }));
    }
    private void clearWeak(Run r) { for (LivingEntity e : r.weak) e.remove(); r.weak.clear(); r.weakHit.clear(); r.weakKind = 0; }

    /** Damage of a basic attack or skill on a weak spot fills the stagger. */
    private void weakDamage(Run r, Player p, LivingEntity e, double dmg) {
        if (!r.one() && !r.dr().team.contains(p.getUniqueId()) || r.revealed || r.eyesDone) return;
        int[] last = r.weakHit.get(p.getUniqueId());
        if (last != null && last[0] == r.t && last[1] != e.getEntityId()) return;   // one wide skill over several bodies counts once
        r.weakHit.put(p.getUniqueId(), new int[]{r.t, e.getEntityId()});
        r.stun += dmg;
        mobs.number(e, dmg);
        Location c = e.getLocation().add(0, e.getHeight() / 2, 0);
        r.w.spawnParticle(Particle.CRIT, c, 12, .5, .5, .5, .3, null, true);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, .8f, 1.2f);
        if (r.stun >= stunNeed(r)) stagger(r);
    }
    private void stagger(Run r) {
        r.stun = 0;
        play(r, STAGGER);
        r.ph = P_STAGGER;
        r.w.playSound(r.dragon.getLocation(), Sound.ENTITY_ENDER_DRAGON_HURT, 2f, .5f);
        r.shown = r.top() ? pickNew(rnd, r.topEyes) : pickEyes(rnd);
        r.revealed = true;
        if (r.top()) for (int e : r.shown) r.topEyes.add(e);
    }

    private void slam(Run r, List<Player> them, boolean left) {
        double dmg = cd("slam-damage-pct") / 100;
        for (double[] m : WHIP) { double[] q = dragonPoint(r, m, left); r.fx.crater("rage", q[0], r.by, q[2], 2.2, PIN); }
        double[] c = tentacleMid(r, left);
        r.w.playSound(new Location(r.w, c[0], r.by, c[2]), Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.6f, .6f);
        for (Player p : them) {
            Location l = p.getLocation();
            boolean near = inFront(r, l, left);
            for (double[] m : WHIP) { double[] q = dragonPoint(r, m, left); if (Math.hypot(l.getX() - q[0], l.getZ() - q[2]) < 2.6 && l.getY() < r.by + 3) near = true; }
            if (near) { hurt(p, dmg); Vector out = new Vector(l.getX() - r.bx, 0, l.getZ() - r.bz); if (out.lengthSquared() < .01) out = new Vector(0, 0, -1); p.setVelocity(out.normalize().setY(.5).multiply(.9)); }
        }
    }

    private void fire(Run r, List<Player> them) {
        double[] m = dragonPoint(r, MAW_FIRE, false);
        Location from = new Location(r.w, m[0], m[1], m[2]);
        r.w.spawnParticle(Particle.FLAME, from, 40, 2, 1, 2, .25, null, true);
        double pct = cd("fire-damage-pct") / 100;
        for (Player p : them) {
            Location e = p.getEyeLocation();
            Vector to = e.toVector().subtract(from.toVector());
            RayTraceResult hit = r.w.rayTraceBlocks(from, to.clone().normalize(), to.length() - .3, FluidCollisionMode.NEVER, true);
            if (hit != null) continue;   // hidden behind a pillar
            hurt(p, pct);
            p.setFireTicks(30);
            r.w.spawnParticle(Particle.FLAME, e, 8, .3, .5, .3, .02);
        }
    }

    // ---- round 2: the black orb
    private void startOrb(Run r, List<Player> them) {
        play(r, ORB, LENGTH.get(ORB) + orbTicks(r) + 40);
        r.ph = P_ORB;
        r.hit.clear();
        for (Player p : them) { p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.2f, .5f); }
    }
    private int orbTicks(Run r) { return (r.step == Step.LAST ? ci2("last-orb-seconds") : r.top() ? ci2("orb-seconds") : ci("orb-seconds")) * 20; }
    private double orbSize(Run r, int k) { int open = LENGTH.get(ORB), all = Math.max(1, orbTicks(r)); return 1.2 + 4.8 * Math.max(0, Math.min(1, (k - open) / (double) all)); }
    private void orbTick(Run r, List<Player> them, int k) {
        int open = LENGTH.get(ORB), all = orbTicks(r);
        double[] c = dragonPoint(r, ORB_AT, false);
        if (k == open) {
            if (r.step != Step.LAST) eyesLit(r, (1 << EYES.length) - 1);   // every eye is lit (not in the room after the rift)
            r.orb = r.fx.add("orb", "orb", c[0], c[1], c[2], 0, 1.2, 0).spin(1.5).key(1, all, 6.0);
        }
        if (k > open && k % 4 == 0) { double s = orbSize(r, k); r.w.spawnParticle(Particle.DUST, c[0], c[1], c[2], 10, s * .3, s * .3, s * .3, 0, new Particle.DustOptions(Color.fromRGB(20, 8, 30), 3f), true); }
        if (k > open && (k - open) % 20 == 0) for (Player p : them) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_AMBIENT, .8f, .5f + (k - open) / (float) all);
        if (k >= open + all) {
            removeOrb(r);
            r.fx.boom("rage", c[0], c[1], c[2], 8);
            wipe(r, "검은 구체가 터졌습니다");
        }
    }

    private static void hurt(Player p, double pct) {
        var a = p.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        p.damage((a == null ? 20 : a.getValue()) * pct);
    }
    /** the hit of one aimed attack: the player's own 공격력 */
    private static double attack(Player p) { try { return Math.max(1, CombatStats.stats(p).attackBonus()); } catch (RuntimeException ex) { return 10; } }

    /** An aimed hit by p (look ray or projectile): in the orb phase the eyes or the orb. The stagger is filled by real damage (weakDamage). */
    private void aimed(Run r, Player p, double[] eye, double[] dir) {
        if (r.step == Step.HEART) { heartHit(r, p, eye, dir); return; }
        if (r.dragon == null || r.step != Step.ROUND1 && r.step != Step.ROUND2 && !r.one() || !r.one() && !r.dr().team.contains(p.getUniqueId())) return;
        Integer last = r.cool.get(p.getUniqueId());
        if (last != null && r.t - last < 4) return;
        int k = r.animT;
        if (r.step == Step.DIVE) { pusHit(r, p, eye, dir); return; }
        if (r.step == Step.LAST && (r.hp <= 0 || r.ph != P_ORB)) return;
        if (r.ph == P_ORB && k >= LENGTH.get(ORB) && !r.eyesDone) {
            int best = -1; double near = 1e9;
            for (int i = 0; i < ORB_EYES.length && r.step != Step.LAST; i++) { double t = aim(eye, dir, dragonPoint(r, ORB_EYES[i], false), R_EYE, 64); if (t >= 0 && t < near) { near = t; best = i; } }
            double[] c = dragonPoint(r, ORB_AT, false);
            double o = aim(eye, dir, c, orbSize(r, k) * .5 + .4, 64);
            if (o >= 0 && (best < 0 || o < near)) {
                r.cool.put(p.getUniqueId(), r.t);
                double dmg = attack(p);
                r.dealt += dmg;
                damageBoss(r, dmg * cd2(r.step == Step.LAST ? "last-orb-scale" : "orb-damage-scale"));
                if (r.step == Step.LAST && r.hp <= 0) dragonDown(r);
                r.w.spawnParticle(Particle.CRIT, c[0], c[1], c[2], 10, .6, .6, .6, .3, null, true);
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, .8f, .8f);
                return;
            }
            if (best < 0) return;
            r.cool.put(p.getUniqueId(), r.t);
            eyeHit(r, p, best);
            return;
        }
    }
    /** the stagger: ref-power x people in the room x stun-hits-per-player of real damage */
    private double stunNeed(Run r) { return Math.max(1, power(crew(r)) * cd("stun-hits-per-player")); }
    /** the health of every gimmick is set for the planned 전투력 (상태창 공격력) per person, not for the party that came: weaker parties need more hits */
    private double power(List<Player> them) { double ref = cd2("ref-power"); if (ref > 0) return ref * Math.max(1, them.size()); double s = 0; for (Player p : them) s += attack(p); return s; }

    private void eyeHit(Run r, Player p, int e) {
        double[] q = dragonPoint(r, ORB_EYES[e], false);
        boolean right = false;
        for (int s : r.shown) right |= s == e;
        if (!right) { wipe(r, p.getName() + " 님이 틀린 눈(" + EYE_NAMES[e] + ")을 맞혔습니다"); return; }
        if (!r.hit.add(e)) return;
        r.fx.boom("rage", q[0], q[1], q[2], 3);
        r.w.playSound(new Location(r.w, q[0], q[1], q[2]), Sound.BLOCK_GLASS_BREAK, 2f, .6f);
        int m = (1 << EYES.length) - 1;
        for (int h : r.hit) m &= ~(1 << h);
        eyesLit(r, m);
        if (r.hit.size() >= r.shown.length) {
            r.eyesDone = true;
            removeOrb(r);
            eyesLit(r, 0);
            play(r, STAGGER);
            r.ph = P_STAGGER;
            r.w.playSound(r.dragon.getLocation(), Sound.ENTITY_ENDER_DRAGON_HURT, 2f, .5f);
            say(r, NAME + "§a용이 물러납니다.");
        }
    }

    private void wipe(Run r, String why) {
        for (Player p : all(r)) { p.sendTitle("§4전멸", "", 0, 60, 20); p.setHealth(0); }
        finish(r, false);
    }

    // ---- the watcher room (user 2026-12-22)
    // The captain drops the essence and whoever takes it holds it. Only they see one symbol at the foot of the 정해진 기둥 and tell the others which it is.
    // Whoever climbs the pillar sees the symbols scattered over the floor (random places, the told one is there once) and says where
    // it lies. The holder walks there (a symbol shows to them only within near-sight) and releases with Q. The essence is used up
    // by the release: the right symbol cleanses, a wrong one kills the holder, nothing near wastes it. Lost essence = a new captain.
    private void watcherRoom(Run r) {
        r.cleansed = false;
        letGo(r);
        clearSymbols(r);
        r.autoW = r.t + ci("auto-seconds") * 20;
        r.captain = null;
        r.captainAt = -1;
        spawnCaptain(r);
    }

    private void spawnCaptain(Run r) {
        Room w = r.wr();
        r.captainAt = -1;
        if (players(r, w).isEmpty()) return;
        mobs.spawn(r, "captain", new int[]{w.side * 42, r.y() + 1, -3}, .5, 1 - r.d);
        for (AhamkaraMobs.Foe f : mobs.of(r)) if (f.kind.equals("captain") && f.zone == 1 - r.d) r.captain = f.e.getUniqueId();
        if (r.captain == null) Bukkit.getScheduler().runTaskLater(plugin, () -> { if (run == r && !r.cleansed && r.holder == null) captainDown(r, null); }, 1);   // no PipiFacilities on the server: straight to the essence
    }

    private void clearFallen(Run r) {
        if (r.fallen != null && r.fallen.d.isValid()) r.fallen.d.remove();
        r.fx.clear("fallen");
        r.fallen = null; r.fallenAt = null;
    }
    private void clearSymbols(Run r) {
        clearFallen(r);
        for (WardenFx.Piece q : r.marks) if (q.d.isValid()) q.d.remove();
        if (r.ref != null && r.ref.d.isValid()) r.ref.d.remove();
        r.marks.clear(); r.spots.clear(); r.ids.clear(); r.ref = null; r.target = -1;
    }

    /** A fresh layout: the 15 symbols shuffled over the 15 fixed places; the one to cleanse is any of them. */
    private void layout(Run r) {
        clearSymbols(r);
        Room w = r.wr();
        int F = r.y();
        List<double[]> spots = spotsOf(w.side, F);
        List<Integer> deck = new ArrayList<>();
        for (int i = 0; i < SYMBOLS.length; i++) deck.add(i);
        Collections.shuffle(deck, rnd);
        for (int i = 0; i < spots.size(); i++) {
            double[] s = spots.get(i);
            r.spots.add(s); r.ids.add(deck.get(i));
            WardenFx.Piece q = r.fx.add("sym", "sym_" + SYMBOLS[deck.get(i)] + "_dim", s[0], s[1] + .3, s[2], 0, 1.4, 0).billboard();
            q.d.setVisibleByDefault(false);      // sight() shows it to those who may see it
            r.marks.add(q);
        }
        r.target = r.ids.isEmpty() ? -1 : r.ids.get(rnd.nextInt(r.ids.size()));
        if (r.target >= 0) r.ref = r.fx.add("sym", "sym_" + SYMBOLS[r.target] + "_lit", w.side * 45 + .5, F + 2.3, 11.5, 0, 1.1, 0).billboard();   // at the foot of the pillar
        sight(r);
    }

    /** The captain fell: its essence drops to the floor. Whoever walks into it has it (사용자 지시 2026-12-22). at = null: where the captain stands. */
    private void captainDown(Run r, Location at) {
        r.captain = null;
        Room w = r.wr();
        Location home = new Location(r.w, w.side * 42 + .5, r.y() + 1, -2.5);
        if (at == null) at = home;
        at = at.clone();
        while (at.getY() > r.y() + .5 && at.clone().add(0, -.1, 0).getBlock().isPassable()) at.add(0, -.5, 0);
        if (at.getY() < r.y() + .5 || !at.getBlock().isPassable()) at = home;   // over the shaft or inside a wall: nobody could reach it
        clearFallen(r);
        r.fallenAt = at;
        r.fallenT = r.t;
        r.fallen = r.fx.add("fallen", "hrun_flash", at.getX(), at.getY() + 1, at.getZ(), 0, .9, 0).spin(4);
        r.fallen.d.setItemStack(essenceItem());
        r.fx.add("fallen", "wish_beam", at.getX(), at.getY(), at.getZ(), 0, .35, 8, .35, 0);
        AhamkaraMobs.flash(r.fx, at, 1, 5, 16);
        r.w.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.6f, .8f);
    }

    /** Somebody took the essence from the floor. */
    private void taken(Run r, Player by) {
        Room w = r.wr();
        layout(r);     // takes the fallen one away as well
        give(r, by);
        say(r, NAME + "§b" + by.getName() + "§f 님이 정수를 주웠습니다.");
    }

    private void give(Run r, Player p) {
        letGo(r);
        r.holder = p.getUniqueId();
        HOLDERS.add(r.holder);
        hand(p);
        r.essence = ci("essence-seconds") * 20;
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.4f);
        sight(r);
        if (r.solo) p.sendMessage(NAME + "§7[혼자 테스트] 기둥 위의 동료가 없어서 바닥의 문양 15개를 모두 보여 줍니다. 기둥 아래와 같은 문양 옆에서 Q로 방출하세요.");
        else if (players(r, r.wr()).size() <= 1)   // alone in the room: nobody can climb the pillar for them
            { }
    }

    /** The essence is gone without a cleanse (wasted, the holder died or left): a new captain comes, then a new layout. */
    private void lost(Run r, String why) {
        letGo(r);
        clearSymbols(r);
        say(r, NAME + "§c" + why);
        r.captainAt = r.t + ci("captain-again-seconds") * 20;
    }

    /** Who sees what: those on top of the 정해진 기둥 see every symbol on the floor; the holder sees only the one at the foot of the
     *  pillar and any symbol within near-sight (= release-reach: whatever Q would hit can be seen); everyone else sees none of them,
     *  not even where they are. Solo test: there is no friend on the pillar, so the holder sees them all. */
    private void sight(Run r) {
        if (r.cleansed) return;
        Room w = r.wr();
        double near = cd("near-sight");
        for (Player p : r.w.getPlayers()) {
            boolean mine = w.team.contains(p.getUniqueId()), holder = p.getUniqueId().equals(r.holder), up = mine && !holder && onPerch(w.side, r.y(), p.getLocation());
            Location l = p.getLocation();
            for (int i = 0; i < r.marks.size(); i++) {
                double[] s = r.spots.get(i);
                boolean sees = up || holder && r.solo || holder && Math.hypot(l.getX() - s[0], l.getZ() - s[2]) <= near && Math.abs(l.getY() - s[1]) < 3;
                if (sees) p.showEntity(plugin, r.marks.get(i).d); else p.hideEntity(plugin, r.marks.get(i).d);
            }
            if (r.ref != null) { if (holder) p.showEntity(plugin, r.ref.d); else p.hideEntity(plugin, r.ref.d); }
        }
    }

    private void watcherTick(Run r) {
        if (r.cleansed) return;
        if (r.t % 2 == 0) sight(r);
        List<Player> them = players(r, r.wr());
        if (them.isEmpty()) { if (r.t >= r.autoW) cleanse(r, null); return; }
        if (r.captainAt >= 0 && r.t >= r.captainAt) spawnCaptain(r);
        if (r.captain != null && mobs.of(r).stream().noneMatch(f -> f.e.getUniqueId().equals(r.captain))) {   // it fell out of the room: a new one
            r.captain = null;
            r.captainAt = r.t + ci("captain-again-seconds") * 20;
        }
        if (r.fallenAt != null && r.holder == null) {
            if (r.t % 10 == 0) r.w.spawnParticle(Particle.SOUL_FIRE_FLAME, r.fallenAt.clone().add(0, 1, 0), 4, .3, .4, .3, .01, null, true);
            if (r.t - r.fallenT < 20) return;     // a moment to see it drop
            Player first = null; double best = 1.6;
            for (Player p : them) {
                Location l = p.getLocation();
                double q = Math.hypot(l.getX() - r.fallenAt.getX(), l.getZ() - r.fallenAt.getZ());
                if (q <= best && Math.abs(l.getY() - r.fallenAt.getY()) < 2) { best = q; first = p; }
            }
            if (first != null) taken(r, first);
            return;
        }
        if (r.holder == null) return;
        Player h = Bukkit.getPlayer(r.holder);
        if (h == null || h.isDead() || !them.contains(h)) { lost(r, "정수를 든 사람이 쓰러져 정수가 사라졌습니다."); return; }
        if (--r.essence <= 0) {
            h.sendTitle("§4정수가 터졌습니다", "", 0, 40, 10);
            h.setHealth(0);
        }
    }

    private void cleanse(Run r, Player by) {
        r.cleansed = true;
        clearFallen(r);
        if (by != null) {
            int n = r.stacks.merge(by.getUniqueId(), 1, Integer::sum);
            say(r, NAME + "§b" + by.getName() + "§f 님이 문양을 정화했습니다.");
        } else if (!r.wr().team.isEmpty() || r.solo) say(r, NAME + "§7[서버 진행] " + r.wr().name() + "§7의 문양이 정화되었습니다.");
        letGo(r);
        int hit = r.ids.indexOf(r.target);
        if (hit >= 0) { WardenFx.Piece q = r.marks.get(hit); if (q.d.isValid()) { model(q, "sym_" + SYMBOLS[r.target] + "_clean"); for (Player p : r.w.getPlayers()) p.showEntity(plugin, q.d); } }
        List<WardenFx.Piece> old = new ArrayList<>(r.marks);   // only these: the next room may already have its own by then
        WardenFx.Piece ref = r.ref;
        if (ref != null && ref.d.isValid()) ref.d.remove();
        r.marks.clear(); r.spots.clear(); r.ids.clear(); r.ref = null;
        Bukkit.getScheduler().runTaskLater(plugin, () -> { for (WardenFx.Piece q : old) if (q.d.isValid()) q.d.remove(); }, 40);
    }

    // ---- the essence skills
    private static double[] vec3(Location l) { return new double[]{l.getX(), l.getY(), l.getZ()}; }
    /** 평타 with the essence: a short wide laser that hurts every foe along it. It does not cleanse. */
    void laser(Run r, Player p) {
        if (!p.getUniqueId().equals(r.holder) || r.t - r.laserAt < Math.max(2, (int) Math.round(cd("laser-seconds") * 20))) return;
        r.laserAt = r.t;
        Location e = p.getEyeLocation();
        Vector d = e.getDirection().normalize();
        RayTraceResult wall = r.w.rayTraceBlocks(e, d, cd("laser-range"), FluidCollisionMode.NEVER, true);
        double len = wall == null ? cd("laser-range") : wall.getHitPosition().distance(e.toVector());
        for (double s = .8; s < len; s += .45) r.w.spawnParticle(Particle.END_ROD, e.clone().add(d.clone().multiply(s)), 1, .08, .08, .08, 0, null, true);
        Location end = e.clone().add(d.clone().multiply(len));
        r.w.spawnParticle(Particle.FLASH, end, 1, 0, 0, 0, 0, null, true);
        r.w.playSound(e, Sound.BLOCK_BEACON_DEACTIVATE, .7f, 1.9f);
        double[] eye = vec3(e), dir = {d.getX(), d.getY(), d.getZ()};
        for (AhamkaraMobs.Foe f : mobs.of(r)) {
            Location c = f.e.getLocation().add(0, f.e.getHeight() / 2, 0);
            if (aim(eye, dir, vec3(c), cd("laser-width") + f.e.getWidth() / 2, len) >= 0) mobs.hurt(f, p, Math.max(cd("laser-damage"), attack(p) * cd("laser-attack-scale")));
        }
    }

    /** Q with the essence: it is used up. The symbol nearest the holder (within release-reach) takes it: the told one cleanses,
     *  another kills the holder, none at all wastes it. Either way without a cleanse a new captain comes for a new essence. */
    void release(Run r, Player p) {
        if (r.cleansed || !p.getUniqueId().equals(r.holder)) return;
        if (r.t - r.releaseAt < 5) return;
        r.releaseAt = r.t;
        Location l = p.getLocation();
        int best = -1; double near = cd("release-reach");
        for (int i = 0; i < r.spots.size(); i++) { double[] s = r.spots.get(i), dd = {l.getX() - s[0], l.getZ() - s[2]}; double h = Math.hypot(dd[0], dd[1]); if (h <= near && Math.abs(l.getY() - s[1]) < 3) { near = h; best = i; } }
        Location e = p.getEyeLocation();
        r.w.playSound(e, Sound.ENTITY_BREEZE_WIND_BURST, 1f, 1.3f);
        if (best < 0) {
            r.w.spawnParticle(Particle.SOUL_FIRE_FLAME, l.clone().add(0, 1, 0), 30, .6, .4, .6, .02, null, true);
            p.sendTitle("§7정수가 흩어졌습니다", "", 0, 40, 10);
            lost(r, "정수가 흩어졌습니다.");
            return;
        }
        double[] at = r.spots.get(best);
        Location to = new Location(r.w, at[0], at[1], at[2]);
        Vector d = to.toVector().subtract(e.toVector());
        for (double s = .6; s < d.length(); s += .25) r.w.spawnParticle(Particle.SOUL_FIRE_FLAME, e.clone().add(d.clone().normalize().multiply(s)), 2, .08, .08, .08, 0, null, true);
        int id = r.ids.get(best);
        if (id == r.target) {
            r.fx.boom("echo", at[0], at[1], at[2], 2.4);
            p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.4f, 1.4f);
            cleanse(r, p);
        } else {
            r.fx.boom("rage", at[0], at[1], at[2], 1.6);
            p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, .8f, .6f);
            p.sendTitle("§7정수가 흩어졌습니다", "", 0, 40, 10);
            lost(r, "정수가 흩어졌습니다.");
            p.setHealth(0);
        }
    }

    private static void model(WardenFx.Piece p, String id) {
        Material m = RaidSorrow.fxMaterial("w_" + id);
        if (m != null && p.d.isValid()) p.d.setItemStack(new org.bukkit.inventory.ItemStack(m));
    }

    // ---- the change of rooms
    private void swapTick(Run r) {
        int k = ++r.swapT;
        if (k == LENGTH.get(RETREAT)) {
            r.d = 1 - r.d;
            summonDragon(r);
            watcherRoom(r);
            r.step = Step.ROUND2;
            r.hit.clear();
            if (players(r, r.rooms[1 - r.d]).isEmpty() || r.solo) {   // the room that saw the eyes was the server's: tell the eyes
                List<String> n = new ArrayList<>();
                for (int e : r.shown) n.add(EYE_NAMES[e]);
                for (Player p : players(r, r.dr())) p.sendMessage(NAME + "§e[옆 방] §f켜진 눈은 §d" + String.join(" · ", n) + "§f 입니다.");
            }
        }
    }

    private void swap(Run r) {
        r.step = Step.SWAP;
        r.swapT = 0;
        eyesLit(r, 0);
        play(r, RETREAT);
        for (AhamkaraMobs.Foe f : mobs.of(r)) mobs.remove(f);
    }

    // ---- next floor
    private void floorClear(Run r) {
        r.step = Step.LIFT;
        if (r.dragon != null) { play(r, RETREAT); LivingEntity old = r.dragon; r.dragon = null; Bukkit.getScheduler().runTaskLater(plugin, old::remove, LENGTH.get(RETREAT)); }
        for (AhamkaraMobs.Foe f : mobs.of(r)) mobs.remove(f);
        r.fx.clear("sym");
        for (Room room : r.rooms) { Location l = liftOf(r, room, r.y()); r.fx.add("lift", "wish_beam", l.getX(), l.getY() - 1, l.getZ(), 0, 1.4, 10, 1.4, 0); }
        for (Player p : all(r)) { p.sendTitle("§a" + (r.floor + 1) + "층 통과", "", 5, 50, 10); p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, .7f, 1.2f); }
    }

    private void liftTick(Run r) {
        boolean last = r.floor == FLOORS.length - 1;
        int to = last ? TOP : FLOORS[r.floor + 1];
        for (Room room : r.rooms) for (Player p : players(r, room)) {
            if (r.lifted.contains(p.getUniqueId())) continue;
            Location c = liftOf(r, room, r.y());
            Location l = p.getLocation();
            if (Math.hypot(l.getX() - c.getX(), l.getZ() - c.getZ()) > 2.6 || l.getY() < r.y() - 3 || l.getY() > r.y() + 7) continue;   // on the 2nd floor the lift is an open tube
            r.lifted.add(p.getUniqueId());
            p.teleport(new Location(r.w, room.side * 50 + .5, to + 1, .5, room.side > 0 ? 90 : -90, 0));
            p.setFallDistance(0);
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.3f);
        }
        if (r.lifted.containsAll(aliveIds(r))) {
            if (last) startTop(r);
            else { r.floor++; startFloor(r); }
        }
    }
    // ---- 2관문 「소원을 삼킨 용」 (the top, then the dive)
    // Everyone meets on the top. The dragon climbs out of the well and does the same feeler / breath; each stagger lights two new
    // eyes. After three staggers it opens its mouth: the black orb grows (hits on it are damage) and every eye is lit; all six eyes
    // from before must each be hit once before it bursts. Then it falls down the well: everybody jumps after it and bursts the six
    // wish sores on its belly while falling (the real damage). At the bottom: boss at 5 % opens the rift, otherwise the two rooms again.
    private Location topSpawn(Run r) { return new Location(r.w, .5, TOP + 1, -34.5, 0, 0); }

    private void startTop(Run r) {
        for (AhamkaraMobs.Foe f : mobs.of(r)) mobs.remove(f);
        letGo(r);
        clearSymbols(r);
        r.fx.clear("lift"); r.fx.clear("sym");
        if (r.dragon != null) { r.dragon.remove(); r.dragon = null; }
        removeOrb(r);
        r.step = Step.TOP;
        r.rounds = 0; r.topEyes.clear(); r.hit.clear(); r.shown = new int[0];
        r.revealed = r.eyesDone = false; r.dealt = 0;
        r.bx = TOP_BOSS[0]; r.by = TOP + 1; r.bz = TOP_BOSS[2]; r.yaw = TOP_YAW;
        r.dragon = Bridge.spawn(r.w, "ahamkara", r.bx, r.by, r.bz, r.yaw);
        if (r.dragon != null) { r.dragon.addScoreboardTag(TAG); r.dragon.setPersistent(false); r.dragon.setInvulnerable(true); r.dragon.setSilent(true); }
        play(r, APPEAR);
        r.ph = P_APPEAR;
        r.stun = 0;
        for (Player p : all(r)) {
            p.sendTitle("§62관문 「소원을 삼킨 용」", "", 5, 70, 15);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.2f, .5f);
        }
    }

    private void topAdds(Run r) {
        if (++r.adds % Math.max(1, ci("adds-seconds")) != 0 || r.ph == P_ORB) return;
        int people = all(r).size();
        long here = mobs.of(r).stream().filter(f -> !f.kind.equals("captain")).count();
        if (here >= 1 + people) return;
        double a = Math.toRadians(200 + rnd.nextInt(140)), d = 27 + rnd.nextInt(16);
        int zone = r.rooms[0].team.isEmpty() || rnd.nextBoolean() && !r.rooms[1].team.isEmpty() ? 1 : 0;
        mobs.spawn(r, rnd.nextInt(3) == 0 ? "archer" : "servant", new int[]{(int) Math.round(Math.cos(a) * d), TOP + 1, (int) Math.round(Math.sin(a) * d)}, 1.2, zone);
    }

    private void damageBoss(Run r, double amount) {
        if (r.hp < 0 || amount <= 0) return;
        r.hp = AhamkaraRift.bossHealthAfter(r.hp, r.max, amount, riftPct(), r.riftDone);
        if (r.bar != null) { r.bar.setProgress(Math.max(0, Math.min(1, r.hp / r.max))); r.bar.setTitle("§6아함카라 §f" + pctLeft(r) + "%"); }
        if (!r.riftDone && r.step != Step.RIFT && AhamkaraRift.opens(r.hp, r.max, riftPct(), false)) r.toRift = true;
    }
    private double riftPct() { return plugin.getConfig().getDouble("raid.ahamkara.rift.boss-hp-pct", 5); }
    private String pctLeft(Run r) { return String.format(Locale.ROOT, "%.1f", r.hp * 100 / r.max); }

    private void startDive(Run r) {
        r.step = Step.DIVE;
        r.ph = P_DONE;
        r.diveT = 0;
        r.gathered = false;
        r.sore = new double[PUS.length];
        for (AhamkaraMobs.Foe f : mobs.of(r)) mobs.remove(f);
        removeOrb(r);
        eyesLit(r, 0);
        r.bx = .5; r.bz = .5; r.by = TOP - 4;   // the dragon waits in the middle of the well
        if (r.dragon != null) { r.dragon.teleport(new Location(r.w, r.bx, r.by, r.bz, r.yaw, 0)); Bridge.act(r.dragon, FALL, 20 * 90); }
        r.fx.add("circle", "tele_disc", CIRCLE[0], TOP + 1.05, CIRCLE[2], 0, R_CIRCLE, 0);
        r.fx.add("circle", "wish_beam", CIRCLE[0], TOP + 1, CIRCLE[2], 0, 1.2, 5, 1.2, 0);
        for (Player p : all(r)) {
            p.sendTitle("§b마법진이 열렸습니다", "", 0, 60, 10);
            p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_FRAME_FILL, 1.2f, .7f);
        }
    }

    private boolean inCircle(Location l) { return Math.hypot(l.getX() - CIRCLE[0], l.getZ() - CIRCLE[2]) <= R_CIRCLE && Math.abs(l.getY() - (TOP + 1)) < 2.5; }
    private double[] pusPoint(Run r, int i) { return world(PUS[i], r.bx, r.by, r.bz, r.yaw, false); }

    private void gather(Run r) {
        List<Player> party = all(r);
        if (r.diveT % 4 == 0) for (int q = 0; q < 24; q++) { double a = q * Math.PI / 12; r.w.spawnParticle(Particle.DUST, CIRCLE[0] + Math.cos(a) * R_CIRCLE, TOP + 1.2, CIRCLE[2] + Math.sin(a) * R_CIRCLE, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(110, 200, 255), 1.6f), true); }
        for (Player p : party) if (!inCircle(p.getLocation())) return;
        r.gathered = true;
        r.diveT = 0;
        r.fx.clear("circle");
        double sum = power(party);
        Arrays.fill(r.sore, Math.max(1, sum * cd2("pus-hits-per-player")));
        for (int i = 0; i < PUS.length; i++) { double[] q = pusPoint(r, i); r.pus.add(r.fx.add("pus", "hrun_orb", q[0], q[1], q[2], 0, .45, 0).follow(2).spin(3)); }
        for (int i = 0; i < party.size(); i++) {   // around the dragon, a little above it
            Player p = party.get(i);
            double a = Math.PI * 2 * i / party.size() - Math.PI / 2;
            Location l = new Location(r.w, .5 + Math.cos(a) * 10, r.by + 12, .5 + Math.sin(a) * 10);
            l.setDirection(new Vector(-Math.cos(a), -.5, -Math.sin(a)));
            p.teleport(l); p.setFallDistance(0);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, .8f);
        }
    }

    private void diveTick(Run r) {
        int k = ++r.diveT;
        if (!r.gathered) { gather(r); return; }
        int wait = ci2("dive-wait-seconds") * 20;
        double speed = cd2("dive-speed"), bottom = Y0 + 1;
        if (k > wait && r.by > bottom) r.by = Math.max(bottom, r.by - speed);
        r.yaw = (r.yaw + 1.2f) % 360;   // turns slowly so every lump comes round to everybody
        if (r.dragon != null) r.dragon.teleport(new Location(r.w, r.bx, r.by, r.bz, r.yaw, 0));
        for (int i = 0; i < r.pus.size(); i++) {
            WardenFx.Piece piece = r.pus.get(i);
            if (r.sore[i] <= 0 || piece == null) continue;
            double[] q = pusPoint(r, i);
            piece.at(q[0], q[1], q[2], 0);
            if (k % 4 == i % 4) r.w.spawnParticle(Particle.DUST, q[0], q[1], q[2], 3, .3, .3, .3, 0, new Particle.DustOptions(Color.fromRGB(230, 200, 60), 1.8f), true);
        }
        for (Player p : all(r)) {
            Location l = p.getLocation();
            if (Math.hypot(l.getX() - .5, l.getZ() - .5) > SR - 1 || l.getY() > r.by + 22) { p.teleport(new Location(r.w, .5 + 10, r.by + 8, .5, 90, 0)); bar(p, "§7용 곁으로 돌아갑니다"); }
            p.setFallDistance(0);
            if (l.getY() > bottom + .2) { Vector v = p.getVelocity(); if (v.getY() < -speed) p.setVelocity(v.setY(-speed)); }
        }
        boolean down = r.by <= bottom;
        boolean landed = true; for (Player p : all(r)) if (p.getLocation().getY() > bottom + 2.5) landed = false;
        if (down && (landed || k > wait + (TOP - Y0) / speed + 200)) endDive(r);
    }

    private void pusHit(Run r, Player p, double[] eye, double[] dir) {
        if (!r.gathered) return;
        int best = -1; double near = 1e9;
        for (int i = 0; i < r.sore.length; i++) { if (r.sore[i] <= 0) continue; double t = aim(eye, dir, pusPoint(r, i), R_PUS, 64); if (t >= 0 && t < near) { near = t; best = i; } }
        if (best < 0) return;
        r.cool.put(p.getUniqueId(), r.t);
        double[] q = pusPoint(r, best);
        r.sore[best] -= attack(p);
        r.w.spawnParticle(Particle.CRIT, q[0], q[1], q[2], 10, .4, .4, .4, .3, null, true);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, .8f, 1.1f);
        if (r.sore[best] > 0) return;
        WardenFx.Piece piece = r.pus.get(best);
        if (piece != null && piece.d.isValid()) piece.d.remove();
        r.fx.boom("rage", q[0], q[1], q[2], 3);
        r.w.playSound(new Location(r.w, q[0], q[1], q[2]), Sound.BLOCK_SLIME_BLOCK_BREAK, 1.6f, .6f);
        int left = 0; for (double s : r.sore) if (s > 0) left++;
        damageBoss(r, r.max * cd2("pus-pop-pct") / 100);   // the damage is in the lumps: 1 % each
        say(r, NAME + "§6고름§f을 터뜨렸습니다. (" + (PUS.length - left) + "/" + PUS.length + ") §7· 아함카라 §c" + pctLeft(r) + "%");
    }

    private void endDive(Run r) {
        r.fx.clear("pus"); r.pus.clear();
        if (r.dragon != null) { Bridge.act(r.dragon, RETREAT, LENGTH.get(RETREAT)); LivingEntity old = r.dragon; r.dragon = null; Bukkit.getScheduler().runTaskLater(plugin, old::remove, LENGTH.get(RETREAT)); }
        r.fx.clear("lift");
        if (AhamkaraRift.opens(r.hp, r.max, riftPct(), r.riftDone)) { goRift(r); return; }
        r.loop++;
        say(r, NAME + "아함카라 " + pctLeft(r) + "% · 용이 다시 탑을 오릅니다.");
        r.step = Step.ROUND1;
        r.floor = 0;
        for (Room room : r.rooms) for (Player p : players(r, room)) { p.teleport(spawnOf(r, room)); p.setFallDistance(0); }
        startFloor(r);
    }

    // ---- the rift, the last room, the heart (user 2026-12-22)
    // The moment the boss is at 5 % the party is taken into 소원의 틈. Coming out, everybody stands in one room (red room, 1st floor):
    // the dragon opens its mouth and the black orb grows like before, but no eye lights up. Hits on the orb are damage; the last 5 %
    // must go before it bursts (= wipe). Then the dragon falls with its mouth open, everybody goes in and kills the heart: section 1 done.
    private void goRift(Run r) {
        for (AhamkaraMobs.Foe f : mobs.of(r)) mobs.remove(f);
        letGo(r);
        clearSymbols(r);
        removeOrb(r);
        r.fx.clear("lift"); r.fx.clear("sym"); r.fx.clear("pus"); r.fx.clear("circle"); r.pus.clear();
        if (r.dragon != null) { r.dragon.remove(); r.dragon = null; }
        List<Player> party = all(r);
        for (Player p : party) p.sendTitle("§d소원의 틈이 열립니다", "§7아함카라 " + pctLeft(r) + "%", 5, 50, 15);
        say(r, NAME + "아함카라의 체력이 " + pctLeft(r) + "%입니다. §d소원의 틈§f으로 끌려갑니다.");
        String error = rift == null ? "소원의 틈을 불러오지 못했습니다." : rift.begin(party, won -> Bukkit.getScheduler().runTask(plugin, () -> afterRift(r, won)));
        if (error == null) { r.step = Step.RIFT; return; }
        plugin.getLogger().warning("[갈라진 소원] 소원의 틈을 열지 못해 다음 방으로 바로 갑니다: " + error);
        say(r, NAME + "§c" + error + " §7다음 방으로 바로 갑니다.");
        afterRift(r, true);
    }

    private void afterRift(Run r, boolean won) {
        if (run != r) return;
        if (!won) {
            for (Player p : all(r)) p.sendTitle("§4전멸", "", 0, 60, 20);
            finish(r, false);
            return;
        }
        r.riftDone = true;
        startLast(r);
    }

    private void startLast(Run r) {
        r.step = Step.LAST;
        r.floor = 0;
        r.d = 0;   // the dragon looks into the red room
        r.lastT = 0;
        r.hit.clear();
        r.shown = new int[0];
        r.eyesDone = false;
        removeOrb(r);
        for (AhamkaraMobs.Foe f : mobs.of(r)) mobs.remove(f);
        Room room = r.rooms[0];
        List<Player> party = all(r);
        for (int i = 0; i < party.size(); i++) {
            Player p = party.get(i);
            if (p.isInsideVehicle()) p.leaveVehicle();
            p.teleport(spawnOf(r, room).add(0, 0, (i - (party.size() - 1) / 2.0) * 2)); p.setFallDistance(0);
            p.sendTitle("§6" + room.name(), "", 5, 70, 15);
        }
        summonDragon(r);
        if (r.bar != null) { r.bar.setColor(org.bukkit.boss.BarColor.PURPLE); r.bar.setTitle("§6아함카라 §f" + pctLeft(r) + "%"); }
    }

    private void lastTick(Run r) {
        if (r.hp > 0) { dragonTick(r); return; }
        if (++r.lastT >= DEATH_LEN + 20) startHeart(r);   // it fell with the mouth open: in we go
    }

    private void dragonDown(Run r) {
        removeOrb(r);
        eyesLit(r, 0);
        r.ph = P_DONE;
        r.lastT = 0;
        if (r.dragon != null) { Bridge.act(r.dragon, DEATH, 20 * 60); r.w.playSound(r.dragon.getLocation(), Sound.ENTITY_ENDER_DRAGON_DEATH, 1.2f, .8f); }
        for (Player p : all(r)) p.sendTitle("§6아함카라가 쓰러집니다", "", 5, 60, 15);
    }

    private void startHeart(Run r) {
        r.step = Step.HEART;
        if (r.dragon != null) { r.dragon.remove(); r.dragon = null; }
        double sum = power(all(r));
        r.heartMax = r.heart = Math.max(1, sum * cd2("heart-hits-per-player"));
        if (r.bar != null) { r.bar.setColor(org.bukkit.boss.BarColor.RED); r.bar.setTitle("§c아함카라의 심장"); r.bar.setProgress(1); }
        for (Player p : all(r)) {
            p.teleport(new Location(r.w, MAW_IN[0], MAW_IN[1], MAW_IN[2], 0, 0)); p.setFallDistance(0);
            p.sendTitle("§c용의 입속", "", 5, 60, 15);
        }
        showHeart(r);
    }

    private void showHeart(Run r) {
        r.fx.clear("heart");
        r.heartFx = r.fx.add("heart", "hrun_heart", HEART_AT[0], HEART_AT[1], HEART_AT[2], 0, 1.6, 0).spin(1);
        r.fx.add("heart", "hrun_flash", HEART_AT[0], HEART_AT[1], HEART_AT[2], 0, 5, 0).billboard().tilt(90, 0);
        r.fx.add("heart", "wish_beam", HEART_AT[0], HEART_AT[1] - 3.5, HEART_AT[2], 0, .5, 12, .5, 0);
    }

    private void heartTick(Run r) {
        if (r.t % 10 == 0 && (r.heartFx == null || r.heartFx.d.isDead())) showHeart(r);   // its chunk was still loading, or unloaded in between
        if (r.t % 20 == 0) {   // it beats
            for (Player p : all(r)) p.playSound(new Location(r.w, HEART_AT[0], HEART_AT[1], HEART_AT[2]), Sound.ENTITY_WARDEN_HEARTBEAT, 2f, .6f);
            if (r.heartFx != null) r.heartFx.size(1.85, 1.85, 1.85, 4);
        }
        if (r.t % 20 == 5 && r.heartFx != null) r.heartFx.size(1.6, 1.6, 1.6, 8);
    }

    private void heartHit(Run r, Player p, double[] eye, double[] dir) {
        Integer last = r.cool.get(p.getUniqueId());
        if (r.heart <= 0 || last != null && r.t - last < 4 || aim(eye, dir, HEART_AT, R_HEART, 48) < 0) return;
        r.cool.put(p.getUniqueId(), r.t);
        r.heart -= attack(p);
        r.w.spawnParticle(Particle.CRIT, HEART_AT[0], HEART_AT[1], HEART_AT[2], 14, .8, .8, .8, .3, null, true);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, .8f, .9f);
        if (r.bar != null) r.bar.setProgress(Math.max(0, r.heart / r.heartMax));
        if (r.heart > 0) return;
        r.fx.clear("heart");
        r.fx.boom("rage", HEART_AT[0], HEART_AT[1], HEART_AT[2], 10);
        r.w.playSound(new Location(r.w, HEART_AT[0], HEART_AT[1], HEART_AT[2]), Sound.ENTITY_GENERIC_EXPLODE, 2f, .6f);
        for (Player q : all(r)) { q.sendTitle("§61구간 완료", "§f아함카라의 심장을 부쉈습니다", 5, 80, 15); q.playSound(q.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, .8f, 1f); }
        say(r, NAME + "§61구간 완료! §f심장이 바닥으로 떨어집니다. 곧 §c심장런§f이 시작됩니다.");
        // section 1 is over: the broken heart drops on the floor of this chamber and the heart run (3관문) starts here
        List<Player> party = all(r);
        boolean solo = r.solo;
        Consumer<Boolean> done = r.done;
        r.done = won -> { };
        finish(r, true);
        if (rewards != null) rewards.cleared(party, 1, solo);   // 1구간 보상
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            List<Player> alive = new ArrayList<>(), all = regroup == null || solo ? null : regroup.apply(party);
            for (Player q : all == null ? party : all) if (q.isOnline() && !q.isDead() && q.getWorld().getName().equals(AhamkaraMap.WORLD)) alive.add(q);
            String error = heartRun == null ? "심장런을 불러오지 못했습니다." : alive.isEmpty() ? "남은 사람이 없습니다." : heartRun.begin(alive, solo, done);
            if (error != null) { for (Player q : alive) q.sendMessage(NAME + "§c" + error); done.accept(true); }
        }, 60);
    }

    private Set<UUID> aliveIds(Run r) { Set<UUID> s = new HashSet<>(); for (Player p : all(r)) s.add(p.getUniqueId()); return s; }

    // ---- monsters: they only get in the way
    private void adds(Run r) {
        if (++r.adds % Math.max(1, ci("adds-seconds")) != 0) return;
        for (int i = 0; i < 2; i++) {
            Room room = r.rooms[i];
            int people = players(r, room).size();
            if (people == 0) continue;
            int zone = i;
            long here = mobs.of(r).stream().filter(f -> f.zone == zone && !f.kind.equals("captain")).count();
            if (here >= 1 + people) continue;
            int[] a = ADDS[rnd.nextInt(ADDS.length)];
            mobs.spawn(r, rnd.nextInt(3) == 0 ? "archer" : "servant", new int[]{room.side * a[0], r.y() + 1, a[1]}, 1.2, i);
        }
    }

    // ---- the screen
    /** The essence interface of PipiTravel (EssenceHud): seconds left, seconds in all, is a symbol within reach of the release. Sent on change and once a second. */
    private void essenceHud(Run r, Player p) {
        Location l = p.getLocation();
        double reach = cd("release-reach");
        boolean near = false;
        for (double[] s : r.spots) near |= Math.hypot(l.getX() - s[0], l.getZ() - s[2]) <= reach && Math.abs(l.getY() - s[1]) < 3;
        String text = "PIPI_ESSENCE:" + (r.essence + 19) / 20 + "|" + ci("essence-seconds") + "|" + (near ? 1 : 0);
        if (text.equals(r.essenceHud) && r.t % 20 != 0) return;
        r.essenceHud = text;
        p.sendMessage(text);
    }
    private void hud(Run r) {
        if (r.step == Step.HEART) RaidBar.show(r.bar, "아함카라의 심장", r.heart, r.heartMax, "", "ahamkara_soul_stone");
        else RaidBar.show(r.bar, "아함카라", r.hp, r.max, "", "ahamkara_soul_stone");
        for (Room room : r.rooms) for (Player p : players(r, room)) {
            boolean dragonRoom = room == r.dr();
            String s;
            if (r.step == Step.TOP) {
                int pct = (int) Math.min(99, r.stun * 100 / stunNeed(r));
                s = r.ph == P_ORB || r.eyesDone ? "" : "§c그로기 §f" + r.rounds + "/" + ci2("rounds") + " · " + pct + "%";
                if (!s.isEmpty()) bar(p, s);
                continue;
            }
            if (r.step == Step.LAST) {
                bar(p, r.hp <= 0 ? "§6아함카라가 쓰러집니다" : "§6아함카라 §f" + pctLeft(r) + "%");
                continue;
            }
            if (r.step == Step.HEART) { bar(p, "§c심장 §f" + (int) Math.ceil(Math.max(0, r.heart) * 100 / r.heartMax) + "%"); continue; }
            if (r.step == Step.DIVE) {
                if (!r.gathered) { int in = 0; List<Player> party = all(r); for (Player q : party) if (inCircle(q.getLocation())) in++; bar(p, "§b마법진 §f" + in + "/" + party.size()); continue; }
                int left = 0; for (double v : r.sore) if (v > 0) left++; bar(p, "§6고름 §f" + (PUS.length - left) + "/" + PUS.length + " §7· 아함카라 " + pctLeft(r) + "%"); continue;
            }
            if (r.step == Step.LIFT) s = r.lifted.contains(p.getUniqueId()) ? "§7다른 사람을 기다리는 중" : "";
            else if (r.step == Step.SWAP) s = "";
            else if (dragonRoom) {
                int pct = (int) Math.min(99, r.stun * 100 / stunNeed(r));
                s = r.step == Step.ROUND2 || r.revealed ? "" : "§c그로기 §f" + pct + "%";
            } else {
                s = "";
                if (r.cleansed || r.captain != null || r.holder == null) { }
                else if (p.getUniqueId().equals(r.holder)) essenceHud(r, p);
                else s = "§b정수: " + Bukkit.getOfflinePlayer(r.holder).getName() + " §f" + (r.essence + 19) / 20 + "초";
            }
            if (!s.isEmpty()) bar(p, s);
        }
    }

    // ------------------------------------------------------------------ 관리자 테스트: /pipilife raid test ahamkara gate1 [party|stop]
    void test(Player player, String[] args) {
        if (!player.isOp()) { player.sendMessage("§c관리자 전용 명령어입니다."); return; }
        String mode = args.length > 4 ? args[4].toLowerCase(Locale.ROOT) : "";
        if (mode.equals("stop")) { if (run == null) player.sendMessage(NAME + "진행 중이 아닙니다."); else finish(run, false); return; }
        if (player.isDead()) return;
        List<Player> team = new ArrayList<>(List.of(player));
        if (mode.equals("party")) for (Player p : player.getWorld().getPlayers())
            if (p != player && !p.isDead() && !RaidDeepDark.ghost(p) && p.getLocation().distanceSquared(player.getLocation()) < 256 && team.size() < 6) team.add(p);
        String error = begin(team, team.size() == 1, won -> { });
        if (error != null) { player.sendMessage("§c" + error); return; }
        Run r = run;
        String jump = args.length > 5 ? args[5].toLowerCase(Locale.ROOT) : mode;
        if (jump.equals("rift") || jump.equals("last")) {   // straight to 5 %: the rift, or the last fight after it
            r.hp = r.max * riftPct() / 100;
            r.floor = FLOORS.length - 1;
            startTop(r);
            if (r.dragon != null) { r.dragon.remove(); r.dragon = null; }
            if (jump.equals("rift")) goRift(r); else { r.riftDone = true; startLast(r); }
        } else if (jump.equals("heart")) {
            r.hp = 0; r.riftDone = true;
            r.floor = 0;
            startLast(r);
            startHeart(r);
        } else if (jump.equals("dive")) {
            r.floor = FLOORS.length - 1;
            startTop(r);
            startDive(r);
        } else if (jump.equals("top")) {   // straight to the top: /pipilife raid test ahamkara gate1 [party] top
            for (Room room : r.rooms) for (Player p : players(r, room)) { p.teleport(new Location(r.w, room.side * 50 + .5, TOP + 1, .5, room.side > 0 ? 90 : -90, 0)); p.setFallDistance(0); }
            r.floor = FLOORS.length - 1;
            startTop(r);
        }
        player.sendMessage(NAME + (team.size() == 1 ? "§e[혼자 테스트] §f사람이 없는 방은 서버가 대신 진행합니다." : "§e[" + team.size() + "명 테스트]") + " §7그만두기: /pipilife raid test ahamkara gate1 stop");
        Map<UUID, Location> back = new HashMap<>(r.back);
        r.done = won -> {
            for (Map.Entry<UUID, Location> e : back.entrySet()) {
                Player p = Bukkit.getPlayer(e.getKey());
                if (p == null) continue;
                p.sendMessage(NAME + (won ? "§a성공." : "§c실패."));
                if (!p.isDead() && p.getWorld().getName().equals(AhamkaraMap.WORLD)) { p.teleport(e.getValue()); p.setFallDistance(0); }
            }
        };
    }

    // ------------------------------------------------------------------ listeners
    private static double[] vec(Location l) { return new double[]{l.getX(), l.getY(), l.getZ()}; }
    private static double[] vec(Vector v) { return new double[]{v.getX(), v.getY(), v.getZ()}; }

    @EventHandler(priority = EventPriority.MONITOR)
    public void swing(PlayerAnimationEvent e) {
        Run r = run;
        if (r == null || e.getAnimationType() != PlayerAnimationType.ARM_SWING || !in(e.getPlayer())) return;
        Player p = e.getPlayer();
        aimed(r, p, vec(p.getEyeLocation()), vec(p.getEyeLocation().getDirection()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void use(PlayerInteractEvent e) {
        Run r = run;
        if (r == null || e.getHand() != EquipmentSlot.HAND || !in(e.getPlayer())) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        aimed(r, p, vec(p.getEyeLocation()), vec(p.getEyeLocation().getDirection()));
    }

    /** Q with the essence in hand = release; nothing else can be dropped and the essence never falls to the ground. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void drop(PlayerDropItemEvent e) {
        boolean ess = isEssence(e.getItemDrop().getItemStack());
        if (!ess && !holding(e.getPlayer())) return;
        e.setCancelled(true);
        Run r = run;
        if (ess && r != null && holding(e.getPlayer())) release(r, e.getPlayer());
        else if (ess && !holding(e.getPlayer())) Bukkit.getScheduler().runTask(plugin, () -> unhand(e.getPlayer()));
    }
    /** The essence stays in the hand: no other slot, no inventory moves, no off hand. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void holderSlot(PlayerItemHeldEvent e) { if (holding(e.getPlayer())) { e.setCancelled(true); bar(e.getPlayer(), "§b정수를 방출하기 전에는 다른 무기를 들 수 없습니다"); } }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void holderClick(InventoryClickEvent e) { if (e.getWhoClicked() instanceof Player p && (holding(p) || isEssence(e.getCurrentItem()) || isEssence(e.getCursor()))) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void holderDrag(InventoryDragEvent e) { if (e.getWhoClicked() instanceof Player p && holding(p)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void holderHands(PlayerSwapHandItemsEvent e) { if (holding(e.getPlayer())) e.setCancelled(true); }
    /** A stray essence (server stopped while holding it) is taken away on joining. */
    @EventHandler
    public void joinClean(PlayerJoinEvent e) { if (!holding(e.getPlayer())) unhand(e.getPlayer()); }
    /** Outside combat mode a left click is the laser too; the bow does not shoot while holding the essence. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void holderSwing(PlayerAnimationEvent e) { Run r = run; if (r != null && e.getAnimationType() == PlayerAnimationType.ARM_SWING && holding(e.getPlayer())) laser(r, e.getPlayer()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void holderBow(org.bukkit.event.entity.EntityShootBowEvent e) { if (e.getEntity() instanceof Player p && holding(p)) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void shot(ProjectileHitEvent e) {
        Run r = run;
        if (r == null || !(e.getEntity().getShooter() instanceof Player p) || !in(p)) return;
        Vector v = e.getEntity().getVelocity();
        if (v.lengthSquared() < 1e-4) return;
        v.normalize();
        Location l = e.getEntity().getLocation();
        aimed(r, p, new double[]{l.getX() - v.getX() * 12, l.getY() - v.getY() * 12, l.getZ() - v.getZ() * 12}, vec(v));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void dragonHurt(EntityDamageEvent e) {
        if (!e.getEntity().getScoreboardTags().contains(TAG)) return;
        boolean was = e.isCancelled();
        double dmg = e.getFinalDamage();
        e.setCancelled(true);
        Run r = run;
        if (r == null || was || dmg <= 0 || !weakSpot(r, e.getEntity()) || !(e instanceof EntityDamageByEntityEvent by) || !(AhamkaraMobs.source(by.getDamager()) instanceof Player p) || !in(p) || holding(p)) return;
        weakDamage(r, p, (LivingEntity) e.getEntity(), dmg);
    }

    private void leave(Player p) {
        Run r = run;
        HOLDERS.remove(p.getUniqueId());   // r.holder stays: watcherTick sees the holder gone and passes the essence on
        unhand(p);
        if (r == null || !IN.remove(p.getUniqueId())) return;
        for (Room room : r.rooms) room.team.remove(p.getUniqueId());
        if (r.rooms[0].team.isEmpty() && r.rooms[1].team.isEmpty()) finish(r, false);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { leave(e.getPlayer()); }
    @EventHandler public void death(PlayerDeathEvent e) { e.getDrops().removeIf(AhamkaraGate::isEssence); leave(e.getEntity()); }
    @EventHandler public void changedWorld(PlayerChangedWorldEvent e) { if (in(e.getPlayer()) && !e.getPlayer().getWorld().getName().equals(AhamkaraMap.WORLD)) leave(e.getPlayer()); }

    // ------------------------------------------------------------------ bridge to PipiFacilities RaidMobs (the dragon model)
    private static final class Bridge {
        private static final String C = "dev.pipi.facilities.RaidMobs";
        private static Object handle(Entity e) throws ReflectiveOperationException { return e.getClass().getMethod("getHandle").invoke(e); }
        static LivingEntity spawn(World w, String kind, double x, double y, double z, float yaw) {
            try {
                Object level = w.getClass().getMethod("getHandle").invoke(w);
                Object nms = Class.forName(C).getMethod("spawn", Object.class, String.class, double.class, double.class, double.class, float.class).invoke(null, level, kind, x, y, z, yaw);
                LivingEntity made = (LivingEntity) nms.getClass().getMethod("getBukkitEntity").invoke(nms);
                DRAGONS.add(made.getEntityId());
                return made;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                Bukkit.getLogger().warning("[PipiLife] 아함카라를 만들지 못했습니다. PipiFacilities 서버 버전을 확인하세요: " + ex);
                return null;
            }
        }
        static void act(Entity e, int action, int ticks) {
            try { Class.forName(C).getMethod("act", Object.class, int.class, int.class).invoke(null, handle(e), action, ticks); } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
        }
        static void eyes(Entity e, int mask) {
            try { Class.forName(C).getMethod("eyes", Object.class, int.class).invoke(null, handle(e), mask); } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
        }
    }
}
