package dev.pipi.facilities;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * PipiLife equipment and special items as real mod items (no vanilla base item, so no vanilla name/texture leaks).
 * Ids keep the vanilla suffixes (_sword, _pickaxe, _helmet, ...) because the PipiLife plugin recognises gear by its Bukkit name.
 * Stats copy the vanilla item each one replaces: tiers 0-1 iron, 2-4 diamond, 5 netherite.
 */
public final class PipiGear {
    private PipiGear() {}

    static final List<DeferredItem<? extends Item>> BOWS = new ArrayList<>();
    static final List<DeferredItem<? extends Item>> RODS = new ArrayList<>();

    private static final String[] FAMILIES = {"melee", "ranged", "magic"};

    static void register(DeferredRegister.Items items) {
        for (int t = 0; t <= 5; t++) {
            Tier tier = tier(t);
            boolean fire = t == 5;
            items.register("t" + t + "_sword", () -> new PipiSwordItem(tier, props(fire).attributes(SwordItem.createAttributes(tier, 3, -2.4f))));
            BOWS.add(items.register("t" + t + "_bow", () -> new PipiBowItem(props(fire).durability(384))));
            items.register("t" + t + "_staff", () -> new PipiStaffItem(props(fire)));
            Holder<ArmorMaterial> material = t < 2 ? ArmorMaterials.IRON : t < 5 ? ArmorMaterials.DIAMOND : ArmorMaterials.NETHERITE;
            int factor = t < 2 ? 15 : t < 5 ? 33 : 37;
            for (String family : FAMILIES) for (ArmorItem.Type type : ArmorItem.Type.values()) {
                if (type == ArmorItem.Type.BODY) continue;
                items.register("t" + t + "_" + family + "_" + type.getName(),
                    () -> new PipiArmorItem(material, type, props(fire).durability(type.getDurability(factor))));
            }
        }
        items.register("pipi_iron_pickaxe", () -> new PipiPickaxeItem(Tiers.IRON, props(false).attributes(DiggerItem.createAttributes(Tiers.IRON, 1.0f, -2.8f))));
        items.register("pipi_diamond_pickaxe", () -> new PipiPickaxeItem(Tiers.DIAMOND, props(false).attributes(DiggerItem.createAttributes(Tiers.DIAMOND, 1.0f, -2.8f))));
        items.register("pipi_amber_pickaxe", () -> new PipiPickaxeItem(AMBER, props(false).attributes(DiggerItem.createAttributes(AMBER, 1.0f, -2.8f))));
        items.register("pipi_red_jade_pickaxe", () -> new PipiPickaxeItem(RED_JADE, props(false).attributes(DiggerItem.createAttributes(RED_JADE, 1.0f, -2.8f))));
        RODS.add(items.register("pipi_fishing_rod", () -> new PipiFishingRodItem(props(false).durability(64))));
        // special items (logic lives in the PipiLife plugin)
        items.registerSimpleItem("return_stone", new Item.Properties().stacksTo(16));
        items.registerSimpleItem("land_deed", new Item.Properties().stacksTo(1));
        items.registerSimpleItem("level_voucher", new Item.Properties().stacksTo(64));
        items.registerSimpleItem("skillbook_random", new Item.Properties().stacksTo(16));
        for (String accessory : new String[]{"necklace", "earring", "bracelet"})
            items.registerSimpleItem(accessory, new Item.Properties().stacksTo(1));
    }

    /** 호박석 / 홍옥석 곡괭이: 내구도, 채굴 속도, 추가 공격력 (다이아몬드 1561 / 8 / 3). 모루 수리 재료 없음 (수리 키트 사용). */
    private static final Tier AMBER = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2031, 9f, 4f, 10, () -> Ingredient.EMPTY);
    private static final Tier RED_JADE = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2500, 10f, 4f, 10, () -> Ingredient.EMPTY);

    private static Tier tier(int t) { return t < 2 ? Tiers.IRON : t < 5 ? Tiers.DIAMOND : Tiers.NETHERITE; }

    private static Item.Properties props(boolean fireResistant) {
        Item.Properties p = new Item.Properties();
        return fireResistant ? p.fireResistant() : p;
    }

    /** 삐삐서버 검 (swings, blocks-breaking speed and attack attributes like a vanilla sword of the same tier). */
    public static final class PipiSwordItem extends SwordItem {
        PipiSwordItem(Tier tier, Item.Properties properties) { super(tier, properties); }
    }

    /** 삐삐서버 활: vanilla draw / release (the Bukkit shoot-bow event still fires), its own pull models. */
    public static final class PipiBowItem extends BowItem {
        PipiBowItem(Item.Properties properties) { super(properties.stacksTo(1)); }
    }

    /** 삐삐서버 지팡이: no vanilla use action; PipiLife casts the mage skills from clicks. */
    public static final class PipiStaffItem extends Item {
        PipiStaffItem(Item.Properties properties) { super(properties.stacksTo(1)); }
    }

    public static final class PipiPickaxeItem extends PickaxeItem {
        PipiPickaxeItem(Tier tier, Item.Properties properties) { super(tier, properties); }
    }

    /** 삐삐서버 방어구: vanilla iron/diamond/netherite protection; the worn look comes from PipiTravel (smith_catalog). */
    public static final class PipiArmorItem extends ArmorItem {
        PipiArmorItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Item.Properties properties) { super(material, type, properties); }
    }

    public static final class PipiFishingRodItem extends FishingRodItem {
        PipiFishingRodItem(Item.Properties properties) { super(properties); }
    }
}
