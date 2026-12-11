package dev.pipi.life;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.boss.DragonBattle;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * 바닐라 엔더 드래곤 끄기 (config end.vanilla-dragon: false, 기본): the End is used as a place (공허의 탑 입구 등), not for the vanilla
 * boss fight. Any vanilla ender dragon in an End world is removed (spawn, chunk load, every 30 s), the battle is marked as already won
 * so it never comes back by itself, and its boss bar is hidden. The 공허의 탑 dragon (tagged, in its own world) is never touched.
 * 엔드 경계 (end.border-radius, 기본 500): no end gateways exist (the dragon was never killed), and a player walking / bridging farther
 * than this from the centre is pushed back inside, so the outer islands and end cities stay out of reach. Creative / spectator are free.
 */
final class EndDragonOff implements Listener {
    private final PipiLife plugin;

    EndDragonOff(PipiLife plugin) {
        this.plugin = plugin;
        plugin.getConfig().addDefault("end.vanilla-dragon", false);
        plugin.getConfig().addDefault("end.border-radius", 500);
        Bukkit.getScheduler().runTaskTimer(plugin, this::sweep, 40, 100);   // every 5 s
    }

    private boolean off() { return !plugin.getConfig().getBoolean("end.vanilla-dragon", false); }
    /** The End: by environment, or by its key / folder name (a hybrid server may report mod dimensions differently). */
    static boolean isEnd(World w) {
        if (w == null) return false;
        if (w.getEnvironment() == World.Environment.THE_END) return true;
        String k = w.getKey().toString(), n = w.getName();
        return k.equals("minecraft:the_end") || n.endsWith("_the_end") || n.endsWith("DIM1");
    }
    private static boolean vanilla(Entity e) { return e != null && e.getType() == org.bukkit.entity.EntityType.ENDER_DRAGON && !e.getScoreboardTags().contains(VoidTower.TAG) && isEnd(e.getWorld()); }

    private void sweep() {
        if (!off()) return;
        for (World w : Bukkit.getWorlds()) {
            if (!isEnd(w)) continue;
            for (Entity d : w.getEntities()) if (vanilla(d)) { d.remove(); plugin.getLogger().info("엔드의 바닐라 엔더 드래곤을 없앴습니다 (" + w.getName() + ")"); }
            try {
                DragonBattle b = w.getEnderDragonBattle();
                if (b != null) {
                    if (!b.hasBeenPreviouslyKilled()) b.setPreviouslyKilled(true);
                    b.getBossBar().setVisible(false);
                    b.getBossBar().removeAll();
                }
            } catch (RuntimeException | LinkageError ignored) { }   // a server without the battle API: removing the dragon is enough
        }
    }

    /** Players beyond end.border-radius from the End centre (0, 0) are put back just inside (the outer islands are off limits). */
    @EventHandler(ignoreCancelled = true)
    public void border(PlayerMoveEvent e) {
        Location to = e.getTo();
        if (to == null || to.getWorld() == null || !isEnd(to.getWorld())) return;
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;
        double r = Math.max(100, plugin.getConfig().getDouble("end.border-radius", 500)), d = Math.hypot(to.getX(), to.getZ());
        if (d <= r) return;
        double k = (r - 3) / d;
        Location back = to.clone(); back.setX(to.getX() * k); back.setZ(to.getZ() * k);
        e.setTo(back);
        p.sendActionBar("§5공허가 더 나아가는 것을 막습니다");
    }

    @EventHandler(ignoreCancelled = true)
    public void borderTeleport(PlayerTeleportEvent e) {
        Location to = e.getTo();
        if (to == null || to.getWorld() == null || !isEnd(to.getWorld())) return;
        if (e.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL && e.getCause() != PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT) return;
        double r = Math.max(100, plugin.getConfig().getDouble("end.border-radius", 500));
        if (Math.hypot(to.getX(), to.getZ()) > r) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void spawn(CreatureSpawnEvent e) { if (off() && vanilla(e.getEntity())) e.setCancelled(true); }

    @EventHandler
    public void load(ChunkLoadEvent e) {
        if (!off() || !isEnd(e.getWorld())) return;
        for (Entity en : e.getChunk().getEntities()) if (vanilla(en)) en.remove();
    }
}
