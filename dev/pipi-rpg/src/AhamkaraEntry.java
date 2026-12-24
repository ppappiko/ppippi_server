package dev.pipi.life;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * 아함카라 정식 입장: 소원의 비석 우클릭 → 입장 창 (PipiTravel RaidGateScreen) → 파티 투표 (Y / N) → 1구간 (1·2관문) → 2구간 (심장런) → 거주지.
 * The fights themselves are AhamkaraGate / AhamkaraRift / AhamkaraHeart; they only know who still stands. This class owns the party around them:
 * the dead watch as ghosts (same as 통곡의 왕좌) and stand up again when 심장런 starts, and everybody goes home at the end.
 * 입장 구간은 파티장 기준: 이번 회차에 1구간을 깼으면 심장런부터.
 */
final class AhamkaraEntry implements Listener {
    static final String TITLE = "아함카라 · 소원의 비석";   // PipiTravel RaidGateScreen.AHAMKARA_TITLE
    private static final String P = "raid.ahamkara.", STELE = "PIPIFACILITIES_WISH_STELE", NAME = "§6[아함카라] §f";
    private static final String[] SECTION = {"", "갈라진 소원 · 소원을 삼킨 용", "심장런"};
    private static final int INFO = 4, MEMBERS = 9, REWARDS = 36, ENTER = 49, CLOSE = 53;

    private static final class Session {
        final Set<UUID> members = new LinkedHashSet<>(), dead = new HashSet<>();
        final Map<UUID, Location> deathAt = new HashMap<>();
        final Map<UUID, Integer> vote = new LinkedHashMap<>();   // 0 pending, 1 yes; empty = the raid runs
        int section = 1, voteTotal, voteLeft, voteAge, clear = -1, t;
        boolean voting() { return !vote.isEmpty(); }
    }

    private static final class Menu implements InventoryHolder {
        Inventory inv; Location at;
        @Override public Inventory getInventory() { return inv; }
    }

    private static AhamkaraEntry current;
    private final PipiLife plugin;
    private final TownSystems town;
    private final RaidSorrow sorrow;      // ghosts and the way home are shared with 통곡의 왕좌
    private final AhamkaraMap map;
    private final AhamkaraGate gate;
    private final AhamkaraRift rift;
    private final AhamkaraHeart heart;
    private final AhamkaraRewards rewards;
    private Session session;

    AhamkaraEntry(PipiLife plugin, TownSystems town, RaidSorrow sorrow, AhamkaraMap map, AhamkaraGate gate, AhamkaraRift rift, AhamkaraHeart heart, AhamkaraRewards rewards) {
        this.plugin = plugin; this.town = town; this.sorrow = sorrow; this.map = map; this.gate = gate; this.rift = rift; this.heart = heart; this.rewards = rewards;
        for (Object o : new Object[]{sorrow, gate, rift, heart, rewards}) if (o == null) throw new IllegalStateException("아함카라 구성 요소가 없습니다");
        var c = plugin.getConfig();
        c.addDefault(P + "enabled", true);
        c.addDefault(P + "min-players", 4);             // 두 방에 두 명씩 (정수를 든 사람 + 기둥 위)
        c.addDefault(P + "max-players", 4);
        c.addDefault(P + "recommended-power", 400);     // 입장 창 표시용 (입장 제한 없음)
        c.addDefault(P + "vote-seconds", 15);
        c.addDefault(P + "clear-seconds", 20);          // 심장런을 끝낸 뒤 거주지로 돌아가기까지
        gate.regroup(this::regroup);
        rewards.whole(this::whole);
        current = this;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    private int ci(String k) { return plugin.getConfig().getInt(P + k); }
    private int cap() { return Math.clamp(ci("max-players"), 1, PartySystem.MAX); }
    private int min() { return Math.clamp(ci("min-players"), 1, cap()); }
    private static void say(Player p, String text) { p.sendMessage(NAME + text); }
    private static boolean here(World w) { return w != null && w.getName().equals(AhamkaraMap.WORLD); }
    private Session of(Player p) { Session s = session; return s != null && s.members.contains(p.getUniqueId()) ? s : null; }

    /** In the party of a running raid (not while it still votes). */
    static boolean member(Player p) { AhamkaraEntry e = current; Session s = e == null ? null : e.of(p); return s != null && !s.voting(); }
    /** Votes or plays: no second raid at the same time. */
    static boolean busy(Player p) { AhamkaraEntry e = current; return e != null && e.of(p) != null; }
    /** /pipilife raid … of this player belongs here. */
    boolean owns(Player p) { return of(p) != null; }

    private List<Player> online(Session s) {
        List<Player> out = new ArrayList<>();
        for (UUID id : s.members) { Player p = Bukkit.getPlayer(id); if (p != null && p.isOnline()) out.add(p); }
        return out;
    }
    private List<Player> standing(Session s) {
        List<Player> out = new ArrayList<>();
        for (Player p : online(s)) if (!s.dead.contains(p.getUniqueId()) && !p.isDead() && !RaidDeepDark.ghost(p) && here(p.getWorld())) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------ the stele and its window
    @EventHandler(priority = EventPriority.HIGH)
    public void steleClick(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || b == null || !b.getType().name().equals(STELE)) return;
        Player p = e.getPlayer();
        if (p.isSneaking() && e.getItem() != null && p.getGameMode() == GameMode.CREATIVE) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND || RaidDeepDark.ghost(p)) return;
        open(p, b.getLocation().add(.5, 0, .5));
    }

