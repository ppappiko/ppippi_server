package dev.pipi.life;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * 아함카라 (세 번째 레이드) 구간별 보상.
 * 1구간 = 1관문 + 2관문 (입속 심장을 부수면), 2구간 = 심장런 (심장을 제단에 놓으면).
 * 구간마다 회차당 1번 (raid.ahamkara.reset-hours, 기본 6시 · 18시, 서울 시간). 혼자 시험은 보상 없음.
 */
final class AhamkaraRewards {
    static final String P = "raid.ahamkara.", RAID_NAME = "아함카라", BOSS_NAME = "아함카라";
    private static final String NAME = "§d[아함카라] ";
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    private final PipiLife plugin;
    private final TownSystems town;

    AhamkaraRewards(PipiLife plugin, TownSystems town) {
        this.plugin = plugin;
        this.town = town;
        FileConfiguration c = plugin.getConfig();
        c.addDefault(P + "reset-hours", List.of(6, 18));
        c.addDefault(P + "s1.reward.gold", 250000);          // 1구간 (1·2관문)
        c.addDefault(P + "s1.reward.steel", 50);
        c.addDefault(P + "s1.reward.level-vouchers", 4);
        c.addDefault(P + "s1.reward.accessory-count-min", 1); // 3티어 장신구 (줄마다 에픽 30% / 유니크 67% / 레전더리 3%)
        c.addDefault(P + "s1.reward.accessory-count-max", 3);
        c.addDefault(P + "s2.reward.gold", 400000);          // 2구간 (심장런)
        c.addDefault(P + "s2.reward.steel", 80);
        c.addDefault(P + "s2.reward.level-vouchers", 6);
        c.addDefault(P + "s2.reward.accessory-count-min", 1);
        c.addDefault(P + "s2.reward.accessory-count-max", 3);
        c.addDefault(P + "s2.auction.start", 10000);          // 경매 최소 입찰가
        c.addDefault(P + "s2.auction.accessory-chance", 5.0); // 경매에 3티어 보스 장신구 (아함카라의 팔찌)가 올라올 확률 (%)
    }

    private int ci(String k) { return plugin.getConfig().getInt(P + k); }

