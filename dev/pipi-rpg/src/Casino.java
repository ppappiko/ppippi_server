package dev.pipi.life;

import java.security.SecureRandom;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scoreboard.Score;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 지하 도박장 in pipi_town (building: CasinoHall): 광물 슬롯 (eight machines), 닭 도박 (two cocks with hidden stats, rules in CockFight) and 주식장 (StockExchange), all with 골드.
 * Fair games: every bet pays back 100% on average. The outcome is drawn by the server with SecureRandom before anything moves; what is shown only acts it out.
 * No bet limit apart from the gold one owns; a bet whose biggest possible win would not fit the gold scoreboard (int) is refused.
 * A stake is taken when the bet is made and paid out by player name, so it also reaches somebody who left; a plugin stop gives every open stake back.
 *
 * Client commands: /pipilife casino spin &lt;gold&gt; | cock &lt;0|1&gt; &lt;gold&gt; | buy / sell &lt;company&gt; &lt;shares&gt; &lt;price seen&gt;    admins: build | visit
 * Hidden lines to CasinoScreen / StockScreen of PipiTravel ("PIPI_CASINO:" + ...):
 *   open:slot|cock|stock   gold:&lt;balance&gt;   msg:&lt;text&gt;   spin:&lt;a&gt;,&lt;b&gt;,&lt;c&gt;:&lt;win&gt;:&lt;bet&gt;   stock...: see StockExchange
 *   round:cock:bet|run|rest:&lt;seconds&gt;:&lt;name~pay in hundredths~bets~five stats, -1 = hidden;...&gt;:&lt;my pick or -1&gt;:&lt;my bet&gt;:&lt;winner or -1&gt;
 */
final class Casino implements Listener {
    static final String TAG = "pipi_casino";
    private static final int FLOOR = 46, PIT = 38;          // where people stand: upper halls, 주식장 (dev/art/town/casino.mjs)
    private static final SecureRandom RNG = new SecureRandom();

    // ------------------------------------------------------------------ slot odds: three of a kind pays; chances in 1/1000, sum of chance x pay = 1000
    static final Material[] SYMBOLS = {Material.DIAMOND, Material.EMERALD, Material.GOLD_INGOT, Material.IRON_INGOT, Material.COPPER_INGOT, Material.COAL};
    static final String[] SYMBOL_NAMES = {"다이아몬드", "에메랄드", "금", "철", "구리", "석탄"};
    static final int[] PAY = {100, 25, 10, 5, 3, 2}, CHANCE = {1, 4, 10, 30, 50, 200};
    private static final int[] REEL_STOP = {24, 38, 54};

    private static final String[] CORNER = {"§c홍닭", "§9청닭"};

    private enum Phase { BET, RUN, REST }
    private record Bet(String name, int pick, int stake) {}

    /** The cock table: betting time, the fight, a short rest, again and again while somebody is in the hall. */
    private static final class Table {
        static final String LABEL = "닭 도박";
        static final int BET = 35 * 20, REST = 9 * 20;
        Phase phase = Phase.BET; int left = BET, runTicks, winner = -1;
        final int[][] stats = new int[2][];
        final int[] odds = {200, 200}, seen = {0, 1};           // pay in hundredths, the two stats on show
        final Map<UUID, Bet> bets = new LinkedHashMap<>();
        long pot(int i) { long n = 0; for (Bet b : bets.values()) if (b.pick == i) n += b.stake; return n; }
        boolean shows(int stat) { return phase == Phase.REST || stat == seen[0] || stat == seen[1]; }
    }
    private static final class Machine { ItemDisplay[] reel = new ItemDisplay[3]; ItemDisplay lever; UUID by; String name; int[] show; int tick, stake, win; }

