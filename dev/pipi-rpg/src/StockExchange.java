package dev.pipi.life;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Score;

/**
 * 주식장: the market (StockMarket) once a minute while the server runs, the shares people hold and trading with 골드 (only in the hall, at the price seen).
 * Everything is in plugins/PipiLife/stocks.yml, written every minute and with every trade; a trade that cannot be saved does not happen.
 * Nothing of it goes to the chat: news stands in the window and on the wall. Window lines (after "PIPI_CASINO:"): note:&lt;text&gt;   stock:&lt;i&gt;:&lt;name&gt;:&lt;risk&gt;:&lt;price&gt;:&lt;crisis minutes&gt;:&lt;shares&gt;:&lt;paid&gt;
 *   bars:&lt;i&gt;:&lt;open,high,low,close;...&gt;   bar:&lt;i&gt;:&lt;o,h,l,c&gt;:&lt;minute&gt; (one more)   stocknews:&lt;text|text|...&gt;   stockclock:&lt;seconds&gt;:&lt;minutes&gt;
 */
final class StockExchange {
    private static final class Share { long count, paid; }
    private final PipiLife plugin;
    private final TownSystems town;
    private final File file;
    private final SecureRandom rng = new SecureRandom();
    final StockMarket market = new StockMarket();
    private final Map<UUID, Share[]> shares = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Deque<String> news = new ArrayDeque<>();
    private final boolean[] redrawn = new boolean[6];      // whose whole chart changed in the last minute
    private long next;
    private boolean broken;                // stocks.yml could not be read: never overwrite it, no trading

    StockExchange(PipiLife plugin, TownSystems town) {
        this.plugin = plugin;
        this.town = town;
        file = new File(plugin.getDataFolder(), "stocks.yml");
        load();
        next = System.currentTimeMillis() + 60_000;
    }

