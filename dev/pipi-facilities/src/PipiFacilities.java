package dev.pipi.facilities;

import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

@Mod("pipifacilities")
public final class PipiFacilities {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("pipifacilities");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("pipifacilities");
    /** 크리에이티브 탭 "삐삐서버": every PipiFacilities item (not the fx_ effect models) in one place to take out easily. */
    private static final DeferredRegister<net.minecraft.world.item.CreativeModeTab> TABS =
        DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, "pipifacilities");
    static {
        TABS.register("pipi", () -> net.minecraft.world.item.CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.literal("삐삐서버"))
            .icon(() -> ITEMS.getEntries().stream().filter(e -> e.getId().getPath().equals("warden_soul_stone")).findFirst()
                .map(e -> new net.minecraft.world.item.ItemStack(e.get())).orElse(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ECHO_SHARD)))
            .displayItems((params, out) -> { for (var e : ITEMS.getEntries()) if (!e.getId().getPath().startsWith("fx_")) out.accept(e.get()); })
            .build());
    }
    /** Plain stackable custom materials (no vanilla behaviour; the plugin owns their logic). */
    private static final String[] MATERIALS = {
        "plank", "steel", "reinforced_plank", "coated_plank", "blue_diamond", "refined_diamond",
        "iron_core", "diamond_core", "gold_core", "blueprint_paper", "repair_kit",
        "basic_trap", "iron_trap", "diamond_trap", "fish_feed", "river_fish", "straw", "pet_carrot", "raw_salmon", "amber_core", "advanced_blueprint_paper",
        "warden_soul_stone", "sorrow_soul_stone", "amber", "amber_ingot", "redwood_log", "redwood_plank", "cabbage", "vitality_crystal", "amber_trap",
        "salt", "sugar", "pepper", "soy_sauce", "hearty_salmon_stew", "hearty_carrot_soup", "hearty_veggie_salad", "failed_dish",
        "station_farm", "station_carrot_farm", "station_potato_farm", "station_cabbage_farm", "station_mine", "station_diamond_mine",
        "station_amber_quarry", "station_gold_mine", "station_lumber", "station_redwood_lumber", "station_ranch",
        "wool", "hide", "milk", "red_jade", "chili",
        // 5티어 (홍옥석)
        "red_jade_ingot", "courage_crystal", "redwood_reinforced_plank", "red_jade_trap", "ahamkara_soul_stone", "station_red_jade_quarry", "station_chili_farm", "station_transport_box", "station_search_camp"
    };
    public PipiFacilities(IEventBus bus) { PipiPets.init(bus);
        for (String id : new String[]{"craft","farm","carrot_farm","potato_farm","lumber","mine","gold_mine","diamond_mine","feeder","pet_storage","research","pet_market","amber_quarry","cabbage_farm","redwood_lumber","cooking_table","ranch","red_jade_quarry","chili_farm","fishing_camp","search_camp","transport_box"}) {
            BLOCKS.register(id, () -> new FacilityBlock(BlockBehaviour.Properties.of().strength(1.5f).noOcclusion()
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
            ITEMS.registerSimpleItem(id + "_blueprint", new Item.Properties().stacksTo(64));
        }
        for (String id : MATERIALS)
            ITEMS.registerSimpleItem(id, new Item.Properties().stacksTo(64));
        // 레이드 스킬북 (PipiLife ClassSkills): one item per learnable skill, texture = the skill icon; right-click teaches it
        for (String id : new String[]{"w_heavy", "a_shotgun", "m_hammer", "w_iai", "a_gale", "m_bow", "w_thrust", "w_fort", "w_meteor", "a_tiger", "a_turtle", "a_dragon", "m_mrain", "m_spear", "m_reset"})
            ITEMS.registerSimpleItem("skillbook_" + id, new Item.Properties().stacksTo(16));
        ITEMS.registerSimpleItem("club", new Item.Properties().stacksTo(1).durability(30));
        ITEMS.registerSimpleItem("iron_club", new Item.Properties().stacksTo(1).durability(30));
        ITEMS.registerSimpleItem("diamond_club", new Item.Properties().stacksTo(1).durability(30));
        ITEMS.registerSimpleItem("amber_club", new Item.Properties().stacksTo(1).durability(30));
        ITEMS.registerSimpleItem("red_jade_club", new Item.Properties().stacksTo(1).durability(30));
        ITEMS.registerSimpleItem("warp_stone_blueprint", new Item.Properties().stacksTo(16));
        ITEMS.registerSimpleItem("hammer", new Item.Properties().stacksTo(1).durability(250));
        PipiGear.register(ITEMS); // 장비 (검·활·지팡이·방어구·도구) + 귀환석/땅 문서/교환권/랜덤 스킬북/악세서리
        // 3D skill-effect models for ItemDisplay (not obtainable, no recipes).
        for (String fx : new String[]{"casino_owner","casino_slot","casino_lever","casino_cock_red","casino_cock_red_body","casino_cock_red_head","casino_cock_red_leg","casino_cock_red_wingl","casino_cock_red_wingr","casino_cock_blue","casino_cock_blue_body","casino_cock_blue_head","casino_cock_blue_leg","casino_cock_blue_wingl","casino_cock_blue_wingr","w_sym_sun_dim","w_sym_sun_lit","w_sym_sun_clean","w_sym_moon_dim","w_sym_moon_lit","w_sym_moon_clean","w_sym_star_dim","w_sym_star_lit","w_sym_star_clean","w_sym_cloud_dim","w_sym_cloud_lit","w_sym_cloud_clean","w_sym_mountain_dim","w_sym_mountain_lit","w_sym_mountain_clean","w_sym_wave_dim","w_sym_wave_lit","w_sym_wave_clean","w_sym_lotus_dim","w_sym_lotus_lit","w_sym_lotus_clean","w_sym_butterfly_dim","w_sym_butterfly_lit","w_sym_butterfly_clean","w_sym_turtle_dim","w_sym_turtle_lit","w_sym_turtle_clean","w_sym_gourd_dim","w_sym_gourd_lit","w_sym_gourd_clean","w_sym_bell_dim","w_sym_bell_lit","w_sym_bell_clean","w_sym_key_dim","w_sym_key_lit","w_sym_key_clean","w_sym_fan_dim","w_sym_fan_lit","w_sym_fan_clean","w_sym_lantern_dim","w_sym_lantern_lit","w_sym_lantern_clean","w_sym_pouch_dim","w_sym_pouch_lit","w_sym_pouch_clean","slash_arc","slash_red","whirl_ring","shockwave","giant_sword","arrow_big","wind_spiral","leaf","orb","ice_lance","meteor","heal_cross","crystal","tiger_claw","wind_bow","spirit_wolf","mana_hammer","mana_bow","dragon_head","lightning_bolt","rock_arrow","water_arrow","phoenix","dragon_breath","mana_beam","mana_circle","mana_shell","mana_blast","blue_bolt","phantom_bow","phantom_sword","phantom_staff","sorrow_body","sorrow_hand_l","sorrow_hand_r","ult_crescent","ult_sigil_gold","ult_halo_gold","ult_sigil_green","ult_beam_green","full_moon","mana_lance","tear_vessel","sorrow_crystal","soul_shield","soul_ring","village_chief","npc_smith","npc_merchant","npc_armory","npc_alchemist","moon_blue","moon_true","moon_half","moon_crescent","moon_halo","spirit_earth","earth_spike","spirit_water","water_ring","spirit_wind","wind_ring","front_slash_1","front_slash_2","front_slash_3","front_crescent","front_fade","rush_blade","rush_cut","whirl_blades","flying_sword","dance_blossom","guard_blade","cross_cut","thrust_lance","heart_flame","war_banner","bastion","iron_will","sword_storm","claw_blades","tiger_claw_mark","sword_meteor","leaf_arrow","swallow","rain_cloud","rain_arrow","burst_bloom","forest_stag","hawk_eye","wind_sprite","white_tiger","black_tortoise","wind_veil","storm_bow","phoenix_reborn","azure_dragon","mana_comet","seeker_bolt","rune_greatsword","arcane_bomb","arcane_tide","titan_hammer","star_greatbow","star_arrow","mana_drop","crystal_spear","heal_seraph","focus_grimoire","time_clock","hex_ward","hex_cannon","dash_wings","w_tele_disc","w_tele_fill","w_tele_cone","w_tele_cone_fill","w_tele_lane","w_tele_lane_fill","w_tele_box","w_tele_box_fill","w_ring_echo","w_ring_rage","w_ring_vio","w_wave_echo","w_wave_rage","w_crater_echo","w_crater_rage","w_boom_echo","w_boom_rage","w_chunks","w_column","w_spikes","w_fissure","w_tiles","w_sigil_echo","w_sigil_rage","w_sigil_gold","w_sigil_vio","w_pillar_rune","w_shock","w_halo_gold","w_halo_echo","w_reticle","w_heart","w_ribs","w_roots","w_orb","w_wipe","w_pulse","w_dome","w_wish_orb_0","w_wish_orb_1","w_wish_orb_2","w_wish_orb_3","w_wish_orb_4","w_wish_orb_5","w_wish_claws","w_wish_glow_0","w_wish_glow_1","w_wish_glow_2","w_wish_rays","w_wish_beam","w_wish_shards","w_wish_wave","w_hrun_heart","w_hrun_claws","w_hrun_fire","w_hrun_curtain","w_hrun_crown","w_hrun_orb","w_hrun_dome","w_hrun_ring","w_hrun_flash","w_hrun_shards","w_hrun_bolt","w_hrun_cone"})
            ITEMS.registerSimpleItem("fx_" + fx, new Item.Properties().stacksTo(1));
        // Tier-4 region blocks: placeable by builders, no loot (the plugin handles drops/respawn).
        regionBlock("amber_rock", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.0f).requiresCorrectToolForDrops().sound(SoundType.STONE).noLootTable()));
        regionBlock("red_jade_ore", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.0f).requiresCorrectToolForDrops().sound(SoundType.STONE).noLootTable()));   // 홍옥석 광석
        regionBlock("rock_pile", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.0f).sound(SoundType.STONE).noLootTable()));
        regionBlock("redwood_tree_log", () -> new RotatedPillarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_STEM).strength(2.0f).sound(SoundType.WOOD).noLootTable()));
        regionBlock("redwood_tree_leaves", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_HYPHAE).strength(0.2f).sound(SoundType.GRASS)
            .noOcclusion().isValidSpawn((s, l, p, e) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).noLootTable()));
        regionBlock("cabbage_crop", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.CROP)
            .pushReaction(PushReaction.DESTROY).noOcclusion().noLootTable()));
        // 고추 작물 (2.5D cross, like the cabbage crop): placeable by builders, no loot (the plugin handles harvest / regrow)
        regionBlock("chili_crop", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.CROP)
            .pushReaction(PushReaction.DESTROY).noOcclusion().noLootTable()));
        regionBlock("warp_stone", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(35.0f, 1200.0f).sound(SoundType.AMETHYST)
            .lightLevel(s -> 7).noOcclusion().isViewBlocking((s, l, p) -> false).noLootTable()));
        ITEMS.registerSimpleItem("cabbage_seed",new Item.Properties().stacksTo(64));
        // Boss gate of 깊은 어둠: right-click opens the raid entry window (PipiLife RaidDeepDark). 2 blocks tall model.
        regionBlock("sealed_stele", () -> new SteleBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(50.0f, 1200.0f).sound(SoundType.DEEPSLATE_TILES)
            .lightLevel(s -> 6).noOcclusion().isViewBlocking((s, l, p) -> false).noLootTable()));
        // Boss gate of 통곡의 왕좌: right-click opens the raid entry window (PipiLife RaidSorrow). Same shape as the sealed stele.
        regionBlock("void_stele", () -> new SteleBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(50.0f, 1200.0f).sound(SoundType.STONE)
            .lightLevel(s -> 7).noOcclusion().isViewBlocking((s, l, p) -> false).noLootTable()));   // 공허의 비석 (경험치 던전 「공허의 탑」 입장)
        regionBlock("wailing_stele", () -> new SteleBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(50.0f, 1200.0f).sound(SoundType.DEEPSLATE_TILES)
            .lightLevel(s -> 6).noOcclusion().isViewBlocking((s, l, p) -> false).noLootTable()));
        // Boss gate of 아함카라 (소원의 비석, dev/art/make-wish-stele.mjs): right-click opens the entry window (PipiLife AhamkaraEntry)
        regionBlock("wish_stele", () -> new SteleBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(50.0f, 1200.0f).sound(SoundType.DEEPSLATE_TILES)
            .lightLevel(s -> 10).noOcclusion().isViewBlocking((s, l, p) -> false).noLootTable()));
        // Fills the other cells of a placed facility: invisible, walk-through (players and pets), still clickable (full outline).
        BLOCKS.register("facility_footprint", () -> new FacilityBlock(BlockBehaviour.Properties.of().strength(-1f, 3600000f).noOcclusion().noLootTable()
            .isValidSpawn((s, l, p, e) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }

    private static void regionBlock(String id, java.util.function.Supplier<Block> sup) {
        var holder = BLOCKS.register(id, sup);
        ITEMS.registerSimpleBlockItem(id, holder, new Item.Properties().stacksTo(64));
    }

    /** Plain block with a smaller-than-full shape (outline + collision) matching its model. */
    private static final class ShapedBlock extends Block {
        private final net.minecraft.world.phys.shapes.VoxelShape shape;
        ShapedBlock(BlockBehaviour.Properties properties, net.minecraft.world.phys.shapes.VoxelShape shape) { super(properties); this.shape = shape; }
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) { return shape; }
    }

    private static final class SteleBlock extends Block {
        private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = Block.box(1, 0, 1, 15, 32, 15);
        SteleBlock(BlockBehaviour.Properties properties) { super(properties); }
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) { return SHAPE; }
    }

    /** Invisible facility block: full outline (crosshair / right-click reach it) but no collision, so players and pets walk through. */
    private static final class FacilityBlock extends Block {
        FacilityBlock(BlockBehaviour.Properties properties) { super(properties); }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) { return net.minecraft.world.phys.shapes.Shapes.empty(); }
        @Override protected boolean isPathfindable(BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) { return true; }
    }
}