    private String blocked(Player p) {
        if (!plugin.getConfig().getBoolean(P + "enabled")) return "레이드가 비활성화되어 있습니다";
        if (!plugin.canTravel(p)) return "튜토리얼을 완료한 뒤 입장할 수 있습니다";
        UUID leader = town.partyLeader(p);
        if (leader != null && !leader.equals(p.getUniqueId())) return "파티장만 입장을 신청할 수 있습니다";
        if (elsewhere(p)) return "이미 다른 전투에 참여 중입니다";
        if (session != null || gate.running() || heart.running()) return "다른 파티가 도전 중입니다";
        if (town.partyOnline(p).size() < min()) return min() + "인 파티가 필요합니다";
        return null;
    }
    private boolean elsewhere(Player p) {
        String w = p.getWorld().getName();
        return busy(p) || AhamkaraHeart.busy(p) || sorrow.owns(p) || w.equals(DeepDarkMap.WORLD) || w.equals(AhamkaraMap.WORLD) || plugin.inVoidTower(p);
    }
    private int sectionFor(Player leader) { return done(leader.getUniqueId(), 1) ? 2 : 1; }
    private boolean done(UUID id, int section) { return rewards.today().equals(plugin.data().getString("ahamkara." + id + ".s" + section)); }
    private static String power(Player p) { try { return String.valueOf(Math.round(CombatStats.stats(p).attackBonus())); } catch (RuntimeException ex) { return "-"; } }