    /** 구간 클리어: 살아 있든 아니든 레이드 월드에 있는 파티 전원에게 2초 뒤 지급. */
    void cleared(List<Player> party, int section, boolean solo) {
        List<Player> on = new ArrayList<>(), all = solo || whole == null ? null : whole.apply(party);
        for (Player p : all == null ? party : all) if (p != null && p.isOnline()) on.add(p);
        if (solo) { for (Player p : on) p.sendMessage(NAME + "§e[혼자 시험] §7보상과 클리어 기록은 없습니다."); return; }
        if (section == 2 && plugin.extras != null) plugin.extras.firstClear("ahamkara", on);   // 서버 최초 클리어 칭호
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            String day = today();
            for (Player p : on) {
                if (!p.isOnline()) continue;
                if (section == 2) town.grantBossClear(List.of(p.getUniqueId()), "ahamkara");   // 대장간 3티어
                String path = "ahamkara." + p.getUniqueId() + ".s" + section;
                if (day.equals(plugin.data().getString(path))) { p.sendMessage(NAME + "§7이번 회차에 이미 " + section + "구간 보상을 받았습니다. §8(" + resetText() + " 초기화)"); continue; }
                if (!plugin.store(path, day)) { p.sendMessage(NAME + "§c클리어 기록 저장에 실패했습니다. 관리자에게 문의하세요."); continue; }
                give(p, section);
            }
        }, 40L);
        if (section == 2) Bukkit.getScheduler().runTaskLater(plugin, () -> auction(on), 70L);
    }

    /** AhamkaraEntry: the party with its fallen members; null for tests. */
    void whole(java.util.function.UnaryOperator<List<Player>> f) { whole = f; }
    private java.util.function.UnaryOperator<List<Player>> whole;

    /** 입장 창의 기대 보상. */
    List<ItemStack> preview(int section) {
        String s = "s" + section + ".";
        List<ItemStack> out = new ArrayList<>();
        out.add(plugin.statusIcon(org.bukkit.Material.GOLD_INGOT, "§6골드 " + fmt(Math.max(0, ci(s + "reward.gold"))), "§7" + section + "구간 보상 (회차당 1번)"));
        try { out.add(town.raidItem("plate", Math.max(1, ci(s + "reward.steel")))); } catch (RuntimeException ignored) { }
        try { out.add(town.levelVoucher(Math.max(1, ci(s + "reward.level-vouchers")))); } catch (RuntimeException ignored) { }
        int a = Math.max(0, ci(s + "reward.accessory-count-min")), b = Math.max(0, ci(s + "reward.accessory-count-max"));
        if (Math.max(a, b) > 0) out.add(plugin.statusIcon(org.bukkit.Material.AMETHYST_SHARD, "§d2단계 장신구 " + Math.min(a, b) + "~" + Math.max(a, b) + "개", "§7부위와 옵션은 무작위"));
        if (section == 2 && plugin.getConfig().getDouble(P + "s2.auction.accessory-chance") > 0) out.add(plugin.statusIcon(org.bukkit.Material.NETHER_STAR, "§6보스 전용 장신구", "§7클리어 뒤 파티 경매"));
        return out;
    }

    /** 관리자: 구간 보상 그대로 (기록 없음). */
    void adminReward(Player p, int section) { give(p, section); }

    private void give(Player p, int section) {
        String s = "s" + section + ".";
        try {
            long gold = Math.max(0, ci(s + "reward.gold"));
            var sc = town.gold(p);
            sc.setScore((int) Math.min(Integer.MAX_VALUE, sc.getScore() + gold));
            int steel = Math.max(1, ci(s + "reward.steel")), vouchers = Math.max(1, ci(s + "reward.level-vouchers"));
            put(p, town.raidItem("plate", steel));
            put(p, town.levelVoucher(vouchers));
            p.sendMessage(NAME + "§6[" + section + "구간 보상] §f골드 " + fmt(gold) + " · 강철 " + steel + " · 레벨 +1 교환권 " + vouchers);
        } catch (RuntimeException ex) {
            plugin.getLogger().severe("ahamkara reward failed for " + p.getName() + ": " + ex);
            p.sendMessage(NAME + "§c보상 지급 중 오류가 발생했습니다. 관리자에게 문의하세요.");
        }
        try {
            int a = Math.max(0, ci(s + "reward.accessory-count-min")), b = Math.max(0, ci(s + "reward.accessory-count-max"));
            int n = a == b ? a : java.util.concurrent.ThreadLocalRandom.current().nextInt(Math.min(a, b), Math.max(a, b) + 1);
            List<String> got = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                ItemStack it = Accessories.normal(3, RAID_NAME);
                if (it == null) break;
                put(p, it);
                got.add(it.getItemMeta().getDisplayName() + " §7(" + Accessories.summary(it) + "§7)");
            }
            if (!got.isEmpty()) p.sendMessage(NAME + "§6[" + section + "구간 보상] §f3티어 장신구 " + got.size() + "개");
            for (String g : got) p.sendMessage("  §8- " + g);
        } catch (RuntimeException ex) {
            plugin.getLogger().severe("ahamkara accessory reward failed for " + p.getName() + ": " + ex);
            p.sendMessage(NAME + "§c장신구 지급 중 오류가 발생했습니다. 관리자에게 문의하세요.");
        }
    }

    /** 2구간 전리품 경매: s2.auction.accessory-chance % 확률로 3티어 보스 장신구 (아함카라의 팔찌) (딥 다크 경매 창 · 타이머 공유). */
    private void auction(List<Player> party) {
        RaidDeepDark dd = plugin.deepDarkRaid();
        List<Player> on = new ArrayList<>();
        for (Player p : party) if (p.isOnline()) on.add(p);
        if (dd == null || on.isEmpty()) return;
        if (java.util.concurrent.ThreadLocalRandom.current().nextDouble(100) >= plugin.getConfig().getDouble(P + "s2.auction.accessory-chance")) return;
        ItemStack boss = Accessories.boss(3, RAID_NAME, BOSS_NAME);
        if (boss == null) return;
        try { dd.startLootAuction(RAID_NAME, on, new ArrayList<>(List.of(new RaidAuction.Lot("보스 장신구", boss, Math.max(1, ci("s2.auction.start"))))), 0); }
        catch (RuntimeException ex) { plugin.getLogger().severe("ahamkara auction start failed: " + ex); }
    }

    private void put(Player p, ItemStack it) {
        if (it == null) return;
        for (ItemStack extra : p.getInventory().addItem(it).values()) p.getWorld().dropItemNaturally(p.getLocation(), extra).setOwner(p.getUniqueId());
    }

    private List<Integer> hours() {
        List<Integer> h = new ArrayList<>();
        for (Object o : plugin.getConfig().getList(P + "reset-hours", List.of(6, 18))) if (o instanceof Number n) h.add(Math.floorMod(n.intValue(), 24));
        if (h.isEmpty()) h.add(0);
        Collections.sort(h);
        return h;
    }

    String today() {
        ZonedDateTime now = ZonedDateTime.now(ZONE);
        List<Integer> hours = hours();
        int h = now.getHour(), at = -1;
        for (int x : hours) if (x <= h) at = x;
        LocalDate day = now.toLocalDate();
        if (at < 0) { day = day.minusDays(1); at = hours.get(hours.size() - 1); }
        return day + "@" + String.format("%02d", at);
    }

    String resetText() {
        List<String> o = new ArrayList<>();
        for (int x : hours()) o.add(x + "시");
        return String.join(" · ", o);
    }

    private static String fmt(double v) { return String.format(Locale.ROOT, "%,d", Math.round(v)); }
}
