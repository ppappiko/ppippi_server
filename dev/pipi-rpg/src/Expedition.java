package dev.pipi.life;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * 수색캠프: 창고에서 쉬는 펫을 최대 5마리까지 원정 보내고, 시간이 지나면 팀 전투력에 따라 부산물을 받는다.
 * 화면(PipiTravel SearchCampScreen) 프로토콜, 54칸:
 *   0-4 원정지 (이름, lore: 권장 전투력, 분, 설명) · 5 상태 (이름 대기/원정 중/완료, lore: 원정지, 남은 ms, 전체 ms, 팀 전투력)
 *   6 페이지 (lore: 현재, 전체) · 9-33 원정지마다 보상 5칸 (수량 = 권장 전투력일 때, lore[0] = 확률 %)
 *   34-53 펫 (대기: 전투력 높은 순, 원정 중: 팀; lore: 창고 번호, 전투력, 적성)
 * 명령: /pipilife camp page <n> | start <원정지> <창고번호,창고번호...> | claim | recall
 * 저장: expeditions.<uuid>.<x_y_z> = area, start, end, power, team
 */
final class Expedition implements Listener {
    static final String TITLE = "삐삐서버 · 수색캠프";
    static final int TEAM = 5, PETS_AT = 34, PAGE = 20, REWARDS_AT = 9;

    /** One possible find: count at exactly the recommended power, chance in percent. */
    private record Loot(String item, int count, int chance) {}
    private record Area(String name, Material icon, int power, int minutes, String desc, List<Loot> loot) {}

    // 임시 값: 시간·권장 전투력·보상
    private static final List<Area> AREAS = List.of(
        new Area("햇살 초원", Material.GRASS_BLOCK, 1200, 20, "바람이 부는 들판에서 실과 가죽을 모아 옵니다.", List.of(
            new Loot("STRING", 8, 100), new Loot("LEATHER", 6, 100), new Loot("FEATHER", 8, 100), new Loot("straw", 12, 100), new Loot("EMERALD", 1, 20))),
        new Area("메아리 동굴", Material.STONE, 2200, 40, "깊은 동굴에서 철과 석탄을 캐 옵니다.", List.of(
            new Loot("IRON_INGOT", 16, 100), new Loot("COAL", 24, 100), new Loot("REDSTONE", 12, 100), new Loot("BONE", 8, 100), new Loot("iron_core", 1, 25))),
        new Area("모래 유적", Material.CHISELED_SANDSTONE, 3000, 60, "묻힌 유적을 파헤쳐 보석을 찾아 옵니다.", List.of(
            new Loot("GOLD_INGOT", 14, 100), new Loot("GUNPOWDER", 10, 100), new Loot("DIAMOND", 5, 100), new Loot("EMERALD", 5, 100), new Loot("diamond_core", 1, 20))),
        new Area("홍서나무 숲", Material.MANGROVE_LOG, 4000, 120, "붉은 숲 깊은 곳의 호박석을 노립니다.", List.of(
            new Loot("amber", 12, 100), new Loot("redwood_log", 24, 100), new Loot("cabbage", 16, 100), new Loot("DIAMOND", 8, 100), new Loot("diamond_core", 1, 35))),
        new Area("붉은 협곡", Material.RED_SANDSTONE, 5000, 180, "가장 험한 협곡. 홍옥석이 잠들어 있습니다.", List.of(
            new Loot("red_jade", 10, 100), new Loot("chili", 16, 100), new Loot("amber", 16, 100), new Loot("DIAMOND", 12, 100), new Loot("diamond_core", 2, 50))));

    private final PipiLife plugin;
    private final TownSystems town;

