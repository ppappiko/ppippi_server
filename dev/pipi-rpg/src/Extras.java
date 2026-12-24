package dev.pipi.life;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * 재력 순위(/순위, 광장 순위판) · 칭호(/칭호).
 * 서버 최초 클리어 칭호: the party that beats a raid first keeps it for good (data "title-first.<boss>").
 * 30분 칭호: 골드 1위 / 전투력 1위, measured every half hour (data "title-top"); offline players count with their last known 전투력.
 */
final class Extras implements Listener {
    private static final String BOARD_TAG = "pipi_rank_board";
    private final PipiLife plugin;
    private final TownSystems town;
    /** Chat runs async: prefixes are read from this copy. */
    private final Map<UUID, String> prefixes = new ConcurrentHashMap<>();

    Extras(PipiLife plugin, TownSystems town) {
        this.plugin = plugin;
        this.town = town;
        command("칭호", "칭호를 고릅니다", "title");
        command("순위", "재력 순위를 봅니다", "rank");
        command("치장", "옷과 탈것 스킨을 고릅니다 (/치장 상점 = 구매)", "cosmetic");
        seedFirst();
        Bukkit.getScheduler().runTaskTimer(plugin, this::refresh, 100L, 600L);
    }

    private void command(String name, String description, String sub) {
        try {
            ((org.bukkit.command.CommandMap) Bukkit.getServer().getClass().getMethod("getCommandMap").invoke(Bukkit.getServer())).register("pipilife", new Command(name, description, "/" + name, List.of()) {
                @Override public boolean execute(CommandSender sender, String label, String[] args) {
                    if (!(sender instanceof Player p)) return true;
                    String[] full = new String[args.length + 1];
                    full[0] = sub;
                    System.arraycopy(args, 0, full, 1, args.length);
                    return Extras.this.command(p, full);
                }
            });
        } catch (ReflectiveOperationException | RuntimeException ex) { plugin.getLogger().warning("/" + name + " 명령을 등록하지 못했습니다: " + ex); }
    }

    boolean command(Player p, String[] args) {
        String sub = args.length > 1 ? args[1] : "";
        switch (args[0]) {
            case "cosmetic" -> { if (plugin.cosmetics() != null) plugin.cosmetics().open(p, sub.equals("상점") || sub.equals("shop")); }
            case "title" -> {
                String boss = args.length > 2 ? switch (args[2]) { case "워든", "warden" -> "warden"; case "왕좌", "sorrow" -> "sorrow"; case "아함카라", "ahamkara" -> "ahamkara"; default -> ""; } : "";
                if (p.isOp() && sub.equals("측정")) { measure(); p.sendMessage("§a골드 · 전투력 1위를 지금 다시 쟀습니다."); }
                else if (p.isOp() && sub.equals("최초초기화")) {
                    if (boss.isEmpty()) p.sendMessage("/칭호 최초초기화 <워든|왕좌|아함카라>");
                    else {
                        plugin.store("title-first." + boss, List.of());   // an empty list = nobody yet (and do not seed it again)
                        for (Player o : Bukkit.getOnlinePlayers()) applyTitle(o);
                        p.sendMessage("§e최초 클리어 기록을 지웠습니다. 다음에 처음 깨는 파티가 칭호를 받습니다.");
                    }
                } else openTitles(p);
            }
            case "rank" -> {
                if (p.isOp() && Arrays.asList("place", "설치").contains(sub)) {
                    Location at = p.getLocation().add(0, 2.2, 0);
                    plugin.data().createSection("rank-board", Map.of("world", at.getWorld().getName(), "x", at.getX(), "y", at.getY(), "z", at.getZ(), "yaw", (double) p.getLocation().getYaw() + 180));
                    plugin.persist();
                    removeBoards(at.getWorld());
                    refresh();
                    p.sendMessage("§a이 자리에 재력 순위판을 세웠습니다. 지우기: /순위 제거");
                } else if (p.isOp() && Arrays.asList("remove", "제거").contains(sub)) {
                    var s = plugin.data().getConfigurationSection("rank-board");
                    World w = s == null ? null : Bukkit.getWorld(s.getString("world", ""));
                    if (w != null) { w.getChunkAt(new Location(w, s.getDouble("x"), 0, s.getDouble("z"))).load(); removeBoards(w); }
                    plugin.store("rank-board", null);
                    p.sendMessage("§e재력 순위판을 지웠습니다.");
                } else p.sendMessage(rankText());
            }
            default -> { }
        }
        return true;
    }