    // ------------------------------------------------------------------ file
    private void load() {
        if (!file.isFile()) return;
        YamlConfiguration y = new YamlConfiguration();
        try { y.load(file); } catch (Exception ex) { broken = true; plugin.getLogger().severe("stocks.yml을 읽지 못해 주식장을 멈춥니다: " + ex); return; }
        for (int i = 0; i < market.list.length; i++) {
            var c = market.list[i];
            ConfigurationSection s = y.getConfigurationSection("company." + i);
            if (s == null) continue;
            c.name = s.getString("name", c.name); c.price = s.getDouble("price", c.price);
            c.rumour = s.getInt("rumour"); c.sign = s.getInt("sign"); c.crisis = s.getInt("crisis");
            c.history.clear();
            if (s.isString("bars")) for (String bar : s.getString("bars").split(";")) c.history.add(Arrays.stream(bar.split(",")).mapToInt(Integer::parseInt).toArray());
            else { int before = 0; for (int v : s.getIntegerList("history")) { int o = before == 0 ? v : before; c.history.add(new int[]{o, Math.max(o, v), Math.min(o, v), v}); before = v; } }     // first version: closes only
            if (c.history.isEmpty()) c.remember(c.shown(), 0, null);
        }
        market.minutes = y.getLong("minutes", market.list[0].history.size());
        news.addAll(y.getStringList("news"));
        ConfigurationSection owners = y.getConfigurationSection("shares");
        if (owners != null) for (String id : owners.getKeys(false)) {
            Share[] mine = of(UUID.fromString(id));
            names.put(UUID.fromString(id), owners.getString(id + ".name"));
            for (int i = 0; i < mine.length; i++) { mine[i].count = owners.getLong(id + "." + i + ".count"); mine[i].paid = owners.getLong(id + "." + i + ".paid"); }
        }
    }
    private boolean save() {
        if (broken) return false;
        YamlConfiguration y = new YamlConfiguration();
        for (int i = 0; i < market.list.length; i++) {
            var c = market.list[i];
            String p = "company." + i + ".";
            y.set(p + "name", c.name); y.set(p + "price", c.price); y.set(p + "rumour", c.rumour); y.set(p + "sign", c.sign); y.set(p + "crisis", c.crisis);
            y.set(p + "bars", bars(c.history));
        }
        y.set("minutes", market.minutes);
        y.set("news", new ArrayList<>(news));
        shares.forEach((id, mine) -> { for (int i = 0; i < mine.length; i++) if (mine[i].count > 0) { y.set("shares." + id + ".name", names.get(id)); y.set("shares." + id + "." + i + ".count", mine[i].count); y.set("shares." + id + "." + i + ".paid", mine[i].paid); } });
        File temp = new File(file.getPath() + ".tmp");
        try { y.save(temp); Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING); return true; }
        catch (IOException ex) { plugin.getLogger().severe("stocks.yml 저장 실패: " + ex); return false; }
    }
    private static String bar(int[] b) { return b[0] + "," + b[1] + "," + b[2] + "," + b[3]; }
    private static String bars(Collection<int[]> all) { StringJoiner s = new StringJoiner(";"); for (int[] b : all) s.add(bar(b)); return s.toString(); }
    private Share[] of(UUID id) { return shares.computeIfAbsent(id, k -> { Share[] a = new Share[market.list.length]; for (int i = 0; i < a.length; i++) a[i] = new Share(); return a; }); }

    // ------------------------------------------------------------------ every minute
    int seconds() { return (int) Math.max(0, (next - System.currentTimeMillis() + 999) / 1000); }

    /** True when a minute has passed and the prices moved. */
    boolean tick() {
        if (broken || System.currentTimeMillis() < next) return false;
        next = System.currentTimeMillis() + 60_000;
        Arrays.fill(redrawn, false);
        for (var e : market.step(rng)) {
            int i = e.company();
            if (e.kind() == StockMarket.Kind.DELIST || e.kind() == StockMarket.Kind.SPLIT || e.kind() == StockMarket.Kind.MERGE) redrawn[i] = true;
            for (var en : shares.entrySet()) {
                Share s = en.getValue()[i];
                if (s.count == 0) continue;
                switch (e.kind()) {
                    case DELIST -> { plugin.getLogger().info("[주식장] " + names.get(en.getKey()) + " 상장폐지로 " + s.count + "주 소멸"); s.count = s.paid = 0; }
                    case SPLIT -> s.count *= 5;
                    case MERGE -> {
                        long rest = s.count % 5, cash = Math.round(rest * market.list[i].price / 5);
                        s.count /= 5;
                        if (s.count == 0) s.paid = 0;
                        if (cash > 0) credit(names.get(en.getKey()), cash);
                    }
                    default -> {}
                }
            }
            news.addFirst(e.text());
            while (news.size() > 5) news.removeLast();
        }
        save();
        return true;
    }
    private static void credit(String name, long amount) {
        var objective = Bukkit.getScoreboardManager().getMainScoreboard().getObjective("en_money");
        if (objective == null || name == null) return;
        Score score = objective.getScore(name);
        score.setScore((int) Math.min(Integer.MAX_VALUE, score.getScore() + amount));
    }

    // ------------------------------------------------------------------ trading
    /** reserved = what open bets could still pay (must fit the gold scoreboard too). Null when done, else the reason. */
    String trade(Player p, boolean buy, int i, String countText, String priceText, long reserved) {
        if (broken) return "주식장을 잠시 쉬고 있습니다.";
        if (i < 0 || i >= market.list.length) return "없는 회사입니다.";
        long count; int seen;
        try { count = Long.parseLong(countText); seen = Integer.parseInt(priceText); } catch (NumberFormatException ex) { return "수량을 숫자로 입력하세요."; }
        var c = market.list[i];
        int price = c.shown();
        if (count < 1 || count > Integer.MAX_VALUE) return "1주 이상 입력하세요.";
        if (seen != price) return "가격이 바뀌었습니다. 다시 확인하세요.";
        Share s = of(p.getUniqueId())[i];
        Score gold = town.gold(p);
        long total = count * price, before = s.count, paid = s.paid;
        if (buy) {
            if (total > gold.getScore()) return "골드가 부족합니다.";
            s.count += count; s.paid += total;
        } else {
            if (count > s.count) return "가진 주식보다 많이 팔 수 없습니다.";
            if (gold.getScore() + total + reserved > Integer.MAX_VALUE) return "골드 보유 한도(약 21억)를 넘습니다. 나눠서 파세요.";
            s.paid -= Math.round((double) s.paid * count / s.count); s.count -= count;
            if (s.count == 0) s.paid = 0;
        }
        names.put(p.getUniqueId(), p.getName());
        if (!save()) { s.count = before; s.paid = paid; return "저장하지 못했습니다. 다시 시도하세요."; }
        gold.setScore((int) (gold.getScore() + (buy ? -total : total)));
        plugin.getLogger().info("[주식장] " + p.getName() + " " + c.name + " " + count + "주 " + (buy ? "매수" : "매도") + " @" + price + " = " + total);
        long profit = total - (paid - s.paid);
        Casino.send(p, "note:" + (buy ? "샀어요  -" + TownSystems.fmt(total) + " 골드" : "팔았어요  +" + TownSystems.fmt(total) + " (" + (profit >= 0 ? "이익 " : "손해 ") + TownSystems.fmt(Math.abs(profit)) + ")"));
        p.playSound(p.getLocation(), buy ? Sound.ITEM_BOOK_PAGE_TURN : Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .8f, 1.1f);
        return null;
    }

    // ------------------------------------------------------------------ window and boards
    /** The state of all companies for one player; whole = with every bar (window opened). */
    void send(Player p, boolean whole) {
        Share[] mine = shares.get(p.getUniqueId());
        for (int i = 0; i < market.list.length; i++) {
            var c = market.list[i];
            Casino.send(p, "stock:" + i + ":" + c.name + ":" + StockMarket.RISK[i] + ":" + c.shown() + ":" + c.crisis + ":" + (mine == null ? 0 : mine[i].count) + ":" + (mine == null ? 0 : mine[i].paid));
            if (whole) Casino.send(p, "bars:" + i + ":" + bars(c.history));
        }
        Casino.send(p, "stocknews:" + String.join("|", news));
        Casino.send(p, "stockclock:" + seconds() + ":" + market.minutes);
    }
    /** After a minute: only the new bar of each company. */
    void sendMinute(Player p) {
        for (int i = 0; i < market.list.length; i++) Casino.send(p, redrawn[i] ? "bars:" + i + ":" + bars(market.list[i].history) : "bar:" + i + ":" + bar(market.list[i].history.getLast()) + ":" + market.minutes);
        send(p, false);
    }
    List<String> news() { return List.copyOf(news); }
    /** Change over the last ten minutes. */
    double change(int i) { int[][] h = market.list[i].history.toArray(new int[0][]); return h.length < 2 ? 0 : (double) h[h.length - 1][3] / h[Math.max(0, h.length - 11)][3] - 1; }
    String changeText(int i) { double d = change(i) * 100; return (d >= .05 ? "§c▲" : d <= -.05 ? "§9▼" : "§7") + String.format(Locale.ROOT, "%.1f%%", Math.abs(d)); }
}
