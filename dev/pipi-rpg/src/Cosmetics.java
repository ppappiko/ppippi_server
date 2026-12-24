package dev.pipi.life;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

/**
 * 치장: two windows, 꾸미기 (/치장, F1 바의 치장 버튼) wears what one owns and 치장 상점 (/치장 상점) sells it; each has a button to the other. Clothes in four slots (모자 · 옷 · 신발 · 등) and skins for the pets one can ride. Looks only: no stats, abilities or items.
 * Bought with 골드 (config cosmetics.price.*, cosmetics.set-discount). Data "cosmetics.<uuid>": owned = ["<set>.<kind>"], worn.<kind> = set, mount.<pet> = true.
 * The model of a set is cos_<set> / skin_<set> in PipiFacilities; its Cosmetics layer draws what "PIPI_COS:<uuid>:<hat>:<clothes>:<shoes>:<back>" says,
 * and its WardrobeScreen draws the chest opened here: slot set*5+kind, PublicBukkitValues["pipilife:cos"] = "state:price[:has the pet]" (state 0 not owned, 1 owned, 2 worn),
 * slots 40~47 the whole set ("missing pieces:price"), 48 = "gold", 49 = take everything off, 50 = the other window, 51 = 장신구 보이기/숨기기 ("1" shown, "0" hidden; hideacc = true).
 */
final class Cosmetics implements Listener {
    static final String TITLE = "삐삐서버 · 치장", SHOP_TITLE = "삐삐서버 · 치장 상점";
    private static final String[] KINDS = {"hat", "clothes", "shoes", "back", "mount"}, KIND_NAMES = {"모자", "옷", "신발", "등 장식", "펫 스킨"};
    private static final int[] PRICES = {1000000, 1000000, 1000000, 1000000, 1000000};
    private static final Material[] ICONS = {Material.LEATHER_HELMET, Material.LEATHER_CHESTPLATE, Material.LEATHER_BOOTS, Material.BUNDLE, Material.SADDLE};
    private static final int MOUNT = 4, SET = 40, GOLD = 48, OFF = 49, OTHER = 50, ACC = 51;
    /** id = the pet the skin is for, which is also the model name. */
    private record Outfit(String id, String name, String... pieces) {}
    private static final List<Outfit> SETS = List.of(
        new Outfit("redpanda", "솜사탕", "솜사탕 토끼 후드", "솜사탕 잠옷", "토끼 실내화", "솜사탕 가방", "솜사탕 토끼"),
        new Outfit("thundersheep", "수박", "수박 베레모", "수박 멜빵바지", "수박 장화", "수박 조각 가방", "수박 양"),
        new Outfit("ostrich", "홍학", "홍학 티아라", "홍학 발레복", "발레 슈즈", "홍학 날개", "발레리나 홍학"),
        new Outfit("penguin", "눈썰매", "방울 털모자", "눈썰매 파카", "털장화", "꼬마 썰매", "눈썰매 물범"),
        new Outfit("rhino", "기관사", "고글 기관사 모자", "기관사 조끼", "기관사 구두", "보일러 가방", "칙칙폭폭 코뿔소"),
        new Outfit("fairy", "벚꽃", "벚꽃 족두리", "벚꽃 한복", "꽃신", "꽃잎 날개", "한복 벚꽃 요정"),
        new Outfit("tortoise", "별지기", "별지기 모자", "별지기 로브", "별밤 구두", "별 망토", "별하늘 용"),
        new Outfit("deer", "눈꽃", "얼음 왕관", "눈꽃 왕실복", "눈꽃 부츠", "눈꽃 망토", "눈꽃 사슴"));

    private final PipiLife plugin;
    private final TownSystems town;

    Cosmetics(PipiLife plugin, TownSystems town) {
        this.plugin = plugin;
        this.town = town;
        for (int k = 0; k < KINDS.length; k++) plugin.getConfig().addDefault("cosmetics.price." + KINDS[k], PRICES[k]);
        plugin.getConfig().addDefault("cosmetics.set-discount", 20);
    }