    private void open(Player p, Location at) {
        Menu menu = new Menu();
        menu.at = at;
        menu.inv = Bukkit.createInventory(menu, 54, TITLE);
        List<Player> party = town.partyOnline(p);
        UUID leader = town.partyLeader(p);
        Player lead = leader == null ? p : Bukkit.getPlayer(leader);
        int section = sectionFor(lead == null ? p : lead), cap = cap();
        List<String> lore = new ArrayList<>(List.of("§7권장 전투력 " + Math.max(0, ci("recommended-power")), "§7파티원 " + Math.min(party.size(), cap) + " / " + cap, "§7보스 아함카라"));
        for (int i = 1; i <= 2; i++)
            lore.add((i <= section ? "§a" : "§8") + i + "구간 · " + SECTION[i] + (done(p.getUniqueId(), i) ? " §7(이번 회차 보상 받음)" : "") + (i == section ? " §f← 입장" : i > section ? " §8(1구간에서 이어짐)" : ""));
        lore.add("§7쓰러지면 관전 · 심장런이 시작될 때 다시 일어섭니다");
        menu.inv.setItem(INFO, plugin.statusIcon(Material.FIRE_CHARGE, "§6아함카라", lore.toArray(new String[0])));
        for (int i = 0; i < party.size() && i < cap; i++) {
            Player m = party.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            var meta = (org.bukkit.inventory.meta.SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(m);
            meta.setDisplayName("§f" + m.getDisplayName());
            meta.setLore(List.of("§7전투력 " + power(m), m.equals(lead) ? "§6파티장" : "§7파티원"));
            head.setItemMeta(meta);
            menu.inv.setItem(MEMBERS + i, head);
        }
        List<ItemStack> loot = rewards.preview(p, section);
        for (int i = 0; i < loot.size() && i < 9; i++) menu.inv.setItem(REWARDS + i, loot.get(i));
        String why = blocked(p);
        menu.inv.setItem(ENTER, why == null ? plugin.statusIcon(Material.LIME_DYE, "§a" + section + "구간 입장", "§7파티원 전원이 찬성하면 이동합니다",
            section > 1 ? "§7파티장이 이번 회차에 1구간을 깨서 심장런부터 시작합니다" : "§71구간을 깨면 심장런이 바로 이어집니다", "§8보상은 구간마다 회차당 1번 (" + rewards.resetText() + " 초기화)")
            : plugin.statusIcon(Material.GRAY_DYE, "§7" + why));
        menu.inv.setItem(CLOSE, plugin.statusIcon(Material.BARRIER, "§c닫기"));
        p.openInventory(menu.inv);
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, .6f);
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (e.getRawSlot() == CLOSE) { p.closeInventory(); return; }
        if (e.getRawSlot() != ENTER) return;
        p.closeInventory();
        startVote(p, menu.at);
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true); }

    // ------------------------------------------------------------------ the vote (HUD and Y / N keys of PipiTravel, same as the other raids)
    private void startVote(Player leader, Location at) {
        String why = blocked(leader);
        if (why != null) { say(leader, "§c" + why + "."); return; }
        if (leader.isDead()) return;
        if (at == null || at.getWorld() != leader.getWorld() || at.distance(leader.getLocation()) > 8) { say(leader, "§c소원의 비석 가까이에서 입장할 수 있습니다."); return; }
        if (map.building() || map.open() == null) { say(leader, "§c아함카라 맵이 없습니다. 관리자가 /pipilife maps buildahamkara 를 실행해야 합니다."); return; }
        Session s = new Session();
        for (Player m : town.partyOnline(leader)) {
            if (s.members.size() >= cap()) break;
            if (m.isDead() || RaidDeepDark.ghost(m) || !plugin.canTravel(m)) { say(leader, "§7" + m.getDisplayName() + "님은 지금 입장할 수 없습니다."); continue; }
            if (elsewhere(m)) { say(leader, "§7" + m.getDisplayName() + "님이 다른 전투에 참여 중입니다."); continue; }
            s.members.add(m.getUniqueId());
        }
        if (s.members.size() < min()) { say(leader, "§c입장 가능한 파티원이 부족합니다. §7(" + s.members.size() + " / " + min() + ")"); return; }
        s.section = sectionFor(leader);
        s.voteTotal = s.voteLeft = Math.max(5, ci("vote-seconds")) * 20;
        for (UUID id : s.members) s.vote.put(id, id.equals(leader.getUniqueId()) ? 1 : 0);
        session = s;
        for (Player m : online(s)) {
            m.playSound(m.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.2f);
            say(m, leader.getDisplayName() + "님이 " + s.section + "구간 입장을 신청했습니다. §a찬성 Y §7/ §c반대 N §8(/pipilife raid vote yes|no)");
        }
        sendVote(s);
    }

    private void castVote(Player p, boolean yes) {
        Session s = of(p);
        if (s == null || !s.voting()) { say(p, "진행 중인 투표가 없습니다."); return; }
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, yes ? 1.4f : .7f);
        if (!yes) { noVote(s, p.getDisplayName() + "님이 반대했습니다."); return; }
        if (Objects.equals(s.vote.put(p.getUniqueId(), 1), 1)) return;
        sendVote(s);
    }
    private void sendVote(Session s) {
        StringBuilder st = new StringBuilder();
        for (int v : s.vote.values()) st.append(v);
        int i = 0;
        for (UUID id : s.vote.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.sendMessage("PIPI_VOTE:enter:" + s.voteTotal + ":" + Math.max(0, s.voteLeft) + ":" + st + ":" + i + ":아함카라");
            i++;
        }
    }
    private void voteHudEnd(Session s, boolean ok) { for (UUID id : s.vote.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) p.sendMessage("PIPI_VOTE_END:" + (ok ? 1 : 0)); } s.vote.clear(); }
    private void noVote(Session s, String why) {
        if (session == s) session = null;
        voteHudEnd(s, false);
        for (Player p : online(s)) { say(p, "§c입장 투표가 취소되었습니다. §7" + why); p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, .6f); }
    }
    private void voteTick(Session s) {
        s.voteAge++;
        if (--s.voteLeft <= 0) { noVote(s, "시간이 초과되었습니다."); return; }
        boolean all = true;
        for (int v : s.vote.values()) all &= v == 1;
        if (all && s.voteAge >= 20) { voteHudEnd(s, true); start(s); return; }
        if (s.voteAge % 40 == 0) sendVote(s);
    }

    // ------------------------------------------------------------------ the raid
    private void start(Session s) {
        List<Player> on = online(s);
        for (Player p : on) if (p.isDead() || RaidDeepDark.ghost(p) || sorrow.owns(p) || AhamkaraHeart.busy(p) || plugin.inVoidTower(p)) {
            session = null;
            for (Player q : on) say(q, "§c" + p.getDisplayName() + "님이 지금 입장할 수 없어 취소되었습니다.");
            return;
        }
        for (Player p : on) sorrow.heal(p);
        String error = s.section == 2 ? heart.begin(on, false, won -> over(s, won)) : gate.begin(on, false, won -> over(s, won));
        if (error == null) return;
        session = null;
        for (Player p : on) { say(p, "§c" + error); if (here(p.getWorld())) sorrow.goHome(p); }
    }

    /** The last fight ended, from inside its own tick or a death event: act on the next tick. */
    private void over(Session s, boolean won) {
        if (session != s) return;
        if (!plugin.isEnabled()) { end(s, null); return; }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (session != s) return;
            if (!won) {
                for (Player p : online(s)) p.sendTitle("§c레이드 실패", "§7" + s.section + "구간 · " + SECTION[s.section], 5, 50, 10);
                end(s, "§c" + s.section + "구간에서 실패했습니다. §7소원의 비석에서 다시 도전할 수 있습니다.");
                return;
            }
            raise(s);
            s.clear = Math.max(3, ci("clear-seconds")) * 20;
        });
    }

    private void end(Session s, String message) {
        if (session == s) session = null;
        if (s.voting()) voteHudEnd(s, false);
        for (Player p : online(s)) {
            sorrow.unGhost(p);
            if (message != null) say(p, message);
            if (here(p.getWorld()) && !p.isDead()) sorrow.goHome(p);   // the dead respawn at home
        }
        s.members.clear();
    }

    /** Everybody who fell stands again. */
    private void raise(Session s) {
        List<Player> up = standing(s);
        for (Player p : online(s)) {
            if (!s.dead.remove(p.getUniqueId())) continue;
            if (p.isDead()) p.spigot().respawn();
            sorrow.unGhost(p);
            if (!up.isEmpty()) { p.teleport(up.get(0).getLocation()); p.setFallDistance(0); }
        }
        s.dead.clear();
        s.deathAt.clear();
    }

    /** AhamkaraGate: the mouth is won and 심장런 starts now. null = a test, no party of ours. */
    private List<Player> regroup(List<Player> party) {
        Session s = session;
        if (s == null || s.voting() || party.stream().noneMatch(p -> s.members.contains(p.getUniqueId()))) return null;
        s.section = 2;
        raise(s);
        List<Player> on = online(s);
        on.removeIf(p -> !here(p.getWorld()));
        for (Player p : on) sorrow.heal(p);
        return on;
    }
    /** AhamkaraRewards: the fallen members earn the section too. null = a test, no party of ours. */
    private List<Player> whole(List<Player> party) {
        Session s = session;
        return s == null || s.voting() || party.stream().noneMatch(p -> s.members.contains(p.getUniqueId())) ? null : online(s);
    }

    private void tick() {
        Session s = session;
        if (s == null) return;
        if (s.voting()) { voteTick(s); return; }
        s.t++;
        if (s.clear >= 0) {
            if (s.clear-- == 0) { end(s, "§7소원이 끝나 거주지로 돌아갑니다."); return; }
            if (s.clear % 100 == 0) for (Player p : online(s)) AhamkaraRift.bar(p, "§7" + s.clear / 20 + "초 뒤 거주지로 이동합니다 (/pipilife raid leave 로 바로 이동)");
            return;
        }
        if (s.t % 20 != 0) return;
        List<Player> up = standing(s);
        if (up.isEmpty()) return;
        for (Player p : online(s)) {   // the raid moves between far places: a spectator who is left behind follows
            if (!RaidDeepDark.ghost(p) || p.isDead()) continue;
            Player near = null; double best = 1e18;
            for (Player q : up) { double d = here(p.getWorld()) ? q.getLocation().distanceSquared(p.getLocation()) : 1e17; if (d < best) { best = d; near = q; } }
            if (best > 90 * 90 && near != null) p.teleport(near.getLocation().add(0, 2, 0));
            AhamkaraRift.bar(p, "§7관전 중 · 가까운 동료 §f" + near.getDisplayName() + (s.section == 1 ? " §7· 심장런이 시작될 때 다시 일어섭니다" : ""));
        }
    }

    private void drop(Session s, Player p) {
        if (s.voting()) { noVote(s, p.getDisplayName() + "님이 나갔습니다."); return; }
        sorrow.unGhost(p);
        s.members.remove(p.getUniqueId());
        s.dead.remove(p.getUniqueId());
        s.deathAt.remove(p.getUniqueId());
        if (s.members.isEmpty()) stopFights(s);
        else for (Player q : online(s)) say(q, "§7" + p.getDisplayName() + "님이 레이드에서 나갔습니다.");
    }
    /** Ends whatever still runs; the fights call over(), which no longer finds the session. */
    private void stopFights(Session s) {
        if (session == s) session = null;
        rift.shutdown(); gate.shutdown(); heart.shutdown();
    }

    void shutdown() { Session s = session; if (s != null) { session = null; end(s, null); } current = null; }

    // ------------------------------------------------------------------ /pipilife raid vote | leave | status | stop
    boolean command(Player p, String[] args) {
        Session s = of(p);
        String sub = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "", v = args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : "";
        switch (sub) {
            case "vote", "ready", "unready" -> {
                if (sub.equals("ready") || v.equals("yes") || v.equals("y") || v.equals("찬성")) castVote(p, true);
                else if (sub.equals("unready") || v.equals("no") || v.equals("n") || v.equals("반대")) castVote(p, false);
                else say(p, "/pipilife raid vote yes|no");
            }
            case "leave" -> {
                if (s == null) return true;
                boolean voting = s.voting();
                drop(s, p);
                if (voting) return true;
                if (here(p.getWorld()) && !p.isDead()) sorrow.goHome(p);
                say(p, "레이드에서 나왔습니다.");
            }
            case "stop" -> {
                if (!p.isOp()) { say(p, "§c관리자 전용 명령어입니다."); return true; }
                if (s == null) return true;
                stopFights(s);
                end(s, "§e관리자가 레이드를 종료했습니다.");
            }
            default -> {
                if (s == null) return true;
                List<String> names = new ArrayList<>();
                for (Player q : online(s)) names.add(q.getDisplayName() + (s.dead.contains(q.getUniqueId()) ? "(사망)" : ""));
                say(p, (s.voting() ? "입장 투표 중" : s.section + "구간 " + (s.clear >= 0 ? "완료" : "전투 중")) + " · " + String.join(", ", names) + " §8· /pipilife raid leave 로 나가기");
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ death, spectating, leaving
    @EventHandler(priority = EventPriority.MONITOR)
    public void death(PlayerDeathEvent e) {
        Player p = e.getEntity();
        Session s = of(p);
        if (s == null) return;
        if (s.voting()) { noVote(s, p.getDisplayName() + "님이 쓰러졌습니다."); return; }
        if (!here(p.getWorld())) return;
        s.dead.add(p.getUniqueId());
        s.deathAt.put(p.getUniqueId(), p.getLocation().clone());
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline() && p.isDead()) p.spigot().respawn(); }, 30L);
    }

    /** Called by PipiLife's respawn handler before the residence fallback. true = the place is set. */
    boolean respawn(PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        Session s = of(p);
        if (s == null || s.voting()) return false;
        List<Player> up = standing(s);
        up.remove(p);
        if (up.isEmpty()) return false;   // nobody left to watch: home, the raid is ending
        Location died = s.deathAt.get(p.getUniqueId()), at = up.get(0).getLocation();
        for (Player q : up) if (died != null && q.getLocation().distanceSquared(died) < at.distanceSquared(died)) at = q.getLocation();
        event.setRespawnLocation(at.clone().add(0, 1, 0));
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline() || p.isDead() || session != s || !s.dead.contains(p.getUniqueId())) return;
            sorrow.makeGhost(p);
            say(p, "§7관전 중입니다. " + (s.section == 1 ? "심장런이 시작될 때 다시 일어섭니다. " : "") + "§8(/pipilife raid leave 로 나가기)");
        });
        return true;
    }

    @EventHandler public void quit(PlayerQuitEvent e) { Session s = of(e.getPlayer()); if (s != null) drop(s, e.getPlayer()); }
    @EventHandler public void changedWorld(PlayerChangedWorldEvent e) { Session s = of(e.getPlayer()); if (s != null && !s.voting() && !here(e.getPlayer().getWorld())) drop(s, e.getPlayer()); }
}
