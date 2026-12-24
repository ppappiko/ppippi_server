package dev.pipi.life;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

/**
 * One look for every raid boss: the PipiTravel boss bar of 심연의 감시자 워든 (RaidHud, hidden chat line PIPI_BOSS).
 * A fight keeps its Bukkit bar as the list of viewers (and as the fallback without the mod) and calls {@link #show} whenever it
 * likes; whoever leaves that bar gets PIPI_BOSS_END by itself.
 */
final class RaidBar {
    private RaidBar() {}

    private record Sent(String text, long at) {}
    private static final Map<BossBar, String> BARS = new IdentityHashMap<>();
    private static final Map<Player, Sent> SEEN = new HashMap<>();
    private static long now;

    static void start(PipiLife plugin) { Bukkit.getScheduler().runTaskTimer(plugin, RaidBar::tick, 4, 4); }

    /** Boss health; label = the small line under the bar (may be empty), icon = PipiFacilities item id of the emblem. */
    static void show(BossBar bar, String name, double hp, double max, String label, String icon) {
        put(bar, name, (long) Math.ceil(Math.max(0, hp)), (long) Math.ceil(Math.max(1, max)), label, icon, "");
    }
    /** No boss to hit yet: the same bar filled by progress (0~1). */
    static void progress(BossBar bar, String name, double part, String label, String icon) {
        put(bar, name, Math.round(Math.clamp(part, 0, 1) * 1000), 1000, label, icon, "p");
    }
    private static void put(BossBar bar, String name, long hp, long max, String label, String icon, String mode) {
        if (bar != null) BARS.put(bar, line(name, hp, max, label, icon, mode));
    }
    /** name|hp|max|gates|released|locked|label|rage|icon|mode */
    static String line(String name, long hp, long max, String label, String icon, String mode) {
        return "PIPI_BOSS:" + name.replace('|', '/') + "|" + hp + "|" + max + "||0|0|" + label.replace('|', '/') + "|-1|" + icon + "|" + mode;
    }

    private static void tick() {
        now += 4;
        if (BARS.isEmpty() && SEEN.isEmpty()) return;
        Set<Player> on = new HashSet<>();
        for (Iterator<Map.Entry<BossBar, String>> it = BARS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            boolean any = false;
            for (Player p : e.getKey().getPlayers()) {
                if (!p.isOnline()) continue;
                any = true;
                on.add(p);
                Sent last = SEEN.get(p);
                if (last != null && last.text().equals(e.getValue()) && now - last.at() < 100) continue;   // again every 5 s in case a line got lost
                p.sendMessage(e.getValue());
                SEEN.put(p, new Sent(e.getValue(), now));
            }
            if (!any) it.remove();
        }
        SEEN.keySet().removeIf(p -> { if (on.contains(p)) return false; if (p.isOnline()) p.sendMessage("PIPI_BOSS_END"); return true; });
    }
}
