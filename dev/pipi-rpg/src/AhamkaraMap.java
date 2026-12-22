package dev.pipi.life;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * 세 번째 레이드 아함카라의 맵 (world {@link #WORLD}). 블록은 dev/art/ahamkara/map.mjs 가 만들고 ahamkara_map.bin.gz 로 담긴다
 * (node dev/art/make-ahamkara-map.mjs check / save). 여기서는 읽어서 놓기만 한다: /pipilife maps buildahamkara, 틱당 {@link #SLICE_MS}ms.
 *   tower (0, 0): 우물과 시작 바닥(y 48) · 붉은 방(서) / 푸른 방(동) 1층 y 60, 2층 y 100 · 합류 층 y 150
 *   maw   (0, 400): 용의 입속 · 심장방 · 심장런 · 소원 제단
 *   rift  (400, 0): 소원의 틈. 낙하 뒤 떠 있는 바위를 건너 마지막 전투로 돌아가는 곳
 *   within (0, -400): 심장 속. 시간이 끝난 운반자가 갇혀 싸우고 구슬로 바깥 시간을 늘리는 방
 */
final class AhamkaraMap {
    static final String WORLD = "pipi_ahamkara";
    private static final String FILE = "ahamkara_map.bin.gz";
    private static final long SLICE_MS = 20;
    private static final String FLAT = """
        {"biome":"minecraft:crimson_forest","layers":[{"block":"minecraft:bedrock","height":1}],
        "features":false,"lakes":false,"structure_overrides":[]}
        """;
    /** 둘러보기 위치: x, y, z, yaw */
    static final Map<String, double[]> VISIT = Map.ofEntries(
        Map.entry("ahamkara", new double[]{.5, 49, 16.5, 180}),       // 시작 바닥
        Map.entry("ahamkara-red", new double[]{-49.5, 61, .5, -90}),  // 붉은 방 1층
        Map.entry("ahamkara-blue", new double[]{50.5, 61, .5, 90}),   // 푸른 방 1층
        Map.entry("ahamkara-red2", new double[]{-49.5, 101, .5, -90}),
        Map.entry("ahamkara-blue2", new double[]{50.5, 101, .5, 90}),
        Map.entry("ahamkara-top", new double[]{.5, 151, -33.5, 0}),   // 합류 층
        Map.entry("ahamkara-maw", new double[]{.5, 71, 364.5, 0}),    // 입속
        Map.entry("ahamkara-run", new double[]{.5, 63, 422.5, 0}),    // 심장런 출발
        Map.entry("ahamkara-altar", new double[]{118.5, 89, 522.5, 90}),
        Map.entry("ahamkara-garden", new double[]{208.5, 85, 508.5, 30}),  // 뜰
        Map.entry("ahamkara-inside", new double[]{.5, 63, -391.5, 180}), // 심장 속
        Map.entry("ahamkara-rift", new double[]{425.5, 59, .5, 0}));     // 소원의 틈

    record Region(String name, int[] lo, int[] size, String[] palette, short[] runs) {}

    private final PipiLife plugin;
    private boolean building;

    AhamkaraMap(PipiLife plugin) { this.plugin = plugin; }

    static List<Region> read(InputStream raw) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw), 1 << 16))) {
            List<Region> out = new ArrayList<>();
            for (int n = in.readInt(); n > 0; n--) {
                String name = in.readUTF();
                int[] lo = {in.readInt(), in.readInt(), in.readInt()}, size = {in.readInt(), in.readInt(), in.readInt()};
                String[] palette = new String[in.readInt()];
                for (int i = 0; i < palette.length; i++) palette[i] = in.readUTF();
                short[] runs = new short[in.readInt() * 2];
                for (int i = 0; i < runs.length; i++) runs[i] = in.readShort();
                out.add(new Region(name, lo, size, palette, runs));
            }
            return out;
        }
    }

    private static boolean onDisk() { return new File(Bukkit.getWorldContainer(), WORLD + "/level.dat").isFile(); }

    World open() {
        World loaded = Bukkit.getWorld(WORLD);
        if (loaded != null) return loaded;
        if (!onDisk()) return null;
        World w = Bukkit.createWorld(new WorldCreator(WORLD));
        if (w != null) SorrowMap.rules(w);
        return w;
    }

    Location visit(String place) {
        double[] v = VISIT.get(place);
        World w = v == null || building ? null : open();
        return w == null ? null : new Location(w, v[0], v[1], v[2], (float) v[3], 0);
    }

    boolean building() { return building; }

    void build(Player player) {
        if (building) { player.sendMessage("아함카라 맵을 만드는 중입니다."); return; }
        boolean had = Bukkit.getWorld(WORLD) != null || onDisk();
        if (!had && new File(Bukkit.getWorldContainer(), WORLD).exists()) {
            player.sendMessage("§c" + WORLD + " 폴더가 있지만 월드가 아닙니다. 폴더를 확인한 뒤 다시 실행하세요.");
            return;
        }
        final List<Region> regions;
        final List<BlockData[]> palettes = new ArrayList<>();
        try (InputStream in = plugin.getResource(FILE)) {
            if (in == null) { player.sendMessage("§c맵 파일이 플러그인에 없습니다."); return; }
            regions = read(in);
            for (Region r : regions) {
                BlockData[] p = new BlockData[r.palette().length];
                for (int i = 0; i < p.length; i++) p[i] = Bukkit.createBlockData(r.palette()[i]);
                palettes.add(p);
            }
        } catch (IOException | IllegalArgumentException ex) {
            plugin.getLogger().severe("ahamkara map: " + ex);
            player.sendMessage("§c맵 파일을 읽지 못했습니다. 콘솔을 확인하세요.");
            return;
        }
        building = true;
        World world = had ? open() : Bukkit.createWorld(new WorldCreator(WORLD).type(WorldType.FLAT).generatorSettings(FLAT).generateStructures(false));
        if (world == null) { building = false; player.sendMessage("§c월드를 열지 못했습니다."); return; }
        SorrowMap.rules(world);
        world.setSpawnLocation(0, 49, 16);
        long total = 0;
        for (Region r : regions) total += (long) r.size()[0] * r.size()[1] * r.size()[2];
        final long cells = total;
        final UUID who = player.getUniqueId();
        player.sendMessage("§e아함카라 맵 생성 시작. §7끝날 때까지 서버를 끄지 마세요.");
        new BukkitRunnable() {
            private int region, run, used;      // position inside the run list
            private long at, done;              // cell inside the region, cells finished in all
            private int lastPct;
            private void say(String text) { Player p = Bukkit.getPlayer(who); if (p != null) p.sendMessage(text); }
            @Override public void run() {
                try {
                    long end = System.nanoTime() + SLICE_MS * 1_000_000L;
                    while (region < regions.size()) {
                        Region r = regions.get(region);
                        if (run >= r.runs().length) { region++; run = used = 0; at = 0; continue; }
                        int id = r.runs()[run] & 0xFFFF, len = r.runs()[run + 1] & 0xFFFF;
                        if (id == 0 && !had) { at += len - used; done += len - used; used = 0; run += 2; continue; }   // 새 월드는 이미 비어 있다
                        BlockData data = palettes.get(region)[id];
                        int nx = r.size()[0], nz = r.size()[2];
                        while (used < len) {
                            Block b = world.getBlockAt((int) (at % nx) + r.lo()[0], (int) (at / nx / nz) + r.lo()[1], (int) (at / nx % nz) + r.lo()[2]);
                            if (id != 0 || !b.getType().isAir()) b.setBlockData(data, false);
                            used++; at++; done++;
                            if ((used & 63) == 0 && System.nanoTime() > end) { progress(); return; }
                        }
                        used = 0;
                        run += 2;
                        if (System.nanoTime() > end) { progress(); return; }
                    }
                    world.save();
                    say("§a아함카라 맵 완성. §7/pipilife maps visit ahamkara (-red · -blue · -red2 · -blue2 · -top · -maw · -run · -garden · -altar · -inside · -rift)");
                } catch (RuntimeException ex) {
                    plugin.getLogger().log(java.util.logging.Level.SEVERE, "ahamkara build failed", ex);
                    say("§c맵 생성 중 오류가 발생했습니다. 콘솔을 확인하세요.");
                }
                building = false;
                cancel();
            }
            private void progress() {
                int pct = (int) (done * 100 / Math.max(1, cells));
                if (pct / 20 != lastPct / 20) say("§7아함카라 맵 진행 " + pct + "%");
                lastPct = pct;
            }
        }.runTaskTimer(plugin, 1, 1);
    }
}
