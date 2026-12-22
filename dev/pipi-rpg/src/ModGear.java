package dev.pipi.life;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.ChatColor;
import org.bukkit.Material;

/**
 * Gear as PipiFacilities mod items (PipiGear): t&lt;n&gt;_sword / _bow / _staff, t&lt;n&gt;_&lt;melee|ranged|magic&gt;_&lt;helmet|chestplate|leggings|boots&gt;,
 * pipi_iron_pickaxe, pipi_diamond_pickaxe, pipi_amber_pickaxe, pipi_red_jade_pickaxe, pipi_fishing_rod.
 * {@link #base} maps a mod gear type back to the vanilla type it replaces so all existing gear logic (job, family, slot, rank,
 * enchant target, 계승 kind) keeps working unchanged; {@link #mod} picks the mod type for a recipe's vanilla type + label.
 */
final class ModGear {
    private ModGear() {}

    private static final String PREFIX = "PIPIFACILITIES_";
    private static final Pattern TIERED = Pattern.compile("^T([0-5])_(.+)$");
    private static final Pattern LABEL_TIER = Pattern.compile("^([0-5])티어");

    static boolean isMod(Material m) { return m != null && m.name().startsWith(PREFIX); }

    /** The vanilla material a mod gear type replaces (e.g. PIPIFACILITIES_T3_SWORD -> DIAMOND_SWORD); any other material unchanged. */
    static Material base(Material m) {
        if (!isMod(m)) return m;
        String id = m.name().substring(PREFIX.length());
        Matcher t = TIERED.matcher(id);
        if (t.matches()) {
            int tier = Integer.parseInt(t.group(1));
            String rest = t.group(2), metal = tier < 2 ? "IRON_" : tier < 5 ? "DIAMOND_" : "NETHERITE_";
            switch (rest) {
                case "SWORD": return Material.valueOf(metal + "SWORD");
                case "BOW": return Material.BOW;
                case "STAFF": return Material.BLAZE_ROD;
                default: {
                    int cut = rest.indexOf('_');
                    if (cut > 0) {
                        Material armour = Material.matchMaterial(metal + rest.substring(cut + 1));
                        if (armour != null) return armour;
                    }
                    return m;
                }
            }
        }
        return switch (id) {
            case "PIPI_IRON_PICKAXE" -> Material.IRON_PICKAXE;
            case "PIPI_DIAMOND_PICKAXE" -> Material.DIAMOND_PICKAXE;
            case "PIPI_AMBER_PICKAXE", "PIPI_RED_JADE_PICKAXE" -> Material.NETHERITE_PICKAXE;
            case "PIPI_FISHING_ROD" -> Material.FISHING_ROD;
            default -> m;
        };
    }

    /** Mod gear id for a vanilla recipe type and its label ("3티어 검", "2티어 마법 투구", "철 곡괭이"), or null. */
    static String idFor(Material vanilla, String label) {
        if (vanilla == null) return null;
        String plain = label == null ? "" : ChatColor.stripColor(label).trim();
        String name = vanilla.name();
        Matcher lt = LABEL_TIER.matcher(plain);
        int tier = lt.find() ? Integer.parseInt(lt.group(1)) : name.startsWith("NETHERITE_") ? 5 : name.startsWith("DIAMOND_") ? 2 : 0;
        if (name.endsWith("_SWORD")) return "t" + tier + "_sword";
        if (vanilla == Material.BOW) return "t" + tier + "_bow";
        if (vanilla == Material.BLAZE_ROD) return "t" + tier + "_staff";
        if (name.endsWith("_PICKAXE") && plain.startsWith("호박석")) return "pipi_amber_pickaxe";
        if (name.endsWith("_PICKAXE") && plain.startsWith("홍옥석")) return "pipi_red_jade_pickaxe";
        if (vanilla == Material.IRON_PICKAXE) return "pipi_iron_pickaxe";
        if (vanilla == Material.DIAMOND_PICKAXE) return "pipi_diamond_pickaxe";
        if (vanilla == Material.FISHING_ROD) return "pipi_fishing_rod";
        Matcher a = Pattern.compile("^(IRON|DIAMOND|NETHERITE)_(HELMET|CHESTPLATE|LEGGINGS|BOOTS)$").matcher(name);
        if (a.matches()) {
            String family = plain.contains("원거리") ? "ranged" : plain.contains("마법") ? "magic" : "melee";
            return "t" + tier + "_" + family + "_" + a.group(2).toLowerCase(Locale.ROOT);
        }
        return null;
    }

    /** Forge catalog label of a weapon / armour mod type ("3티어 검", "2티어 마법 각반"); null for tools and anything else. */
    static String labelFor(Material m) {
        if (!isMod(m)) return null;
        String id = m.name().substring(PREFIX.length());
        Matcher t = TIERED.matcher(id);
        if (!t.matches()) return null;
        String tier = t.group(1) + "티어 ", rest = t.group(2);
        switch (rest) {
            case "SWORD": return tier + "검";
            case "BOW": return tier + "활";
            case "STAFF": return tier + "지팡이";
            default: break;
        }
        String[] parts = rest.split("_");
        if (parts.length != 2) return null;
        String family = switch (parts[0]) { case "MELEE" -> "근거리"; case "RANGED" -> "원거리"; case "MAGIC" -> "마법"; default -> null; };
        String piece = switch (parts[1]) { case "HELMET" -> "투구"; case "CHESTPLATE" -> "갑옷"; case "LEGGINGS" -> "각반"; case "BOOTS" -> "신발"; default -> null; };
        return family == null || piece == null ? null : tier + family + " " + piece;
    }

    /** The mod material for a vanilla gear type + label; the vanilla type itself when there is none (or the mod is missing). */
    static Material mod(Material vanilla, String label) {
        if (isMod(vanilla)) return vanilla;
        String id = idFor(vanilla, label);
        Material m = id == null ? null : ModItems.byIdOrNull(id);
        return m != null ? m : vanilla;
    }
}
