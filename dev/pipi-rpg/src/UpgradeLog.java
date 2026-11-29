package dev.pipi.life;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.bukkit.entity.Player;

/**
 * 강화 기록: every 강화 attempt appends one line to plugins/PipiLife/upgrade-log.csv
 *   시각,아이디,닉네임,장비,종류(무기|방어구),강화 전,강화 후,확률(%),뽑은 수(0~999),결과(성공|실패),축복 전(%),축복 후(%)
 * /pipilife upgradelog [플레이어] (op): attempts / successes / actual rate per shown success chance, plus the expected rate.
 */
final class UpgradeLog {
    private static final String HEADER = "시각,아이디,닉네임,장비,종류,강화 전,강화 후,확률(%),뽑은 수,결과,축복 전(%),축복 후(%)";
    private final PipiLife plugin;
    private final File file;

    UpgradeLog(PipiLife plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "upgrade-log.csv");
    }

    private static String clean(String s) { return s == null ? "" : s.replaceAll("§.", "").replace(",", " ").replace("\n", " ").trim(); }

    void record(Player p, String item, boolean armor, int level, int next, int chanceTenths, int roll, boolean success, int gauge, int nextGauge) {
        String line = String.join(",", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")), p.getName(),
            clean(p.getDisplayName()), clean(item), armor ? "방어구" : "무기", Integer.toString(level), Integer.toString(next),
            TownSystems.percentText(chanceTenths).replace("%", ""), Integer.toString(roll), success ? "성공" : "실패",
            Integer.toString(gauge), Integer.toString(nextGauge));
        try {
            if (!file.isFile()) Files.writeString(file.toPath(), "﻿" + HEADER + "\n", StandardCharsets.UTF_8);   // BOM: Excel opens Korean correctly
            Files.writeString(file.toPath(), line + "\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        } catch (IOException ex) {
            plugin.getLogger().warning("강화 기록 저장 실패: " + ex.getMessage());
        }
        plugin.getLogger().info("[강화] " + p.getName() + " " + clean(item) + " +" + level + " -> +" + next + " · 확률 " + TownSystems.percentText(chanceTenths)
            + " · 뽑은 수 " + roll + " · " + (success ? "성공" : "실패"));
    }

    /** op summary: per shown chance, attempts / successes / actual %. */
    boolean command(Player p, String[] args) {
        if (!p.isOp()) return true;
        if (!file.isFile()) { p.sendMessage("§7아직 강화 기록이 없습니다."); return true; }
        String who = args.length > 1 ? args[1] : null;
        TreeMap<Double, int[]> by = new TreeMap<>(Comparator.reverseOrder());
        int total = 0, ok = 0, guaranteed = 0;
        try {
            for (String raw : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                String[] c = raw.replace("﻿", "").split(",", -1);
                if (c.length < 12 || c[0].startsWith("시각")) continue;
                if (who != null && !c[1].equalsIgnoreCase(who) && !c[2].equalsIgnoreCase(who)) continue;
                double chance;
                try { chance = Double.parseDouble(c[7]); } catch (NumberFormatException ex) { continue; }
                boolean s = c[9].equals("성공");
                if (chance >= 100) { guaranteed++; continue; }   // 축복 100% 확정 강화는 확률 계산에서 뺀다
                int[] v = by.computeIfAbsent(chance, k -> new int[2]);
                v[0]++; if (s) v[1]++;
                total++; if (s) ok++;
            }
        } catch (IOException ex) { p.sendMessage("§c기록을 읽지 못했습니다: " + ex.getMessage()); return true; }
        p.sendMessage("§6[강화 기록] §f" + (who == null ? "전체" : who) + " · 시도 " + total + "번 · 성공 " + ok + "번" + (guaranteed > 0 ? " §7(축복 확정 " + guaranteed + "번 제외)" : ""));
        double expected = 0;
        for (var e : by.entrySet()) {
            int n = e.getValue()[0], s = e.getValue()[1];
            expected += n * e.getKey() / 100.0;
            p.sendMessage("§7확률 §e" + fmt(e.getKey()) + "% §7· 시도 §f" + n + " §7· 성공 §f" + s + " §7· 실제 §" + (s * 100.0 / n < e.getKey() - 15 ? "c" : "a") + fmt(s * 100.0 / n) + "%");
        }
        if (total > 0) p.sendMessage("§7기대 성공 횟수 §f" + fmt(expected) + "번 §7/ 실제 §f" + ok + "번 §8(기록 파일: plugins/PipiLife/upgrade-log.csv)");
        return true;
    }

    private static String fmt(double d) { return d == Math.rint(d) ? Long.toString((long) d) : String.format(Locale.ROOT, "%.1f", d); }
}
