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

/** 쓰레기통(/쓰레기통) · 재력 순위(/순위, 광장 순위판) · 칭호(/칭호). */
final class Extras implements Listener {
    private static final String BOARD_TAG = "pipi_rank_board";
    private final PipiLife plugin;
    private final TownSystems town;
    /** Last thrown-away items, kept in memory until the next use or logout (/쓰레기통 복구). */
    private final Map<UUID, ItemStack[]> lastTrash = new HashMap<>();
    /** Chat runs async: prefixes are read from this copy. */
    private final Map<UUID, String> prefixes = new ConcurrentHashMap<>();
    private UUID richest;

    Extras(PipiLife plugin, TownSystems town) {
        this.plugin = plugin;
        this.town = town;
        command("쓰레기통", "버릴 아이템을 넣고 닫으면 삭제합니다", "trash");
        command("칭호", "칭호를 고릅니다", "title");
        command("순위", "재력 순위를 봅니다", "rank");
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
            case "trash" -> openTrash(p, sub.equals("복구") || sub.equals("restore"));
            case "title" -> openTitles(p);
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

    // ------------------------------------------------------------------ 쓰레기통
    private static final class Trash implements InventoryHolder {
        Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    private void openTrash(Player p, boolean restore) {
        Trash holder = new Trash();
        holder.inventory = Bukkit.createInventory(holder, 36, "쓰레기통 · 닫으면 삭제됩니다");
        ItemStack[] last = restore ? lastTrash.remove(p.getUniqueId()) : null;
        if (restore && last == null) { p.sendMessage("§7되돌릴 아이템이 없습니다."); return; }
        if (last != null) {
            for (ItemStack rest : last) if (rest != null)
                for (ItemStack over : p.getInventory().addItem(rest).values()) p.getWorld().dropItemNaturally(p.getLocation(), over).setOwner(p.getUniqueId());
            p.sendMessage("§a마지막에 버린 아이템을 돌려받았습니다.");
            return;
        }
        p.openInventory(holder.inventory);
    }

    @EventHandler
    public void closeTrash(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Trash) || !(e.getPlayer() instanceof Player p)) return;
        ItemStack[] thrown = Arrays.stream(e.getInventory().getContents()).filter(i -> i != null && !i.getType().isAir()).map(ItemStack::clone).toArray(ItemStack[]::new);
        e.getInventory().clear();
        if (thrown.length == 0) return;
        lastTrash.put(p.getUniqueId(), thrown);
        p.sendMessage("§7아이템 " + Arrays.stream(thrown).mapToInt(ItemStack::getAmount).sum() + "개를 버렸습니다. 실수였다면 나가기 전에 §f/쓰레기통 복구");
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

    /** Every 30 s: the richest player, everyone's title prefix, and the plaza board (a non-persistent text display, rebuilt when its chunk is loaded). */
    private void refresh() {
        List<Rich> list = ranking();
        richest = list.isEmpty() ? null : list.get(0).id();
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

    // ------------------------------------------------------------------ 칭호
    private record Title(String id, String text, Material icon, String how) {}
    private static final List<Title> TITLES = List.of(
        new Title("rookie", "§a새내기", Material.OAK_SAPLING, "처음부터 쓸 수 있습니다"),
        new Title("rich", "§6섬의 부호", Material.GOLD_BLOCK, "재력 순위 1위인 동안"),
        new Title("tamer", "§b펫 수집가", Material.LEAD, "펫 10종 모으기"),
        new Title("shiny", "§e빛을 쫓는 자", Material.GLOWSTONE_DUST, "빛나는 개체를 가지고 있기"),
        new Title("scholar", "§d연구왕", Material.ENCHANTED_BOOK, "연구소 4티어 개방"),
        new Title("warden", "§3파수꾼 사냥꾼", Material.SCULK_CATALYST, "깊은 어둠의 파수꾼 처치"),
        new Title("sorrow", "§5비탄을 넘은 자", Material.AMETHYST_SHARD, "통곡의 왕좌 3관문 돌파"));

    private boolean earned(Player p, Title t) {
        return switch (t.id()) {
            case "rookie" -> true;
            case "rich" -> p.getUniqueId().equals(richest);
            case "tamer" -> plugin.storageEntries(p).stream().map(PipiLife::entryPet).filter(java.util.Objects::nonNull).distinct().count() >= 10;
            case "shiny" -> plugin.storageEntries(p).stream().anyMatch(e -> plugin.shinyEntry(p, e));
            case "scholar" -> plugin.data().getInt("town." + p.getUniqueId() + ".research-stage", 1) >= 4;
            case "warden" -> plugin.bossCleared(p.getUniqueId(), "warden");
            case "sorrow" -> plugin.data().contains("sorrow." + p.getUniqueId() + ".g3");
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
        String next = t != null && earned(p, t) ? "§7[" + t.text() + "§7] §r" : "";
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

    private void openTitles(Player p) {
        Titles holder = new Titles();
        holder.inventory = Bukkit.createInventory(holder, 18, "칭호");
        String worn = plugin.data().getString("title." + p.getUniqueId(), "");
        for (int i = 0; i < TITLES.size(); i++) {
            Title t = TITLES.get(i);
            boolean ok = earned(p, t);
            holder.inventory.setItem(i, plugin.statusIcon(ok ? t.icon() : Material.GRAY_DYE, ok ? t.text() : "§8" + org.bukkit.ChatColor.stripColor(t.text()),
                "§7" + t.how(), t.id().equals(worn) ? "§a사용 중" : ok ? "§e클릭하여 사용" : "§c아직 얻지 못했습니다"));
        }
        holder.inventory.setItem(17, plugin.statusIcon(Material.BARRIER, "§f칭호 떼기"));
        p.openInventory(holder.inventory);
    }

    @EventHandler
    public void clickTitle(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Titles)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int slot = e.getRawSlot();
        if (slot == 17) plugin.store("title." + p.getUniqueId(), null);
        else if (slot >= 0 && slot < TITLES.size() && earned(p, TITLES.get(slot))) plugin.store("title." + p.getUniqueId(), TITLES.get(slot).id());
        else return;
        applyTitle(p);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, .5f, 1.4f);
        Bukkit.getScheduler().runTask(plugin, () -> openTitles(p));
    }

    @EventHandler public void dragTitle(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Titles) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent e) {
        String prefix = prefix(e.getPlayer().getUniqueId());
        if (!prefix.isEmpty()) e.setFormat(prefix + e.getFormat());
    }

    @EventHandler public void join(PlayerJoinEvent e) { Bukkit.getScheduler().runTaskLater(plugin, () -> { if (e.getPlayer().isOnline()) { applyTitle(e.getPlayer()); sendTitles(e.getPlayer()); } }, 60L); }
    @EventHandler public void quit(PlayerQuitEvent e) { prefixes.remove(e.getPlayer().getUniqueId()); lastTrash.remove(e.getPlayer().getUniqueId()); }
}