    Expedition(PipiLife plugin, TownSystems town) {
        this.plugin = plugin;
        this.town = town;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 100L, 100L);
    }

    private static final class Menu implements InventoryHolder {
        final Block camp;
        int page;
        Inventory inventory;
        Menu(Block camp) { this.camp = camp; }
        @Override public Inventory getInventory() { return inventory; }
    }

    /** 펫 전투력: Lv.1 600 · Lv.2 800 · Lv.3 1000. 수색캠프 화면에서만 보인다. */
    static int power(PipiLife.Pet pet) { return pet == null ? 0 : 400 + 200 * Math.clamp(pet.level, 1, 3); }

    /** 성과 배율: 권장 전투력 대비. 절반 이하 0.5배, 두 배 이상 2배. */
    static double rate(int power, int recommended) { return Math.clamp(power / (double) recommended, .5, 2.0); }

    private String root(OfflinePlayer p) { return "expeditions." + p.getUniqueId(); }
    private String key(OfflinePlayer p, Block camp) { return root(p) + "." + plugin.coordinates(camp); }

    boolean busy(OfflinePlayer p, Block camp) { return plugin.data().contains(key(p, camp) + ".end"); }

    /** True while the pet is on (or waiting to be welcomed back from) an expedition. */
    boolean away(OfflinePlayer p, String entry) {
        var section = plugin.data().getConfigurationSection(root(p));
        if (section == null || entry == null) return false;
        for (String camp : section.getKeys(false)) if (section.getStringList(camp + ".team").contains(entry)) return true;
        return false;
    }

    private static Material icon(String id) {
        Material mod = ModItems.byIdOrNull(id);
        if (mod != null) return mod;
        Material vanilla = Material.matchMaterial(id);
        return vanilla != null ? vanilla : Material.PAPER;
    }

    private ItemStack lootItem(String id, int amount) {
        ItemStack item = switch (id) {
            case "straw" -> town.foodItem("straw");
            case "iron_core" -> town.taggedItem("iron_core", "철 코어");
            case "diamond_core" -> town.taggedItem("diamond_core", "다이아몬드 코어");
            default -> new ItemStack(icon(id));
        };
        item.setAmount(Math.max(1, amount));
        return item;
    }

    void open(Player p, Block camp, int page) {
        Menu menu = new Menu(camp);
        Inventory inv = Bukkit.createInventory(menu, 54, TITLE);
        menu.inventory = inv;
        for (int a = 0; a < AREAS.size(); a++) {
            Area area = AREAS.get(a);
            inv.setItem(a, plugin.statusIcon(area.icon(), area.name(), Integer.toString(area.power()), Integer.toString(area.minutes()), area.desc()));
            for (int i = 0; i < area.loot().size(); i++) {
                Loot loot = area.loot().get(i);
                ItemStack item = lootItem(loot.item(), loot.count());
                var meta = item.getItemMeta();
                meta.setLore(List.of(Integer.toString(loot.chance())));
                item.setItemMeta(meta);
                inv.setItem(REWARDS_AT + a * 5 + i, item);
            }
        }
        List<String> entries = plugin.storageEntries(p);
        String key = key(p, camp);
        var data = plugin.data();
        int pages = 1;
        if (busy(p, camp)) {
            long now = System.currentTimeMillis(), start = data.getLong(key + ".start"), end = data.getLong(key + ".end");
            inv.setItem(5, plugin.statusIcon(Material.CLOCK, now >= end ? "완료" : "원정 중", Integer.toString(data.getInt(key + ".area")),
                Long.toString(Math.max(0, end - now)), Long.toString(Math.max(1, end - start)), Integer.toString(data.getInt(key + ".power"))));
            int at = PETS_AT;
            for (String entry : data.getStringList(key + ".team")) if (at < PETS_AT + TEAM) inv.setItem(at++, petIcon(p, entry, entries.indexOf(entry)));
        } else {
            inv.setItem(5, plugin.statusIcon(Material.CLOCK, "대기", "0", "0", "1", "0"));
            List<Integer> free = new ArrayList<>();
            for (int i = 0; i < entries.size(); i++)
                if (!entries.get(i).isEmpty() && plugin.petAssignment(p, entries.get(i)).equals("창고 대기")) free.add(i);
            free.sort(Comparator.comparingInt((Integer i) -> -power(PipiLife.entryPet(entries.get(i)))));
            pages = Math.max(1, (free.size() + PAGE - 1) / PAGE);
            page = Math.clamp(page, 0, pages - 1);
            menu.page = page;
            for (int i = 0; i < PAGE && page * PAGE + i < free.size(); i++) {
                int index = free.get(page * PAGE + i);
                inv.setItem(PETS_AT + i, petIcon(p, entries.get(index), index));
            }
        }
        inv.setItem(6, plugin.statusIcon(Material.BOOK, "페이지", Integer.toString(menu.page + 1), Integer.toString(pages)));
        p.openInventory(inv);
    }

    private ItemStack petIcon(Player p, String entry, int index) {
        PipiLife.Pet pet = PipiLife.entryPet(entry);
        if (pet == null) return null;
        return plugin.statusIcon(plugin.petIcon(pet), plugin.entryLabel(p, entry), Integer.toString(index), Integer.toString(power(pet)),
            PipiLife.aptitudeLabel(pet.aptitude) + " Lv." + pet.level);
    }

    boolean command(Player p, String[] args) {
        if (!(p.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu)) return true;
        if (plugin.facilityAt(menu.camp) != Facility.SEARCH_CAMP || !plugin.owns(p, plugin.plotAt(menu.camp.getLocation())) || !plugin.nearStation(p, menu.camp)) {
            p.closeInventory();
            return true;
        }
        try {
            switch (args.length > 1 ? args[1] : "") {
                case "page" -> { menu.page = Integer.parseInt(args[2]) - 1; open(p, menu.camp, menu.page); }
                case "start" -> { start(p, menu.camp, Integer.parseInt(args[2]), args[3]); open(p, menu.camp, 0); }
                case "claim" -> { claim(p, menu.camp); open(p, menu.camp, 0); }
                case "recall" -> {
                    if (busy(p, menu.camp) && plugin.data().getLong(key(p, menu.camp) + ".end") > System.currentTimeMillis() && plugin.store(key(p, menu.camp), null))
                        p.sendMessage("§e원정대를 불러들였습니다. 보상은 없습니다.");
                    open(p, menu.camp, 0);
                }
                default -> { }
            }
        } catch (NumberFormatException | IndexOutOfBoundsException ignored) { }
        return true;
    }

    private void start(Player p, Block camp, int areaIndex, String picked) {
        if (areaIndex < 0 || areaIndex >= AREAS.size()) return;
        if (busy(p, camp)) { p.sendMessage("§c이미 원정 중입니다."); return; }
        List<String> entries = plugin.storageEntries(p), team = new ArrayList<>();
        int power = 0;
        for (String number : picked.split(",")) {
            int index = Integer.parseInt(number);
            if (index < 0 || index >= entries.size()) return;
            String entry = entries.get(index);
            if (entry.isEmpty() || team.contains(entry)) continue;
            if (!plugin.petAssignment(p, entry).equals("창고 대기")) { p.sendMessage("§c작업 중인 펫은 원정을 보낼 수 없습니다."); return; }
            team.add(entry);
            power += power(PipiLife.entryPet(entry));
        }
        if (team.isEmpty() || team.size() > TEAM) { p.sendMessage("§c펫을 1~" + TEAM + "마리 고르세요."); return; }
        Area area = AREAS.get(areaIndex);
        long now = System.currentTimeMillis();
        String key = key(p, camp);
        var data = plugin.data();
        data.set(key + ".area", areaIndex);
        data.set(key + ".start", now);
        data.set(key + ".end", now + area.minutes() * 60_000L);
        data.set(key + ".power", power);
        data.set(key + ".team", team);
        if (!plugin.persist()) { data.set(key, null); p.sendMessage("§c저장하지 못해 원정을 시작하지 못했습니다."); return; }
        p.sendMessage("§a" + area.name() + "(으)로 펫 " + team.size() + "마리가 원정을 떠났습니다. §7팀 전투력 " + TownSystems.fmt(power) + " · " + area.minutes() + "분 뒤 돌아옵니다.");
        p.playSound(p.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_0, .5f, 1.2f);
    }

    private void claim(Player p, Block camp) {
        String key = key(p, camp);
        var data = plugin.data();
        if (!busy(p, camp) || data.getLong(key + ".end") > System.currentTimeMillis()) return;
        Area area = AREAS.get(Math.clamp(data.getInt(key + ".area"), 0, AREAS.size() - 1));
        double rate = rate(data.getInt(key + ".power"), area.power());
        if (!plugin.store(key, null)) { p.sendMessage("§c저장하지 못했습니다. 다시 시도하세요."); return; }
        var random = ThreadLocalRandom.current();
        StringBuilder got = new StringBuilder();
        for (Loot loot : area.loot()) {
            int count = 0;
            if (loot.chance() >= 100) count = Math.max(1, (int) Math.round(loot.count() * rate * random.nextDouble(.85, 1.15)));
            else if (random.nextDouble(100) < loot.chance() * rate) count = loot.count();
            if (count <= 0) continue;
            ItemStack item = lootItem(loot.item(), 1);
            String name = item.hasItemMeta() && item.getItemMeta().hasDisplayName() ? item.getItemMeta().getDisplayName() : null;
            for (int left = count; left > 0; ) {
                int size = Math.min(left, item.getMaxStackSize());
                for (ItemStack rest : p.getInventory().addItem(lootItem(loot.item(), size)).values())
                    p.getWorld().dropItemNaturally(p.getLocation(), rest).setOwner(p.getUniqueId());
                left -= size;
            }
            if (name != null) got.append(got.isEmpty() ? "" : "§7, ").append("§f").append(name).append(" ×").append(count);
        }
        String grade = rate >= 1.5 ? "§6대성공" : rate >= 1 ? "§a성공" : "§e아쉬운 성과";
        p.sendMessage("§a[원정] §f" + area.name() + " " + grade + " §7(보상 " + Math.round(rate * 100) + "%)" + (got.isEmpty() ? "" : " §7특별 발견: " + got));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, .6f, 1.3f);
    }

    /** Tells online owners once when a team is back. */
    private void tick() {
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            var section = plugin.data().getConfigurationSection(root(p));
            if (section == null) continue;
            for (String camp : section.getKeys(false)) {
                long end = section.getLong(camp + ".end");
                if (end <= 0 || end > now || section.getBoolean(camp + ".told")) continue;
                section.set(camp + ".told", true);
                p.sendMessage("§a[원정] §f펫들이 원정에서 돌아왔습니다! §7수색캠프에서 보상을 받으세요.");
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, .8f, 1.2f);
            }
        }
    }

    @EventHandler public void click(InventoryClickEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true); }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true); }
}
