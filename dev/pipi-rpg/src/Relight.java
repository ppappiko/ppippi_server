package dev.pipi.life;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * 숨은 조명 (op): /pipilife maps relight [반경 48] [간격 6] [밝기 15] lights the floors around the player with invisible
 * LIGHT blocks: on a grid (world coordinates, so running it twice never doubles up) every floor within 15 blocks above / below the
 * player that has two free blocks over it gets a light 2 blocks up. Caves and halls with several levels get one per level.
 * /pipilife maps unlight [반경 48] removes every LIGHT block in that area (same height window). Spread over ticks (no lag spike).
 */
final class Relight {
    private Relight() {}

    static String run(PipiLife plugin, Player player, String[] args) {
        boolean remove = args[1].equalsIgnoreCase("unlight");
        int radius, spacing, level;
        try {
            radius = Math.clamp(args.length > 2 ? Integer.parseInt(args[2]) : 48, 4, 160);
            spacing = Math.clamp(args.length > 3 ? Integer.parseInt(args[3]) : 6, 3, 16);
            level = Math.clamp(args.length > 4 ? Integer.parseInt(args[4]) : 15, 1, 15);
        } catch (NumberFormatException ex) {
            return "§c/pipilife maps relight [반경 4~160] [간격 3~16] [밝기 1~15] · /pipilife maps unlight [반경]";
        }
        World w = player.getWorld();
        Location c = player.getLocation();
        int cx = c.getBlockX(), cy = c.getBlockY(), cz = c.getBlockZ();
        int step = remove ? 1 : spacing;
        List<int[]> cols = new ArrayList<>();
        for (int x = cx - radius; x <= cx + radius; x++) for (int z = cz - radius; z <= cz + radius; z++) {
            if (!remove && (Math.floorMod(x, step) != 0 || Math.floorMod(z, step) != 0)) continue;
            if ((x - cx) * (x - cx) + (z - cz) * (z - cz) > radius * radius) continue;
            cols.add(new int[]{x, z});
        }
        int top = Math.min(w.getMaxHeight() - 1, cy + 15), bottom = Math.max(w.getMinHeight() + 1, cy - 15);
        var light = Material.LIGHT.createBlockData();
        if (light instanceof Levelled lv) lv.setLevel(level);
        int perTick = remove ? 600 : 300;
        new BukkitRunnable() {
            int i, done;
            @Override public void run() {
                if (!player.isOnline()) { cancel(); return; }
                for (int n = 0; n < perTick && i < cols.size(); n++, i++) {
                    int x = cols.get(i)[0], z = cols.get(i)[1];
                    if (remove) {
                        for (int y = bottom; y <= top; y++) { Block b = w.getBlockAt(x, y, z); if (b.getType() == Material.LIGHT) { b.setType(Material.AIR, false); done++; } }
                        continue;
                    }
                    for (int y = top - 2; y >= bottom; y--) {
                        Block floor = w.getBlockAt(x, y, z);
                        if (!floor.getType().isSolid()) continue;
                        Block a1 = floor.getRelative(0, 1, 0), a2 = floor.getRelative(0, 2, 0);
                        if (!a1.getType().isAir() || !a2.getType().isAir()) continue;
                        a2.setBlockData(light, false);
                        done++;
                        y -= 3;   // the next floor below needs its own headroom
                    }
                }
                if (i < cols.size()) return;
                cancel();
                player.sendMessage(remove ? "§a숨은 조명 " + done + "개를 지웠습니다." : "§a숨은 조명 " + done + "개를 설치했습니다. §7(반경 " + radius + " · 간격 " + spacing + " · 밝기 " + level + ", 되돌리기: /pipilife maps unlight " + radius + ")");
            }
        }.runTaskTimer(plugin, 1, 1);
        return "§e" + (remove ? "숨은 조명 지우는 중" : "숨은 조명 설치 중") + "… §7(" + cols.size() + "칸 · 높이 " + bottom + "~" + top + ")";
    }
}
