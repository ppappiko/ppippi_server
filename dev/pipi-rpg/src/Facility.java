package dev.pipi.life;

import org.bukkit.Material;

enum Facility {
    FARM("밀 농장", Material.COMPOSTER, Material.HAY_BLOCK),
    CARROT_FARM("당근 농장", Material.BEEHIVE, Material.CARROT),
    POTATO_FARM("감자 농장", Material.BEE_NEST, Material.POTATO),
    LUMBER("벌목장", Material.LOOM, Material.OAK_LOG),
    MINE("철광석 채석장", Material.STONECUTTER, Material.RAW_IRON),
    GOLD_MINE("금광석 채석장", Material.BLAST_FURNACE, Material.RAW_GOLD),
    DIAMOND_MINE("다이아 채석장", Material.GRINDSTONE, Material.DIAMOND),
    AMBER_QUARRY("호박석 채석장", Material.LODESTONE, Material.AMETHYST_SHARD),
    CABBAGE_FARM("양배추 농장", Material.CAULDRON, Material.BEETROOT),
    REDWOOD_LUMBER("홍서나무 벌목장", Material.CARTOGRAPHY_TABLE, Material.DARK_OAK_LOG),
    RED_JADE_QUARRY("홍옥석 채석장", Material.CHISELED_DEEPSLATE, Material.AMETHYST_SHARD),
    CHILI_FARM("고추밭", Material.MUD_BRICKS, Material.BEETROOT),
    FISHING_CAMP("낚시캠프", Material.PRISMARINE_BRICKS, Material.SALMON),
    SEARCH_CAMP("수색캠프", Material.CHISELED_TUFF, Material.COMPASS),
    TRANSPORT_BOX("운반상자", Material.CHISELED_COPPER, Material.CHEST),
    COOKING_TABLE("조리대", Material.SMOKER, Material.COOKED_BEEF),
    RANCH("목장", Material.HAY_BLOCK, Material.WHEAT),
    FEEDER("식량 저장소", Material.BARREL, Material.OAK_PLANKS),
    PET_STORAGE("펫 창고", Material.CHEST, Material.OAK_PLANKS),
    RESEARCH("연구소", Material.LECTERN, Material.BOOK),
    PET_MARKET("펫 가판대", Material.FLETCHING_TABLE, Material.OAK_PLANKS),
    CRAFT("기본 작업대", Material.SMITHING_TABLE, Material.IRON_INGOT),
    TRANSPORT("운반", Material.OAK_PLANKS, Material.IRON_INGOT);

    final String label;
    final Material block;
    final Material ingredient;
    Facility(String label, Material block, Material ingredient) {
        this.label = label;
        this.block = block;
        this.ingredient = ingredient;
    }

    Material installedBlock() {
        if (this == TRANSPORT) return block;
        Material material = Material.matchMaterial("PIPIFACILITIES_" + name());
        if (material == null) throw new IllegalStateException("PipiFacilities 모드가 필요합니다: " + name());
        return material;
    }

    Material blueprintMaterial() {
        if (this == TRANSPORT) return block;
        Material material = Material.matchMaterial("PIPIFACILITIES_" + name() + "_BLUEPRINT");
        if (material == null) throw new IllegalStateException("PipiFacilities 청사진이 등록되지 않았습니다: " + name());
        return material;
    }

    boolean isQuarry() { return this==MINE || this==GOLD_MINE || this==DIAMOND_MINE || this==AMBER_QUARRY || this==RED_JADE_QUARRY; }
    boolean wide3() { return isQuarry() || this==FARM || this==CRAFT || this==RESEARCH || this==LUMBER || this==REDWOOD_LUMBER || this==COOKING_TABLE || this==PET_STORAGE || this==PET_MARKET || this==SEARCH_CAMP; }
    int width() { return this == RANCH ? RANCH_SIZE : wide3() ? 3 : 2; }
    int depth() { return this == RANCH ? RANCH_SIZE : this==CRAFT || this==RESEARCH || this==COOKING_TABLE ? 1 : isQuarry() || this==LUMBER || this==REDWOOD_LUMBER || this==PET_STORAGE || this==SEARCH_CAMP ? 3 : 2; }

