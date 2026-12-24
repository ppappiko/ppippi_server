package dev.pipi.life;

import java.io.File;
import java.io.IOException;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * 악세서리 (목걸이·귀걸이·팔찌). 갑옷처럼 가방(E) 화면의 악세서리 칸 3개에 장착한다 (칸은 PipiTravel 이 그린다).
 * 장착한 악세서리는 서버(plugins/PipiLife/accessories.yml)에 보관된다. 바닐라에는 빈 슬롯이 없어서 클라이언트 칸 조작을
 * 아래 명령어로 받아 서버가 검증한 뒤 처리한다:
 *   /pipilife accessory equip <slot>       커서에 든 악세서리를 칸에 장착 (원래 끼던 것은 커서로)
 *   /pipilife accessory unequip <slot>     칸의 악세서리를 커서로 (커서가 비었을 때)
 *   /pipilife accessory quick <invSlot>    가방 칸의 악세서리를 Shift+클릭으로 장착 (원래 끼던 것은 그 가방 칸으로)
 *   /pipilife accessory quickoff <slot>    칸의 악세서리를 Shift+클릭으로 가방에
 *   /pipilife accessory give <slot> [모델] 테스트 악세서리 (관리자)
 * 손에 들고 우클릭해도 장착된다. 바뀔 때마다 본인에게 "PIPI_ACCI:<모델~아이템|…|…>", 모두에게 외형용
 * "PIPI_ACC:<uuid>:<모델>:<모델>:<모델>" 을 보낸다. 능력치는 CombatStats.stats() 가 equipped() 의 옵션 줄을 더한다 (아이템 레벨 평균 제외).
 */
final class Accessories implements Listener {
    enum Slot {
        NECKLACE("necklace", "목걸이", Material.GOLD_NUGGET),
        EARRING("earring", "귀걸이", Material.AMETHYST_SHARD),
        BRACELET("bracelet", "팔찌", Material.IRON_NUGGET);

        final String id, label;
        final Material icon;
        Slot(String id, String label, Material icon) { this.id = id; this.label = label; this.icon = icon; }

        static Slot of(String id) { for (Slot s : values()) if (s.id.equals(id)) return s; return null; }
    }

    private static Accessories instance;
    private final PipiLife plugin;
    private final CombatStats combat;
    private final File file;
    private final YamlConfiguration data;
    private final NamespacedKey typeKey, modelKey, tierKey, bossKey, sourceKey;

    Accessories(PipiLife plugin, CombatStats combat) {
        this.plugin = plugin;
        this.combat = combat;
        typeKey = new NamespacedKey(plugin, "accessory");
        modelKey = new NamespacedKey(plugin, "accessory_model");
        tierKey = new NamespacedKey(plugin, "accessory_tier");     // "1"~"3" (세트효과·계승)
        bossKey = new NamespacedKey(plugin, "accessory_boss");     // "1" = 보스 장신구
        sourceKey = new NamespacedKey(plugin, "accessory_source"); // 설명 마지막 줄 (출처)
        file = new File(plugin.getDataFolder(), "accessories.yml");
        data = YamlConfiguration.loadConfiguration(file);
        instance = this;
    }

    // ------------------------------------------------------------------ 조회 (CombatStats 등)

    /** 장착한 악세서리 (목걸이, 귀걸이, 팔찌 순서, 빈 칸은 null). */
    static ItemStack[] equipped(Player player) {
        Accessories a = instance;
        ItemStack[] out = new ItemStack[Slot.values().length];
        if (a == null) return out;
        for (Slot s : Slot.values()) out[s.ordinal()] = a.stored(player.getUniqueId(), s);
        return out;
    }

    static boolean isAccessory(ItemStack item) { return instance != null && instance.slotOf(item) != null; }

    private ItemStack stored(UUID id, Slot slot) {
        ItemStack item = data.getItemStack(id + "." + slot.id);
        return empty(item) ? null : item.clone();
    }

    private static boolean empty(ItemStack item) { return item == null || item.getType().isAir() || item.getAmount() <= 0; }