    private final PipiLife plugin;
    private final TownSystems town;
    private final Table cock = new Table();
    private final StockExchange stocks;
    private final Machine[] machines = new Machine[8];
    private final Map<UUID, Integer> seat = new HashMap<>();
    private final List<Entity> props = new ArrayList<>();
    private final ItemDisplay[][] cocks = new ItemDisplay[2][CockBrawl.PARTS.length];
    private final CockBrawl brawl = new CockBrawl(new SplittableRandom());
    private final TextDisplay[] hearts = new TextDisplay[2];
    private final StockWall wall = new StockWall();
    private ItemDisplay owner;
    private final int[] shoutUntil = new int[2], life = {100, 100};
    private boolean open;
    private int clock, spawnRetry;

    Casino(PipiLife plugin, TownSystems town) {
        this.plugin = plugin;
        this.town = town;
        for (int i = 0; i < machines.length; i++) machines[i] = new Machine();
        stocks = new StockExchange(plugin, town);
        newCocks();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 60L, 1L);
    }

    // ------------------------------------------------------------------ place
    private static World world() { return Bukkit.getWorld(TownMap.WORLD); }
    static boolean inHall(Location l) { return l.getWorld() != null && l.getWorld().getName().equals(TownMap.WORLD) && l.getX() >= 43 && l.getX() <= 120 && l.getZ() >= 69 && l.getZ() <= 128 && l.getY() >= 36 && l.getY() <= 54; }
    private static List<Player> guests() {
        World w = world();
        if (w == null) return List.of();
        List<Player> out = new ArrayList<>();
        for (Player p : w.getPlayers()) if (inHall(p.getLocation())) out.add(p);
        return out;
    }
    private static Location slotAt(int i) { return new Location(world(), 96.4 + i * 2.6, FLOOR, 72.45, 0, 0); }

    // ------------------------------------------------------------------ gold
    private static Score account(String name) {
        var board = Bukkit.getScoreboardManager().getMainScoreboard();
        var objective = board.getObjective("en_money");
        return objective == null ? null : objective.getScore(name);
    }
    private void pay(UUID id, String name, long amount) {
        Score score = account(name);
        if (score != null && amount > 0) score.setScore((int) Math.min(Integer.MAX_VALUE, score.getScore() + amount));
        Player p = Bukkit.getPlayer(id);
        if (p != null) gold(p);
    }
    private void gold(Player p) { send(p, "gold:" + town.gold(p).getScore()); }
    static void send(Player p, String text) { p.sendMessage("PIPI_CASINO:" + text); }
    private static void refuse(Player p, String text) { send(p, "msg:" + text); p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, .5f, 1.1f); }
    private static String fmt(long n) { return TownSystems.fmt(n); }

    /** The most the open bets of this player could still pay. */
    private long possible(UUID id) {
        long sum = 0;
        for (Machine m : machines) if (id.equals(m.by)) sum += (long) m.stake * PAY[0];
        Bet b = cock.bets.get(id);
        if (b != null) sum += (long) b.stake * cock.odds[b.pick] / 100;
        return sum;
    }
    /** Checks and takes a stake (pays = the biggest pay in hundredths); 0 when refused (the reason was sent). */
    private int stake(Player p, String text, int pays) {
        long amount;
        try { amount = Long.parseLong(text); } catch (NumberFormatException ex) { refuse(p, "걸 골드를 숫자로 입력하세요."); return 0; }
        Score score = town.gold(p);
        if (amount < 1) { refuse(p, "1골드 이상 걸어 주세요."); return 0; }
        if (amount > score.getScore()) { refuse(p, "가진 골드보다 많이 걸 수 없습니다."); return 0; }
        if (score.getScore() - amount + possible(p.getUniqueId()) + amount * pays / 100 > Integer.MAX_VALUE) { refuse(p, "이겼을 때 보유 한도(약 21억 골드)를 넘는 금액입니다."); return 0; }
        score.setScore((int) (score.getScore() - amount));
        return (int) amount;
    }

    // ------------------------------------------------------------------ commands
    boolean command(Player p, String[] args) {
        String sub = args.length > 1 ? args[1] : "";
        if (sub.equals("build") || sub.equals("visit")) {
            if (!p.isOp()) { p.sendMessage("§c관리자 전용 명령어입니다."); return true; }
            World w = world();
            if (w == null) { p.sendMessage("§c마을 월드를 찾지 못했습니다."); return true; }
            if (sub.equals("build")) p.sendMessage(String.valueOf(CasinoHall.build(plugin, w, true)));
            else p.teleport(entrance());
            return true;
        }
        if (!inHall(p.getLocation())) { refuse(p, "도박장 안에서만 할 수 있습니다."); return true; }
        if (!open) return true;
        try {
            switch (sub) {
                case "spin" -> { if (args.length > 2) spin(p, args[2]); }
                case "cock" -> { if (args.length > 3) bet(p, Integer.parseInt(args[2]), args[3]); }
                case "buy", "sell" -> {
                    if (args.length < 5) return true;
                    String no = stocks.trade(p, sub.equals("buy"), Integer.parseInt(args[2]), args[3], args[4], possible(p.getUniqueId()));
                    gold(p);
                    stocks.send(p, false);
                    if (no != null) refuse(p, no);
                }
                default -> {}
            }
        } catch (NumberFormatException ignored) {}
        return true;
    }

    private void bet(Player p, int pick, String amount) {
        if (pick < 0 || pick > 1) return;
        if (cock.phase != Phase.BET || cock.left < 10) { refuse(p, "지금은 걸 수 없습니다. 다음 판을 기다려 주세요."); return; }
        if (cock.bets.containsKey(p.getUniqueId())) { refuse(p, "이번 판에는 이미 걸었습니다."); return; }
        int stake = stake(p, amount, cock.odds[pick]);
        if (stake == 0) return;
        cock.bets.put(p.getUniqueId(), new Bet(p.getName(), pick, stake));
        plugin.getLogger().info("[도박장] " + p.getName() + " 닭 도박 " + ChatColor.stripColor(CORNER[pick]) + " x" + pays(cock.odds[pick]) + "에 " + stake);
        for (Player q : guests()) { if (cock.bets.containsKey(q.getUniqueId())) q.sendMessage("§6[닭 도박] §f" + p.getDisplayName() + "§7님이 " + CORNER[pick] + "§7에 §e" + fmt(stake) + " 골드§7를 걸었습니다."); round(q); }
        gold(p);
        p.playSound(p.getLocation(), Sound.BLOCK_CHAIN_PLACE, .8f, 1.6f);
    }
    private static String pays(int hundredths) { return hundredths % 100 == 0 ? Integer.toString(hundredths / 100) : String.format(Locale.ROOT, "%.2f", hundredths / 100.0); }

    // ------------------------------------------------------------------ slot
    private static int drawSlot() {
        int roll = RNG.nextInt(1000);
        for (int i = 0; i < CHANCE.length; i++) if ((roll -= CHANCE[i]) < 0) return i;
        return -1;
    }
    /** Pictures for a result; a loss never shows three of a kind. */
    private static int[] pictures(int hit) {
        if (hit >= 0) return new int[]{hit, hit, hit};
        int a = RNG.nextInt(SYMBOLS.length), b = RNG.nextInt(4) == 0 ? a : RNG.nextInt(SYMBOLS.length), c;
        do c = RNG.nextInt(SYMBOLS.length); while (a == b && b == c);
        return new int[]{a, b, c};
    }
    private void spin(Player p, String amount) {
        Integer i = seat.get(p.getUniqueId());
        if (i == null || slotAt(i).distanceSquared(p.getLocation()) > 36) { refuse(p, "슬롯머신 앞에서 당겨 주세요."); return; }
        Machine m = machines[i];
        for (Machine q : machines) if (p.getUniqueId().equals(q.by)) return;
        if (m.by != null) { refuse(p, "다른 사람이 쓰고 있습니다."); return; }
        int stake = stake(p, amount, PAY[0] * 100);
        if (stake == 0) return;
        int hit = drawSlot();
        m.by = p.getUniqueId(); m.name = p.getName(); m.stake = stake; m.tick = 0;
        m.show = pictures(hit);
        m.win = hit;                              // symbol, -1 = nothing
        gold(p);
        send(p, "spin:" + m.show[0] + "," + m.show[1] + "," + m.show[2] + ":" + (hit < 0 ? 0 : (long) stake * PAY[hit]) + ":" + stake);
        lever(m, 1.15f, 4);
        slotAt(i).getWorld().playSound(slotAt(i), Sound.BLOCK_LEVER_CLICK, .9f, .8f);
    }
    private static void lever(Machine m, float angle, int ticks) {
        if (m.lever == null || !m.lever.isValid()) return;
        m.lever.setInterpolationDelay(0); m.lever.setInterpolationDuration(ticks);
        m.lever.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateX(angle), new Vector3f(.8f), new Quaternionf()));
    }
    private void slotTick(int i) {
        Machine m = machines[i];
        if (m.by == null) return;
        Location at = slotAt(i).add(0, 1.2, .5);
        if (++m.tick == 8) lever(m, 0, 10);
        for (int r = 0; r < 3; r++) {
            boolean stop = m.tick == REEL_STOP[r];
            if (stop || m.tick < REEL_STOP[r] && m.tick % 2 == 0) picture(m.reel[r], stop ? m.show[r] : RNG.nextInt(SYMBOLS.length));
            if (stop) at.getWorld().playSound(at, Sound.BLOCK_NOTE_BLOCK_HAT, .8f, 1f + r * .2f);
        }
        if (m.tick < REEL_STOP[2] && m.tick % 4 == 0) at.getWorld().playSound(at, Sound.UI_BUTTON_CLICK, .18f, 1.7f);
        if (m.tick < REEL_STOP[2] + 4) return;
        UUID by = m.by;
        long win = m.win < 0 ? 0 : (long) m.stake * PAY[m.win];
        m.by = null;
        plugin.getLogger().info("[도박장] " + m.name + " 슬롯 " + m.stake + " -> " + win);
        Player p = Bukkit.getPlayer(by);
        if (win > 0) {
            pay(by, m.name, win);
            at.getWorld().spawnParticle(m.win <= 1 ? Particle.TOTEM_OF_UNDYING : Particle.WAX_ON, at, m.win <= 1 ? 90 : 16, .4, .5, .2, .3);
            at.getWorld().playSound(at, m.win <= 2 ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_PLAYER_LEVELUP, .7f, 1.4f);
            announce(by, m.name, "광물 슬롯", SYMBOL_NAMES[m.win] + " 3개", m.stake, win, PAY[m.win] * 100);
        }
        if (p != null) gold(p);
    }
    private static void picture(ItemDisplay d, int symbol) { if (d != null && d.isValid()) d.setItemStack(new ItemStack(SYMBOLS[symbol])); }

    // ------------------------------------------------------------------ results
    private void announce(UUID id, String name, String game, String how, int stake, long win, int pays) {   // pays in hundredths
        Player p = Bukkit.getPlayer(id);
        String shown = p == null ? name : p.getDisplayName();
        if (p != null) p.sendMessage("§6[" + game + "] §f" + how + "! §e+" + fmt(win) + " 골드 §7(건 돈 " + fmt(stake) + " · " + pays(pays) + "배)");
        if (game.equals(Table.LABEL) || pays < 2500 && win < 1_000_000) return;       // the cock fight only talks to those who bet
        String line = "§6[도박장] §f" + shown + "§7님이 " + game + "에서 §e" + fmt(win) + " 골드§7를 땄습니다! §8(" + pays(pays) + "배)";
        for (Player q : Bukkit.getOnlinePlayers()) if (q != p) q.sendMessage(line);
    }
    /** The people with a bet in this round: only they get chat lines, titles and the countdown. */
    private List<Player> betters() { List<Player> out = new ArrayList<>(); for (UUID id : cock.bets.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); } return out; }
    private void settle() {
        int won = cock.winner;
        for (var e : cock.bets.entrySet()) {
            Bet b = e.getValue();
            long win = b.pick == won ? Math.max(b.stake, (long) b.stake * cock.odds[won] / 100) : 0;
            plugin.getLogger().info("[도박장] " + b.name + " 닭 도박 " + b.stake + " -> " + win);
            if (win > 0) { pay(e.getKey(), b.name, win); announce(e.getKey(), b.name, Table.LABEL, ChatColor.stripColor(CORNER[won]) + " 승리", b.stake, win, cock.odds[won]); }
            else { Player p = Bukkit.getPlayer(e.getKey()); if (p != null) p.sendMessage("§6[닭 도박] " + CORNER[won] + "§7 승리 · 건 §f" + fmt(b.stake) + " 골드§7를 잃었습니다."); }
        }
        List<Player> tell = betters();
        cock.bets.clear();
        for (Player p : tell) {
            p.sendTitle(CORNER[won] + " §f승리!", "§7숨은 능력치가 공개됐어요", 5, 45, 10);
            for (int i = 0; i < 2; i++) p.sendMessage("§6[닭 도박] " + CORNER[i] + " §7" + statLine(i));
        }
    }
    private String statLine(int side) {
        StringJoiner s = new StringJoiner("  ");
        for (int k = 0; k < CockFight.STATS.length; k++) s.add("§7" + CockFight.STATS[k] + (cock.shows(k) ? " §f" + CockFight.shown(k, cock.stats[side][k]) : " §8?"));
        return s.toString();
    }

    // ------------------------------------------------------------------ the cock table
    /** Two fresh cocks, the two stats on show and what those are worth. */
    private void newCocks() {
        var fast = new SplittableRandom(RNG.nextLong());
        for (int i = 0; i < 2; i++) cock.stats[i] = CockFight.roll(RNG);
        cock.seen[0] = RNG.nextInt(5);
        cock.seen[1] = (cock.seen[0] + 1 + RNG.nextInt(4)) % 5;
        double p = CockFight.chance(cock.stats[0], cock.stats[1], cock.seen[0], cock.seen[1], fast, 12000);
        cock.odds[0] = CockFight.pay(p); cock.odds[1] = CockFight.pay(1 - p);
        cock.winner = -1;
    }
    private void round(Player p) {
        StringBuilder s = new StringBuilder("round:cock:").append(cock.phase.name().toLowerCase(Locale.ROOT)).append(':').append(Math.max(0, cock.left + 19) / 20).append(':');
        for (int i = 0; i < 2; i++) {
            s.append(i > 0 ? ";" : "").append(ChatColor.stripColor(CORNER[i])).append('~').append(cock.odds[i]).append('~').append(cock.pot(i)).append('~');
            for (int k = 0; k < CockFight.STATS.length; k++) s.append(k > 0 ? "," : "").append(cock.shows(k) ? cock.stats[i][k] : -1);
        }
        Bet b = cock.bets.get(p.getUniqueId());
        send(p, s.append(':').append(b == null ? -1 : b.pick).append(':').append(b == null ? 0 : b.stake).append(':').append(cock.phase == Phase.REST ? cock.winner : -1).toString());
    }
    private void cockTick() {
        cock.left--;
        brawlTick();
        if (cock.phase == Phase.BET && cock.left % 20 == 0) { if (cock.left > 0 && cock.left <= 60) for (Player p : betters()) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, .5f, 1.2f); }
        if (cock.left > 0) return;
        switch (cock.phase) {
            case BET -> { prepareFight(); cock.phase = Phase.RUN; cock.left = cock.runTicks; }
            case RUN -> { cock.phase = Phase.REST; cock.left = Table.REST; settle(); }
            case REST -> { cock.phase = Phase.BET; cock.left = Table.BET; newCocks(); standUp(); }
        }
        for (Player p : guests()) round(p);
    }

    // ---- the fight: CockFight decides every blow from the real stats, CockBrawl moves the two birds, this shows them
    private void prepareFight() {
        List<CockFight.Blow> log = new ArrayList<>();
        cock.winner = CockFight.fight(cock.stats[0], cock.stats[1], RNG, log);
        cock.runTicks = brawl.start(log, cock.winner);
        for (int i = 0; i < 2; i++) heart(i, life[i] = 100, "");
        world().playSound(ring(), Sound.BLOCK_BELL_USE, .7f, 1.3f);
    }
    private static Location ring() { return new Location(world(), 57.5, FLOOR, 84.5); }
    private void heart(int side, int percent, String shout) {
        if (hearts[side] == null || !hearts[side].isValid()) return;
        int full = (percent + 4) / 5;
        hearts[side].setText((shout.isEmpty() ? "" : shout + "\n") + CORNER[side] + " §f" + percent + "%\n" + (percent > 50 ? "§a" : percent > 20 ? "§e" : "§c") + "|".repeat(full) + "§8" + "|".repeat(20 - full));
    }
    private void standUp() { brawl.rest(); for (int i = 0; i < 2; i++) heart(i, life[i] = 100, ""); }
    private void brawlTick() {
        for (var blow : brawl.step()) {
            int to = 1 - blow.by();
            var hurt = brawl.cocks[to];
            boolean crit = blow.kind() == CockFight.CRIT;
            Location at = ring().add(hurt.x, .7, hurt.z);
            heart(to, life[to] = blow.left(), crit ? "§6치명타!" : "");
            shoutUntil[to] = clock + 14;
            at.getWorld().spawnParticle(Particle.ITEM, at, crit ? 16 : 6, .2, .2, .2, .08, new ItemStack(Material.FEATHER));
            at.getWorld().spawnParticle(crit ? Particle.ENCHANTED_HIT : Particle.CRIT, at, crit ? 18 : 6, .2, .2, .2, .2);
            at.getWorld().playSound(at, crit ? Sound.ENTITY_PLAYER_ATTACK_CRIT : Sound.ENTITY_PLAYER_ATTACK_WEAK, .7f, crit ? .9f : 1.4f);
            at.getWorld().playSound(at, blow.left() == 0 ? Sound.ENTITY_CHICKEN_DEATH : Sound.ENTITY_CHICKEN_HURT, .6f, to == 0 ? .9f : 1.15f);
            if (blow.left() == 0) world().playSound(ring(), Sound.ENTITY_CHICKEN_AMBIENT, .9f, 1.5f);
        }
        for (int i = 0; i < 2; i++) if (shoutUntil[i] == clock) heart(i, life[i], "");
        if (clock % 2 != 0) return;
        for (int i = 0; i < 2; i++) {
            Transformation[] pose = brawl.pose(i);
            for (int k = 0; k < pose.length; k++) {
                ItemDisplay d = cocks[i][k];
                if (d == null || !d.isValid()) continue;
                d.setInterpolationDelay(0); d.setInterpolationDuration(2);
                d.setTransformation(pose[k]);
            }
            var c = brawl.cocks[i];
            if (hearts[i] != null && hearts[i].isValid()) hearts[i].teleport(ring().add(c.x, 1.4 + (i == 0 ? 0 : .02), c.z));
        }
    }

    // ------------------------------------------------------------------ props: only there while somebody is in the hall
    /** The server ignores the yaw of a spawn place for displays: it is set by hand. */
    <T extends Entity> T prop(Location at, Class<T> type, java.util.function.Consumer<T> setup) {
        T e = at.getWorld().spawn(at, type, x -> { x.setRotation(at.getYaw(), at.getPitch()); x.addScoreboardTag(TAG); x.setPersistent(false); setup.accept(x); });
        props.add(e);
        return e;
    }
    private ItemDisplay model(Location at, String id, float scale) {
        return prop(at, ItemDisplay.class, d -> { d.setItemStack(new ItemStack(RaidSorrow.fxMaterial(id))); d.setTeleportDuration(2); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf())); });
    }
    TextDisplay text(Location at, float scale, String text) {
        return prop(at, TextDisplay.class, d -> { d.setText(text); d.setLineWidth(600); d.setShadowed(true); d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); d.setBrightness(new Display.Brightness(15, 15)); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf())); });
    }
    private void button(Location at, float width, float height, String what) {
        prop(at, Interaction.class, i -> { i.setInteractionWidth(width); i.setInteractionHeight(height); i.setResponsive(true); i.addScoreboardTag(TAG + ":" + what); });
    }
    private boolean spawnProps() {
        World w = world();
        if (RaidSorrow.fxMaterial("casino_slot") == null) return false;
        removeProps();
        for (int i = 0; i < machines.length; i++) {
            Machine m = machines[i];
            Location at = slotAt(i);
            model(at.clone().add(0, .5, 0), "casino_slot", 1);
            m.lever = model(at.clone().add(.66, 1.15, 0), "casino_lever", .8f);
            for (int r = 0; r < 3; r++) {
                int n = r;
                m.reel[r] = prop(at.clone().add((r - 1) * .314, 1.23, .33), ItemDisplay.class, d -> { d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED); d.setItemStack(new ItemStack(SYMBOLS[n])); d.setBrightness(new Display.Brightness(15, 15)); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(.27f, .27f, .05f), new Quaternionf())); });
            }
            button(at.clone().add(0, 0, .1), 1.3f, 2f, "slot:" + i);
        }
        text(new Location(w, 105.5, 48.7, 72.1, 0, 0), 2.6f, "§6§l광물 슬롯");
        text(new Location(w, 71.06, 51.2, 81.5, -90, 0), 2.4f, "§6§l닭 도박장");
        text(new Location(w, 91.94, 51.2, 81.5, 90, 0), 2.4f, "§d§l광물 슬롯");
        text(new Location(w, 81.5, 50.2, 90.9, 180, 0), 3, "§b§l주식장");
        for (int side = 0; side < 4; side++) {               // round the die: where to go
            float yaw = side * 90;
            text(new Location(w, 81.5, 46.35, 81.5, yaw, 0).add(new org.bukkit.util.Vector(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw))).multiply(1.56)), 1.05f, switch (side) { case 2 -> "§f§l어서 오세요!"; case 1 -> "§6닭 도박장"; case 3 -> "§d광물 슬롯"; default -> "§b주식장"; });
        }
        owner = model(new Location(w, 81.5, PIT + .5, 108.5, 180, 0), "casino_owner", 1);
        button(new Location(w, 81.5, PIT, 108.5), 7.4f, 2.1f, "stock");
        text(new Location(w, 81.5, PIT + .3, 104.94, 180, 0), .95f, "§6§l도박장 주인\n§f우클릭해서 주식 거래");       // on the counter front, clear of the charts behind
        wall.spawn(this, w);
        button(ring(), 10.4f, 1.5f, "cock");
        for (int i = 0; i < 2; i++) {
            Transformation[] pose = brawl.pose(i);
            for (int k = 0; k < pose.length; k++) {
                cocks[i][k] = model(ring(), (i == 0 ? "casino_cock_red_" : "casino_cock_blue_") + CockBrawl.PARTS[k], CockBrawl.SIZE);
                cocks[i][k].setTransformation(pose[k]);
            }
            hearts[i] = prop(ring().add(i == 0 ? -2 : 2, 1.75, 0), TextDisplay.class, d -> { d.setTeleportDuration(2); d.setBillboard(Display.Billboard.CENTER); d.setShadowed(true); d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); });
            heart(i, 100, "");
        }
        wall.update(stocks);
        return true;
    }
    private void removeProps() {
        for (Entity e : props) if (e != null) e.remove();
        props.clear();
        World w = world();
        if (w != null) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        wall.clear(); for (ItemDisplay[] c : cocks) Arrays.fill(c, null); Arrays.fill(hearts, null);
        owner = null;
    }
    /** Copies this hybrid server saved into the chunk although they are not persistent. */
    @EventHandler public void strays(EntitiesLoadEvent event) {
        if (!event.getWorld().getName().equals(TownMap.WORLD)) return;
        for (Entity e : event.getEntities()) if (e.getScoreboardTags().contains(TAG) && !props.contains(e)) e.remove();
    }

    private boolean busy() { if (!cock.bets.isEmpty()) return true; for (Machine m : machines) if (m.by != null) return true; return false; }

    private void tick() {
        clock++;
        if (clock % 20 == 0) { if (stocks.tick() && open) { wall.update(stocks); for (Player p : guests()) stocks.sendMinute(p); } }
        if (clock % 10 == 0 || !open) {
            if (!open && clock % 10 != 0) return;
            List<Player> in = guests();
            if (!open) {
                if (in.isEmpty() || !plugin.data().getBoolean(CasinoHall.FLAG)) return;
                if (spawnRetry-- > 0) return;
                if (!spawnProps()) { spawnRetry = 10; return; }
                open = true;
                cock.phase = Phase.BET; cock.left = Table.BET; newCocks(); standUp();
            } else if (in.isEmpty() && !busy()) { open = false; removeProps(); seat.clear(); return; }
            if (owner != null && owner.isValid()) {
                Location at = owner.getLocation();
                Player near = null; double best = 64;
                for (Player p : in) { double d = p.getLocation().distanceSquared(at); if (d < best) { best = d; near = p; } }
                float yaw = near == null ? 180 : (float) Math.toDegrees(Math.atan2(-(near.getLocation().getX() - at.getX()), near.getLocation().getZ() - at.getZ()));
                if (Math.abs(((at.getYaw() - yaw) % 360 + 540) % 360 - 180) >= 4) { owner.setTeleportDuration(8); at.setYaw(yaw); owner.teleport(at); }
            }
        }
        for (int i = 0; i < machines.length; i++) slotTick(i);
        cockTick();
    }

    // ------------------------------------------------------------------ clicks
    private final Map<UUID, Long> clicked = new HashMap<>();
    private void openWindow(Player p, String game) {
        long now = System.currentTimeMillis();
        Long last = clicked.put(p.getUniqueId(), now);
        if (last != null && now - last < 300) return;
        gold(p);
        if (game.equals("cock")) round(p); else if (game.equals("stock")) stocks.send(p, true);
        send(p, "open:" + game);
    }
    @EventHandler public void click(PlayerInteractEntityEvent event) {
        var tags = event.getRightClicked().getScoreboardTags();
        if (!tags.contains(TAG)) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND || !open) return;
        for (String tag : tags) {
            if (!tag.startsWith(TAG + ":")) continue;
            String what = tag.substring(TAG.length() + 1);
            if (what.startsWith("slot:")) { seat.put(event.getPlayer().getUniqueId(), Integer.parseInt(what.substring(5))); what = "slot"; }
            openWindow(event.getPlayer(), what);
            return;
        }
    }
    /** The desks and the chart wall open the 주식 window, the board on the west wall the cock fight. */
    @EventHandler public void rail(PlayerInteractEvent event) {
        if (!open || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null || !inHall(event.getPlayer().getLocation())) return;
        var b = event.getClickedBlock();
        if (b.getZ() == 126 || b.getZ() > 98 && b.getType() == Material.LECTERN) openWindow(event.getPlayer(), "stock");
    }

    /** Somebody who left inside the older, smaller hall may come back in a wall of the new one. */
    @EventHandler public void join(org.bukkit.event.player.PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (inHall(p.getLocation()) && (p.getLocation().getBlock().getType().isOccluding() || p.getEyeLocation().getBlock().getType().isOccluding())) p.teleport(entrance());
    }
    private static Location entrance() { return new Location(world(), 81.5, FLOOR + .1, 74.5, 0, 0); }

    /** Plugin stop: open stakes go back, props away. */
    void close() {
        for (Machine m : machines) if (m.by != null) { pay(m.by, m.name, m.stake); m.by = null; }
        cock.bets.forEach((id, b) -> pay(id, b.name, b.stake)); cock.bets.clear();
        removeProps();
        open = false;
    }
}