    boolean matches(Material material) {
        if (this == TRANSPORT) return false;
        if (material == block) return true;
        Material installed = Material.matchMaterial("PIPIFACILITIES_" + name()); // tolerate an older mod without this block
        return installed != null && material == installed;
    }

    boolean isProducer() { return this == LUMBER || this == FARM || this == CARROT_FARM || this == POTATO_FARM || this == MINE || this == DIAMOND_MINE
        || this == AMBER_QUARRY || this == CABBAGE_FARM || this == REDWOOD_LUMBER || this == RANCH
        || this == RED_JADE_QUARRY || this == CHILI_FARM; }

    /** 생산 시설이 1개 만드는 기본 시간(ms): 티어가 높을수록 오래 걸린다. 배치한 펫마다 여기서 초 단위로 줄어든다 (PipiLife.producerCut). */
    long basePeriod() {
        return switch (this) {
            case DIAMOND_MINE -> 65_000L;                                   // 3티어
            case AMBER_QUARRY, REDWOOD_LUMBER, CABBAGE_FARM -> 70_000L;     // 4티어
            case RED_JADE_QUARRY, CHILI_FARM -> 80_000L;                    // 5티어
            default -> 60_000L;                                             // 밀 농장·벌목장·철광석 채석장
        };
    }

    /** Pets are placed in work slots 1..5 here: every producer, and the 운반상자 (its 운반 pets fetch the other facilities' products). */
    boolean staffed() { return isProducer() || this == TRANSPORT_BOX; }
    /** 목장·운반상자: no levels, all five slots open. */
    boolean noLevels() { return this == RANCH || this == TRANSPORT_BOX; }

    /** Ranch footprint cells (x, z offsets from the anchor) that are solid: the fence ring and the hay bales. Pets graze on the rest. */
    /** Ranch size (blocks per side). The ranch is one item model (round fence, entrance, hay) with invisible barriers on the blocked cells. */
    static final int RANCH_SIZE = 15;
    /**
     * Cells (rows z = 0..14, columns x) blocked by invisible barriers under the ranch model: the round fence line and the two hay
     * stacks. The entrance is the open cell on the north side. Generated by dev/art/make-ranch-model.mjs (keep in step with the model).
     */
    private static final String RANCH_SOLID = "..............." + "....###.###...." + "...##.....##..." + "..##.......##.." + ".##.........##." + ".#...........#." + ".#.##.....##.#." + ".#.##.....##.#." + ".#.##.....##.#." + ".#...........#." + ".##.........##." + "..##.......##.." + "...##.....##..." + "....#######...." + "...............";
    static boolean ranchSolid(int x, int z) {
        return x >= 0 && z >= 0 && x < RANCH_SIZE && z < RANCH_SIZE && RANCH_SOLID.charAt(z * RANCH_SIZE + x) == '#';
    }

    /** Retired facilities: no blueprint/recipe/placement any more; already placed ones can still be dismantled (refunded as {@link #refund()}). */
    boolean retired() { return this == CARROT_FARM || this == POTATO_FARM || this == GOLD_MINE; }

    /** Blueprint facility handed back for a retired facility (itself when not retired). */
    Facility refund() {
        return switch (this) {
            case CARROT_FARM, POTATO_FARM -> FARM;
            case GOLD_MINE -> MINE;
            default -> this;
        };
    }

    /** Facilities that exist as blueprints but whose function is not implemented yet: the blueprint can be made and kept, not placed. */
    boolean comingSoon() { return this == FISHING_CAMP; }

    static long duration(long base, int level) {
        if (level < 1 || level > 3) throw new IllegalArgumentException("Invalid aptitude level");
        return base / level;
    }
}