    // ------------------------------------------------------------------ data
    private static String path(UUID id) { return "cosmetics." + id; }
    private int price(int kind) { return Math.max(0, plugin.getConfig().getInt("cosmetics.price." + KINDS[kind], PRICES[kind])); }
    private Set<String> owned(UUID id) { return new LinkedHashSet<>(plugin.data().getStringList(path(id) + ".owned")); }
    private static String key(int set, int kind) { return SETS.get(set).id() + "." + KINDS[kind]; }
    private boolean worn(UUID id, int set, int kind) {
        return kind == MOUNT ? plugin.data().getBoolean(path(id) + ".mount." + SETS.get(set).id()) : SETS.get(set).id().equals(plugin.data().getString(path(id) + ".worn." + KINDS[kind]));
    }
    private void put(UUID id, int set, int kind, boolean on) {
        if (kind == MOUNT) plugin.data().set(path(id) + ".mount." + SETS.get(set).id(), on ? true : null);
        else if (on || worn(id, set, kind)) plugin.data().set(path(id) + ".worn." + KINDS[kind], on ? SETS.get(set).id() : null);
    }
    /** The skin this player's pet of that kind wears ("skin_<pet>"), empty for its own look. */
    String mountLook(String owner, String pet) { return plugin.data().getBoolean("cosmetics." + owner + ".mount." + pet) ? "skin_" + pet : ""; }

    private int missing(Set<String> owned, int set) { int n = 0; for (int k = 0; k < KINDS.length; k++) if (!owned.contains(key(set, k))) n++; return n; }
    /** The pieces still missing, at the set discount. */
    private int setPrice(Set<String> owned, int set) {
        long sum = 0;
        for (int k = 0; k < KINDS.length; k++) if (!owned.contains(key(set, k))) sum += price(k);
        return (int) Math.min(Integer.MAX_VALUE, Math.round(sum * (100 - Math.clamp(plugin.getConfig().getInt("cosmetics.set-discount", 20), 0, 100)) / 100.0));
    }

    // ------------------------------------------------------------------ window
    private static final class Holder implements InventoryHolder {
        final boolean shop;
        Inventory inventory;
        Holder(boolean shop) { this.shop = shop; }
        @Override public Inventory getInventory() { return inventory; }
    }

    /** Worn accessories are not drawn on this player (their stats stay). */
    boolean hidesAccessories(UUID id) { return plugin.data().getBoolean(path(id) + ".hideacc"); }

    void open(Player player, boolean shop) {
        Holder holder = new Holder(shop);
        holder.inventory = Bukkit.createInventory(holder, 54, shop ? SHOP_TITLE : TITLE);
        fill(player, holder.inventory);
        player.openInventory(holder.inventory);
    }

