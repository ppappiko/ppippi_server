package dev.pipi.life;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;

/**
 * This server saves entities with setPersistent(false) all the same. An effect or raid foe whose chunk unloads before it is removed comes
 * back from the chunk file later and nothing moves or removes it any more. This takes such copies away: when their chunk loads (every
 * world, short effects only) and every 2 seconds in the Ahamkara world (its effects, foes and dragon as well).
 */
final class EffectSweep implements Listener {
    /** effects that live a few seconds at most, so one read from a file is always a leftover */
    private static final Set<String> SHORT = Set.of("pipi_skill_fx", "pipi_dmg_num", "pipi_hit_fx", "pipi_mob_health");
    private static final int OLD = 400;      // ticks; no skill effect lives longer than 260

    private final PipiLife plugin;
    private final AhamkaraMobs mobs;
    private final AhamkaraGate gate;

    EffectSweep(PipiLife plugin, AhamkaraMobs mobs, AhamkaraGate gate) {
        this.plugin = plugin; this.mobs = mobs; this.gate = gate;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            World w = Bukkit.getWorld(AhamkaraMap.WORLD);
            if (w != null && !w.getPlayers().isEmpty()) sweep(w.getEntities(), true, false);
        }, 40, 40);
    }

    @EventHandler public void load(EntitiesLoadEvent e) { sweep(e.getEntities(), e.getWorld().getName().equals(AhamkaraMap.WORLD), true); }

    private void sweep(Collection<Entity> all, boolean ahamkara, boolean fromFile) {
        int n = 0;
        for (Entity e : List.copyOf(all)) if (stale(e, ahamkara, fromFile)) { e.remove(); n++; }
        if (n > 0 && ahamkara) plugin.getLogger().info("아함카라 월드에 남아 있던 이펙트와 몬스터 " + n + "개 정리");
    }

    private boolean stale(Entity e, boolean ahamkara, boolean fromFile) {
        if (e instanceof Player) return false;
        Set<String> tags = e.getScoreboardTags();
        if (fromFile && e instanceof Display && !Collections.disjoint(tags, SHORT)) return true;
        if (!ahamkara) return false;
        for (String t : tags) if (t.startsWith("pipi_ahamkara")) return !WardenFx.live(e) && !mobs.live(e) && (gate == null || !gate.live(e));
        return e instanceof Display && tags.isEmpty() && (fromFile || e.getTicksLived() > OLD);   // skill effects saved before they had a tag; the map itself has no displays
    }
}
