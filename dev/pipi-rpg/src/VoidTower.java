package dev.pipi.life;

import java.io.File;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/**
 * 경험치 던전 「공허의 탑」 (dev/plans/xp-dungeon.md). World {@link #WORLD}: built once with /pipilife maps buildvoidtower.
 * 공허의 비석 (PIPIFACILITIES_VOID_STELE) -> 단계 1~5 선택 -> 파티(1~4명, 비석 근처) 입장. 방 5개를 차례로 정리하면 문이 열리고 마지막에 보스 섬.
 *  - 1번방 엔더맨 · 2번방 떠 있는 셜커 · 3번방 엔더맨 · 4번방 엔더맨+셜커 · 5번방 엔더맨 무리+셜커 · 보스 섬 엔더 드래곤.
 *  - 엔더맨: 순간이동 없이 보자마자 빠르게 달려드는 근접. 셜커: 바닥 2~3칸 위에 떠서 바닐라처럼 탄을 쏜다.
 *  - 엔더 드래곤: 직접 만든 모델(PipiFacilities void_dragon, dev/art/make-void-dragon.mjs), 움직임·패턴·동작은 모두 여기서 제어 (꼬리 휘두르고 반대편으로 도약 · 날개로 땅 긁기 · 높이 떠서 내려찍기 ·
 *    맵 끝에서 가로질러 날며 왼쪽 절반에 브레스 · 뒤로 뛰었다가 전방 브레스).
 * 단계에 따라 체력·공격력·보상 배율, 하루 3회 입장 (오전 6시 초기화). 모든 수치는 config dungeon.voidtower.*.
 */
final class VoidTower implements Listener {
    static final String WORLD = "pipi_voidtower";
    static final String TAG = "pipi_vt_mob", KIND = "pipi_vt_";
    private static final String P = "dungeon.voidtower.", STELE = "PIPIFACILITIES_VOID_STELE";
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    static final int FLOOR = 64, ROOM_HALF = 24, WALL_H = 14, ROOM_STEP = 80, ISLAND_R = 52;
    /** Map version: a world built with another one is rebuilt by itself on start (2 = 방·통로·보스 섬 2배). */
    private static final int LAYOUT = 2;
    private static final String LAYOUT_KEY = "voidtower-layout";
    static final String[] ROOM_NAMES = {"", "엔더맨의 방", "셜커의 방", "엔더맨 소굴", "엔더맨과 셜커의 방", "공허의 방"};

    private final PipiLife plugin;
    private final TownSystems town;
    private final DamageNumbers numbers;
    private final ThreadLocalRandom rnd = ThreadLocalRandom.current();
    private Run run;
    private boolean building;

    VoidTower(PipiLife plugin, TownSystems town, DamageNumbers numbers) {
        this.plugin = plugin; this.town = town; this.numbers = numbers;
        var c = plugin.getConfig();
        c.addDefault(P + "enabled", true);
        c.addDefault(P + "runs-per-day", 3);
        c.addDefault(P + "reset-hour", 6);
        c.addDefault(P + "time-limit-minutes", 20);
        c.addDefault(P + "join-range", 16);
        c.addDefault(P + "stage.item-level", List.of(100, 125, 150, 175, 200));   // 권장 아이템 레벨 (상태창 아이템레벨)
        c.addDefault(P + "stage.hp", List.of(1.0, 2.0, 4.0, 7.0, 12.0));          // 체력 배율
        c.addDefault(P + "stage.attack", List.of(1.0, 1.5, 2.0, 2.5, 3.0));       // 공격력 배율
        c.addDefault(P + "stage.reward", List.of(1.0, 1.5, 2.0, 3.0, 4.0));       // 보상 배율
        c.addDefault(P + "stage.speed", List.of(1.0, .93, .86, .79, .72));        // 보스 패턴 간격 배율 (작을수록 빠름)
        c.addDefault(P + "reward.room-vouchers", 1);                              // 방 하나 정리할 때 레벨 +1 교환권 (x 보상 배율, 반올림)
        c.addDefault(P + "reward.boss-vouchers", 5);
        c.addDefault(P + "hp.enderman", 900);
        c.addDefault(P + "hp.shulker", 700);
        c.addDefault(P + "hp.dragon", 40000);
        c.addDefault(P + "hp.per-extra-player-pct", 35);                          // 2명부터 1명당 체력 +%
        c.addDefault(P + "damage.enderman", 70);
        c.addDefault(P + "damage.shulker", 45);
        c.addDefault(P + "damage.tail", 220);
        c.addDefault(P + "damage.wing", 180);
        c.addDefault(P + "damage.slam", 300);
        c.addDefault(P + "damage.breath", 35);                                    // 0.5초마다
        c.addDefault(P + "mobs", List.of("enderman:8", "shulker:7", "enderman:7", "enderman:6,shulker:5", "enderman:5,shulker:4,enderman:5"));   // 항목마다 파티원 추가분이 붙는다
        c.addDefault(P + "mobs-per-extra-player", 2);                             // 파티원 1명 늘 때마다 종류별 +N마리
        c.addDefault(P + "vote-seconds", 20);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        Bukkit.getScheduler().runTaskLater(plugin, this::upgradeMap, 100);
    }

    double cd(String k) { return plugin.getConfig().getDouble(P + k); }
    int ci(String k) { return plugin.getConfig().getInt(P + k); }
    private double stageVal(String list, int stage, double fallback) {
        List<?> l = plugin.getConfig().getList(P + "stage." + list);
        if (l == null) l = List.of();
        Object o = stage - 1 < l.size() ? l.get(stage - 1) : null;
        return o instanceof Number n ? n.doubleValue() : fallback;
    }

    // ================================================================ map
    static int roomX(int i) { return (i - 1) * ROOM_STEP; }                    // room centre x (room i = 1..5), z = 0
    static int islandX() { return roomX(5) + ROOM_STEP / 2 + ROOM_HALF + ISLAND_R + 6; }
    World world() {
        World w = Bukkit.getWorld(WORLD);
        if (w != null) return w;
        if (!new File(Bukkit.getWorldContainer(), WORLD + "/level.dat").isFile()) return null;
        w = Bukkit.createWorld(new WorldCreator(WORLD));
        if (w != null) SorrowMap.rules(w);
        return w;
    }
    Location roomEntry(World w, int i) {
        if (i >= 6) { Location l = new Location(w, islandX() - ISLAND_R + 3.5, FLOOR + 1, .5); l.setYaw(-90); return l; }
        Location l = new Location(w, roomX(i) - ROOM_HALF + 2.5, FLOOR + 1, .5); l.setYaw(-90); return l;
    }

    private final Map<Long, BlockData> plan = new LinkedHashMap<>();
    private static long key(int x, int y, int z) { return ((long) (x + 4096) << 32) | ((long) (y + 256) << 16) | (z + 4096); }
    private void set(int x, int y, int z, Material m) { plan.put(key(x, y, z), m.createBlockData()); }
    private static int hash(int x, int y, int z) { int h = x * 73856093 ^ y * 19349663 ^ z * 83492791; h ^= h >>> 13; return Math.abs(h * 0x5bd1e995); }

    /** An existing map of an older layout is rebuilt without any command; entry is refused until it is done. */
    private void upgradeMap() {
        if (plugin.data().getInt(LAYOUT_KEY) == LAYOUT || run != null || world() == null) return;
        build(Bukkit.getConsoleSender());
    }