    private void put(Inventory inventory, int slot, String tag, ItemStack icon) {
        var meta = icon.getItemMeta();
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "cos"), PersistentDataType.STRING, tag);
        icon.setItemMeta(meta);
        inventory.setItem(slot, icon);
    }

    private void fill(Player player, Inventory inventory) {
        UUID id = player.getUniqueId();
        boolean shop = ((Holder) inventory.getHolder()).shop;
        Set<String> owned = owned(id);
        for (int s = 0; s < SETS.size(); s++) {
            Outfit set = SETS.get(s);
            for (int k = 0; k < KINDS.length; k++) {
                int state = !owned.contains(key(s, k)) ? 0 : worn(id, s, k) ? 2 : 1;
                boolean has = k != MOUNT || plugin.data().isConfigurationSection("players." + id + "." + set.id());
                put(inventory, s * 5 + k, state + ":" + price(k) + ":" + (has ? 1 : 0), plugin.statusIcon(ICONS[k], "§f" + set.pieces()[k],
                    k == MOUNT ? "§7" + pet(set.id()) + "의 스킨 (일할 때와 탈 때 모두)" : "§7" + KIND_NAMES[k],
                    state == 0 ? shop ? "§e클릭하여 구매: " + TownSystems.fmt(price(k)) + " 골드" : "§8치장 상점에서 살 수 있습니다" : shop ? "§a보유 중" : state == 2 ? "§a사용 중 · 클릭하여 벗기" : "§e클릭하여 입기"));
            }
            int missing = missing(owned, s);
            put(inventory, SET + s, missing + ":" + setPrice(owned, s), plugin.statusIcon(Material.CHEST, "§6" + set.name() + " 세트",
                !shop ? "§e클릭하여 가진 것 모두 입기" : missing == 0 ? "§a모두 보유" : "§e클릭하여 남은 " + missing + "개 구매: " + TownSystems.fmt(setPrice(owned, s)) + " 골드"));
        }
        put(inventory, GOLD, Integer.toString(town.gold(player).getScore()), plugin.statusIcon(Material.GOLD_INGOT, "§e" + TownSystems.fmt(town.gold(player).getScore()) + " 골드"));
        put(inventory, OTHER, "go", plugin.statusIcon(shop ? Material.ARMOR_STAND : Material.EMERALD, shop ? "§f꾸미기 창으로" : "§f치장 상점으로"));
        if (shop) return;
        put(inventory, OFF, "off", plugin.statusIcon(Material.BARRIER, "§f모두 벗기"));
        boolean hidden = hidesAccessories(id);
        put(inventory, ACC, hidden ? "0" : "1", plugin.statusIcon(Material.GOLD_NUGGET, "§f장신구 " + (hidden ? "보이기" : "숨기기"), "§7목걸이 · 귀걸이 · 팔찌의 모습만 바뀌고 능력치는 그대로입니다."));
    }

    private static String pet(String id) { PipiLife.Pet pet = PipiLife.Pet.valueOf(id.toUpperCase(Locale.ROOT)); return pet.label; }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) return;
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (!(event.getWhoClicked() instanceof Player player) || event.getClick() != ClickType.LEFT || slot < 0 || slot >= SET + SETS.size() && slot != OTHER && (holder.shop || slot != OFF && slot != ACC)) return;
        if (slot == OTHER) { Bukkit.getScheduler().runTask(plugin, () -> { if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == holder) open(player, !holder.shop); }); return; }
        UUID id = player.getUniqueId();
        // everything below changes the data in memory and is saved once; a failed save puts the old state back and takes no gold
        Map<String, Object> before = new HashMap<>();
        var section = plugin.data().getConfigurationSection(path(id));
        if (section != null) for (String k : section.getKeys(true)) if (!section.isConfigurationSection(k)) before.put(k, section.get(k));
        Set<String> owned = owned(id);
        int cost = 0;
        String bought = null;
        if (slot == OFF) {
            for (int s = 0; s < SETS.size(); s++) for (int k = 0; k < KINDS.length; k++) put(id, s, k, false);
        } else if (slot == ACC) {
            plugin.data().set(path(id) + ".hideacc", hidesAccessories(id) ? null : true);
        } else if (holder.shop) {   // 상점: only buys
            int set = slot < SET ? slot / 5 : slot - SET, kind = slot < SET ? slot % 5 : -1;
            if (kind >= 0 ? owned.contains(key(set, kind)) : missing(owned, set) == 0) return;
            cost = kind >= 0 ? price(kind) : setPrice(owned, set);
            bought = kind >= 0 ? SETS.get(set).pieces()[kind] : SETS.get(set).name() + " 세트";
            for (int k = 0; k < KINDS.length; k++) if (kind < 0 || k == kind) owned.add(key(set, k));
        } else if (slot < SET) {   // 꾸미기: only what one owns
            int set = slot / 5, kind = slot % 5;
            if (!owned.contains(key(set, kind))) return;
            put(id, set, kind, !worn(id, set, kind));
        } else {
            int set = slot - SET;
            if (missing(owned, set) == KINDS.length) return;
            for (int k = 0; k < KINDS.length; k++) if (owned.contains(key(set, k))) put(id, set, k, true);
        }
        var balance = town.gold(player);
        boolean poor = cost > 0 && balance.getScore() < cost;
        if (bought != null) plugin.data().set(path(id) + ".owned", new ArrayList<>(owned));
        if (poor || !plugin.persist()) {
            plugin.data().set(path(id), null);
            before.forEach((k, v) -> plugin.data().set(path(id) + "." + k, v));
            player.sendMessage(poor ? "§c골드가 " + TownSystems.fmt((long) cost - balance.getScore()) + " 부족합니다." : "§c저장하지 못했습니다. 다시 시도하세요.");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, .6f, 1f);
            fill(player, event.getView().getTopInventory());
            return;
        }
        if (cost > 0) balance.setScore(balance.getScore() - cost);
        if (bought != null) {
            player.sendMessage("§d[치장] §f" + bought + "§7을(를) §e" + TownSystems.fmt(cost) + " 골드§7에 샀습니다. 꾸미기 창에서 입을 수 있어요.");
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, .5f, 1.7f);
        } else player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, .8f, 1.2f);
        if (slot == ACC) plugin.accessories().show(player);
        String line = line(player);
        for (Player other : Bukkit.getOnlinePlayers()) other.sendMessage(line);
        plugin.refreshMountLook(player);
        fill(player, event.getView().getTopInventory());
    }

    @EventHandler public void drag(InventoryDragEvent event) { if (event.getView().getTopInventory().getHolder() instanceof Holder) event.setCancelled(true); }

    // ------------------------------------------------------------------ what everybody sees
    private String line(Player player) {
        StringBuilder text = new StringBuilder("PIPI_COS:").append(player.getUniqueId());
        for (int k = 0; k < MOUNT; k++) text.append(':').append(plugin.data().getString(path(player.getUniqueId()) + ".worn." + KINDS[k], "-"));
        return text.toString();
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            String mine = line(player);
            for (Player other : Bukkit.getOnlinePlayers()) { other.sendMessage(mine); if (other != player) player.sendMessage(line(other)); }
        }, 40L);
    }
}
