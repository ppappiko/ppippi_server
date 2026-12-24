package dev.pipi.life;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

/**
 * 지하 도박장 building: a shabby warehouse on the south-east corner of pipi_town and the hall below it, pasted into the finished
 * town from casino.json (dev/art/town/casino.mjs). Built once (data flag town-casino-3; a new number builds it anew over the old one); /pipilife casino build pastes it again.
 */
final class CasinoHall {
    static final String FLAG = "town-casino-3";
    private CasinoHall() {}

    /** Null when nothing was done. */
    static String build(PipiLife plugin, World world, boolean force) {
        if (world == null) return "마을 월드를 찾지 못했습니다.";
        if (!force && plugin.data().getBoolean(FLAG)) return null;
        JsonObject root;
        try (var in = plugin.getResource("casino.json")) {
            if (in == null) return "도박장 데이터(casino.json)를 찾지 못했습니다.";
            root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception ex) { return "도박장 데이터를 읽지 못했습니다: " + ex; }
        JsonArray names = root.getAsJsonArray("palette"), runs = root.getAsJsonArray("runs");
        BlockData[] pal = new BlockData[names.size()];
        int bad = 0;
        for (int i = 0; i < pal.length; i++) {
            try { pal[i] = Bukkit.createBlockData(names.get(i).getAsString()); }
            catch (IllegalArgumentException ex) { bad++; plugin.getLogger().warning("도박장: 알 수 없는 블록 " + names.get(i).getAsString()); }
        }
        for (int y = 64; y <= 74; y++) for (int z = 47; z <= 60; z++) for (int x = 73; x <= 89; x++) world.getBlockAt(x, y, z).setType(Material.AIR, false);
        int placed = 0;
        for (int i = 0; i + 4 < runs.size(); i += 5) {
            BlockData data = pal[runs.get(i + 4).getAsInt()];
            if (data == null) continue;
            int x = runs.get(i).getAsInt(), y = runs.get(i + 1).getAsInt(), z = runs.get(i + 2).getAsInt(), n = runs.get(i + 3).getAsInt();
            for (int k = 0; k < n; k++) { world.getBlockAt(x + k, y, z).setBlockData(data, false); placed++; }
        }
        plugin.data().set(FLAG, true);
        plugin.saveData();
        return "지하 도박장 완성: 블록 " + placed + "개" + (bad > 0 ? " (알 수 없는 블록 종류 " + bad + "개 건너뜀)" : "");
    }
}