    void build(org.bukkit.command.CommandSender player) {
        if (building) { player.sendMessage("공허의 탑을 만드는 중입니다."); return; }
        if (run != null) { player.sendMessage("§c도전 중인 파티가 있습니다. 끝난 뒤 다시 실행하세요."); return; }
        World w = world();
        if (w == null) {
            if (new File(Bukkit.getWorldContainer(), WORLD).exists()) { player.sendMessage("§c" + WORLD + " 폴더가 있지만 월드가 아닙니다."); return; }
            w = Bukkit.createWorld(new WorldCreator(WORLD).type(WorldType.FLAT).generateStructures(false)
                .generatorSettings("{\"biome\":\"minecraft:the_end\",\"layers\":[{\"block\":\"minecraft:air\",\"height\":1}],\"features\":false,\"lakes\":false,\"structure_overrides\":[]}"));
            if (w == null) { player.sendMessage("§c월드를 만들지 못했습니다."); return; }
            SorrowMap.rules(w);
        }
        w.setSpawnLocation(roomX(1), FLOOR + 1, 0);
        plan.clear();
        for (int i = 1; i <= 5; i++) room(i);
        for (int i = 1; i <= 5; i++) corridor(i);
        island();
        for (int i = 1; i <= 5; i++) door(i, true);
        final World world = w;
        final List<Map.Entry<Long, BlockData>> entries = new ArrayList<>(plan.entrySet());
        final Set<Long> kept = new HashSet<>(plan.keySet());
        plan.clear();
        // first the leftovers of an older map (its walls would stand inside the new rooms): every column of the new bounds
        final int cx0 = roomX(1) - ROOM_HALF - 4, cx1 = islandX() + ISLAND_R + 4, cz = ISLAND_R + 4, cy0 = FLOOR - 30, cy1 = FLOOR + 20;
        for (Entity e : w.getEntities()) if (!(e instanceof Player)) e.remove();
        building = true;
        player.sendMessage("§e공허의 탑 생성 시작: 블록 " + entries.size() + "개");
        new BukkitRunnable() {
            int cursor, last = -1, sx = cx0, sz = -cz;
            @Override public void run() {
                if (sx <= cx1) {   // clearing pass: 600 columns a tick, only blocks that are not planned and not air are touched
                    for (int n = 0; n < 600 && sx <= cx1; n++) {
                        for (int y = cy0; y <= cy1; y++) {
                            if (kept.contains(key(sx, y, sz))) continue;
                            Block b = world.getBlockAt(sx, y, sz);
                            if (!b.getType().isAir()) b.setType(Material.AIR, false);
                        }
                        if (++sz > cz) { sz = -cz; sx++; }
                    }
                    return;
                }
                int budget = 5000;
                while (budget-- > 0 && cursor < entries.size()) {
                    var e = entries.get(cursor++); long k = e.getKey();
                    world.getBlockAt((int) (k >> 32) - 4096, (int) ((k >> 16) & 0xFFFF) - 256, (int) (k & 0xFFFF) - 4096).setBlockData(e.getValue(), false);
                }
                int pct = cursor * 100 / Math.max(1, entries.size());
                if (pct / 25 != last / 25) { last = pct; player.sendMessage("§7공허의 탑 " + pct + "%"); }
                if (cursor < entries.size()) return;
                world.save();
                plugin.data().set(LAYOUT_KEY, LAYOUT);
                plugin.saveData();
                building = false;
                player.sendMessage("§a공허의 탑 완성. §7(/pipilife maps visit voidtower)");
                cancel();
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    private void room(int i) {
        int cx = roomX(i), h = ROOM_HALF;
        for (int x = -h - 1; x <= h + 1; x++) for (int z = -h - 1; z <= h + 1; z++) {
            boolean wall = Math.abs(x) == h + 1 || Math.abs(z) == h + 1;
            int hh = hash(cx + x, 0, z);
            set(cx + x, FLOOR - 1, z, Material.OBSIDIAN);
            set(cx + x, FLOOR, z, wall ? Material.OBSIDIAN : (x + z & 7) == 0 ? Material.PURPUR_BLOCK : hh % 9 == 0 ? Material.END_STONE : Material.END_STONE_BRICKS);
            if (wall) for (int y = 1; y <= WALL_H; y++) {
                boolean pillar = (x + h + 1) % 6 == 0 && Math.abs(z) == h + 1 || (z + h + 1) % 6 == 0 && Math.abs(x) == h + 1;
                set(cx + x, FLOOR + y, z, pillar ? Material.PURPUR_PILLAR : y == WALL_H ? Material.PURPUR_SLAB : hash(cx + x, y, z) % 11 == 0 ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN);
            }
        }
        // room features: end rod lamps on the wall pillars, some cover per room type
        for (int k = -h + 5; k <= h - 5; k += 6) { set(cx + k, FLOOR + 6, -h, Material.END_ROD); set(cx + k, FLOOR + 6, h, Material.END_ROD); }
        // four 2 x 2 pillars with a lamp on top in every room (cover + light), sea lanterns in the floor between them
        for (int px : new int[]{-12, 11}) for (int pz : new int[]{-12, 11}) {
            for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) for (int y = 1; y <= 4; y++) set(cx + px + dx, FLOOR + y, pz + dz, Material.PURPUR_PILLAR);
            set(cx + px, FLOOR + 5, pz, Material.END_ROD);
        }
        for (int[] p : new int[][]{{0, 0}, {-12, 0}, {12, 0}, {0, -12}, {0, 12}}) set(cx + p[0], FLOOR, p[1], Material.SEA_LANTERN);
        if (i == 3 || i == 5) for (int[] p : new int[][]{{-18, 0}, {18, 8}, {0, -18}, {0, 18}}) for (int y = 1; y <= 2; y++) set(cx + p[0], FLOOR + y, p[1], Material.AMETHYST_BLOCK);
    }

    /** Corridor from room i's east wall to the next room (or the boss island). */
    private void corridor(int i) {
        int x0 = roomX(i) + ROOM_HALF + 2, x1 = i < 5 ? roomX(i + 1) - ROOM_HALF - 2 : islandX() - ISLAND_R - 1;
        for (int x = x0; x <= x1; x++) for (int z = -3; z <= 3; z++) {
            boolean side = Math.abs(z) == 3;
            set(x, FLOOR - 1, z, Material.OBSIDIAN);
            set(x, FLOOR, z, side ? Material.OBSIDIAN : (x & 1) == 0 ? Material.PURPUR_BLOCK : Material.END_STONE_BRICKS);
            if (side && i < 5) for (int y = 1; y <= 5; y++) set(x, FLOOR + y, z, y == 5 ? Material.PURPUR_SLAB : Material.OBSIDIAN);
            if (i == 5 && side) set(x, FLOOR + 1, z, Material.END_ROD);
        }
        // the doorway through the room wall (filled by the door barrier until the room is cleared)
        for (int z = -2; z <= 2; z++) for (int y = 1; y <= 4; y++) { set(roomX(i) + ROOM_HALF + 1, FLOOR + y, z, Material.AIR); if (i < 5) set(roomX(i + 1) - ROOM_HALF - 1, FLOOR + y, z, Material.AIR); }
    }

    private void island() {
        int cx = islandX();
        for (int x = -ISLAND_R - 3; x <= ISLAND_R + 3; x++) for (int z = -ISLAND_R - 3; z <= ISLAND_R + 3; z++) {
            double r = Math.hypot(x, z);
            if (r > ISLAND_R + .5) continue;
            int hh = hash(cx + x, 1, z);
            int depth = 2 + (int) Math.round((ISLAND_R - r) * .35) + hh % 2;
            for (int y = 0; y < depth; y++) set(cx + x, FLOOR - y, z, y == 0 ? (r > ISLAND_R - 2 ? Material.OBSIDIAN : hh % 13 == 0 ? Material.PURPUR_BLOCK : Material.END_STONE) : Material.END_STONE);
        }
        // obsidian pillars with end rods around the rim (the dragon's perches), a purpur ring in the middle
        for (int k = 0; k < 8; k++) {
            double a = (k + .5) * Math.PI / 4;   // half a step round, so none stands on the entrance
            int px = cx + (int) Math.round(Math.cos(a) * (ISLAND_R - 3)), pz = (int) Math.round(Math.sin(a) * (ISLAND_R - 3));
            int hgt = 6 + hash(px, 2, pz) % 5;
            for (int y = 1; y <= hgt; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(px + dx, FLOOR + y, pz + dz, Material.OBSIDIAN);
            set(px, FLOOR + hgt + 1, pz, Material.END_ROD);
        }
        for (int rad : new int[]{18, 36}) for (int k = 0; k < 360; k++) {   // two purpur rings with sea lanterns
            double a = Math.toRadians(k);
            set(cx + (int) Math.round(Math.cos(a) * rad), FLOOR, (int) Math.round(Math.sin(a) * rad), k % (rad == 18 ? 30 : 18) == 0 ? Material.SEA_LANTERN : Material.PURPUR_BLOCK);
        }
    }

    /** Room i's exit door: a wall of barrier blocks (shut) or air (open). */
    private void door(int i, boolean shut) {
        int x = roomX(i) + ROOM_HALF + 1;
        for (int z = -2; z <= 2; z++) for (int y = 1; y <= 4; y++) set(x, FLOOR + y, z, shut ? Material.BARRIER : Material.AIR);
    }
    private void doorNow(World w, int i, boolean shut) {
        int x = roomX(i) + ROOM_HALF + 1;
        for (int z = -2; z <= 2; z++) for (int y = 1; y <= 4; y++) w.getBlockAt(x, FLOOR + y, z).setType(shut ? Material.BARRIER : Material.AIR, false);
    }

    // ================================================================ daily runs
    private String day() {
        ZonedDateTime now = ZonedDateTime.now(ZONE);
        LocalDate d = now.toLocalDate();
        if (now.getHour() < Math.floorMod(ci("reset-hour"), 24)) d = d.minusDays(1);
        return d.toString();
    }
    int runsLeft(Player p) {
        String base = "voidtower." + p.getUniqueId();
        int used = day().equals(plugin.data().getString(base + ".day")) ? plugin.data().getInt(base + ".runs") : 0;
        return Math.max(0, Math.max(1, ci("runs-per-day")) - used);
    }
    private void useRun(Player p) {
        String base = "voidtower." + p.getUniqueId(), d = day();
        int used = d.equals(plugin.data().getString(base + ".day")) ? plugin.data().getInt(base + ".runs") : 0;
        plugin.data().set(base + ".day", d);
        plugin.data().set(base + ".runs", used + 1);
    }

    // ================================================================ stele menu (레이드와 같은 화면: PipiTravel RaidGateScreen VOID_TITLE)
    static final String TITLE = "공허의 탑 · 공허의 비석";
    private static final int M_INFO = 4, M_MEMBERS = 9, M_TABS = 27, M_REWARDS = 36, M_ENTER = 49, M_CLOSE = 53;
    private static final class Menu implements InventoryHolder { Inventory inv; int stage = 1; @Override public Inventory getInventory() { return inv; } }

    @EventHandler(priority = EventPriority.HIGH)
    public void steleClick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || !e.getClickedBlock().getType().name().equals(STELE)) return;
        Player p = e.getPlayer();
        if (p.isSneaking() && e.getItem() != null && p.getGameMode() == GameMode.CREATIVE) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        openMenu(p);
    }

    private void openMenu(Player p) {
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 54, TITLE);
        // the highest 단계 the player's 아이템 레벨 reaches is selected first
        double ilvl = CombatStats.stats(p).ilvl();
        for (int st = 1; st <= 5; st++) if (ilvl >= stageVal("item-level", st, 75 + st * 25)) m.stage = st;
        fill(p, m);
        p.openInventory(m.inv);
        p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_FRAME_FILL, 1f, .8f);
    }

    private void fill(Player p, Menu m) {
        Inventory inv = m.inv;
        inv.clear();
        int st = m.stage, pw = (int) stageVal("item-level", st, 75 + st * 25);
        List<Player> party = town.partyOnline(p);
        if (party.isEmpty()) party = List.of(p);
        inv.setItem(M_INFO, plugin.statusIcon(Material.DRAGON_HEAD, "§d공허의 탑 · " + st + "단계",
            "§7권장 장비 레벨 " + pw, "§7파티원 " + Math.min(party.size(), PartySystem.MAX) + " / " + PartySystem.MAX, "§7보스 공허의 엔더 드래곤",
            "§7방 5개를 정리하고 보스 섬의 드래곤을 쓰러뜨리세요",
            "§7몬스터 체력 x" + fmt(stageVal("hp", st, 1)) + " · 공격력 x" + fmt(stageVal("attack", st, 1)),
            "§7남은 입장 " + runsLeft(p) + " / " + Math.max(1, ci("runs-per-day")) + " (매일 " + ci("reset-hour") + "시 초기화)"));
        UUID leader = town.partyLeader(p);
        for (int i = 0; i < party.size() && i < PartySystem.MAX; i++) {
            Player mm = party.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            var meta = (org.bukkit.inventory.meta.SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(mm);
            meta.setDisplayName("§f" + mm.getDisplayName());
            boolean lead = leader == null ? mm.equals(p) : leader.equals(mm.getUniqueId());
            meta.setLore(List.of("§7장비 레벨 " + (int) CombatStats.stats(mm).ilvl(), lead ? "§6파티장" : "§7파티원"));
            head.setItemMeta(meta);
            inv.setItem(M_MEMBERS + i, head);
        }
        // 단계 tabs (the client draws them as a tab row under the panel)
        Material[] icons = {Material.END_STONE, Material.PURPUR_BLOCK, Material.OBSIDIAN, Material.CRYING_OBSIDIAN, Material.DRAGON_EGG};
        for (int t = 1; t <= 5; t++) {
            int tp = (int) stageVal("item-level", t, 75 + t * 25);
            ItemStack tab = plugin.statusIcon(icons[t - 1], (t == st ? "§e" : "§f") + t + "단계", "§7권장 장비 레벨 " + tp,
                "§7체력 x" + fmt(stageVal("hp", t, 1)) + " · 공격력 x" + fmt(stageVal("attack", t, 1)) + " · 보상 x" + fmt(stageVal("reward", t, 1)));
            if (t == st) { var tm = tab.getItemMeta(); tm.setEnchantmentGlintOverride(true); tab.setItemMeta(tm); }
            inv.setItem(M_TABS + t - 1, tab);
        }
        // rewards: level vouchers for the 5 rooms and the dragon (x 단계 보상 배율)
        int room = (int) Math.round(Math.max(0, ci("reward.room-vouchers")) * stageVal("reward", st, 1)), boss = (int) Math.round(Math.max(0, ci("reward.boss-vouchers")) * stageVal("reward", st, 1));
        try {
            ItemStack r1 = town.levelVoucher(Math.max(1, room * 5)); var rm = r1.getItemMeta(); rm.setLore(List.of("§7방 5개 정리 (방마다 " + room + "장)")); r1.setItemMeta(rm); inv.setItem(M_REWARDS, r1);
            ItemStack r2 = town.levelVoucher(Math.max(1, boss)); var bm = r2.getItemMeta(); bm.setLore(List.of("§7엔더 드래곤 처치")); r2.setItemMeta(bm); inv.setItem(M_REWARDS + 1, r2);
        } catch (RuntimeException ignored) { }
        String why = entryBlocked(p);
        inv.setItem(M_ENTER, why == null ? plugin.statusIcon(Material.LIME_DYE, "§a" + st + "단계 입장", "§7파티원에게 참여 투표 (과반수 찬성이면 찬성한 사람만 입장)")
            : plugin.statusIcon(Material.GRAY_DYE, "§7" + why));
        inv.setItem(M_CLOSE, plugin.statusIcon(Material.BARRIER, "§c닫기"));
    }

    private String entryBlocked(Player p) {
        if (!plugin.getConfig().getBoolean(P + "enabled", true)) return "공허의 탑이 비활성화되어 있습니다";
        if (world() == null) return "공허의 탑 맵이 없습니다";
        if (building) return "공허의 탑 맵을 넓히는 중입니다";
        UUID lead = town.partyLeader(p);
        if (lead != null && !lead.equals(p.getUniqueId())) return "파티장만 입장을 신청할 수 있습니다";
        if (run != null || vote != null) return "다른 파티가 도전 중입니다";
        if (runsLeft(p) <= 0) return "오늘 입장 횟수를 다 썼습니다";
        return null;
    }
    private static String fmt(double v) { return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v); }

    @EventHandler
    public void menuClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getRawSlot();
        if (slot == M_CLOSE) { p.closeInventory(); return; }
        if (slot >= M_TABS && slot < M_TABS + 5) { m.stage = slot - M_TABS + 1; fill(p, m); p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, .6f, 1.2f); return; }
        if (slot != M_ENTER) return;
        p.closeInventory();
        startVote(p, m.stage);
    }

    @EventHandler
    public void menuDrag(org.bukkit.event.inventory.InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true); }

    // ================================================================ votes (레이드처럼: 파티 전원에게 찬반 창, 과반수 찬성이면 진행)
    private static final class Vote {
        final boolean exit; final int stage; final UUID leader;
        final List<UUID> voters = new ArrayList<>();
        final Map<UUID, Integer> state = new HashMap<>();   // 0 pending, 1 yes, 2 no
        final int total; int left;
        Vote(boolean exit, int stage, UUID leader, int total) { this.exit = exit; this.stage = stage; this.leader = leader; this.total = total; this.left = total; }
        int yes() { int n = 0; for (int v : state.values()) if (v == 1) n++; return n; }
        int no() { int n = 0; for (int v : state.values()) if (v == 2) n++; return n; }
        boolean passed() { return yes() * 2 > voters.size(); }
        boolean failed() { return no() * 2 >= voters.size(); }
    }
    private Vote vote;

    boolean voting(Player p) { return vote != null && vote.voters.contains(p.getUniqueId()); }

    private void startVote(Player leader, int stage) {
        if (building) { leader.sendMessage("§c공허의 탑 맵을 넓히는 중입니다. 잠시 뒤 다시 시도하세요."); return; }
        if (!plugin.getConfig().getBoolean(P + "enabled", true)) { leader.sendMessage("§c공허의 탑이 비활성화되어 있습니다."); return; }
        if (world() == null) { leader.sendMessage("§c공허의 탑 맵이 없습니다. 관리자가 /pipilife maps buildvoidtower 를 실행해야 합니다."); return; }
        if (run != null || vote != null) { leader.sendMessage("§c다른 파티가 공허의 탑을 쓰고 있습니다. 잠시 뒤 다시 시도하세요."); return; }
        UUID lead = town.partyLeader(leader);
        if (lead != null && !lead.equals(leader.getUniqueId())) { leader.sendMessage("§c파티장만 입장을 신청할 수 있습니다."); return; }
        if (runsLeft(leader) <= 0) { leader.sendMessage("§c오늘 입장 횟수를 다 썼습니다."); return; }
        List<Player> party = new ArrayList<>();
        for (Player m : town.partyOnline(leader)) { if (party.size() >= PartySystem.MAX) break; if (!m.isDead()) party.add(m); }
        if (party.isEmpty()) party.add(leader);
        if (party.size() == 1) { start(leader, stage, false, List.of(leader)); return; }
        Vote v = new Vote(false, stage, leader.getUniqueId(), Math.max(5, ci("vote-seconds")) * 20);
        for (Player m : party) { v.voters.add(m.getUniqueId()); v.state.put(m.getUniqueId(), 0); }
        v.state.put(leader.getUniqueId(), 1);
        vote = v;
        for (Player m : party) {
            m.playSound(m.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.2f);
            m.sendMessage("§d[공허의 탑] §f" + leader.getDisplayName() + "님이 " + stage + "단계 입장을 신청했습니다. §a찬성 Y §7/ §c반대 N §8(과반수 찬성이면 찬성한 사람만 입장)");
        }
        sendVote(v);
    }

    private void startExitVote(Player p) {
        Run r = run;
        if (r == null) return;
        List<Player> on = r.online();
        if (on.size() <= 1) { end(r, "§7공허의 탑에서 나왔습니다."); return; }
        if (vote != null) { castVote(p, true); return; }
        Vote v = new Vote(true, r.stage, p.getUniqueId(), Math.max(5, ci("vote-seconds")) * 20);
        for (Player m : on) { v.voters.add(m.getUniqueId()); v.state.put(m.getUniqueId(), 0); }
        v.state.put(p.getUniqueId(), 1);
        vote = v;
        for (Player m : on) m.sendMessage("§d[공허의 탑] §f" + p.getDisplayName() + "님이 나가기 투표를 시작했습니다. §a찬성 Y §7/ §c반대 N §8(과반수 찬성이면 모두 나감)");
        sendVote(v);
    }

    void castVote(Player p, boolean yes) {
        Vote v = vote;
        if (v == null || !v.voters.contains(p.getUniqueId())) { p.sendMessage("진행 중인 투표가 없습니다."); return; }
        if (yes && !v.exit && runsLeft(p) <= 0) { p.sendMessage("§c오늘 입장 횟수를 다 써서 찬성할 수 없습니다."); yes = false; }
        v.state.put(p.getUniqueId(), yes ? 1 : 2);
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, yes ? 1.4f : .7f);
        sendVote(v);
        checkVote(v);
    }

    private void sendVote(Vote v) {
        StringBuilder st = new StringBuilder();
        for (UUID id : v.voters) st.append(v.state.getOrDefault(id, 0));
        for (int i = 0; i < v.voters.size(); i++) {
            Player p = Bukkit.getPlayer(v.voters.get(i));
            if (p != null) p.sendMessage("PIPI_VOTE:" + (v.exit ? "leave" : "enter") + ":" + v.total + ":" + Math.max(0, v.left) + ":" + st + ":" + i + ":공허의 탑 " + v.stage + "단계");
        }
    }

    private void checkVote(Vote v) {
        if (v.passed()) resolveVote(v, true, null);
        else if (v.failed()) resolveVote(v, false, "과반수가 반대했습니다.");
    }

    private void voteTick() {
        Vote v = vote;
        if (v == null) return;
        if (--v.left <= 0) { resolveVote(v, false, "시간이 초과되었습니다."); return; }
        if (v.voters.removeIf(id -> { Player p = Bukkit.getPlayer(id); return p == null || !p.isOnline(); })) { v.state.keySet().retainAll(v.voters); if (v.voters.isEmpty()) { vote = null; return; } checkVote(v); }
        if (vote == v && v.left % 40 == 0) sendVote(v);
    }

    private void resolveVote(Vote v, boolean ok, String why) {
        if (vote != v) return;
        vote = null;
        List<Player> voters = new ArrayList<>(), yes = new ArrayList<>();
        for (UUID id : v.voters) { Player p = Bukkit.getPlayer(id); if (p == null) continue; voters.add(p); if (v.state.getOrDefault(id, 0) == 1) yes.add(p); p.sendMessage("PIPI_VOTE_END:" + (ok ? 1 : 0)); }
        if (v.exit) {
            if (ok && run != null) end(run, "§e과반수가 동의해 공허의 탑을 나갑니다.");
            else for (Player p : voters) p.sendMessage("§c나가기 투표가 취소되었습니다. §7" + (why == null ? "" : why));
            return;
        }
        if (!ok) { for (Player p : voters) p.sendMessage("§c입장 투표가 취소되었습니다. §7" + (why == null ? "" : why)); return; }
        Player leader = Bukkit.getPlayer(v.leader);
        if (leader == null || !yes.contains(leader)) { for (Player p : voters) p.sendMessage("§c파티장이 없어 입장이 취소되었습니다."); return; }
        start(leader, v.stage, false, yes);
    }

    // ================================================================ run
    private enum Phase { ROOM, CLEARED_ROOM, BOSS, DONE }
    private final class Run {
        final int stage; final boolean solo;
        final List<UUID> members = new ArrayList<>();
        final Set<UUID> dead = new HashSet<>();
        final World w;
        int room = 1; Phase phase = Phase.ROOM;
        boolean spawned;
        long ticks, deadline, endAt = -1;
        final Map<UUID, Mob> mobs = new LinkedHashMap<>();
        BossBar bar;
        Dragon dragon;
        Run(int stage, boolean solo, World w) { this.stage = stage; this.solo = solo; this.w = w; }
        double hpMul() { return stageVal("hp", stage, 1) * (1 + Math.max(0, members.size() - 1) * cd("hp.per-extra-player-pct") / 100); }
        double atk() { return stageVal("attack", stage, 1); }
        List<Player> online() { List<Player> o = new ArrayList<>(); for (UUID id : members) { Player p = Bukkit.getPlayer(id); if (p != null && p.isOnline() && p.getWorld().equals(w)) o.add(p); } return o; }
        List<Player> alive() { List<Player> o = online(); o.removeIf(p -> dead.contains(p.getUniqueId()) || p.isDead()); return o; }
    }

    boolean owns(Player p) { return run != null && run.members.contains(p.getUniqueId()); }

    void start(Player leader, int stage, boolean solo) { start(leader, stage, solo, List.of(leader)); }

    void start(Player leader, int stage, boolean solo, List<Player> who) {
        if (building) { leader.sendMessage("§c공허의 탑 맵을 넓히는 중입니다. 잠시 뒤 다시 시도하세요."); return; }
        if (!plugin.getConfig().getBoolean(P + "enabled", true)) { leader.sendMessage("§c공허의 탑이 비활성화되어 있습니다."); return; }
        World w = world();
        if (w == null) { leader.sendMessage("§c공허의 탑 맵이 없습니다. 관리자가 /pipilife maps buildvoidtower 를 실행해야 합니다."); return; }
        if (run != null) { leader.sendMessage("§c다른 파티가 공허의 탑에 있습니다. 잠시 뒤 다시 시도하세요."); return; }
        List<Player> party = new ArrayList<>();
        for (Player m : who) if (m.isOnline() && !m.isDead() && (solo || runsLeft(m) > 0)) party.add(m);
        if (party.isEmpty()) { leader.sendMessage("§c입장할 수 있는 사람이 없습니다."); return; }
        Run r = new Run(stage, solo, w);
        for (Player m : party) { r.members.add(m.getUniqueId()); if (!solo) useRun(m); }
        if (!solo) plugin.saveData();
        run = r;
        r.deadline = Math.max(1, ci("time-limit-minutes")) * 1200L;
        r.bar = Bukkit.createBossBar("", BarColor.PURPLE, BarStyle.SOLID);
        for (int i = 1; i <= 5; i++) doorNow(w, i, true);
        for (Player m : party) {
            m.teleport(roomEntry(w, 1));
            m.setFallDistance(0);
            r.bar.addPlayer(m);
            m.sendTitle("§d공허의 탑 · " + stage + "단계", "§7" + ROOM_NAMES[1], 5, 50, 10);
            m.sendMessage("§d[공허의 탑] §f" + stage + "단계 입장" + (solo ? " §e(혼자 테스트: 횟수 차감 없음 · 보상 없음)" : "") + " §7· 나가기 /pipilife dungeon leave (파티는 과반수 투표)");
        }
        r.ticks = 0;
    }

    private void tick() {
        voteTick();
        Run r = run;
        if (r == null) return;
        try {
            r.ticks++;
            List<Player> on = r.online();
            if (on.isEmpty()) { end(r, null); return; }
            if (r.endAt >= 0) { if (r.ticks >= r.endAt) end(r, "§7공허의 탑을 나와 거주지로 돌아갑니다."); return; }
            if (r.ticks > r.deadline) { fail(r, "제한 시간이 지났습니다."); return; }
            if (r.alive().isEmpty()) { fail(r, "파티가 전멸했습니다."); return; }
            for (Player p : on) if (p.getLocation().getY() < FLOOR - 12) { p.teleport(roomEntry(r.w, r.room)); p.setFallDistance(0); hurt(p, p.getMaxHealth() * .2, null); }
            switch (r.phase) {
                case ROOM -> roomTick(r);
                case CLEARED_ROOM -> { if (playerIn(r, r.room + 1)) { r.room++; r.spawned = false; r.phase = r.room >= 6 ? Phase.BOSS : Phase.ROOM; } }
                case BOSS -> bossTick(r);
                default -> { }
            }
            mobTick(r);
            if (r.ticks % 10 == 0) hud(r);
        } catch (RuntimeException ex) {
            plugin.getLogger().severe("void tower tick failed: " + ex);
            ex.printStackTrace();
            end(r, "§c던전 처리 중 오류가 나서 종료되었습니다.");
        }
    }

    private boolean playerIn(Run r, int room) {
        for (Player p : r.alive()) {
            double x = p.getLocation().getX();
            if (room >= 6 ? x > islandX() - ISLAND_R + 1 : x > roomX(room) - ROOM_HALF + .5 && x < roomX(room) + ROOM_HALF + .5) return true;
        }
        return false;
    }

    private void roomTick(Run r) {
        if (!r.spawned) {
            if (r.ticks < 40 && r.room == 1) return;   // 2초 숨 돌릴 시간
            spawnRoom(r);
            r.spawned = true;
            return;
        }
        if (r.mobs.isEmpty()) {
            doorNow(r.w, r.room, false);
            int vouchers = (int) Math.round(Math.max(0, ci("reward.room-vouchers")) * stageVal("reward", r.stage, 1));
            for (Player p : r.online()) {
                p.sendTitle("§a" + r.room + "번방 정리!", r.room < 5 ? "§7문이 열렸습니다 · 다음 방으로" : "§5보스 섬으로 가세요", 5, 40, 10);
                p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_FRAME_FILL, 1f, 1.2f);
                if (!r.solo && vouchers > 0) give(p, town.levelVoucher(vouchers), "레벨 +1 교환권 " + vouchers + "장");
            }
            revive(r, r.room);
            r.phase = Phase.CLEARED_ROOM;
        }
    }

    private void spawnRoom(Run r) {
        List<?> spec = plugin.getConfig().getList(P + "mobs");
        if (spec == null) spec = List.of();
        String line = r.room - 1 < spec.size() ? String.valueOf(spec.get(r.room - 1)) : "enderman:4";
        int extra = Math.max(0, r.members.size() - 1) * Math.max(0, ci("mobs-per-extra-player"));
        for (String part : line.split(",")) {
            String[] kv = part.trim().split(":");
            int n = (kv.length > 1 ? Integer.parseInt(kv[1].trim()) : 1) + extra;
            String kind = kv[0].trim().equals("phantom") ? "enderman" : kv[0].trim();   // 팬텀은 뺐다: 예전 설정에 남아 있으면 엔더맨으로
            for (int k = 0; k < n; k++) spawnMob(r, kind);
        }
        Map<String, Integer> made = new TreeMap<>();
        for (Mob m : r.mobs.values()) if (m.e.isValid()) made.merge(m.kind, 1, Integer::sum);
        plugin.getLogger().info("공허의 탑 " + r.room + "번방 소환: " + line + " -> 실제 " + made);
        for (Player p : r.online()) { p.sendTitle("§d" + r.room + "번방", "§7" + ROOM_NAMES[Math.min(5, r.room)], 5, 30, 10); p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_STARE, .8f, 1.2f); }
    }

    // ================================================================ mobs
    private static final class Mob {
        final LivingEntity e; final String kind; double hp, max;
        Entity mount;                     // 셜커를 띄우는 투명 받침
        Mob(LivingEntity e, String kind, double max) { this.e = e; this.kind = kind; this.max = this.hp = max; }
    }

    private Location randomInRoom(Run r, double up) {
        int cx = roomX(r.room);
        for (int tries = 0; tries < 30; tries++) {
            double x = cx + rnd.nextDouble(-ROOM_HALF + 3, ROOM_HALF - 2), z = rnd.nextDouble(-ROOM_HALF + 2, ROOM_HALF - 2);
            if (x < cx - ROOM_HALF + 12) continue;   // not right on top of the entrance
            Block b = r.w.getBlockAt((int) Math.floor(x), FLOOR + 1, (int) Math.floor(z));
            if (b.getType().isAir()) return new Location(r.w, x, FLOOR + 1 + up, z);
        }
        return new Location(r.w, cx + 4, FLOOR + 1 + up, 0);
    }

    private void tagMob(LivingEntity e, String kind) {
        e.addScoreboardTag(TAG); e.addScoreboardTag(KIND + kind);
        e.setPersistent(false); e.setRemoveWhenFarAway(false); e.setCanPickupItems(false); e.setCustomNameVisible(true);
        var hp = e.getAttribute(Attribute.GENERIC_MAX_HEALTH); if (hp != null) { hp.setBaseValue(1000); e.setHealth(1000); }
    }

    private void spawnMob(Run r, String kind) {
        double max = Math.max(1, cd("hp." + kind) * r.hpMul());
        switch (kind) {
            case "enderman" -> {
                Enderman e = r.w.spawn(randomInRoom(r, 0), Enderman.class, m -> {
                    tagMob(m, kind);
                    var sp = m.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED); if (sp != null) sp.setBaseValue(.42);
                    var fr = m.getAttribute(Attribute.GENERIC_FOLLOW_RANGE); if (fr != null) fr.setBaseValue(96);
                    var kb = m.getAttribute(Attribute.GENERIC_KNOCKBACK_RESISTANCE); if (kb != null) kb.setBaseValue(.6);
                });
                Mob mob = new Mob(e, kind, max); r.mobs.put(e.getUniqueId(), mob); name(mob);
            }
            case "shulker" -> {
                Location at = randomInRoom(r, rnd.nextDouble(1.6, 2.6));
                ArmorStand stand = r.w.spawn(at, ArmorStand.class, a -> { a.setInvisible(true); a.setGravity(false); a.setMarker(true); a.setInvulnerable(true); a.setPersistent(false); a.addScoreboardTag(TAG + "_mount"); a.setSilent(true); });
                Shulker s = r.w.spawn(at, Shulker.class, m -> { tagMob(m, kind); m.setColor(DyeColor.PURPLE); });
                stand.addPassenger(s);
                Mob mob = new Mob(s, kind, max); mob.mount = stand; r.mobs.put(s.getUniqueId(), mob); name(mob);
            }
            default -> { }
        }
    }

    private void name(Mob m) {
        String n = switch (m.kind) { case "enderman" -> "공허의 엔더맨"; case "shulker" -> "떠도는 셜커"; default -> m.kind; };
        m.e.setCustomName("§d" + n + " §c" + RaidSorrow.fmt(Math.ceil(m.hp)));
    }

    private void killMob(Run r, Mob m, boolean effect) {
        r.mobs.remove(m.e.getUniqueId());
        if (effect) { r.w.spawnParticle(Particle.PORTAL, m.e.getLocation().add(0, 1, 0), 40, .4, .8, .4, .3); r.w.playSound(m.e.getLocation(), Sound.ENTITY_ENDERMAN_DEATH, 1f, 1.3f); }
        if (m.mount != null && m.mount.isValid()) m.mount.remove();
        if (m.e.isValid()) m.e.remove();
    }

    private Player nearest(Run r, Location at, double max) {
        Player best = null; double bd = max * max;
        for (Player p : r.alive()) { if (!p.getWorld().equals(at.getWorld())) continue; double d = p.getLocation().distanceSquared(at); if (d < bd) { bd = d; best = p; } }
        return best;
    }

    private void mobTick(Run r) {
        for (Mob m : new ArrayList<>(r.mobs.values())) {
            if (!m.e.isValid() || m.e.isDead()) { r.mobs.remove(m.e.getUniqueId()); if (m.mount != null && m.mount.isValid()) m.mount.remove(); continue; }
            switch (m.kind) {
                case "enderman" -> { if (r.ticks % 10 == 0 && m.e instanceof Enderman en) { Player t = nearest(r, en.getLocation(), 90); if (t != null && en.getTarget() != t) en.setTarget(t); } }
                case "shulker" -> { if (r.ticks % 20 == 0 && m.e instanceof Shulker s) { Player t = nearest(r, s.getLocation(), 90); if (t != null) s.setTarget(t); } }
                default -> { }
            }
        }
    }

    // ================================================================ dragon
    private enum DS { INTRO, ROAR, STALK, TAIL, LEAP, WING, RISE, SLAM_AIM, SLAM_FALL, FLY_OUT, FLY_PASS, HOP_BACK, BREATH, DEAD }
    private final class Dragon {
        LivingEntity e; double hp, max; int shown = -1; long landUntil; boolean walking, roarNext; DS st = DS.INTRO; int t; Location pos; Vector heading = new Vector(-1, 0, 0);
        Location aim, from, to; Vector passDir; int nextAttack; long flybyReady; boolean enraged; final Set<UUID> hitOnce = new HashSet<>();
        long breathZoneUntil = -1; Vector breathLeft;
    }

    private void bossTick(Run r) {
        if (!r.spawned) {
            if (!playerIn(r, 6)) return;
            spawnDragon(r);
            r.spawned = true;
            return;
        }
        Dragon d = r.dragon;
        if (d == null) return;
        if (d.st == DS.DEAD) return;
        if (!d.e.isValid()) { plugin.getLogger().warning("공허의 탑: 드래곤이 사라져 던전을 종료합니다"); end(r, "§c드래곤이 사라져 던전을 종료합니다."); return; }
        dragonAi(r, d);
        placeDragon(d);
        showPose(r, d);
    }

    // ---- bridge to the modelled dragon (PipiFacilities RaidMobs, by reflection like HiveMobs)
    private static final String BRIDGE = "dev.pipi.facilities.RaidMobs";
    private boolean bridging, bridgeWarned;
    private static Object handle(Entity e) throws ReflectiveOperationException { return e.getClass().getMethod("getHandle").invoke(e); }
    private void bridgeFailed(Throwable t) { if (!bridgeWarned) { bridgeWarned = true; plugin.getLogger().warning("공허의 드래곤 모델 연결 실패 (PipiFacilities 버전 확인): " + t); } }

    private void placeDragon(Dragon d) {
        float yaw = (float) Math.toDegrees(Math.atan2(-d.heading.getX(), d.heading.getZ()));
        try { Class.forName(BRIDGE).getMethod("place", Object.class, double.class, double.class, double.class, float.class, float.class).invoke(null, handle(d.e), d.pos.getX(), d.pos.getY(), d.pos.getZ(), yaw, 0f); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError ex) { bridgeFailed(ex); }
    }
    /** Animation number of the dragon's state (RaidMobRenderer.DRAGON: 10 fly, 11 pass, 12 tail, 13 leap, 14 wing, 15 hop, 16 breath, 17 dive, 18 land, 19 roar, 20 death). */
    private int pose(Run r, Dragon d) {
        return switch (d.st) {
            case INTRO, RISE, SLAM_AIM, FLY_OUT -> 10;
            case FLY_PASS -> 11;
            case TAIL -> 12;
            case LEAP -> 13;
            case WING -> 14;
            case HOP_BACK -> 15;
            case BREATH -> 16;
            case SLAM_FALL -> 17;
            case ROAR -> 19;
            case DEAD -> 20;
            case STALK -> r.ticks < d.landUntil ? 18 : d.pos.getY() > FLOOR + 2.5 ? 10 : d.walking ? 1 : 0;
        };
    }
    private void showPose(Run r, Dragon d) {
        int a = pose(r, d);
        if (a == d.shown) return;
        d.shown = a;
        try { Class.forName(BRIDGE).getMethod("act", Object.class, int.class, int.class).invoke(null, handle(d.e), a, 1 << 28); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError ex) { bridgeFailed(ex); }
    }

    private void spawnDragon(Run r) {
        Dragon d = new Dragon();
        d.max = d.hp = Math.max(1, cd("hp.dragon") * r.hpMul());
        d.pos = new Location(r.w, islandX() - 8, FLOOR + 14, .5);
        try {
            bridging = true;   // our spawn must pass the other spawn rules (ownSpawn); the tag can only be added afterwards
            Object nms = Class.forName(BRIDGE).getMethod("spawn", Object.class, String.class, double.class, double.class, double.class, float.class)
                .invoke(null, r.w.getClass().getMethod("getHandle").invoke(r.w), "void_dragon", d.pos.getX(), d.pos.getY(), d.pos.getZ(), 90f);
            d.e = (LivingEntity) nms.getClass().getMethod("getBukkitEntity").invoke(nms);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) { bridgeFailed(ex); }
        finally { bridging = false; }
        if (d.e == null || !d.e.isValid()) { end(r, "§c드래곤을 불러오지 못해 던전을 종료합니다. 관리자에게 알려주세요."); return; }
        tagMob(d.e, "dragon");
        d.e.setCustomName("§5공허의 엔더 드래곤");
        d.e.setCustomNameVisible(false);
        r.dragon = d;
        d.st = DS.INTRO; d.t = 0;
        r.bar.setColor(BarColor.PURPLE);
        for (Player p : r.online()) { p.sendTitle("§5공허의 엔더 드래곤", "§7" + r.stage + "단계", 10, 60, 10); p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.5f, .7f); }
    }

    private double gap(Run r) { return stageVal("speed", r.stage, 1) * (r.dragon != null && r.dragon.enraged ? .8 : 1); }
    private Location ground(Run r, double x, double z) { return new Location(r.w, x, FLOOR + 1, z); }
    private Location centre(Run r) { return ground(r, islandX() + .5, .5); }
    private Vector flat(Vector v) { Vector f = v.clone().setY(0); return f.lengthSquared() < 1e-6 ? new Vector(1, 0, 0) : f.normalize(); }
    private void moveTowards(Dragon d, Location goal, double speed) {
        Vector v = goal.toVector().subtract(d.pos.toVector());
        if (v.length() > speed) v.normalize().multiply(speed);
        d.pos.add(v);
    }
    /** Turns the dragon towards a flat direction, at most deg degrees this tick (it never snaps round). */
    private void turn(Dragon d, Vector goal, double deg) {
        Vector g = flat(goal);
        double a = Math.atan2(d.heading.getX() * g.getZ() - d.heading.getZ() * g.getX(), d.heading.getX() * g.getX() + d.heading.getZ() * g.getZ()), m = Math.toRadians(deg);
        d.heading = flat(rotate(d.heading, Math.clamp(a, -m, m)));
    }
    /** Keeps the dragon over the island; from outside it glides back in (1 block a tick). */
    private void clampIsland(Dragon d, Run r, double margin) {
        Vector c = centre(r).toVector().setY(0), p = d.pos.toVector().setY(0).subtract(c);
        double far = p.length();
        if (far > ISLAND_R - margin) { p.normalize().multiply(Math.max(ISLAND_R - margin, far - 1)); d.pos.setX(c.getX() + p.getX()); d.pos.setZ(c.getZ() + p.getZ()); }
    }

    private void dragonAi(Run r, Dragon d) {
        List<Player> al = r.alive();
        Player target = al.isEmpty() ? null : nearest(r, d.pos, 200);
        d.t++;
        if (!d.enraged && d.hp <= d.max * .5) { d.enraged = true; d.roarNext = true; for (Player p : r.online()) p.sendTitle("", "§c드래곤이 분노했습니다", 5, 30, 10); r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_GROWL, 2f, .7f); }
        breathZoneTick(r, d);
        switch (d.st) {
            case INTRO -> { moveTowards(d, centre(r).add(-8, 0, 0), .25); if (d.t > 50) { d.pos.setY(FLOOR + 1); d.st = DS.ROAR; d.t = 0; } }
            case ROAR -> {   // head back, wings open, 1.8 s
                if (d.t == 14) { r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_GROWL, 3f, .75f); for (Player p : r.online()) if (p.getLocation().distance(d.pos) < 14) knock(p, d.pos, .7); }
                if (d.t >= 36) { d.st = DS.STALK; d.t = 0; d.nextAttack = 20; }
            }
            case STALK -> {
                d.walking = false;
                if (target == null || r.ticks < d.landUntil) return;
                if (d.roarNext && d.pos.getY() < FLOOR + 1.5) { d.roarNext = false; d.st = DS.ROAR; d.t = 0; return; }
                Vector to = target.getLocation().toVector().subtract(d.pos.toVector());
                turn(d, to, 5);
                double dist = to.clone().setY(0).length();
                if (dist > 8) { d.walking = true; d.pos.add(d.heading.clone().multiply(dist > 16 ? .4 : .16)); }   // 멀면 빠르게 쫓아온다
                d.pos.setY(FLOOR + 1 + Math.max(0, d.pos.getY() - FLOOR - 1) * .85);   // settle onto the ground
                clampIsland(d, r, 4);
                if (d.t >= d.nextAttack && (dist <= 24 || d.t >= d.nextAttack + 60)) chooseAttack(r, d, target);
            }
            case TAIL -> {   // 0.7 s wind-up, the tail sweeps the rear half, then a leap the other way
                if (d.t == 1) r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.2f, 1.4f);
                if (d.t < 14) { warnArc(r, d, d.heading.clone().multiply(-1), 10, 100, Color.fromRGB(255, 80, 60)); return; }
                if (d.t == 14) {
                    for (Player p : al) if (inArc(d, p, d.heading.clone().multiply(-1), 10, 100)) { hurt(p, cd("damage.tail") * r.atk(), d.e); knock(p, d.pos, 1.4); }
                    r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_FLAP, 2f, .6f);
                    sweepParticles(r, d, d.heading.clone().multiply(-1), 10);
                }
                if (d.t >= 20) {   // the swing is through: leap away
                    d.from = d.pos.clone(); d.to = d.pos.clone().add(d.heading.clone().multiply(9));
                    d.st = DS.LEAP; d.t = 0;
                }
            }
            case LEAP -> {   // hop forward (away from where it struck) in an arc
                double k = Math.min(1, d.t / 12.0);
                d.pos = d.from.clone().add(d.to.toVector().subtract(d.from.toVector()).multiply(k)); d.pos.setY(FLOOR + 1 + Math.sin(k * Math.PI) * 4);
                clampIsland(d, r, 4);
                if (d.t >= 12) { land(r, d, 3); endAttack(r, d, 25); }
            }
            case WING -> {   // rise a little, then the wing scrapes the ground across the front
                if (d.t < 12) { d.pos.setY(FLOOR + 1 + d.t / 12.0); warnArc(r, d, d.heading, 9, 200, Color.fromRGB(255, 150, 60)); return; }
                int k = d.t - 12;
                if (k <= 10) {
                    double ang = Math.toRadians(-100 + k * 20);
                    Vector dir = rotate(d.heading, ang);
                    for (int s = 2; s <= 9; s++) r.w.spawnParticle(Particle.BLOCK, d.pos.clone().add(dir.clone().multiply(s)).add(0, .2, 0), 3, .2, .1, .2, 0, Material.END_STONE.createBlockData(), true);
                    for (Player p : al) if (!d.hitOnce.contains(p.getUniqueId()) && inArc(d, p, dir, 9, 30)) { d.hitOnce.add(p.getUniqueId()); hurt(p, cd("damage.wing") * r.atk(), d.e); knock(p, d.pos, 1.1); }
                    if (k == 0) r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_FLAP, 2f, .8f);
                } else { d.pos.setY(FLOOR + 1); if (d.t >= 26) endAttack(r, d, 20); }
            }
            case RISE -> {   // climb high
                d.pos.add(0, .7, 0); if (target != null) turn(d, target.getLocation().toVector().subtract(d.pos.toVector()), 6);
                if (d.t == 1) r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_FLAP, 2f, 1f);
                if (d.t >= 24) { d.st = DS.SLAM_AIM; d.t = 0; }
            }
            case SLAM_AIM -> {   // hover over the target, red ring where it will land
                if (target != null) { d.aim = target.getLocation().clone(); d.aim.setY(FLOOR + 1); }
                if (d.aim != null) { Location over = d.aim.clone().add(0, 16, 0); moveTowards(d, over, .9); Vector way = d.aim.toVector().subtract(d.pos.toVector()).setY(0); if (way.length() > 2) turn(d, way, 8); ring(r, d.aim, 5.5, Color.fromRGB(255, 40, 40)); }
                if (d.t >= (int) (26 * gap(r))) { d.st = DS.SLAM_FALL; d.t = 0; d.from = d.pos.clone(); r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_GROWL, 2f, .5f); }
            }
            case SLAM_FALL -> {
                double k = Math.min(1, d.t / 8.0);
                d.pos = d.from.clone().add(d.aim.toVector().subtract(d.from.toVector()).multiply(k * k));
                if (d.t >= 8) {
                    d.pos = d.aim.clone();
                    for (Player p : al) if (p.getLocation().distance(d.aim) <= 5.5 + .6) { hurt(p, cd("damage.slam") * r.atk(), d.e); knock(p, d.aim, 1.5); }
                    land(r, d, 5.5);
                    r.w.spawnParticle(Particle.EXPLOSION_EMITTER, d.aim, 1, 0, 0, 0, 0);
                    d.landUntil = r.ticks + 14;
                    endAttack(r, d, 35);
                }
            }
            case FLY_OUT -> {   // up and out to the edge of the island
                d.pos.setY(Math.min(FLOOR + 11, d.pos.getY() + .5));
                moveTowards(d, d.from, 1.5);
                boolean there = d.pos.distance(d.from) < 1.6;
                turn(d, there ? d.passDir : d.from.toVector().subtract(d.pos.toVector()), there ? 14 : 8);   // flies out head first, then wheels round
                if (there && d.heading.dot(d.passDir) > .97 || d.t > 140) {
                    d.st = DS.FLY_PASS; d.t = 0;
                    r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_GROWL, 2.5f, .8f);
                }
            }
            case FLY_PASS -> {   // across the island; the whole left half gets the breath
                d.heading = d.passDir.clone();
                d.pos.add(d.passDir.clone().multiply(1.5)); d.pos.setY(FLOOR + 9);
                Location c = centre(r);
                for (int k = 0; k < 24; k++) {
                    double along = rnd.nextDouble(-6, 2), side = rnd.nextDouble(1, ISLAND_R);
                    Location at = d.pos.clone().add(d.passDir.clone().multiply(along)).add(d.breathLeft.clone().multiply(side)); at.setY(FLOOR + 1.2);
                    if (at.distance(c) <= ISLAND_R) r.w.spawnParticle(Particle.DRAGON_BREATH, at, 3, .4, .2, .4, .01);
                }
                d.breathZoneUntil = r.ticks + 45;   // burns behind the dragon and a little after it is through
                if (d.to.toVector().subtract(d.pos.toVector()).dot(d.passDir) <= 0 || d.t > 110) endAttack(r, d, 30);
            }
            case HOP_BACK -> {   // jump back, then breathe forward
                double k = Math.min(1, d.t / 10.0);
                d.pos = d.from.clone().add(d.to.toVector().subtract(d.from.toVector()).multiply(k)); d.pos.setY(FLOOR + 1 + Math.sin(k * Math.PI) * 3);
                clampIsland(d, r, 4);
                if (d.t >= 10) { land(r, d, 2.5); d.st = DS.BREATH; d.t = 0; r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_GROWL, 2f, 1.1f); }
            }
            case BREATH -> {   // draws breath for 0.7 s (the cone is marked), then a 50 degree cone, 16 blocks, until 2.5 s
                if (target != null && d.t < 8) turn(d, target.getLocation().toVector().subtract(d.pos.toVector()), 10);
                if (d.t < 14) { warnArc(r, d, d.heading, 16, 50, Color.fromRGB(200, 90, 255)); return; }
                for (int k = 0; k < 8; k++) {
                    double dist = rnd.nextDouble(6, 16), a = Math.toRadians(rnd.nextDouble(-25, 25));
                    Location at = d.pos.clone().add(rotate(d.heading, a).multiply(dist)); at.setY(FLOOR + 1.3);
                    r.w.spawnParticle(Particle.DRAGON_BREATH, at, 2, .3, .2, .3, .01);
                }
                if (d.t % 10 == 0) for (Player p : al) if (inArc(d, p, d.heading, 16, 50)) hurt(p, cd("damage.breath") * r.atk(), d.e);
                if (d.t >= 50) endAttack(r, d, 25);
            }
            default -> { }
        }
    }

    private void chooseAttack(Run r, Dragon d, Player target) {
        d.t = 0; d.hitOnce.clear();
        List<Player> al = r.alive();
        boolean rear = false, front = false;
        for (Player p : al) {
            Vector rel = p.getLocation().toVector().subtract(d.pos.toVector()).setY(0);
            if (rel.length() > 10) continue;
            if (rel.clone().normalize().dot(d.heading) < -.3) rear = true; else front = true;
        }
        double dist = target.getLocation().distance(d.pos);
        if (rear && rnd.nextDouble() < .7) { d.st = DS.TAIL; return; }
        if (r.ticks >= d.flybyReady && (d.enraged ? rnd.nextDouble() < .45 : rnd.nextDouble() < .25)) {
            double a = rnd.nextDouble(Math.PI * 2);
            Location c = centre(r);
            d.from = c.clone().add(Math.cos(a) * (ISLAND_R + 4), 10, Math.sin(a) * (ISLAND_R + 4));
            d.to = c.clone().add(-Math.cos(a) * (ISLAND_R + 6), 10, -Math.sin(a) * (ISLAND_R + 6));
            d.flybyReady = r.ticks + (long) (600 * gap(r));
            d.passDir = flat(d.to.toVector().subtract(d.from.toVector()));
            d.breathLeft = new Vector(d.passDir.getZ(), 0, -d.passDir.getX());   // left of the flight line (x,z) -> (z,-x)
            d.breathZoneUntil = -1;
            for (Player p : r.online()) p.sendTitle("", "§5드래곤이 맵을 가르며 브레스를 뿜습니다 §7· 드래곤의 오른쪽으로!", 0, 60, 10);   // 섬이 넓어 날아가는 동안 미리 알린다
            d.st = DS.FLY_OUT;
            return;
        }
        if (front && dist < 9 && rnd.nextDouble() < .6) { d.st = DS.WING; return; }
        if (dist > 11 && rnd.nextDouble() < .5) {
            d.from = d.pos.clone(); d.to = d.pos.clone().add(d.heading.clone().multiply(-6)); d.st = DS.HOP_BACK; return;
        }
        d.st = rnd.nextBoolean() ? DS.RISE : DS.HOP_BACK;
        if (d.st == DS.HOP_BACK) { d.from = d.pos.clone(); d.to = d.pos.clone().add(d.heading.clone().multiply(-6)); }
    }

    private void endAttack(Run r, Dragon d, int rest) { d.st = DS.STALK; d.t = 0; d.nextAttack = (int) Math.max(15, rest * 2 * gap(r)); }

    private void breathZoneTick(Run r, Dragon d) {
        if (d.breathZoneUntil < r.ticks || d.breathLeft == null || d.passDir == null) return;
        Location c = centre(r);
        // the line the dragon flew along goes through the centre (it crossed from edge to edge), the left half-plane burns
        // only where the dragon has already passed
        double front = d.st == DS.FLY_PASS ? d.pos.toVector().subtract(c.toVector()).dot(d.passDir) : ISLAND_R;
        if (front <= -ISLAND_R) return;
        if (r.ticks % 3 == 0) for (int k = 0; k < 40; k++) {
            double along = rnd.nextDouble(-ISLAND_R, Math.min(ISLAND_R, front)), side = rnd.nextDouble(.5, ISLAND_R);
            Location at = c.clone().add(d.passDir.clone().multiply(along)).add(d.breathLeft.clone().multiply(side)); at.setY(FLOOR + 1.15);
            if (at.distance(c) <= ISLAND_R) r.w.spawnParticle(Particle.DRAGON_BREATH, at, 1, .3, .1, .3, 0);
        }
        if (r.ticks % 10 == 0) for (Player p : r.alive()) {
            Vector rel = p.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (rel.dot(d.breathLeft) > 0 && rel.dot(d.passDir) <= front) hurt(p, cd("damage.breath") * r.atk(), d.e);
        }
    }

    private static Vector rotate(Vector v, double a) { double c = Math.cos(a), s = Math.sin(a); return new Vector(v.getX() * c - v.getZ() * s, 0, v.getX() * s + v.getZ() * c); }
    private boolean inArc(Dragon d, Player p, Vector dir, double r, double degrees) {
        Vector rel = p.getLocation().toVector().subtract(d.pos.toVector()); if (Math.abs(rel.getY()) > 4) return false;
        rel.setY(0); double len = rel.length(); if (len > r) return false; if (len < 1.5) return true;
        return rel.normalize().dot(flat(dir)) >= Math.cos(Math.toRadians(degrees / 2));
    }
    private void warnArc(Run r, Dragon d, Vector dir, double rad, double degrees, Color col) {
        if (d.t % 3 != 0) return;
        Particle.DustOptions o = new Particle.DustOptions(col, 1.3f);
        for (int k = 0; k <= 12; k++) { double a = Math.toRadians(-degrees / 2 + degrees * k / 12); Location at = d.pos.clone().add(rotate(flat(dir), a).multiply(rad)); at.setY(FLOOR + 1.1); r.w.spawnParticle(Particle.DUST, at, 2, .1, 0, .1, 0, o, true); }
    }
    private void sweepParticles(Run r, Dragon d, Vector dir, double rad) {
        for (int k = 0; k <= 16; k++) { double a = Math.toRadians(-50 + 100 * k / 16.0); for (int s = 3; s <= rad; s += 2) r.w.spawnParticle(Particle.SWEEP_ATTACK, d.pos.clone().add(rotate(flat(dir), a).multiply(s)).add(0, .6, 0), 1, 0, 0, 0, 0); }
    }
    private void ring(Run r, Location c, double rad, Color col) {
        if (r.ticks % 2 != 0) return;
        Particle.DustOptions o = new Particle.DustOptions(col, 1.5f);
        for (int k = 0; k < 28; k++) { double a = k * Math.PI * 2 / 28 + r.ticks * .05; r.w.spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * rad, FLOOR + 1.1, c.getZ() + Math.sin(a) * rad, 1, 0, 0, 0, 0, o, true); }
    }
    private void land(Run r, Dragon d, double rad) {
        d.pos.setY(FLOOR + 1);
        r.w.playSound(d.pos, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, .7f);
        r.w.spawnParticle(Particle.BLOCK, d.pos.clone().add(0, .3, 0), 60, rad * .5, .2, rad * .5, 0, Material.END_STONE.createBlockData(), true);
    }
    private void knock(Player p, Location from, double power) { Vector v = p.getLocation().toVector().subtract(from.toVector()).setY(0); if (v.lengthSquared() < 1e-4) v = new Vector(1, 0, 0); p.setVelocity(v.normalize().multiply(power).setY(.45)); }

    // ================================================================ damage in / out
    static double forced = Double.NaN;
    private void hurt(Player p, double amount, LivingEntity src) {
        if (amount <= 0 || p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return;
        forced = amount;
        try { p.setNoDamageTicks(0); if (src != null && src.isValid()) p.damage(amount, src); else p.damage(amount); }
        finally { forced = Double.NaN; }
    }

    /** Fixed damage from tower mobs (enderman melee, shulker bullets); defense still applies later. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void mobHitsPlayer(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity sh) d = sh;
        if (!d.getScoreboardTags().contains(TAG)) return;
        if (!Double.isNaN(forced)) { e.setDamage(forced); return; }
        if (d.getScoreboardTags().contains(KIND + "dragon")) { e.setCancelled(true); return; }   // 드래곤 몸통 접촉 피해 없음 (패턴만)
        Run r = run;
        double atk = r == null ? 1 : r.atk();
        e.setDamage(Math.max(0, (d instanceof Shulker ? cd("damage.shulker") : cd("damage.enderman")) * atk));
    }

    /** Tower mobs: every hit goes to the virtual HP (the vanilla health never drops). */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void mobDamaged(EntityDamageEvent e) {
        Entity v = e.getEntity();
        if (!v.getScoreboardTags().contains(TAG)) return;
        e.setCancelled(true);
        Run r = run;
        if (r == null) { v.remove(); return; }
        Player p = null;
        if (e instanceof EntityDamageByEntityEvent by) {
            Entity dd = by.getDamager();
            if (dd instanceof Projectile pr && pr.getShooter() instanceof Entity sh) dd = sh;
            if (dd instanceof Player pl) p = pl;
        }
        if (p == null) return;
        double dmg = e.getDamage();
        if (dmg <= 0) return;
        if (r.dragon != null && v.equals(r.dragon.e)) {
            Dragon d = r.dragon;
            if (d.st == DS.INTRO || d.st == DS.DEAD) return;
            double before = d.hp; d.hp = Math.max(0, d.hp - dmg);
            numbers.show(d.e, before - d.hp);
            try { d.e.playHurtAnimation(0); } catch (RuntimeException | LinkageError ignored) { }
            if (d.hp <= 0) dragonDown(r, d);
            return;
        }
        Mob m = r.mobs.get(v.getUniqueId());
        if (m == null) return;
        double before = m.hp; m.hp = Math.max(0, m.hp - dmg);
        numbers.show(m.e, before - m.hp);
        try { m.e.playHurtAnimation(0); } catch (RuntimeException | LinkageError ignored) { }
        name(m);
        if (m.hp <= 0) killMob(r, m, true);
    }

    /** Our own mobs always spawn (other spawn rules - no phantoms, no wild mobs - must not eat them). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void ownSpawn(CreatureSpawnEvent e) { if (e.isCancelled() && (bridging || e.getEntity().getScoreboardTags().contains(TAG))) e.setCancelled(false); }

    @EventHandler(ignoreCancelled = true)
    public void noTeleport(EntityTeleportEvent e) { if (e.getEntity() instanceof Enderman && e.getEntity().getScoreboardTags().contains(TAG)) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void noBlockGrief(EntityChangeBlockEvent e) { if (e.getEntity().getScoreboardTags().contains(TAG)) e.setCancelled(true); }

    @EventHandler
    public void mobDeath(EntityDeathEvent e) { if (e.getEntity().getScoreboardTags().contains(TAG)) { e.getDrops().clear(); e.setDroppedExp(0); } }

    private void dragonDown(Run r, Dragon d) {
        d.st = DS.DEAD;
        r.w.playSound(d.pos, Sound.ENTITY_GENERIC_EXPLODE, 2f, .6f);
        r.w.playSound(d.pos, Sound.ENTITY_ENDER_DRAGON_HURT, 2f, .5f);
        r.w.spawnParticle(Particle.PORTAL, d.pos, 300, 3, 3, 3, 1);
        // it crashes to the ground, the death animation plays, then it dissolves
        new BukkitRunnable() {
            int t;
            @Override public void run() {
                if (!d.e.isValid()) { cancel(); return; }
                d.pos.setY(Math.max(FLOOR + 1, d.pos.getY() - .7));
                placeDragon(d); showPose(r, d);
                if (++t > 50) r.w.spawnParticle(Particle.PORTAL, d.pos.clone().add(0, 1.5, 0), 40, 3, 1.5, 3, .6);
                if (t >= 80) { r.w.spawnParticle(Particle.EXPLOSION_EMITTER, d.pos, 3, 2, 1, 2, 0); d.e.remove(); cancel(); }
            }
        }.runTaskTimer(plugin, 1, 1);
        int vouchers = (int) Math.round(Math.max(0, ci("reward.boss-vouchers")) * stageVal("reward", r.stage, 1));
        revive(r, 6);
        for (Player p : r.online()) {
            p.sendTitle("§a공허의 탑 클리어!", "§7" + r.stage + "단계 · 10초 뒤 거주지로", 10, 80, 20);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            if (!r.solo && vouchers > 0) give(p, town.levelVoucher(vouchers), "레벨 +1 교환권 " + vouchers + "장");
        }
        if (!r.solo) for (Player p : r.online()) {   // 퀘스트: 깬 가장 높은 단계
            String best = "voidtower." + p.getUniqueId() + ".best";
            if (plugin.data().getInt(best, 0) < r.stage) plugin.store(best, r.stage);
        }
        r.phase = Phase.DONE;
        r.endAt = r.ticks + 200;
    }

    // ================================================================ deaths / leaving
    @EventHandler
    public void death(PlayerDeathEvent e) {
        Run r = run;
        Player p = e.getEntity();
        if (r == null || !r.members.contains(p.getUniqueId()) || !p.getWorld().equals(r.w)) return;
        r.dead.add(p.getUniqueId());
        e.setKeepInventory(true); e.getDrops().clear(); e.setKeepLevel(true); e.setDroppedExp(0);
        for (Player o : r.online()) o.sendMessage("§d[공허의 탑] §f" + p.getDisplayName() + "§7님이 쓰러졌습니다. 방을 정리하면 다시 일어납니다.");
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent e) {
        Run r = run;
        Player p = e.getPlayer();
        if (r == null || !r.dead.contains(p.getUniqueId())) return;
        e.setRespawnLocation(roomEntry(r.w, Math.min(6, r.room)));
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline() && r.dead.contains(p.getUniqueId())) p.setGameMode(GameMode.SPECTATOR); });
    }

    private void revive(Run r, int room) {
        for (UUID id : new ArrayList<>(r.dead)) {
            Player p = Bukkit.getPlayer(id);
            r.dead.remove(id);
            if (p == null || !p.isOnline()) continue;
            p.setGameMode(GameMode.SURVIVAL);
            p.teleport(roomEntry(r.w, Math.min(6, room)));
            p.setHealth(p.getMaxHealth());
            p.sendMessage("§d[공허의 탑] §a다시 일어났습니다.");
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        Run r = run;
        Player p = e.getPlayer();
        if (r == null || !r.members.contains(p.getUniqueId())) return;
        leave(r, p, false);
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!p.getWorld().getName().equals(WORLD) || owns(p)) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline() && p.getWorld().getName().equals(WORLD) && !owns(p)) sendHome(p); }, 5L);
    }

    private void sendHome(Player p) {
        if (p.getGameMode() == GameMode.SPECTATOR) p.setGameMode(GameMode.SURVIVAL);
        Location home = plugin.homeFor(p);
        if (home != null) { p.teleport(home); p.setFallDistance(0); }
    }

    private void leave(Run r, Player p, boolean msg) {
        r.members.remove(p.getUniqueId());
        r.dead.remove(p.getUniqueId());
        if (r.bar != null) r.bar.removePlayer(p);
        sendHome(p);
        if (msg) p.sendMessage("§7공허의 탑에서 나왔습니다.");
        if (r.members.isEmpty()) end(r, null);
    }

    private void fail(Run r, String why) {
        for (Player p : r.online()) p.sendTitle("§c실패", "§7" + why, 10, 60, 10);
        r.phase = Phase.DONE;
        r.endAt = r.ticks + 100;
        revive(r, r.room);
    }

    private void end(Run r, String message) {
        if (run == r) run = null;
        for (Mob m : new ArrayList<>(r.mobs.values())) killMob(r, m, false);
        r.mobs.clear();
        if (r.dragon != null && r.dragon.e != null && r.dragon.e.isValid()) r.dragon.e.remove();
        for (Entity e : r.w.getEntities()) if (e.getScoreboardTags().contains(TAG) || e.getScoreboardTags().contains(TAG + "_mount")) e.remove();
        for (int i = 1; i <= 5; i++) doorNow(r.w, i, true);
        if (r.bar != null) r.bar.removeAll();
        for (UUID id : new ArrayList<>(r.members)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            if (p.getWorld().equals(r.w)) sendHome(p);
            if (message != null) p.sendMessage(message);
        }
    }

    void shutdown() { if (run != null) end(run, null); }

    private void give(Player p, ItemStack it, String label) {
        for (ItemStack left : p.getInventory().addItem(it).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
        p.sendMessage("§d[공허의 탑 보상] §e" + label);
    }

    private void hud(Run r) {
        String what;
        double prog;
        if (r.phase == Phase.BOSS && r.dragon != null) { what = "공허의 엔더 드래곤 " + RaidSorrow.fmt(Math.ceil(r.dragon.hp)); prog = r.dragon.hp / r.dragon.max; }
        else if (r.phase == Phase.DONE) { what = "종료"; prog = 0; }
        else if (r.phase == Phase.CLEARED_ROOM) { what = (r.room + 1 >= 6 ? "보스 섬" : (r.room + 1) + "번방") + "으로 이동하세요"; prog = 1; }
        else { what = r.room + "번방 · 남은 몬스터 " + r.mobs.size(); prog = 1; }
        long left = Math.max(0, (r.deadline - r.ticks) / 20);
        r.bar.setTitle("§d공허의 탑 " + r.stage + "단계 §8· §f" + what + " §8· §7" + left / 60 + ":" + String.format("%02d", left % 60));
        r.bar.setProgress(Math.clamp(prog, 0, 1));
        for (Player p : r.online()) if (!r.bar.getPlayers().contains(p)) r.bar.addPlayer(p);
    }

    // ================================================================ commands
    boolean command(Player p, String[] args) {
        String sub = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
        switch (sub) {
            case "leave" -> { if (owns(p)) startExitVote(p); else p.sendMessage("공허의 탑에 있지 않습니다."); }
            case "vote" -> { String v = args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : ""; castVote(p, v.equals("yes") || v.equals("y") || v.equals("찬성")); }
            case "menu" -> openMenu(p);
            case "test" -> {
                if (!p.isOp()) { p.sendMessage("§c관리자 전용입니다."); return true; }
                int stage = 1; if (args.length > 2) try { stage = Math.clamp(Integer.parseInt(args[2]), 1, 5); } catch (NumberFormatException ignored) { }
                start(p, stage, true);
            }
            case "stop" -> { if (!p.isOp()) p.sendMessage("§c관리자 전용입니다."); else if (run == null) p.sendMessage("진행 중인 던전이 없습니다."); else end(run, "§e관리자가 던전을 종료했습니다."); }
            case "skip" -> {   // op: clear the current room instantly (testing)
                if (!p.isOp() || run == null) return true;
                for (Mob m : new ArrayList<>(run.mobs.values())) killMob(run, m, true);
            }
            case "resetruns" -> { if (!p.isOp()) return true; Player t = args.length > 2 ? Bukkit.getPlayerExact(args[2]) : p; if (t != null) { plugin.data().set("voidtower." + t.getUniqueId(), null); plugin.saveData(); p.sendMessage("입장 횟수 초기화: " + t.getName()); } }
            default -> p.sendMessage("§d공허의 탑§7: 공허의 비석 우클릭으로 입장 · /pipilife dungeon leave" + (p.isOp() ? " · test <단계> · stop · skip · resetruns [이름]" : ""));
        }
        return true;
    }
}