    // ------------------------------------------------------------------ 재력 순위
    private record Rich(UUID id, String name, int gold) {}

    private List<Rich> ranking() {
        var objective = Bukkit.getScoreboardManager().getMainScoreboard().getObjective("en_money");
        List<Rich> out = new ArrayList<>();
        if (objective == null) return out;
        for (OfflinePlayer o : Bukkit.getOfflinePlayers()) {
            if (o.getName() == null) continue;
            var score = objective.getScore(o.getName());
            if (!score.isScoreSet() || score.getScore() <= 0) continue;
            String nick = TutorialIsle.nick(plugin, o.getUniqueId());
            out.add(new Rich(o.getUniqueId(), nick == null || nick.isBlank() ? o.getName() : nick, score.getScore()));
        }
        out.sort(Comparator.comparingInt(Rich::gold).reversed());
        return out;
    }

    private String rankText() {
        StringBuilder text = new StringBuilder("§6§l삐삐서버 재력 순위\n");
        List<Rich> list = ranking();
        if (list.isEmpty()) return text.append("§7아직 기록이 없습니다").toString();
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            Rich r = list.get(i);
            text.append(i == 0 ? "\n§e§l1위 " : i == 1 ? "\n§f§l2위 " : i == 2 ? "\n§6§l3위 " : "\n§7" + (i + 1) + "위 ").append("§r§f").append(r.name()).append(" §e").append(TownSystems.fmt(r.gold())).append(" 골드");
        }
        return text.toString();
    }

    private void removeBoards(World w) { for (Entity e : w.getEntitiesByClass(TextDisplay.class)) if (e.getScoreboardTags().contains(BOARD_TAG)) e.remove(); }

    /** Every 30 s: everyone's 전투력, the hourly winners when the hour has changed, everyone's title prefix, and the plaza board (a non-persistent text display, rebuilt when its chunk is loaded). */
    private void refresh() {
        for (Player p : Bukkit.getOnlinePlayers()) savePower(p);
        if (plugin.data().getLong("title-top.hour") != hour() || holder("power") == null) measure();
        for (Player p : Bukkit.getOnlinePlayers()) applyTitle(p);
        var s = plugin.data().getConfigurationSection("rank-board");
        World w = s == null ? null : Bukkit.getWorld(s.getString("world", ""));
        if (w == null) return;
        Location at = new Location(w, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"), (float) s.getDouble("yaw"), 0);
        if (!w.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) return;
        TextDisplay board = null;
        for (Entity e : w.getNearbyEntities(at, 2, 2, 2)) if (e instanceof TextDisplay t && t.getScoreboardTags().contains(BOARD_TAG)) { if (board == null) board = t; else t.remove(); }
        if (board == null) board = w.spawn(at, TextDisplay.class, t -> {
            t.addScoreboardTag(BOARD_TAG);
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.FIXED);
            t.setLineWidth(400);
            t.setBackgroundColor(Color.fromARGB(190, 18, 26, 38));
            t.setBrightness(new Display.Brightness(15, 15));
            var size = t.getTransformation();
            size.getScale().set(1.4f);
            t.setTransformation(size);
        });
        board.setText(rankText());
    }

    // ------------------------------------------------------------------ 30분 칭호 (골드 · 전투력 1위)
    static long hour(long millis) { return millis / 1_800_000L; }
    private static long hour() { return hour(System.currentTimeMillis()); }

    private static double power(Player p) { return Math.round(CombatStats.stats(p).attackBonus() * 10) / 10.0; }   // 상태창 전투력
    private void savePower(Player p) {
        double now;
        try { now = power(p); } catch (RuntimeException ex) { return; }
        String path = "title-power." + p.getUniqueId();
        if (Math.abs(plugin.data().getDouble(path, -1) - now) >= .05) plugin.store(path, now);
    }

    private UUID holder(String kind) {
        String id = plugin.data().getString("title-top." + kind + ".id");
        try { return id == null ? null : UUID.fromString(id); } catch (IllegalArgumentException ex) { return null; }
    }

    /** The highest value wins; a tie keeps the one who already holds the title. */
    static UUID best(Map<UUID, Double> values, UUID now) {
        UUID top = null;
        for (var e : values.entrySet()) {
            if (e.getValue() <= 0) continue;
            double lead = top == null ? 1 : e.getValue() - values.get(top);
            if (lead > 0 || lead == 0 && e.getKey().equals(now)) top = e.getKey();
        }
        return top;
    }

    private void measure() {
        Map<UUID, Double> gold = new java.util.LinkedHashMap<>(), power = new java.util.LinkedHashMap<>();
        for (Rich r : ranking()) gold.put(r.id(), (double) r.gold());
        var s = plugin.data().getConfigurationSection("title-power");
        if (s != null) for (String id : s.getKeys(false)) try { power.put(UUID.fromString(id), s.getDouble(id)); } catch (IllegalArgumentException ignored) { }
        plugin.store("title-top.hour", hour());
        crown("rich", gold);
        crown("power", power);
    }

    private void crown(String kind, Map<UUID, Double> values) {
        UUID was = holder(kind), now = best(values, was);
        plugin.data().set("title-top." + kind + ".id", now == null ? null : now.toString());
        plugin.store("title-top." + kind + ".value", now == null ? null : values.get(now));
        if (now == null || now.equals(was)) return;
        Title t = title(kind);
        Bukkit.broadcastMessage("§6[칭호] §f" + nameOf(now) + "§7님이 " + t.text() + " §7칭호를 차지했습니다!");
        award(now, t);
        if (was != null && Bukkit.getPlayer(was) != null) applyTitle(Bukkit.getPlayer(was));
    }

    private String nameOf(UUID id) {
        String nick = TutorialIsle.nick(plugin, id);
        if (nick != null && !nick.isBlank()) return nick;
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name == null ? "?" : name;
    }

    /** Puts a newly won title on when the player wears none that works; otherwise only tells them. */
    private void award(UUID id, Title t) {
        Player p = Bukkit.getPlayer(id);
        String worn = plugin.data().getString("title." + id, "");
        boolean free = worn.isEmpty() || p != null && prefix(id).isEmpty();
        if (free) plugin.store("title." + id, t.id());
        if (p == null) return;
        applyTitle(p);
        p.sendMessage("§6[칭호] " + t.text() + " §f칭호를 얻었습니다! " + (free ? "§7바로 달아 드렸습니다. /칭호 로 바꿀 수 있어요." : "§7/칭호 에서 달 수 있어요."));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, .7f, 1.2f);
    }

    // ------------------------------------------------------------------ 서버 최초 클리어 칭호
    private static final List<String> RAIDS = List.of("warden", "sorrow", "ahamkara");

    /** Raids beaten before this existed: everyone with a clear record then counts as the first (nobody later can be). */
    private void seedFirst() {
        var town = plugin.data().getConfigurationSection("town");
        if (town == null) return;
        for (String boss : RAIDS) {
            if (plugin.data().contains("title-first." + boss)) continue;
            List<String> ids = new ArrayList<>();
            for (String id : town.getKeys(false)) if (town.getBoolean(id + ".boss-clear." + boss)) ids.add(id);
            if (!ids.isEmpty()) plugin.store("title-first." + boss, ids);
        }
    }

    /** A real clear (never a solo test) by this party. */
    void firstClear(String boss, List<Player> party) {
        if (party.isEmpty() || !plugin.data().getStringList("title-first." + boss).isEmpty()) return;
        List<String> ids = new ArrayList<>(), names = new ArrayList<>();
        for (Player p : party) { ids.add(p.getUniqueId().toString()); names.add(nameOf(p.getUniqueId())); }
        if (!plugin.store("title-first." + boss, ids)) { plugin.getLogger().warning("first clear save failed: " + boss); return; }
        Title t = title("first_" + boss);
        Bukkit.broadcastMessage("§6§l[서버 최초] §f" + String.join(", ", names) + "§7님이 §e" + raidName(boss) + "§7 레이드를 서버에서 처음으로 깼습니다!");
        for (Player p : party) award(p.getUniqueId(), t);
    }

    private static String raidName(String boss) { return switch (boss) { case "warden" -> "딥 다크 시티"; case "sorrow" -> "통곡의 왕좌"; default -> "아함카라"; }; }

    // ------------------------------------------------------------------ 칭호
    private record Title(String id, String text, Material icon, String how) {}
    private static final List<Title> TITLES = List.of(
        new Title("rookie", "§a새내기", Material.OAK_SAPLING, "처음부터 쓸 수 있습니다"),
        new Title("rich", "§6섬의 부호", Material.GOLD_BLOCK, "서버에서 골드가 가장 많은 사람"),
        new Title("power", "§c섬의 최강자", Material.NETHERITE_SWORD, "서버에서 전투력이 가장 높은 사람"),
        new Title("first_warden", "§b§l최초의 파수꾼 사냥꾼", Material.ECHO_SHARD, "딥 다크 시티를 서버에서 처음으로 깬 파티"),
        new Title("first_sorrow", "§d§l최초로 왕좌를 꺾은 자", Material.AMETHYST_CLUSTER, "통곡의 왕좌를 서버에서 처음으로 깬 파티"),
        new Title("first_ahamkara", "§e§l최초로 소원을 이룬 자", Material.DRAGON_HEAD, "아함카라를 서버에서 처음으로 깬 파티"),
        new Title("tamer", "§b펫 수집가", Material.LEAD, "펫 10종 모으기"),
        new Title("shiny", "§e빛을 쫓는 자", Material.GLOWSTONE_DUST, "빛나는 개체를 가지고 있기"),
        new Title("scholar", "§d연구왕", Material.ENCHANTED_BOOK, "연구소 4티어 개방"),
        new Title("warden", "§3파수꾼 사냥꾼", Material.SCULK_CATALYST, "깊은 어둠의 파수꾼 처치"),
        new Title("sorrow", "§5비탄을 넘은 자", Material.AMETHYST_SHARD, "통곡의 왕좌 3관문 돌파"),
        new Title("ahamkara", "§6소원을 삼킨 자", Material.DRAGON_BREATH, "아함카라 심장런 클리어"));

    private static Title title(String id) { return TITLES.stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow(); }

    /** 아함카라 is not open yet: its titles stay hidden until somebody has beaten it (operators see them). */
    private List<Title> listed(Player p) {
        boolean open = p.isOp() || !plugin.data().getStringList("title-first.ahamkara").isEmpty();
        return TITLES.stream().filter(t -> open || !t.id().endsWith("ahamkara")).toList();
    }

    private boolean earned(Player p, Title t) {
        return switch (t.id()) {
            case "rookie" -> true;
            case "rich", "power" -> p.getUniqueId().equals(holder(t.id()));
            case "first_warden", "first_sorrow", "first_ahamkara" -> plugin.data().getStringList("title-first." + t.id().substring(6)).contains(p.getUniqueId().toString());
            case "ahamkara" -> plugin.bossCleared(p.getUniqueId(), "ahamkara");
            case "tamer" -> petKinds(p) >= 10;
            case "shiny" -> plugin.storageEntries(p).stream().anyMatch(e -> plugin.shinyEntry(p, e));
            case "scholar" -> plugin.data().getInt("town." + p.getUniqueId() + ".research-stage", 1) >= 4;
            case "warden" -> plugin.bossCleared(p.getUniqueId(), "warden");
            case "sorrow" -> plugin.bossCleared(p.getUniqueId(), "sorrow") || plugin.data().contains("sorrow." + p.getUniqueId() + ".g3");
            default -> false;
        };
    }

    /** "[칭호] " for chat, the tab list and over the head, empty when none is worn. */
    String prefix(UUID id) { return prefixes.getOrDefault(id, ""); }

    /** PIPI_TITLES:<id>=<prefix>;... for the client mod, which draws the title in front of the name over the head. */
    private void sendTitles(Player to) {
        StringBuilder text = new StringBuilder("PIPI_TITLES:");
        for (Player p : Bukkit.getOnlinePlayers()) if (!prefix(p.getUniqueId()).isEmpty()) text.append(p.getName()).append('=').append(prefix(p.getUniqueId())).append(';');
        to.sendMessage(text.toString());
    }

    private void applyTitle(Player p) {
        String worn = plugin.data().getString("title." + p.getUniqueId(), "");
        Title t = TITLES.stream().filter(x -> x.id().equals(worn)).findFirst().orElse(null);
        String next = t == null || !earned(p, t) ? "" : badge(t) >= 0 ? "§f" + (char) (0xE7A0 + badge(t)) + " §r" : "§7[" + t.text() + "§7] §r";
        if (next.equals(prefix(p.getUniqueId()))) return;
        if (next.isEmpty()) prefixes.remove(p.getUniqueId()); else prefixes.put(p.getUniqueId(), next);
        String nick = TutorialIsle.nick(plugin, p.getUniqueId());
        p.setPlayerListName(next + (nick == null || nick.isBlank() ? p.getName() : nick));
        for (Player o : Bukkit.getOnlinePlayers()) sendTitles(o);
    }

    private static final class Titles implements InventoryHolder {
        Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    private static final int TITLE_OFF = 49;

    /** The PipiTravel client draws this chest as the 칭호 창 (TitleScreen); without the mod it is still a usable chest. */
    private void openTitles(Player p) {
        Titles holder = new Titles();
        holder.inventory = Bukkit.createInventory(holder, 54, "삐삐서버 · 칭호");
        fillTitles(p, holder.inventory);
        p.openInventory(holder.inventory);
    }

    private void fillTitles(Player p, Inventory inventory) {
        String worn = plugin.data().getString("title." + p.getUniqueId(), "");
        List<Title> list = listed(p);
        for (int i = 0; i < list.size(); i++) {
            Title t = list.get(i);
            boolean ok = earned(p, t);
            int state = !ok ? 0 : t.id().equals(worn) ? 2 : 1;
            ItemStack icon = plugin.statusIcon(t.icon(), t.text(), "§7" + t.how(), now(p, t), state == 2 ? "§a사용 중" : ok ? "§e클릭하여 사용" : "§c아직 얻지 못했습니다");
            var meta = icon.getItemMeta();
            meta.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, "title"), org.bukkit.persistence.PersistentDataType.STRING, group(t) + ":" + state + (badge(t) < 0 ? "" : ":" + badge(t)));
            icon.setItemMeta(meta);
            inventory.setItem(i, icon);
        }
        inventory.setItem(TITLE_OFF, plugin.statusIcon(Material.BARRIER, "§f칭호 떼기"));
    }

    /** The five great titles are pictures: characters U+E7A0.. of the PipiTravel mod (TitleBadge there); -1 = plain coloured text. */
    private static int badge(Title t) { return List.of("rich", "power", "first_warden", "first_sorrow", "first_ahamkara").indexOf(t.id()); }

    /** Section of the window: 0 서버 최초 · 1 서버 1위 · 2 레이드 · 3 섬 생활. */
    private static int group(Title t) {
        if (t.id().startsWith("first_")) return 0;
        return switch (t.id()) { case "rich", "power" -> 1; case "warden", "sorrow", "ahamkara" -> 2; default -> 3; };
    }

    private long petKinds(Player p) { return plugin.storageEntries(p).stream().map(PipiLife::entryPet).filter(java.util.Objects::nonNull).distinct().count(); }

    /** Second line of a title in the window: who holds it now. */
    private String now(Player p, Title t) {
        if (t.id().equals("tamer")) return "§7지금 §f" + petKinds(p) + " / 10종";
        if (t.id().equals("scholar")) return "§7지금 §f연구소 " + plugin.data().getInt("town." + p.getUniqueId() + ".research-stage", 1) + "티어";
        if (t.id().equals("rich") || t.id().equals("power")) {
            UUID id = holder(t.id());
            double v = plugin.data().getDouble("title-top." + t.id() + ".value");
            return "§730분마다 측정 · 지금 §f" + (id == null ? "없음" : nameOf(id) + " §e" + (t.id().equals("rich") ? TownSystems.fmt((int) v) + " 골드" : "전투력 " + Math.round(v)));
        }
        if (!t.id().startsWith("first_")) return "§8누구나 얻을 수 있는 칭호";
        List<String> ids = plugin.data().getStringList("title-first." + t.id().substring(6)), names = new ArrayList<>();
        for (String id : ids) try { names.add(nameOf(UUID.fromString(id))); } catch (IllegalArgumentException ignored) { }
        return names.isEmpty() ? "§e아직 아무도 얻지 못했습니다" : "§7최초 클리어: §f" + String.join(", ", names);
    }

    @EventHandler
    public void clickTitle(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Titles)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int slot = e.getRawSlot();
        if (slot == TITLE_OFF) plugin.store("title." + p.getUniqueId(), null);
        else if (slot >= 0 && slot < listed(p).size() && earned(p, listed(p).get(slot))) plugin.store("title." + p.getUniqueId(), listed(p).get(slot).id());
        else return;
        applyTitle(p);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, .5f, 1.4f);
        fillTitles(p, e.getView().getTopInventory());   // in place: reopening would throw the mouse back to the middle
    }

    @EventHandler public void dragTitle(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Titles) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent e) {
        String prefix = prefix(e.getPlayer().getUniqueId());
        if (!prefix.isEmpty()) e.setFormat(prefix + e.getFormat());
    }

    @EventHandler public void join(PlayerJoinEvent e) { Bukkit.getScheduler().runTaskLater(plugin, () -> { if (e.getPlayer().isOnline()) { applyTitle(e.getPlayer()); sendTitles(e.getPlayer()); } }, 60L); }
    @EventHandler public void quit(PlayerQuitEvent e) { savePower(e.getPlayer()); prefixes.remove(e.getPlayer().getUniqueId()); }
}