    Slot slotOf(ItemStack item) {
        if (empty(item) || !item.hasItemMeta()) return null;
        return Slot.of(item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING));
    }

    private String model(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return "-";
        String m = item.getItemMeta().getPersistentDataContainer().get(modelKey, PersistentDataType.STRING);
        return m == null || !m.matches("[a-z0-9_]+") ? "basic" : m;
    }

    /** 한 칸을 바꿔 저장하고 능력치·화면·외형을 갱신한다. 저장에 실패하면 false (호출한 쪽이 아이템을 되돌린다). */
    private boolean put(Player player, Slot slot, ItemStack item) {
        String path = player.getUniqueId() + "." + slot.id;
        Object before = data.get(path);
        data.set(path, empty(item) ? null : item);
        try { data.save(file); }
        catch (IOException ex) {
            data.set(path, before);
            plugin.getLogger().severe("악세서리 저장 실패: " + ex);
            player.sendMessage("§c악세서리를 저장하지 못했어요.");
            return false;
        }
        combat.refresh(player);
        sync(player);
        return true;
    }

    private static ItemStack one(ItemStack item) { ItemStack c = item.clone(); c.setAmount(1); return c; }

    // ------------------------------------------------------------------ 명령어 (클라이언트 칸 조작)

    boolean command(Player player, String[] args) {
        String sub = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        if (sub.equals("give")) return give(player, args);
        Slot slot = args.length >= 3 ? Slot.of(args[2]) : null;
        boolean inventoryOpen = player.getOpenInventory().getType() == InventoryType.CRAFTING;
        switch (sub) {
            case "equip" -> { if (slot != null && inventoryOpen) equipCursor(player, slot); }
            case "unequip" -> { if (slot != null && inventoryOpen) unequipCursor(player, slot); }
            case "quickoff" -> { if (slot != null) unequipToBag(player, slot); }
            case "quick" -> {
                if (args.length >= 3 && inventoryOpen) {
                    try { equipFromBag(player, Integer.parseInt(args[2])); } catch (NumberFormatException ignored) {}
                }
            }
            case "sync" -> sync(player);
            default -> player.sendMessage("§7악세서리는 가방(E) 화면의 목걸이·귀걸이·팔찌 칸에 장착하거나, 손에 들고 우클릭하세요.");
        }
        return true;
    }

    private void equipCursor(Player player, Slot slot) {
        ItemStack cursor = player.getItemOnCursor();
        if (slotOf(cursor) != slot) { if (!empty(cursor)) player.sendMessage("§7이 칸에는 " + slot.label + "만 장착할 수 있어요."); sync(player); return; }
        ItemStack old = stored(player.getUniqueId(), slot);
        if (cursor.getAmount() > 1 && old != null) { player.sendMessage("§7먼저 장착한 " + slot.label + "을(를) 빼 주세요."); sync(player); return; }
        if (!put(player, slot, one(cursor))) return;
        if (cursor.getAmount() > 1) { cursor.setAmount(cursor.getAmount() - 1); player.setItemOnCursor(cursor); }
        else player.setItemOnCursor(old);
        sound(player);
    }

    private void unequipCursor(Player player, Slot slot) {
        ItemStack old = stored(player.getUniqueId(), slot);
        if (old == null || !empty(player.getItemOnCursor())) { sync(player); return; }
        if (!put(player, slot, null)) return;
        player.setItemOnCursor(old);
    }

    private void unequipToBag(Player player, Slot slot) {
        ItemStack old = stored(player.getUniqueId(), slot);
        if (old == null) return;
        if (player.getInventory().firstEmpty() < 0) { player.sendMessage("§7가방에 빈 칸이 없어요."); return; }
        if (!put(player, slot, null)) return;
        player.getInventory().addItem(old);
    }

    /** invSlot: 가방 칸 번호 (0~8 핫바, 9~35 가방). */
    private void equipFromBag(Player player, int invSlot) {
        if (invSlot < 0 || invSlot > 35) return;
        ItemStack item = player.getInventory().getItem(invSlot);
        Slot slot = slotOf(item);
        if (slot == null) return;
        equipFromStack(player, slot, item, rest -> player.getInventory().setItem(invSlot, rest));
    }

    /** item 에서 1개를 장착한다. 원래 끼던 것은 item 이 1개였으면 그 자리로, 아니면 가방으로 돌아간다. */
    private void equipFromStack(Player player, Slot slot, ItemStack item, java.util.function.Consumer<ItemStack> setRest) {
        ItemStack old = stored(player.getUniqueId(), slot);
        if (item.getAmount() > 1 && old != null && player.getInventory().firstEmpty() < 0) { player.sendMessage("§7가방에 빈 칸이 없어요."); return; }
        if (!put(player, slot, one(item))) return;
        if (item.getAmount() > 1) {
            item.setAmount(item.getAmount() - 1);
            setRest.accept(item);
            if (old != null) player.getInventory().addItem(old);
        } else setRest.accept(old);
        sound(player);
        player.sendActionBar("§a" + slot.label + "을(를) 장착했어요");
    }

    private void sound(Player player) { player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, .7f, 1.3f); }

    /** 손에 들고 우클릭 (블록을 볼 때는 Shift+우클릭): 갑옷처럼 바로 장착 (이미 끼고 있으면 서로 바꾼다). */
    @EventHandler(priority = EventPriority.HIGH)
    public void rightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        Slot slot = slotOf(hand);
        if (slot == null) return;
        // 바닐라 갑옷처럼: 허공 우클릭은 바로 장착, 상자 같은 블록을 보고 있으면 그냥 우클릭은 블록을 열고 Shift+우클릭은 장착
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && !player.isSneaking()
            && event.getClickedBlock() != null && event.getClickedBlock().getType().isInteractable()) return;
        event.setCancelled(true);
        equipFromStack(player, slot, hand, rest -> player.getInventory().setItemInMainHand(rest));
    }

    private boolean give(Player player, String[] args) {
        if (!player.isOp()) { player.sendMessage("§c관리자 전용 명령어입니다."); return true; }
        if (args.length >= 3 && args[2].matches("[123]")) { // /pipilife accessory give <1|2|3> [boss]: 레이드 보상과 같은 장신구
            int tier = Integer.parseInt(args[2]);
            boolean boss = args.length >= 4 && args[3].equalsIgnoreCase("boss");
            ItemStack item = boss ? boss(tier, "관리자 테스트", BOSS_NAMES[tier]) : normal(tier, "관리자 테스트");
            if (item == null) return true;
            for (ItemStack left : player.getInventory().addItem(item).values()) player.getWorld().dropItemNaturally(player.getLocation(), left);
            player.sendMessage("§a" + item.getItemMeta().getDisplayName() + " §7(" + summary(item) + "§7)");
            return true;
        }
        Slot slot = args.length >= 3 ? Slot.of(args[2]) : null;
        if (slot == null) { player.sendMessage("/pipilife accessory give <necklace|earring|bracelet> [모델]  ·  give <1|2|3> [boss]"); return true; }
        ItemStack item = testItem(slot, args.length >= 4 ? args[3].toLowerCase(Locale.ROOT) : "basic");
        for (ItemStack left : player.getInventory().addItem(item).values()) player.getWorld().dropItemNaturally(player.getLocation(), left);
        player.sendMessage("§a테스트 " + slot.label + "을(를) 받았어요. 우클릭하거나 가방(E)의 " + slot.label + " 칸에 넣어 장착하세요.");
        return true;
    }

    /** 테스트용 악세서리: 옵션 줄 2개 (티어 없음 = 세트효과 없음). */
    private ItemStack testItem(Slot slot, String model) {
        List<Enchants.Line> lines = switch (slot) {
            case NECKLACE -> List.of(new Enchants.Line(205, 1), new Enchants.Line(212, 0));   // 행운 +40, 치명타 +3%
            case EARRING -> List.of(new Enchants.Line(206, 1), new Enchants.Line(213, 0));    // 힘 +40, 체력 +20
            case BRACELET -> List.of(new Enchants.Line(207, 1), new Enchants.Line(214, 0));   // 민첩 +40, 체력 +3%
        };
        return create(slot, "§b[테스트] " + slot.label, model, 0, false, lines, "§8스탯은 기획 확정 전 임시 값입니다.");
    }

    // ------------------------------------------------------------------ 레이드 보상 장신구 (티어 1~3, 일반 / 보스)

    /** 보스 장신구 이름에 쓰는 보스 (티어별): 1 워든, 2 비탄의 군주, 3 아함카라. */
    static final String[] BOSS_NAMES = {"", "워든", "비탄의 군주", "아함카라"};
    /** 일반 장신구 모델 (티어별 아이콘·외형, PipiTravel 이 그린다). */
    private static final String[] MODELS = {"basic", "deep", "sorrow", "ahamkara"};
    /** 보스 장신구 모델 (티어별): 워든의 귀걸이, 비탄의 군주의 목걸이, 아함카라의 팔찌. */
    private static final String[] BOSS_MODELS = {"lord", "warden", "lord", "ahamkara_boss"};

    /** 장신구 옵션 풀 (클리어 보상·인챈트 공통): 방어구 옵션 201~214 + 올스탯 222·223 (= Enchants.ARMOR_IDS). */
    private static final int[] OPTS = {201, 202, 203, 204, 205, 206, 207, 208, 209, 210, 211, 212, 213, 214, 222, 223};

    /** 클리어 보상 줄 등급 확률 (%) [티어][레어, 에픽, 유니크, 레전더리]: 줄마다 따로 뽑는다. */
    private static final int[][] GRADE_ODDS = {
        {100, 0, 0, 0},
        {97, 3, 0, 0},     // 1티어
        {30, 67, 3, 0},    // 2티어
        {0, 30, 67, 3}};   // 3티어

    private static Enchants.Line set(int opt, double value) { return new Enchants.Line(opt, 0, value); }

    /**
     * 세트효과 [그룹][0 = 2개, 1 = 3개] (3개면 2개 효과도 같이 붙는다). 그룹 0 보스 장신구 (귀걸이·목걸이·팔찌), 1~3 같은 티어 일반 장신구.
     * 보스 장신구는 일반 티어 세트 개수에 들어가지 않는다.
     */
    private static final List<List<List<Enchants.Line>>> SETS = List.of(
        List.of(List.of(set(224, 6), set(225, 6), set(220, 6)), List.of(set(218, 12), set(217, 12), set(224, 9))),   // 보스
        List.of(List.of(set(215, 3)), List.of(set(218, 3))),                                                       // 1티어
        List.of(List.of(set(215, 6), set(212, 5)), List.of(set(218, 6), set(224, 3))),                             // 2티어
        List.of(List.of(set(215, 9), set(212, 8)), List.of(set(218, 9), set(217, 9), set(224, 6))));               // 3티어

    /** 일반 장신구: 부위 랜덤, 옵션 3줄 (줄마다 옵션·등급을 따로 뽑음, 같은 옵션 중복 가능). 시스템이 준비되지 않았으면 null. */
    static ItemStack normal(int tier, String source) {
        Accessories a = instance;
        if (a == null) return null;
        tier = Math.clamp(tier, 1, 3);
        var r = java.util.concurrent.ThreadLocalRandom.current();
        Slot slot = Slot.values()[r.nextInt(Slot.values().length)];
        return a.create(slot, source + " " + slot.label, MODELS[tier], tier, false, rollLines(tier, r), "§8" + source + " 클리어 보상");
    }

    /** 보스 장신구: 부위는 티어로 고정 (1 귀걸이, 2 목걸이, 3 팔찌), 옵션은 같은 티어 일반 장신구와 같은 확률로 3줄. */
    static ItemStack boss(int tier, String source, String bossName) {
        Accessories a = instance;
        if (a == null) return null;
        tier = Math.clamp(tier, 1, 3);
        Slot slot = tier == 1 ? Slot.EARRING : tier == 2 ? Slot.NECKLACE : Slot.BRACELET;
        return a.create(slot, "§6" + bossName + "의 " + slot.label, BOSS_MODELS[tier], tier, true,
            rollLines(tier, java.util.concurrent.ThreadLocalRandom.current()), "§8" + source + " 전리품 경매");
    }

    private static List<Enchants.Line> rollLines(int tier, java.util.Random r) {
        List<Enchants.Line> lines = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int roll = r.nextInt(100), grade = 0;
            for (int acc = 0; grade < 3; grade++) { acc += GRADE_ODDS[tier][grade]; if (roll < acc) break; }
            lines.add(new Enchants.Line(OPTS[r.nextInt(OPTS.length)], Math.min(grade, 3)));
        }
        return lines;
    }

    private static int maxGrade(List<Enchants.Line> lines) {
        int g = 0;
        for (Enchants.Line l : lines) g = Math.max(g, Math.clamp(l.grade(), 0, 3));
        return g;
    }

    private ItemStack create(Slot slot, String name, String model, int tier, boolean boss, List<Enchants.Line> lines, String source) {
        Material mod = ModItems.byIdOrNull(slot.id); // PipiFacilities necklace / earring / bracelet
        ItemStack item = new ItemStack(mod != null ? mod : slot.icon);
        var meta = item.getItemMeta();
        meta.setDisplayName(name);
        var pdc = meta.getPersistentDataContainer();
        pdc.set(typeKey, PersistentDataType.STRING, slot.id);
        pdc.set(modelKey, PersistentDataType.STRING, model);
        if (tier > 0) pdc.set(tierKey, PersistentDataType.STRING, String.valueOf(tier));
        if (boss) pdc.set(bossKey, PersistentDataType.STRING, "1");
        pdc.set(sourceKey, PersistentDataType.STRING, source);
        Enchants.write(meta, lines, maxGrade(lines));
        meta.setMaxStackSize(1);
        item.setItemMeta(meta);
        relore(item);
        return item;
    }

    /** 장신구 티어 (1~3), 티어가 없는 테스트 장신구는 0. 예전 장신구는 모델로 판단 (deep 1, sorrow·lord 2). */
    static int tierOf(ItemStack item) {
        Accessories a = instance;
        if (a == null || a.slotOf(item) == null) return 0;
        String t = item.getItemMeta().getPersistentDataContainer().get(a.tierKey, PersistentDataType.STRING);
        if (t != null && t.matches("[123]")) return Integer.parseInt(t);
        return switch (a.model(item)) { case "deep" -> 1; case "sorrow", "lord" -> 2; default -> 0; };
    }

    /** 보스 장신구 (경매품). 예전 비탄의 군주 장신구는 모델 lord. */
    static boolean isBoss(ItemStack item) {
        Accessories a = instance;
        if (a == null || a.slotOf(item) == null) return false;
        return item.getItemMeta().getPersistentDataContainer().has(a.bossKey, PersistentDataType.STRING) || a.model(item).equals("lord");
    }

    /** 세트 그룹: 0 보스, 1~3 일반 티어, -1 세트 없음. */
    private static int group(ItemStack item) {
        if (isBoss(item)) return 0;
        int t = tierOf(item);
        return t > 0 ? t : -1;
    }

    /** 장착한 장신구로 켜진 세트효과 줄 (값 고정). CombatStats 가 옵션 줄처럼 더한다. */
    static List<Enchants.Line> setLines(ItemStack[] worn) {
        int[] count = new int[4];
        for (ItemStack item : worn) { int g = item == null ? -1 : group(item); if (g >= 0) count[g]++; }
        List<Enchants.Line> out = new ArrayList<>();
        for (int g = 0; g < 4; g++) {
            if (count[g] >= 2) out.addAll(SETS.get(g).get(0));
            if (count[g] >= 3) out.addAll(SETS.get(g).get(1));
        }
        return out;
    }

    private static String describe(Enchants.Line l) {
        Enchants.Opt o = Enchants.byId(l.opt());
        return o == null ? "?" : o.label() + " +" + Enchants.fmt(Enchants.value(o, l)) + (o.pct() ? "%" : "");
    }

    private static String describe(List<Enchants.Line> lines) {
        StringBuilder b = new StringBuilder();
        for (Enchants.Line l : lines) b.append(b.length() > 0 ? ", " : "").append(describe(l));
        return b.toString();
    }

    /** 옵션 줄 요약 (보상 메시지용): "§9[레어] 힘 +20§7, ...". */
    static String summary(ItemStack item) {
        StringBuilder b = new StringBuilder();
        for (Enchants.Line l : Enchants.read(item)) b.append(b.length() > 0 ? "§7, " : "").append(Enchants.loreLine(l));
        return b.toString();
    }

    /** 계승 종류: 일반 장신구끼리 같은 부위만 ("acc_<부위>"), 보스·테스트 장신구는 null (계승 불가). */
    static String inheritKind(ItemStack item) {
        Accessories a = instance;
        if (a == null || isBoss(item) || tierOf(item) == 0) return null;
        Slot slot = a.slotOf(item);
        return slot == null ? null : "acc_" + slot.id;
    }

    /**
     * 이름 색·설명을 지금 옵션 줄에 맞게 다시 쓴다 (생성·인챈트·계승 후). 일반 장신구 이름 색은 가장 높은 줄 등급,
     * 아이템 등급(smith_grade)도 가장 높은 줄 등급으로 맞춘다.
     */
    static void relore(ItemStack item) {
        Accessories a = instance;
        Slot slot = a == null ? null : a.slotOf(item);
        if (slot == null) return;
        int tier = tierOf(item);
        boolean boss = isBoss(item);
        var meta = item.getItemMeta();
        var lines = Enchants.read(item);
        int grade = maxGrade(lines);
        Enchants.write(meta, lines, grade);
        String source = meta.getPersistentDataContainer().get(a.sourceKey, PersistentDataType.STRING);
        if (source == null && meta.hasLore()) // 예전 장신구: 출처 줄을 그대로 옮긴다
            for (String l : meta.getLore()) if (l.contains("클리어 보상") || l.contains("전리품 경매")) source = l;
        if (!boss && tier > 0 && meta.hasDisplayName())
            meta.setDisplayName(Enchants.COLORS[grade] + meta.getDisplayName().replaceFirst("^(§.)+", ""));
        List<String> lore = new ArrayList<>();
        lore.add("§7" + slot.label + " §8· " + (tier > 0 ? tier + "티어 " + (boss ? "보스 장신구" : "장신구") : "악세서리"));
        for (Enchants.Line l : lines) lore.add(Enchants.loreLine(l));
        int g = boss ? 0 : tier > 0 ? tier : -1;
        if (g >= 0) {
            lore.add(boss ? "§e세트효과 §7(보스 장신구 귀걸이·목걸이·팔찌)" : "§e세트효과 §7(" + tier + "티어 일반 장신구)");
            lore.add("§7 2개: " + describe(SETS.get(g).get(0)));
            lore.add("§7 3개: " + describe(SETS.get(g).get(1)));
        }
        lore.add("§8우클릭하거나 가방(E)의 " + slot.label + " 칸에 넣어 장착");
        if (tier > 0) lore.add(boss ? "§8인챈트 가능 · 계승 불가" : "§8인챈트 · 계승 가능 (같은 부위 일반 장신구끼리)");
        if (source != null) lore.add(source);
        meta.setLore(lore);
        item.setItemMeta(meta);
    }

    // ------------------------------------------------------------------ 동기화

    /** 본인: 칸에 그릴 아이템, 모두: 몸에 그릴 모델. */
    private void sync(Player player) {
        StringBuilder items = new StringBuilder("PIPI_ACCI:");
        ItemStack[] worn = equipped(player);
        for (int i = 0; i < worn.length; i++) {
            if (i > 0) items.append('|');
            String wire = worn[i] == null ? null : ItemWire.encode(worn[i], player);
            // "<모델>~<아이템>": 아이템 전송에서 PDC가 빠질 수 있어 클라이언트가 아이콘을 고르도록 모델을 따로 붙인다
            items.append(wire == null ? "-" : model(worn[i]) + "~" + wire);
        }
        Armory.sendLine(player, items.toString());
        show(player);
    }

    /** 모두에게 외형: 치장 꾸미기 창에서 숨기면 아무것도 끼지 않은 것처럼 보낸다. */
    void show(Player player) {
        String line = visualLine(player);
        for (Player other : Bukkit.getOnlinePlayers()) other.sendMessage(line);
    }

    private String visualLine(Player player) {
        StringBuilder b = new StringBuilder("PIPI_ACC:").append(player.getUniqueId());
        boolean hidden = plugin.cosmetics() != null && plugin.cosmetics().hidesAccessories(player.getUniqueId());
        for (ItemStack item : equipped(player)) b.append(':').append(hidden || item == null ? "-" : model(item));
        return b.toString();
    }

    @EventHandler public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            for (Player other : Bukkit.getOnlinePlayers()) if (other != player) player.sendMessage(visualLine(other));
            sync(player);
        }, 40L);
    }
}
