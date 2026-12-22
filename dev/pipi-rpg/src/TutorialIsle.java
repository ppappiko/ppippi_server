package dev.pipi.life;

import java.io.File;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * 별빛 섬 (튜토리얼 월드 {@link #WORLD}): a long straight floating causeway in a starry void, walked from south (z 0) to north,
 * closed by an invisible 별빛 장막 on its edges. Six stations in order (each lights up the next with a beam):
 *   ① 별빛 제단 (도착 · 키 안내 · 긴급 탈출) → ② 바라 들판: 펫 조련사 NPC gives a 별빛 포획틀 (100%, island only, one at a time) and
 *   explains capture; catch one of the wild 바라 in the fenced meadow, then press Z (탈것 고르기 ring) and ride it
 *   → ③ 무기 제단 (전투) → ④ 작은 공방 (거주지 · 생산) → ⑤ 지도의 샘 (지도 · 워프 · 퀘스트) → ⑥ 별의 안내자: 닉네임 → 공동 마을.
 * Built with /pipilife maps buildisle (op, async; rebuilding clears the old layout). It becomes the tutorial world
 * (VillageMaps.TUTORIAL) after the next restart; until then /pipilife maps visit isle shows it.
 * Nicknames: data nick.&lt;uuid&gt; (+ nick-index.&lt;lower&gt;), shown as the chat / tab name, PIPI_NICKS for the client mod.
 */
final class TutorialIsle implements Listener {
    static final String WORLD = "pipi_isle";
    static final int Y = 100;
    /** Station centres (x, z) in path order; ② is the 펫 조련사 at the meadow gate. */
    static final double[][] ST = {{0, -2}, {-7, -20}, {0, -70}, {0, -96}, {0, -120}, {0, -146}};
    static final String[] NAME = {"별빛 제단", "바라 들판", "무기 제단", "작은 공방", "지도의 샘", "별의 안내자"};
    /** Plaza radius around each station (the road between them is ~18 wide). */
    private static final double[] PLAZA = {10, 6, 10, 10, 10, 12};
    /** 바라 들판: fenced meadow centre / radius, number of wild 바라 kept in it. */
    static final double MX = 0, MZ = -40, MR = 16;
    private static final int HERD = 6;
    static final String TAG = "pipi_isle", BARA = "pipi_isle_bara";
    private static final String CIRCLED = "①②③④⑤⑥";
    private static final String VOID = """
        {"biome":"minecraft:the_void","layers":[{"block":"minecraft:air","height":1}],"features":false,"lakes":false,"structure_overrides":[]}
        """;
    private static final int BUDGET = 3000;
    private static final int LAST = NAME.length - 1;   // ⑥ 별의 안내자
    /** 안내판 (지도 그림 액자): one per station, a 4 x 2 map board on a stone wall at x = BOARD_X, centred on these z, facing west. */
    private static final int[] BOARD_Z = {4, -16, -62, -88, -112, -136};
    private static final int BOARD_X = 7;
    private final Set<Integer> rendered = new HashSet<>();
    private final Map<Integer, java.awt.image.BufferedImage> boardImages = new HashMap<>();
    static volatile boolean built;
    private static PipiLife P;

    private final PipiLife plugin;
    private Tutorial tutorial;
    private final Map<Long, BlockData> plan = new LinkedHashMap<>();
    private final Set<UUID> naming = new HashSet<>();
    private boolean building;
    private long tick;

    TutorialIsle(PipiLife plugin) {
        this.plugin = plugin;
        P = plugin;
        built = plugin.data().getBoolean("tutorial-isle");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickAll, 40L, 10L);
    }

    void tutorial(Tutorial t) { this.tutorial = t; }

    static boolean isIsle(World w) { return w != null && w.getName().equals(WORLD); }
    static Location st(World w, int i, double up) { return new Location(w, ST[i][0] + .5, Y + 1 + up, ST[i][1] + .5); }
    static Location arrival(World w) { return new Location(w, .5, Y + 1, 6.5, 180, 0); }
    static Location petSpot(World w) { return new Location(w, MX + .5, Y + 1, MZ + .5, 180, 0); }

    World open() {
        World w = Bukkit.getWorld(WORLD);
        if (w != null) return w;
        if (!new File(Bukkit.getWorldContainer(), WORLD + "/level.dat").isFile()) return null;
        w = Bukkit.createWorld(new WorldCreator(WORLD));
        if (w != null) rules(w);
        return w;
    }

    private static void rules(World w) {
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        w.setGameRule(GameRule.DO_FIRE_TICK, false);
        w.setGameRule(GameRule.MOB_GRIEFING, false);
        w.setGameRule(GameRule.FALL_DAMAGE, false);
        w.setGameRule(GameRule.KEEP_INVENTORY, true);
        w.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        w.setStorm(false);
        w.setTime(18000);   // midnight: stars over the void
    }

    // ================================================================== progress

    private String key(Player p, String k) { return plugin.tutorialPath(p) + ".isle-" + k; }
    private boolean flag(Player p, String k) { return plugin.data().getBoolean(key(p, k)); }
    private void mark(Player p, String k) { if (!flag(p, k)) plugin.store(key(p, k), true); }

    private boolean done(Player p, int i) {
        if (i == 1) return tutorial != null && tutorial.hasStarterPet(p) && flag(p, "ride");   // 바라 잡기 + 타 보기
        return flag(p, Integer.toString(i));
    }
    /** First station not done yet (0..LAST-1), or LAST when only the 별의 안내자 is left. */
    int next(Player p) { for (int i = 0; i < LAST; i++) if (!done(p, i)) return i; return LAST; }

    List<String> questLines(Player p) {
        int n = next(p);
        List<String> lines = new ArrayList<>();
        lines.add("튜토리얼 · 별빛 섬 " + (n + 1) + "/" + NAME.length);
        if (n == 1) {   // the meadow has its own sub-steps
            boolean pet = tutorial != null && tutorial.hasStarterPet(p);
            lines.add("✔ ① " + NAME[0]);
            lines.add((pet ? "✔ " : "▶ ") + "② 조련사에게 별빛 포획틀 받기 · 바라 잡기");
            lines.add((pet ? "▶ " : "· ") + "② Z를 눌러 바라 타 보기");
            lines.add("· ③ " + NAME[2]);
            return lines;
        }
        int from = Math.clamp(n - 1, 0, NAME.length - 5);
        for (int i = from; i < from + 5 && i < NAME.length; i++) lines.add((i < n ? "✔ " : i == n ? "▶ " : "· ") + CIRCLED.charAt(i) + " " + NAME[i]);
        return lines;
    }

    String barTitle(Player p) {
        int n = next(p);
        String extra = n == 1 ? (tutorial != null && tutorial.hasStarterPet(p) ? " §7(Z를 눌러 바라를 타 보세요)" : " §7(조련사에게 포획틀을 받아 바라를 잡으세요)")
            : n == LAST ? " §7(우클릭해서 닉네임 정하고 출발)" : " §7(빛기둥을 따라가 우클릭)";
        return "§d별빛 섬 §f" + (n + 1) + "/" + NAME.length + " · " + CIRCLED.charAt(n) + " " + NAME[n] + extra;
    }
    double barProgress(Player p) { return next(p) / (double) NAME.length; }

    void welcome(Player p) {
        p.sendTitle("§d별빛 섬", "§f삐삐서버에 오신 걸 환영해요", 10, 70, 20);
        p.sendMessage("§d[별빛 섬] §f여기는 모험을 떠나기 전에 지나는 별빛 길이에요.");
        p.sendMessage("§d[별빛 섬] §f앞으로 걸어가며 §e빛기둥§f이 선 곳을 차례로 우클릭하면 이 세계에서 지내는 법을 알려 줄게요.");
        p.sendMessage("§d[별빛 섬] §f먼저 바로 앞 §e① 별빛 제단§f을 우클릭하세요.");
    }

    // ================================================================== stations

    @EventHandler(priority = EventPriority.HIGHEST)
    public void clickStation(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !isIsle(e.getRightClicked().getWorld())) return;
        Set<String> tags = e.getRightClicked().getScoreboardTags();
        if (!tags.contains(TAG)) return;
        e.setCancelled(true);
        for (int i = 0; i < NAME.length; i++) if (tags.contains(TAG + "_" + i)) { use(e.getPlayer(), i); return; }
    }

    private void use(Player p, int i) {
        if (plugin.tutorialComplete(p) && !p.isOp()) { p.sendMessage("§7이미 튜토리얼을 마쳤어요."); return; }
        int n = next(p);
        if (i > n) {
            p.sendMessage("§7먼저 §e" + CIRCLED.charAt(n) + " " + NAME[n] + "§7부터 들러 주세요. §8(빛기둥이 선 곳)");
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, .8f, .8f);
            return;
        }
        p.getWorld().spawnParticle(Particle.END_ROD, st(p.getWorld(), i, 1), 30, .6, .8, .6, .03);
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.2f);
        if (i == LAST) { askName(p); return; }
        if (i == 1) { trainer(p); return; }
        explain(p, i);
        mark(p, Integer.toString(i));
        afterStation(p, i);
    }

    private void afterStation(Player p, int i) {
        int n = next(p);
        if (n > i) {
            p.sendMessage("§d[별빛 섬] §7다음: §e" + CIRCLED.charAt(n) + " " + NAME[n] + " §8(앞으로 가서 빛기둥을 찾으세요)");
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, .6f, 1.6f);
        }
        if (tutorial != null) tutorial.refreshFor(p);
    }

    // ---- ② 바라 들판 · 펫 조련사

    private int tutorialTraps(Player p) {
        int n = 0;
        for (ItemStack it : p.getInventory().getContents()) if (PipiLife.isTutorialTrap(it)) n += it.getAmount();
        if (PipiLife.isTutorialTrap(p.getItemOnCursor())) n += p.getItemOnCursor().getAmount();
        return n;
    }

    private void trainer(Player p) {
        String h = "§d[펫 조련사] §f";
        boolean pet = tutorial != null && tutorial.hasStarterPet(p);
        if (!pet) {
            p.sendTitle("§d② 바라 들판", "§f포획틀로 바라를 잡아 보세요", 10, 50, 15);
            p.sendMessage(h + "야생 펫은 §e몽둥이§f로 체력을 깎은 뒤 §e포획틀§f로 잡아요. 체력이 적을수록, 좋은 포획틀일수록 잘 잡혀요.");
            p.sendMessage(h + "포획틀을 손에 들고 §e우클릭을 누른 채§f 펫을 조준했다가 §e떼면§f 던져요. 오래 누를수록 멀리 날아가요.");
            p.sendMessage(h + "포획틀이 §e3번 흔들리고§f 버티면 성공! 지역마다 사는 펫과 레벨이 다르고, 아주 드물게 §e✦ 빛나는 개체§f도 나와요.");
            if (tutorialTraps(p) > 0) { p.sendMessage(h + "이미 §d별빛 포획틀§f을 가지고 있어요. 울타리 안의 바라에게 던져 보세요!"); return; }
            // 9번 칸에 준다 (선택된 칸에 바로 들어가 우클릭이 그대로 투척되지 않게): 그 칸에 있던 물건은 가방 다른 칸으로
            var inv = p.getInventory();
            ItemStack old = inv.getItem(8);
            inv.setItem(8, plugin.tutorialTrap());
            if (old != null && !old.getType().isAir()) for (ItemStack left : inv.addItem(old).values()) p.getWorld().dropItemNaturally(p.getLocation(), left).setOwner(p.getUniqueId());
            if (inv.getHeldItemSlot() == 8) inv.setHeldItemSlot(0);
            p.sendMessage(h + "자, §d✦ 별빛 포획틀§f이에요. 이건 §e무조건 잡히는§f 연습용이라 몽둥이 없이도 돼요. 울타리 안의 바라 하나를 맞혀 보세요!");
            p.sendMessage("§7(별빛 포획틀은 이 섬에서만 쓸 수 있고, 하나만 가질 수 있어요)");
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1.2f);
            return;
        }
        if (!flag(p, "ride")) {
            p.sendTitle("§d② 바라 들판", "§fZ를 눌러 바라를 타 보세요", 10, 50, 15);
            p.sendMessage(h + "잘했어요! 바라는 §e탑승 적성§f이 있어서 탈 수 있어요.");
            p.sendMessage(h + "§eZ§f를 누르면 §e탈것 고르기§f 창이 떠요. 바라를 골라 타 보세요. 다시 §eZ§f를 누르면 내려요. (전투 모드에서는 못 타요)");
            return;
        }
        p.sendMessage(h + "포획도 탑승도 완벽해요! 앞으로 가서 §e③ 무기 제단§f을 찾아보세요.");
        afterStation(p, 1);
    }

    /** CaptureSystem: a pet was caught on the island. */
    void captured(Player p) {
        if (tutorial != null) tutorial.markStarter(p);
        if (tutorial != null) tutorial.refreshFor(p);
    }

    /** Mounts: the player rode a pet on the island. */
    void rode(Player p) {
        if (flag(p, "ride")) return;
        mark(p, "ride");
        p.sendTitle("§a탑승 성공!", "§f다시 Z를 누르면 내려요", 5, 45, 10);
        p.sendMessage("§d[바라 들판] §a바라를 탔어요!§f 바라 들판 완료. 바라를 타고 앞으로 달려 §e③ 무기 제단§f으로 가 보세요.");
        afterStation(p, 1);
    }

    private void explain(Player p, int i) {
        String h = "§d[" + CIRCLED.charAt(i) + " " + NAME[i] + "] §f";
        switch (i) {
            case 0 -> {
                p.sendTitle("§d① 별빛 제단", "§f자주 쓰는 키를 알려 줄게요", 10, 50, 15);
                p.sendMessage(h + "삐삐서버는 §e펫§f과 함께 재료를 모으고, 집을 꾸리고, 보스를 쓰러뜨리는 서버예요.");
                p.sendMessage(h + "§eU§f 퀘스트 창 · §eP§f 파티 · §eK§f 스킬 · §eM§f 지도 · §eZ§f 탈것 · §e`§f 목표 패널 접기");
                p.sendMessage(h + "§eAlt§f 전투 모드 켜고 끄기 · 다른 플레이어 §e우클릭§f = 거래 · 파티 초대 메뉴");
                p.sendMessage(h + "어딘가에 갇혔다면 §eR을 길게 누르세요§f = §e긴급 탈출§f (전투 모드가 아닐 때, 3초 뒤 근처 평지로 · 30분 쿨타임)");
            }
            case 2 -> {
                p.sendTitle("§d③ 무기 제단", "§f검 · 활 · 지팡이, 쓰는 무기가 곧 직업이에요", 10, 50, 15);
                p.sendMessage(h + "마을 §e대장간§f에서 0티어 §e검(전사) · 활(궁수) · 지팡이(마법사)§f를 만들 수 있어요. 들고 있는 무기가 곧 직업이에요.");
                p.sendMessage(h + "§eAlt§f로 전투 모드를 켜면 아래 칸이 스킬로 바뀌어요: §e좌클릭§f 평타 · §e1 2 3§f 공격 · §e4§f 버프 · §e우클릭§f 회복 · §eR§f 궁극기");
                p.sendMessage(h + "§e스페이스 두 번§f 대시 · 스킬은 §eK§f 창에서 바꿔 달 수 있어요.");
            }
            case 3 -> {
                p.sendTitle("§d④ 작은 공방", "§f펫이 일하는 내 거주지", 10, 50, 15);
                p.sendMessage(h + "마을에 가면 §e땅 문서§f로 빈 부지를 골라 내 거주지로 삼을 수 있어요.");
                p.sendMessage(h + "§e청사진§f으로 펫 창고 · 작업대 · 연구소 · 농장 · 채석장을 짓고, 적성이 맞는 펫을 배치하면 알아서 일해요.");
                p.sendMessage(h + "§e연구소§f에서 새 제작법을 열고, §e대장간§f에서 장비를 만들고 강화해요. 일하는 펫은 배가 고파지니 먹이를 챙겨 주세요.");
            }
            case 4 -> {
                p.sendTitle("§d⑤ 지도의 샘", "§f길을 잃지 않는 법", 10, 50, 15);
                p.sendMessage(h + "§eM§f 지도에서 마을·야생·레이드 위치를 볼 수 있어요. §e워프석§f을 열면 그 사이를 바로 오갈 수 있어요.");
                p.sendMessage(h + "§eU§f 퀘스트 창에는 촌장이 들려주는 §e메인 이야기§f와 직업·생활·일일 퀘스트가 있어요. 따라가다 보면 길이 보여요.");
                p.sendMessage(h + "준비가 됐으면 길 끝의 §e⑥ 별의 안내자§f에게 말을 거세요.");
            }
            default -> { }
        }
    }

    // ================================================================== 별빛 포획틀 rules

    /** At most one in the bag, never picked up off the island. */
    @EventHandler(ignoreCancelled = true)
    public void pickupTrap(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p) || !PipiLife.isTutorialTrap(e.getItem().getItemStack())) return;
        if (!isIsle(p.getWorld()) || tutorialTraps(p) >= 1 || e.getItem().getItemStack().getAmount() > 1) {
            e.setCancelled(true);
            if (!isIsle(p.getWorld())) e.getItem().remove();
        }
    }

    /** Leaving the island any other way: the practice traps stay behind. */
    @EventHandler
    public void leftIsle(PlayerChangedWorldEvent e) {
        if (!isIsle(e.getFrom())) return;
        Player p = e.getPlayer();
        ItemStack[] c = p.getInventory().getContents();
        boolean any = false;
        for (int i = 0; i < c.length; i++) if (PipiLife.isTutorialTrap(c[i])) { c[i] = null; any = true; }
        if (any) { p.getInventory().setContents(c); p.sendMessage("§7별빛 포획틀은 별빛 섬에 두고 왔어요."); }
    }

    // ================================================================== nickname

    private static final java.util.regex.Pattern NICK = java.util.regex.Pattern.compile("^[가-힣A-Za-z0-9_]{2,10}$");

    private void askName(Player p) {
        if (next(p) < LAST) return;
        if (tutorialTraps(p) > 0) {
            p.sendMessage("§d[별의 안내자] §f가방에 §d별빛 포획틀§f이 있네요. 그건 이 섬에 두고 가야 해요. §7(가방에서 꺼내 버린 뒤 다시 말을 걸어 주세요)");
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, .8f, .8f);
            return;
        }
        String have = nick(plugin, p.getUniqueId());
        if (have != null && !have.isBlank() && !plugin.tutorialComplete(p)) {   // 닉네임은 정했는데 출발이 안 된 경우: 다시 묻지 않고 바로 보낸다
            naming.remove(p.getUniqueId());
            p.sendMessage("§d[별의 안내자] §e" + have + "§f님, 공동 마을로 보내 드릴게요!");
            depart(p);
            return;
        }
        naming.add(p.getUniqueId());
        p.sendTitle("§d⑥ 별의 안내자", "§f이 세계에서 불릴 이름을 정해 주세요", 10, 60, 15);
        p.sendMessage("§d[별의 안내자] §f별빛 길을 끝까지 걸어왔군요. 마지막으로, 이 세계에서 불릴 §e닉네임§f을 알려 주세요.");
        p.sendMessage("§7(2~10자 · 한글/영문/숫자/_ · 창이 열리지 않으면 채팅에 /pipilife nick <닉네임>)");
        p.sendMessage("PIPI_NICK_OPEN");
    }

    static String nick(PipiLife plugin, UUID id) { return plugin.data().getString("nick." + id); }
    /** Name to show for any player (online or not): the nickname, else the given fallback (usually the Minecraft id). */
    static String display(UUID id, String fallback) {
        String n = P == null || id == null ? null : nick(P, id);
        return n != null && !n.isBlank() ? n : fallback;
    }

    /** PIPI_NICKS:<id>=<nick>;... to everyone online (PipiTravel shows them over heads and in the party window). */
    void broadcast() {
        StringBuilder sb = new StringBuilder("PIPI_NICKS:");
        for (Player o : Bukkit.getOnlinePlayers()) {
            String n = nick(plugin, o.getUniqueId());
            if (n != null && !n.isBlank()) sb.append(o.getName()).append('=').append(n).append(';');
        }
        String line = sb.toString();
        for (Player o : Bukkit.getOnlinePlayers()) o.sendMessage(line);
    }

    /** Chat / tab name. */
    void apply(Player p) {
        String n = nick(plugin, p.getUniqueId());
        if (n == null || n.isBlank()) return;
        p.setDisplayName(n);
        p.setPlayerListName((plugin.extras == null ? "" : plugin.extras.prefix(p.getUniqueId())) + n);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent e) {
        apply(e.getPlayer());
        Bukkit.getScheduler().runTaskLater(plugin, this::broadcast, 40L);   // after the client mod is ready
        Player p = e.getPlayer();
        if (isIsle(p.getWorld()) && !plugin.tutorialComplete(p)) Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline() && next(p) == 0) welcome(p); }, 30L);
    }

    @EventHandler public void quit(PlayerQuitEvent e) { naming.remove(e.getPlayer().getUniqueId()); }

    /** /pipilife nick &lt;이름&gt;: only right after talking to the 별의 안내자 (op: any time, own nickname). */
    boolean command(Player p, String[] args) {
        if (args.length < 2) { p.sendMessage("/pipilife nick <닉네임>"); return true; }
        boolean pending = naming.contains(p.getUniqueId());
        if (!pending && !p.isOp()) { p.sendMessage("§7닉네임은 별빛 섬의 ⑥ 별의 안내자에게 말을 걸어 정할 수 있어요."); return true; }
        if (pending && tutorialTraps(p) > 0) { p.sendMessage("PIPI_NICK_ERR:별빛 포획틀을 섬에 두고 가야 해요 (가방에서 버려 주세요)."); return true; }
        String name = args[1].trim();
        String err = null;
        if (!NICK.matcher(name).matches()) err = "2~10자, 한글·영문·숫자·_ 만 쓸 수 있어요.";
        else {
            String owner = plugin.data().getString("nick-index." + name.toLowerCase(Locale.ROOT));
            if (owner != null && !owner.equals(p.getUniqueId().toString())) err = "이미 다른 사람이 쓰는 닉네임이에요.";
            for (Player o : Bukkit.getOnlinePlayers()) if (o != p && o.getName().equalsIgnoreCase(name)) err = "다른 플레이어의 아이디와 같아요.";
        }
        if (err != null) { p.sendMessage("PIPI_NICK_ERR:" + err); p.sendMessage("§c" + err); return true; }
        String old = nick(plugin, p.getUniqueId());
        if (old != null) plugin.store("nick-index." + old.toLowerCase(Locale.ROOT), null);
        if (!plugin.store("nick." + p.getUniqueId(), name) || !plugin.store("nick-index." + name.toLowerCase(Locale.ROOT), p.getUniqueId().toString())) {
            p.sendMessage("PIPI_NICK_ERR:저장하지 못했어요. 잠시 후 다시 시도하세요.");
            return true;
        }
        apply(p);
        broadcast();
        p.sendMessage("PIPI_NICK_OK");
        if (!pending) { p.sendMessage("§a닉네임을 §e" + name + "§a(으)로 바꿨습니다."); return true; }
        naming.remove(p.getUniqueId());
        p.sendTitle("§d" + name + "님", "§f좋은 여행 되세요!", 10, 50, 15);
        p.sendMessage("§d[별의 안내자] §e" + name + "§f님, 별빛이 함께하길. 공동 마을로 보내 드릴게요!");
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.1f);
        depart(p);
        return true;
    }

    /** 닉네임을 정한 뒤 2초 뒤 공동 마을로. 탄 펫에서 먼저 내리고, 못 가면 이유를 알리고 다시 말을 걸면 바로 출발하게 한다. */
    private void depart(Player p) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline() || plugin.tutorialComplete(p) && !isIsle(p.getWorld())) return;
            if (p.getVehicle() != null) p.leaveVehicle();
            p.closeInventory();
            plugin.finishTutorial(p);
            if (isIsle(p.getWorld())) {
                plugin.getLogger().warning("[튜토리얼] " + p.getName() + " 공동 마을 출발 실패 (pet=" + (tutorial != null && tutorial.hasStarterPet(p))
                    + ", done=" + plugin.tutorialComplete(p) + ", vehicle=" + p.getVehicle() + ")");
                p.sendMessage("§d[별의 안내자] §f출발하지 못했어요. §e다시 말을 걸면§f 바로 보내 드릴게요.");
            }
        }, 40L);
    }

    // ================================================================== runtime: markers, beacons, the 바라 herd, void rescue

    private void tickAll() {
        tick++;
        World w = Bukkit.getWorld(WORLD);
        if (w == null || w.getPlayers().isEmpty()) return;
        if (tick % 4 == 0) { sweepStale(w.getEntities()); keepMarkers(w); keepHerd(w); keepBoards(w); }
        for (Player p : w.getPlayers()) {
            if (plugin.tutorialComplete(p) && !p.isOp()) continue;
            int n = next(p);
            Location b = st(w, n, 0);
            if (n == 1 && tutorial != null && tutorial.hasStarterPet(p)) continue;   // riding step: nothing to walk to
            for (double y = 0; y < 7; y += .5) p.spawnParticle(Particle.END_ROD, b.clone().add(0, y, 0), 1, .08, .1, .08, 0);
            p.spawnParticle(Particle.ENCHANT, b.clone().add(0, 1, 0), 12, .8, .6, .8, .4);
        }
    }

    // ---- 안내판: res/isle/board_<n>.png (dev/art/make-isle-boards.ps1), cut into 128 x 128 map tiles in invisible fixed item frames

    private java.awt.image.BufferedImage boardImage(int n) {
        return boardImages.computeIfAbsent(n, k -> {
            try (var in = plugin.getResource("isle/board_" + k + ".png")) { return in == null ? null : javax.imageio.ImageIO.read(in); }
            catch (java.io.IOException ex) { plugin.getLogger().warning("안내판 이미지를 읽지 못했습니다: " + ex.getMessage()); return null; }
        });
    }

    /** The map for tile (col, row) of board n: kept by id in data so it survives restarts; our renderer is attached once per run. */
    private MapView boardMap(World w, int n, int col, int row) {
        String key = "isle-map." + n + "." + col + "." + row;
        MapView view = plugin.data().contains(key) ? Bukkit.getMap(plugin.data().getInt(key)) : null;
        if (view == null) {
            view = Bukkit.createMap(w);
            plugin.store(key, view.getId());
        }
        if (rendered.add(view.getId())) {
            java.awt.image.BufferedImage img = boardImage(n);
            if (img == null) return view;
            java.awt.image.BufferedImage tile = img.getSubimage(Math.min(col * 128, img.getWidth() - 128), Math.min(row * 128, img.getHeight() - 128), 128, 128);
            for (MapRenderer r : new ArrayList<>(view.getRenderers())) view.removeRenderer(r);
            view.setScale(MapView.Scale.CLOSEST);
            view.setTrackingPosition(false);
            view.setUnlimitedTracking(false);
            view.addRenderer(new MapRenderer(false) {
                boolean drawn;
                @Override public void render(MapView v, MapCanvas canvas, Player p) {
                    if (drawn) return;
                    canvas.drawImage(0, 0, tile);
                    drawn = true;
                }
            });
        }
        return view;
    }

    private void keepBoards(World w) {
        for (int n = 0; n < BOARD_Z.length; n++) {
            int bz = BOARD_Z[n];
            if (!w.isChunkLoaded(BOARD_X >> 4, bz >> 4)) continue;
            boolean found = false;
            for (Entity e : w.getNearbyEntities(new Location(w, BOARD_X - .5, Y + 3, bz + .5), 2, 3, 4)) if (e.getScoreboardTags().contains(TAG + "_board_" + n)) { found = true; break; }
            if (found || boardImage(n) == null) continue;
            if (w.getBlockAt(BOARD_X, Y + 2, bz).getType().isAir()) continue;   // the wall is not built yet (old layout): nothing to hang on
            for (int col = 0; col < 4; col++) for (int row = 0; row < 2; row++) {
                MapView view = boardMap(w, n, col, row);
                ItemStack map = new ItemStack(Material.FILLED_MAP);
                if (map.getItemMeta() instanceof MapMeta mm) { mm.setMapView(view); map.setItemMeta(mm); }
                // viewer looks east at the wall: left = north (smaller z)
                Location at = new Location(w, BOARD_X - 1, Y + 3 - row, bz - 2 + col);
                final int board = n;
                try {
                    w.spawn(at, ItemFrame.class, f -> {
                        f.setFacingDirection(BlockFace.WEST, true);
                        f.setItem(map, false);
                        f.setFixed(true);
                        f.setVisible(false);
                        f.setInvulnerable(true);
                        f.setPersistent(false);
                        f.addScoreboardTag(TAG);
                        f.addScoreboardTag(TAG + "_board_" + board);
                    });
                } catch (IllegalArgumentException ex) { plugin.getLogger().warning("안내판 액자를 걸지 못했습니다 (" + n + "): " + ex.getMessage()); }
            }
        }
    }

    private void keepHerd(World w) {
        Location c = petSpot(w);
        if (!w.isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4)) return;
        int have = 0;
        for (Entity e : w.getNearbyEntities(c, MR + 6, 8, MR + 6)) if (e.getScoreboardTags().contains(BARA) && e.isValid()) {
            if (Math.hypot(e.getLocation().getX() - MX, e.getLocation().getZ() - MZ) > MR + 3) e.teleport(c);   // strayed out of the meadow
            have++;
        }
        Random r = new Random();
        for (int i = have; i < HERD; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = r.nextDouble() * (MR - 4);
            Location at = new Location(w, MX + .5 + Math.cos(a) * d, Y + 1, MZ + .5 + Math.sin(a) * d, r.nextFloat() * 360, 0);
            LivingEntity bara = plugin.spawnWildPet(at, "redpanda");
            if (bara == null) return;
            bara.addScoreboardTag(BARA);
            bara.setPersistent(false);
        }
    }

    private void keepMarkers(World w) {
        for (int i = 0; i < NAME.length; i++) {
            Location at = st(w, i, 0);
            if (!w.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) continue;
            boolean found = false;
            for (Entity e : w.getNearbyEntities(at, 2, 4, 2)) if (e.getScoreboardTags().contains(TAG + "_" + i)) { found = true; break; }
            if (found) continue;
            final int idx = i;
            boolean npc = idx == 1 || idx == LAST;
            w.spawn(at, Interaction.class, it -> {
                it.setInteractionWidth(npc ? 1.2f : 2.4f);
                it.setInteractionHeight(npc ? 2.2f : 1.6f);
                it.setResponsive(true);
                it.setPersistent(false);
                it.addScoreboardTag(TAG);
                it.addScoreboardTag(TAG + "_" + idx);
            });
            String label = idx == 1 ? "펫 조련사" : NAME[idx];
            w.spawn(at.clone().add(0, npc ? 2.7 : 2.2, 0), TextDisplay.class, t -> {
                t.setText("§d" + CIRCLED.charAt(idx) + " §f§l" + label + "\n§7우클릭");
                t.setBillboard(Display.Billboard.CENTER);
                t.setShadowed(true);
                t.setBackgroundColor(Color.fromARGB(90, 20, 10, 40));
                t.setPersistent(false);
                t.addScoreboardTag(TAG);
                t.addScoreboardTag(TAG + "_" + idx + "_label");
            });
            if (npc) {   // NPC models: 펫 조련사 = merchant, 별의 안내자 = robed alchemist (fallback: amethyst cluster)
                Material m = RaidSorrow.fxMaterial(idx == 1 ? "npc_merchant" : "npc_alchemist");
                float yaw = idx == 1 ? -90 : 0;   // 조련사 faces east (the meadow gate), 안내자 faces south
                w.spawn(at.clone().add(0, .5, 0), ItemDisplay.class, d -> {
                    d.setItemStack(new ItemStack(m != null ? m : Material.AMETHYST_CLUSTER));
                    d.setRotation(yaw, 0);
                    d.setPersistent(false);
                    d.addScoreboardTag(TAG);
                    d.addScoreboardTag(TAG + "_" + idx + "_model");
                });
            }
        }
    }

    /** Leftovers of older tutorial versions (labels like "⑦ 별의 안내자", old NPCs / click boxes) were saved with the chunks.
     *  Everything the current isle spawns is non-persistent, so any saved marker-type entity on the isle is stale. */
    private static final Set<EntityType> MARKERS = EnumSet.of(EntityType.TEXT_DISPLAY, EntityType.INTERACTION, EntityType.ITEM_DISPLAY,
        EntityType.BLOCK_DISPLAY, EntityType.ARMOR_STAND, EntityType.VILLAGER, EntityType.WANDERING_TRADER);
    private void sweepStale(Collection<? extends Entity> list) {
        int n = 0;
        for (Entity e : list) {
            if (!MARKERS.contains(e.getType()) || !e.isValid() || !e.isPersistent() || !e.getPassengers().isEmpty() || e.getVehicle() != null) continue;
            e.remove();
            n++;
        }
        if (n > 0) plugin.getLogger().info("별빛 섬: 예전 튜토리얼 NPC·라벨 " + n + "개 정리");
    }
    @EventHandler
    public void staleOnLoad(EntitiesLoadEvent e) { if (isIsle(e.getWorld())) sweepStale(e.getEntities()); }

    // ---- 섬 보호: 크리에이티브 OP만 지형을 바꿀 수 있다 ----
    private static boolean guarded(Player p, World w) { return isIsle(w) && !(p.isOp() && p.getGameMode() == GameMode.CREATIVE); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noBreak(BlockBreakEvent e) { if (guarded(e.getPlayer(), e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noPlace(BlockPlaceEvent e) { if (guarded(e.getPlayer(), e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noBucket(PlayerBucketEmptyEvent e) { if (guarded(e.getPlayer(), e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noBucketFill(PlayerBucketFillEvent e) { if (guarded(e.getPlayer(), e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noExplode(EntityExplodeEvent e) { if (isIsle(e.getLocation().getWorld())) e.blockList().clear(); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noBlockExplode(BlockExplodeEvent e) { if (isIsle(e.getBlock().getWorld())) e.blockList().clear(); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noIgnite(BlockIgniteEvent e) { if (isIsle(e.getBlock().getWorld()) && (e.getPlayer() == null || guarded(e.getPlayer(), e.getBlock().getWorld()))) e.setCancelled(true); }
    /** 밭 밟기, 엔더맨·양 등 몹이 블록을 바꾸는 것도 막는다. */
    @EventHandler(priority = EventPriority.HIGHEST) public void noChange(EntityChangeBlockEvent e) { if (isIsle(e.getBlock().getWorld()) && !(e.getEntity() instanceof Player p && !guarded(p, p.getWorld()))) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void noTrample(PlayerInteractEvent e) {
        if (e.getAction() == Action.PHYSICAL && e.getClickedBlock() != null && e.getClickedBlock().getType() == Material.FARMLAND && isIsle(e.getClickedBlock().getWorld())) e.setCancelled(true);
    }
    /** 안내판 액자·그림은 부수거나 돌릴 수 없다. */
    @EventHandler(priority = EventPriority.HIGHEST) public void noHangingBreak(HangingBreakByEntityEvent e) {
        if (isIsle(e.getEntity().getWorld()) && !(e.getRemover() instanceof Player p && !guarded(p, p.getWorld()))) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void noFrameHit(EntityDamageByEntityEvent e) {
        if ((e.getEntity() instanceof Hanging || e.getEntity() instanceof ArmorStand) && e.getDamager() instanceof Player p && guarded(p, e.getEntity().getWorld())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void noFrameTurn(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof ItemFrame && guarded(e.getPlayer(), e.getRightClicked().getWorld())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void noStandEdit(PlayerArmorStandManipulateEvent e) { if (guarded(e.getPlayer(), e.getRightClicked().getWorld())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void voidRescue(PlayerMoveEvent e) {
        if (e.getTo() == null || e.getTo().getY() > Y - 25 || !isIsle(e.getTo().getWorld())) return;
        Player p = e.getPlayer();
        int n = next(p);
        Location back = n == 0 ? arrival(p.getWorld()) : st(p.getWorld(), Math.min(n, LAST), 0);
        if (p.getVehicle() != null) p.getVehicle().eject();
        p.teleport(back);
        p.setFallDistance(0);
        p.sendMessage("§7별빛이 당신을 길 위로 되돌려 놓았어요.");
    }

    // ================================================================== build

    void build(Player player) {
        if (building) { player.sendMessage("별빛 섬을 짓는 중입니다."); return; }
        World w = open();
        if (w == null) {
            if (new File(Bukkit.getWorldContainer(), WORLD).exists()) { player.sendMessage("§c" + WORLD + " 폴더가 있지만 월드가 아닙니다."); return; }
            w = Bukkit.createWorld(new WorldCreator(WORLD).type(WorldType.FLAT).generatorSettings(VOID).generateStructures(false));
        }
        if (w == null) { player.sendMessage("§c월드를 만들지 못했습니다."); return; }
        rules(w);
        building = true;
        plan.clear();
        causeway();
        final World world = w;
        final List<Map.Entry<Long, BlockData>> entries = new ArrayList<>(plan.entrySet());
        plan.clear();
        player.sendMessage("§e별빛 길 짓기 시작: 블록 " + entries.size() + "개.");
        new BukkitRunnable() {
            int cursor, lastPct = -1;
            @Override public void run() {
                try {
                    int budget = BUDGET;
                    while (budget-- > 0 && cursor < entries.size()) {
                        var e = entries.get(cursor++);
                        long k = e.getKey();
                        world.getBlockAt((int) (k >> 32) - 4096, (int) ((k >> 16) & 0xFFFF) - 256, (int) (k & 0xFFFF) - 4096).setBlockData(e.getValue(), false);
                    }
                    int pct = cursor * 100 / Math.max(1, entries.size());
                    if (pct / 25 != lastPct / 25) { lastPct = pct; player.sendMessage("§7별빛 길 " + pct + "%"); }
                    if (cursor < entries.size()) return;
                    world.setSpawnLocation(arrival(world));
                    world.save();
                    plugin.store("tutorial-isle", true);
                    built = true;
                    player.sendMessage("§a별빛 길 완성! §7/pipilife maps visit isle 로 둘러보세요. 서버를 재시작하면 신규 플레이어 튜토리얼이 여기로 바뀝니다.");
                } catch (RuntimeException ex) {
                    plugin.getLogger().severe("isle build failed: " + ex);
                    ex.printStackTrace();
                    player.sendMessage("§c짓다가 오류가 났습니다. 콘솔을 확인하세요.");
                }
                building = false;
                cancel();
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    private static long key(int x, int y, int z) { return ((x + 4096L) << 32) | ((long) (y + 256) << 16) | (z + 4096L); }
    private void set(int x, int y, int z, Material m) { plan.put(key(x, y, z), m.createBlockData()); }
    private boolean air(int x, int y, int z) { BlockData d = plan.get(key(x, y, z)); return d == null || d.getMaterial().isAir(); }
    private void light(int x, int y, int z, int level) {
        BlockData l = Material.LIGHT.createBlockData();
        if (l instanceof Levelled lv) lv.setLevel(level);
        plan.put(key(x, y, z), l);
    }
    private static int hash(int x, int z, int salt) {
        int h = x * 73856093 ^ z * 19349663 ^ salt * 83492791;
        h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15;
        return h & 0x7fffffff;
    }

    /** Distance inside the walkable shape (> 0 inside): the road along z plus round plazas and the meadow. */
    private static double inside(double x, double z) {
        double best = -99;
        if (z <= 12 && z >= -162) best = Math.max(best, 9 + 1.2 * Math.sin(z * .21) + .8 * Math.sin(z * .53 + 1) - Math.abs(x));
        for (int i = 0; i < ST.length; i++) {
            double cx = i == 1 ? MX : ST[i][0], cz = i == 1 ? MZ : ST[i][1], r = i == 1 ? MR + 4 : PLAZA[i];
            double a = Math.atan2(z - cz, x - cx);
            best = Math.max(best, r + 1.5 * Math.sin(3 * a + i) + Math.sin(5 * a + 2 * i) - Math.hypot(x - cx, z - cz));
        }
        if (z > 12) best = Math.max(best, 10 - Math.hypot(x, z - 2));   // rounded south end
        if (z < -150) best = Math.max(best, 14 - Math.hypot(x, z + 150));   // the 안내자's plaza at the north end
        return best;
    }

    private void causeway() {
        int x0 = -40, x1 = 40, z0 = -175, z1 = 22;
        // ---- body: grass top, dirt, then a tapering underside of deepslate / calcite / amethyst with glowing veins; veil on the edge
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            double in = inside(x + .5, z + .5);
            if (in > 0) {
                int depth = (int) (4 + Math.min(in, 14) * .9 + hash(x, z, 1) % 3);
                for (int y = Y - depth; y <= Y; y++) {
                    int hh = hash(x, y * 31, z);
                    Material m;
                    if (y == Y) m = in < 1.4 ? (hh % 3 == 0 ? Material.MOSSY_COBBLESTONE : Material.CALCITE) : hh % 9 == 0 ? Material.MOSS_BLOCK : Material.GRASS_BLOCK;
                    else if (y >= Y - 3) m = hh % 7 == 0 ? Material.ROOTED_DIRT : Material.DIRT;
                    else if (y == Y - depth && hh % 6 == 0) m = Material.SHROOMLIGHT;
                    else m = hh % 13 == 0 ? Material.AMETHYST_BLOCK : hh % 4 == 0 ? Material.CALCITE : hh % 5 == 0 ? Material.TUFF : Material.DEEPSLATE;
                    set(x, y, z, m);
                }
                for (int y = Y + 1; y <= Y + 16; y++) set(x, y, z, Material.AIR);   // clears an older build
            } else if (in > -1.3) {
                for (int y = Y + 1; y <= Y + 10; y++) set(x, y, z, Material.BARRIER);   // 별빛 장막
            } else if (built && Math.hypot(x, z) <= 66) {   // the earlier round island (radius 44 + rocks) stood around (0, 0): clear it
                for (int y = Y - 42; y <= Y + 16; y++) plan.putIfAbsent(key(x, y, z), Material.AIR.createBlockData());
            }
        }
        // ---- the path: calcite with amethyst chips down the middle of the road
        for (int z = -158; z <= 8; z++) for (int x = -2; x <= 2; x++) {
            if (inside(x + .5, z + .5) <= 1) continue;
            set(x, Y, z, Math.abs(x) <= 1 ? (hash(x, z, 3) % 7 == 0 ? Material.AMETHYST_BLOCK : Material.CALCITE) : (hash(x, z, 4) % 3 == 0 ? Material.MOSSY_COBBLESTONE : Material.MOSS_BLOCK));
        }
        // ---- rune circles with soul lantern posts at the stations (not under the NPC 조련사, who stands at the meadow gate)
        for (int i = 0; i < ST.length; i++) {
            if (i == 1) continue;
            int cx = (int) Math.floor(ST[i][0]), cz = (int) Math.floor(ST[i][1]);
            double big = i == LAST ? 5.5 : 4;
            for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
                double d = Math.hypot(dx, dz);
                if (Math.abs(d - big) < .55) set(cx + dx, Y, cz + dz, Material.AMETHYST_BLOCK);
                else if (d < big - .5) set(cx + dx, Y, cz + dz, dx == 0 && dz == 0 ? Material.CRYING_OBSIDIAN
                    : dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz) ? Material.PURPUR_BLOCK : Material.POLISHED_DEEPSLATE);
            }
            for (int[] o : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                int px = cx + (int) Math.round(o[0] * (big + .5) * .72), pz = cz + (int) Math.round(o[1] * (big + .5) * .72);
                set(px, Y + 1, pz, Material.POLISHED_BLACKSTONE_WALL);
                set(px, Y + 2, pz, Material.POLISHED_BLACKSTONE_WALL);
                set(px, Y + 3, pz, Material.SOUL_LANTERN);
            }
        }
        props();
        decor();
        // ---- floating rocks beside the causeway
        for (int k = 0; k < 22; k++) {
            int side = k % 2 == 0 ? -1 : 1;
            int rz = 10 - k * 8 - hash(k, 0, 7) % 5, rx = side * (24 + hash(k, 1, 7) % 12), ry = Y - 6 + hash(k, 2, 7) % 16;
            int size = 1 + hash(k, 3, 7) % 3;
            for (int dx = -size; dx <= size; dx++) for (int dy = -size; dy <= size; dy++) for (int dz = -size; dz <= size; dz++) {
                double q = Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz);
                if (q > size + .3) continue;
                int hh = hash(rx + dx, ry + dy, rz + dz);
                set(rx + dx, ry + dy, rz + dz, q < .8 ? Material.SHROOMLIGHT : dy == size ? Material.MOSS_BLOCK : hh % 3 == 0 ? Material.AMETHYST_BLOCK : Material.CALCITE);
            }
        }
        // ---- soft hidden light over the top
        for (int x = x0; x <= x1; x += 6) for (int z = z0; z <= z1; z += 6)
            if (inside(x + .5, z + .5) > 1 && air(x, Y + 3, z)) light(x, Y + 3, z, 12);
    }

    private void props() {
        // 안내판 벽: polished deepslate with a gilded frame, the map frames hang on its west face
        for (int bz : BOARD_Z) {
            for (int z = bz - 3; z <= bz + 2; z++) for (int y = 1; y <= 4; y++) {
                boolean edge = z == bz - 3 || z == bz + 2 || y == 1 || y == 4;
                set(BOARD_X, Y + y, z, edge ? Material.GILDED_BLACKSTONE : Material.POLISHED_DEEPSLATE);
                set(BOARD_X - 1, Y + y, z, Material.AIR);   // keep the frame spots clear
            }
            for (int z = bz - 3; z <= bz + 2; z++) set(BOARD_X, Y + 5, z, Material.POLISHED_BLACKSTONE_BRICK_SLAB);
            set(BOARD_X - 1, Y + 5, bz - 3, Material.SOUL_LANTERN);
            set(BOARD_X - 1, Y + 5, bz + 2, Material.SOUL_LANTERN);
        }
        // ① 별빛 제단: a purpur arch the player walks through from the arrival point
        int ax = (int) ST[0][0], az = (int) ST[0][1] + 4;
        for (int side = -1; side <= 1; side += 2) {
            for (int y = 1; y <= 5; y++) set(ax + side * 3, Y + y, az, Material.PURPUR_PILLAR);
            set(ax + side * 3, Y + 6, az, Material.END_ROD);
        }
        for (int x = -3; x <= 3; x++) set(ax + x, Y + 5, az, x == 0 ? Material.AMETHYST_BLOCK : Material.PURPUR_SLAB);
        // ② 바라 들판: flowery meadow inside a fence ring, gates on the path (south and north)
        for (int dx = -(int) MR - 2; dx <= MR + 2; dx++) for (int dz = -(int) MR - 2; dz <= MR + 2; dz++) {
            double d = Math.hypot(dx, dz);
            int x = (int) MX + dx, z = (int) MZ + dz;
            if (d < MR - .5) {
                set(x, Y, z, hash(x, z, 12) % 11 == 0 ? Material.MOSS_BLOCK : Material.GRASS_BLOCK);
                int h = hash(x, z, 13) % 100;
                if (Math.abs(dx) > 2 || Math.abs(dz) < MR - 3) {
                    if (h < 10) set(x, Y + 1, z, Material.SHORT_GRASS);
                    else if (h < 13) set(x, Y + 1, z, Material.CORNFLOWER);
                    else if (h < 16) set(x, Y + 1, z, Material.OXEYE_DAISY);
                    else if (h < 17) set(x, Y + 1, z, Material.FLOWERING_AZALEA);
                }
            }
            boolean gate = Math.abs(dx) <= 2;   // the path runs through
            if (Math.abs(d - MR) < .6 && !gate) set(x, Y + 1, z, Material.SPRUCE_FENCE);
        }
        for (int dz : new int[]{-(int) MR, (int) MR}) for (int dx : new int[]{-3, 3}) {   // gate posts with lanterns
            set((int) MX + dx, Y + 1, (int) MZ + dz, Material.STRIPPED_SPRUCE_LOG);
            set((int) MX + dx, Y + 2, (int) MZ + dz, Material.STRIPPED_SPRUCE_LOG);
            set((int) MX + dx, Y + 3, (int) MZ + dz, Material.LANTERN);
        }
        // 펫 조련사 stand: a little platform with a hay bale beside the south gate
        int tx = (int) Math.floor(ST[1][0]), tz = (int) Math.floor(ST[1][1]);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(tx + dx, Y, tz + dz, Material.STRIPPED_SPRUCE_WOOD);
        set(tx - 2, Y + 1, tz, Material.HAY_BLOCK);
        set(tx - 2, Y + 1, tz + 1, Material.BARREL);
        // ③ 무기 제단: practice targets on posts + a lodestone pedestal
        int wx = (int) ST[2][0], wz = (int) ST[2][1];
        set(wx, Y + 1, wz - 2, Material.LODESTONE);
        for (int k = -1; k <= 1; k++) {
            set(wx - 7 + 0, Y + 1, wz + k * 2, Material.SPRUCE_FENCE);
            set(wx - 7, Y + 2, wz + k * 2, Material.TARGET);
            set(wx + 7, Y + 1, wz + k * 2, Material.SPRUCE_FENCE);
            set(wx + 7, Y + 2, wz + k * 2, Material.TARGET);
        }
        // ④ 작은 공방: an open-front hut on the east side of the circle
        int hx = (int) ST[3][0] + 9, hz = (int) ST[3][1];
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            set(hx + dx, Y, hz + dz, Material.SPRUCE_PLANKS);
            set(hx + dx, Y + 4, hz + dz, Material.SPRUCE_SLAB);
            if (Math.abs(dx) == 2 && Math.abs(dz) == 2) for (int y = 1; y <= 3; y++) set(hx + dx, Y + y, hz + dz, Material.STRIPPED_SPRUCE_LOG);
        }
        set(hx + 2, Y + 1, hz - 1, Material.CRAFTING_TABLE);
        set(hx + 2, Y + 1, hz, Material.BARREL);
        set(hx + 2, Y + 1, hz + 1, Material.LECTERN);
        set(hx, Y + 3, hz, Material.LANTERN);
        // ⑤ 지도의 샘: a glowing pool on the west side of the circle
        int sx = (int) ST[4][0] - 9, sz = (int) ST[4][1];
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double d = Math.hypot(dx, dz);
            if (d < 2.2) { set(sx + dx, Y, sz + dz, Material.WATER); set(sx + dx, Y - 1, sz + dz, d < 1 ? Material.SEA_LANTERN : Material.PRISMARINE_BRICKS); }
            else if (d < 3.2) set(sx + dx, Y, sz + dz, Material.DARK_PRISMARINE);
        }
        // ⑥ 별의 안내자: a tall crystal spire behind (north of) the guide
        int px = 0, pz = (int) ST[LAST][1] - 8;
        for (int y = 1; y <= 13; y++) {
            double r = 2.2 * (1 - (y - 1) / 13.0);
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
                if (Math.hypot(dx, dz) <= r + .2) set(px + dx, Y + y, pz + dz, (y + dx + dz) % 3 == 0 ? Material.PURPUR_BLOCK : Material.AMETHYST_BLOCK);
        }
        set(px, Y + 14, pz, Material.END_ROD);
        light(px, Y + 15, pz, 15);
    }

    private void tree(int x, int z, int h) {
        for (int y = 1; y <= h; y++) set(x, Y + y, z, Material.OAK_LOG);
        for (int dx = -2; dx <= 2; dx++) for (int dy = 0; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
            if (Math.abs(dx) + Math.abs(dz) + dy > 3) continue;
            if (dx == 0 && dz == 0 && dy == 0) continue;
            set(x + dx, Y + h + dy, z + dz, hash(x + dx, dy, z + dz) % 3 == 0 ? Material.FLOWERING_AZALEA_LEAVES : Material.AZALEA_LEAVES);
        }
    }

    private void decor() {
        // azalea trees along the road edges (not in the meadow, not on the plazas)
        for (int z = 4; z >= -160; z -= 11) for (int side = -1; side <= 1; side += 2) {
            int x = side * (6 + hash(z, side, 21) % 2);
            if (Math.hypot(x - MX, z - MZ) < MR + 3) continue;
            boolean plaza = false;
            for (double[] s : ST) if (Math.hypot(x - s[0], z - s[1]) < 9) plaza = true;
            for (int bz : BOARD_Z) if (side > 0 && Math.abs(z - bz) <= 5) plaza = true;   // keep the 안내판 walls clear
            if (!plaza && inside(x + .5, z + .5) > 2) tree(x, z, 3 + hash(z, side, 22) % 2);
        }
        for (int x = -40; x <= 40; x++) for (int z = -175; z <= 22; z++) {
            if (inside(x + .5, z + .5) <= 2) continue;
            if (Math.hypot(x - MX, z - MZ) < MR + 1) continue;
            BlockData top = plan.get(key(x, Y, z));
            if (top == null || (top.getMaterial() != Material.GRASS_BLOCK && top.getMaterial() != Material.MOSS_BLOCK)) continue;
            if (!air(x, Y + 1, z)) continue;
            boolean near = Math.abs(x) <= 3;
            for (double[] s : ST) if (Math.hypot(x - s[0], z - s[1]) < 7) { near = true; break; }
            if (near) continue;
            int h = hash(x, z, 11) % 100;
            if (h < 3) set(x, Y + 1, z, Material.FLOWERING_AZALEA);
            else if (h < 5) set(x, Y + 1, z, Material.AMETHYST_CLUSTER);
            else if (h < 14) set(x, Y + 1, z, Material.SHORT_GRASS);
            else if (h < 16) set(x, Y + 1, z, Material.ALLIUM);
            else if (h < 17) set(x, Y + 1, z, Material.TORCHFLOWER);
        }
    }
}
