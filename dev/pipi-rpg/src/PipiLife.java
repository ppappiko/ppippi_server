package dev.pipi.life;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class PipiLife extends JavaPlugin implements Listener {
    private static final long CYCLE = 120_000;
    private static final int CAPACITY = 64;
    private static final String WILD = "world";

    enum Pet {
        SPARROW(EntityType.CHICKEN, "짱새", Facility.FARM, 1, "forest"),
        CAT(EntityType.CAT, "검은고양이", Facility.LUMBER, 1, "plains"),
        RABBIT(EntityType.RABBIT, "마토", Facility.CRAFT, 2, "cherry_grove"),
        FOX(EntityType.FOX, "레디", Facility.MINE, 1, "desert"),
        REDPANDA(EntityType.PANDA, "바라", Facility.CRAFT, 1, "forest"),
        OTTER(EntityType.AXOLOTL, "해달수", Facility.LUMBER, 2, "warm_ocean"),
        TORTOISE(EntityType.TURTLE, "딱지", Facility.MINE, 3, "windswept_gravelly_hills"),
        RACCOON(EntityType.PANDA, "피토", Facility.CRAFT, 3, "mushroom_fields"),
        MOLE(EntityType.SILVERFISH, "두류", Facility.MINE, 2, "wooded_badlands"),
        THUNDERSHEEP(EntityType.SHEEP, "썬더쉽", Facility.MINE, 2, "sunflower_plains"),
        MOONBEAR(EntityType.POLAR_BEAR, "달투", Facility.LUMBER, 3, "deep_dark"),
        FERRET(EntityType.FOX, "장꾸펫", Facility.FARM, 1, "forest"),
        ANGELPIG(EntityType.PIG, "천사픽", Facility.FARM, 2, "flower_forest"),
        FROG(EntityType.FROG, "가마", Facility.LUMBER, 2, "mangrove_swamp"),
        SUNLIZARD(EntityType.AXOLOTL, "파로", Facility.FARM, 3, "stony_peaks"),
        VAMPBAT(EntityType.BAT, "블벳", Facility.TRANSPORT, 1, "wild_se"),   // 남동 대륙 (운반 해금 후 낮은 확률)
        COW(EntityType.COW, "젖소", Facility.RANCH, 2, "meadow"),
        // ---- 적성 기획 (2026-11-27): 1레벨 = 흔한 바이옴 + 채집지, 2레벨 = 채집지 3곳, 3레벨 = 남동(농사·가공) / 북동(벌목·채광)
        SQUIRREL(EntityType.FOX, "도토리", Facility.FARM, 1, "forest"),
        BEAVER(EntityType.RABBIT, "댐돌이", Facility.LUMBER, 1, "river"),
        WOODPECKER(EntityType.PARROT, "딱따구", Facility.LUMBER, 1, "forest"),
        HEDGEHOG(EntityType.ARMADILLO, "뾰족", Facility.MINE, 1, "plains"),
        HERMITCRAB(EntityType.TURTLE, "집게", Facility.MINE, 1, "beach"),
        MONKEY(EntityType.OCELOT, "망고", Facility.CRAFT, 1, "plains"),
        HAMSTER(EntityType.RABBIT, "토실", Facility.CRAFT, 1, "plains"),
        OSTRICH(EntityType.CHICKEN, "깃털이", Facility.FARM, 2, "savanna"),
        BEE(EntityType.BEE, "꿀벌찌", Facility.FARM, 2, "flower_forest"),
        BEETLE(EntityType.SILVERFISH, "기사단장", Facility.LUMBER, 2, "forest"),
        PENGUIN(EntityType.CHICKEN, "펭이", Facility.MINE, 2, "snowy_plains"),
        OWL(EntityType.PARROT, "밤눈", Facility.CRAFT, 2, "dark_forest"),
        CLOCKFOX(EntityType.FOX, "톱니", Facility.CRAFT, 2, "plains"),
        CLOUDSHEEP(EntityType.SHEEP, "뭉게", Facility.FARM, 3, "meadow"),
        DEER(EntityType.GOAT, "하얀뿔", Facility.LUMBER, 3, "forest"),
        RHINO(EntityType.RAVAGER, "뿔소", Facility.MINE, 3, "savanna"),
        FAIRY(EntityType.ALLAY, "포포", Facility.CRAFT, 3, "meadow");

        final EntityType type;
        final String label;
        final Facility aptitude;
        final int level;
        final String place;

        Pet(EntityType type, String label, Facility aptitude, int level, String place) {
            this.type = type;
            this.label = label;
            this.aptitude = aptitude;
            this.level = level;
            this.place = place;
        }

        Material product() {
            return switch (aptitude) {
                case FARM -> ModItems.byId("straw");
                case LUMBER -> Material.OAK_LOG;
                default -> Material.IRON_INGOT;
            };
        }

        int maxHp() { return new int[]{35, 55, 80}[level - 1]; }
        int captureRate() { return new int[]{120, 3, 1}[level - 1]; }
        int salePrice() { return new int[]{3000, 8000, 20000}[level - 1]; }
        boolean transport() { return aptitude == Facility.TRANSPORT; }
        /** 운반 적성 (second aptitude): 블벳 and the flying 2·3레벨 pets (천사픽; new flyers join here). */
        boolean carries() { return aptitude == Facility.TRANSPORT || switch (this) { case ANGELPIG, BEE, BEETLE, OWL, CLOUDSHEEP, FAIRY -> true; default -> false; }; }
        /** 탑승 적성 레벨, 0 = cannot be ridden: 바라 1 (튜토리얼 펫) · 썬더쉽 / 딱지 / 젖소 2 · 달투 / 파로 3. */
        int rideLevel() { return switch (this) { case REDPANDA -> 1; case THUNDERSHEEP, OSTRICH, PENGUIN -> 2; case RHINO, FAIRY, TORTOISE, DEER -> 3; default -> 0; }; }
        /**
         * Where it spawns besides its 1레벨 biome ({@link #place}, outside the regions): the wild regions nw (중세 판타지) / ne (기계화) /
         * se (천상계), or "deepdark" (딥 다크 시티). 1·2레벨 in all three regions; 3레벨 농사·가공 in se, 벌목·채광 in ne; 두류 only in the 딥 다크 시티.
         */
        java.util.Set<String> spawnRegions() {
            if (this == MOLE) return java.util.Set.of("deepdark", "nw");   // 2레벨 중 유일하게 딥 다크 시티 + 북서 대륙
            if (aptitude == Facility.TRANSPORT) return java.util.Set.of("se");   // 블벳: 남동 대륙
            if (level <= 2) return java.util.Set.of("nw", "ne", "se");
            // 3레벨: 적성(농사·벌목·채광·제작)을 섞어 세 대륙에 나눔
            return switch (this) {
                case DEER, TORTOISE, RACCOON -> java.util.Set.of("nw");        // 북서: 벌목 · 채광 · 제작
                case MOONBEAR, RHINO, SUNLIZARD -> java.util.Set.of("ne");     // 북동: 벌목 · 채광 · 농사
                default -> java.util.Set.of("se");                             // 남동: 포포(제작) · 뭉게(농사)
            };
        }
        /** 방목 적성: can graze in a ranch (as a second aptitude for 썬더쉽 / 해달수). */
        /** Name used in commands and tab completion (바라 keeps the internal id REDPANDA for saved data). */
        String cmd() { return this == REDPANDA ? "capybara" : name().toLowerCase(Locale.ROOT); }

        /** Pet from a command argument: the command name, the internal id or the Korean label. */
        static Pet byCommand(String s) {
            if (s == null) return null;
            for (Pet p : values()) if (p.cmd().equalsIgnoreCase(s) || p.name().equalsIgnoreCase(s) || p.label.equals(s)) return p;
            return null;
        }

        boolean grazes() { return this == THUNDERSHEEP || this == OTTER || this == COW || this == CLOUDSHEEP; }
        /** Mod item id this pet produces in a ranch. */
        String ranchProduct() { return this == OTTER ? "hide" : this == COW ? "milk" : "wool"; }
        boolean netherPlace() { return place.equals("bastion") || place.equals("fortress"); }
    }

    static Pet petBySkin(String skin) {
        if (skin == null) return null;
        try { return Pet.valueOf(skin.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) { return null; }
    }

    private static final int MAX_FOOD = 100;

    private record Workshop(int food, int stock, long since, boolean active, int cap) {
        Workshop(int food, int stock, long since, boolean active) { this(food, stock, since, active, CAPACITY); }
        Workshop settle(long now, long cycle) {
            if (!active || food == 0 || stock >= cap) return new Workshop(food, stock, now, active, cap);
            int made = (int) Math.min(Math.min(food, cap - stock), Math.max(0, now - since) / cycle);
            return new Workshop(food - made, stock + made, since + made * cycle, active, cap);
        }
    }

    private YamlConfiguration data;
    private Path stateFile;
    private NamespacedKey trapKey;
    private NamespacedKey compassKey;
    private NamespacedKey stationKey;
    private static NamespacedKey facilityLevelKey;
    private VillageMaps maps;
    private Village2 village2;
    private TownMap townMap;
    private WildRegions wildRegions;
    private ClassSkills skills;
    private TownSystems town;
    private CombatStats combat;
    private Armory armory;
    private Social social;
    private TradeWindow tradeWindow;
    private CustomPets customPets;
    private Mounts mounts;
    private Accessories accessories;
    private Cosmetics cosmetics;
    private Casino casino;
    private CaptureSystem captures;
    private ResourceNodes resourceNodes;
    private MobHealthBars healthBars;
    Regions regions;
    private Warps warps;
    private boolean warnedRemovedSpecies;
    Cooking cooking;
    private TrainingDummy dummies;
    private DamageNumbers damageNumbers;
    private HitEffects hitEffects;
    private Tutorial tutorial;
    private TutorialIsle isle;
    private Expedition expedition;
    Extras extras;
    private RaidDeepDark raid;
    private RaidSorrow sorrow;
    boolean sorrowMelee(Player p) { return sorrow != null && sorrow.melee(p, true); }
    private final AhamkaraMap ahamkaraMap = new AhamkaraMap(this);
    private AhamkaraMobs ahamkaraMobs;   // the husks, shared by every gate of the third raid
    private AhamkaraRift ahamkaraRift;
    private AhamkaraGate ahamkaraGate;
    private AhamkaraHeart ahamkaraHeart;
    private AhamkaraEntry ahamkaraEntry;
    boolean inVoidTower(Player p) { return voidTower != null && (voidTower.owns(p) || voidTower.voting(p)); }
    private DeepDarkFinder deepDarkFinder;
    private VoidTower voidTower;   // 경험치 던전 「공허의 탑」
    /** 심층 나침반 (quest reward); null when the finder failed to load. */
    ItemStack deepDarkFinderItem() { return deepDarkFinder == null ? null : deepDarkFinder.create(); }

    @Override public void onEnable() {
        saveDefaultConfig();
        trapKey = new NamespacedKey(this, "capture_trap");
        compassKey = new NamespacedKey(this, "travel_compass");
        stationKey = new NamespacedKey(this, "pet_station");
        facilityLevelKey = new NamespacedKey(this, "facility_level");
        stateFile = getDataFolder().toPath().resolve("workshops.yml");
        data = new YamlConfiguration();
        try {
            Files.createDirectories(stateFile.getParent());
            if (Files.exists(stateFile)) data.load(stateFile.toFile());
        } catch (IOException | InvalidConfigurationException ex) {
            getLogger().severe("Failed to load workshop data: " + ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!migrateFacilities()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        sanitizePlacements();
        maps = new VillageMaps(this);
        village2 = new Village2(this);
        townMap = new TownMap(this);
        wildRegions = new WildRegions(this);
        adoptVillage2();
        retireOldVillage();
        town = new TownSystems(this);
        RaidBar.start(this);
        armory = new Armory(this, town.npcs());
        getServer().getPluginManager().registerEvents(armory, this);
        chief = new VillageChief(this);
        chief.house(chiefHouse = new ChiefHouse(this));
        getServer().getPluginManager().registerEvents(chief, this);
        npcModels = new TownNpcModels(this, town.npcs());
        getServer().getPluginManager().registerEvents(npcModels, this);
        try { quests = new QuestSystem(this, town); getServer().getPluginManager().registerEvents(quests, this); }
        catch (RuntimeException ex) { quests = null; getLogger().warning("퀘스트를 시작하지 못했습니다: " + ex); }
        combat =new CombatStats(this, town);
        combat.startHpSync();
        new HudSync(this, town).start();
        getServer().getPluginManager().registerEvents(combat, this);
        accessories = new Accessories(this, combat);
        getServer().getPluginManager().registerEvents(accessories, this);
        getServer().getScheduler().runTaskTimer(this, combat::tick, 1, 5);
        skills = new ClassSkills(this);
        getServer().getPluginManager().registerEvents(skills, this);
        getServer().getPluginManager().registerEvents(town, this);
        social = new Social(this, town, combat);
        getServer().getPluginManager().registerEvents(social, this);
        tradeWindow = new TradeWindow(this, town);
        social.trades = tradeWindow;
        getServer().getPluginManager().registerEvents(tradeWindow, this);
        cooking = new Cooking(this);
        getServer().getPluginManager().registerEvents(cooking, this);
        try {
            resourceNodes = new ResourceNodes(this, town);
            getServer().getPluginManager().registerEvents(resourceNodes, this);
        } catch (RuntimeException ex) {
            getLogger().warning("자원 노드를 시작하지 못했습니다: " + ex);
        }
        autoSetupMaps();
        // the old village world ("village") is retired and no longer loaded: only the tutorial opens here
        if (data.getBoolean("maps-ready")) maps.open(VillageMaps.TUTORIAL);
        if (data.getBoolean("maps-v2-ready")) {
            World village2World = village2.open();
            if (village2World != null) getLogger().info(installV2Npcs(village2World));
        }
        if (townReady()) {
            World townWorld = townMap.open();
            if (townWorld != null) getLogger().info(setupTown(townWorld));
        }
        try {
            regions = new Regions(this);
            getServer().getPluginManager().registerEvents(regions, this);
            // plots claimed before deed protection existed get their owner region once the village world is up
            getServer().getScheduler().runTaskLater(this, () -> {
                if (regions == null) return;
                for (String name : allPlotIds()) {
                    String owner = data.getString(plotPath(name) + ".owner");
                    org.bukkit.World plotWorld = Bukkit.getWorld(plotWorldName(name));
                    if (owner == null || plotWorld == null || regions.hasRegion(name)) continue;
                    String ownerName;
                    try { UUID oid = UUID.fromString(owner); ownerName = TutorialIsle.display(oid, Bukkit.getOfflinePlayer(oid).getName()); } catch (IllegalArgumentException ex) { continue; }
                    regions.claimPlot(name, owner, ownerName, plotWorld, plotX(name), plotZ(name));
                }
            }, 120L);
        } catch (RuntimeException ex) {
            regions = null;
            getLogger().warning("보호 구역을 시작하지 못했습니다: " + ex);
        }
        try {
            warps = new Warps(this);
            getServer().getPluginManager().registerEvents(warps, this);
        } catch (RuntimeException | LinkageError ex) {
            warps = null;
            getLogger().warning("워프석을 시작하지 못했습니다: " + ex);
        }
        retireVillageAux();
        if (data.getBoolean("maps-v2-ready")) scheduleGateway(0);
        if (townReady()) scheduleTownStones(0);
        wildRegions.scheduleStones(0); // 야생 워프석 3개: 처음 한 번만 자동 설치 (data flag)
        wildRegions.publicStones(); // 야생 워프석 = 공개 웨이포인트 (기존 warps.yml 항목도 public: true)
        wildRegions.scheduleResume(); // 재시작 전에 짓던 지역이 있으면 이어서 건설
        getServer().getPluginManager().registerEvents(wildRegions, this);
        try {
            getServer().getPluginManager().registerEvents(new WorldRules(this), this);
        } catch (RuntimeException | LinkageError ex) {
            getLogger().warning("월드 규칙을 적용하지 못했습니다: " + ex);
        }
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::keepEveryoneFull, 1, 1);
        getServer().getScheduler().runTaskLater(this, () -> {
            for (var world : getServer().getWorlds()) for (var chunk : world.getLoadedChunks()) refreshStationModels(chunk);
        }, 100L);
        if(Bukkit.getPluginManager().isPluginEnabled("ModelEngine")){customPets=new CustomPets(this);getServer().getPluginManager().registerEvents(customPets,this);getServer().getScheduler().runTaskTimer(this,customPets::tick,40,10);getServer().getScheduler().runTaskTimer(this,customPets::spawnWild,60,Math.max(20,getConfig().getLong("pet-spawn.interval-ticks",200)));mounts=new Mounts(this,customPets);getServer().getPluginManager().registerEvents(mounts,this);}
        tutorial = new Tutorial(this);
        getServer().getPluginManager().registerEvents(tutorial, this);
        isle = new TutorialIsle(this);   // 별빛 섬 튜토리얼 + 닉네임
        isle.tutorial(tutorial);
        tutorial.isle(isle);
        getServer().getPluginManager().registerEvents(isle, this);
        getServer().getScheduler().runTaskTimer(this, tutorial::tick, 40, 20);
        expedition = new Expedition(this, town);
        getServer().getPluginManager().registerEvents(expedition, this);
        extras = new Extras(this, town);
        cosmetics = new Cosmetics(this, town);
        getServer().getPluginManager().registerEvents(cosmetics, this);
        casino = new Casino(this, town);
        getServer().getPluginManager().registerEvents(casino, this);
        getServer().getPluginManager().registerEvents(extras, this);
        captures=new CaptureSystem(this);
        healthBars=new MobHealthBars(this);
        getServer().getPluginManager().registerEvents(captures,this);
        getServer().getPluginManager().registerEvents(healthBars,this);
        getServer().getScheduler().runTaskTimer(this,captures::tick,1,1);
        getServer().getScheduler().runTaskTimer(this,healthBars::tick,5,5);



        dummies = new TrainingDummy(this);
        getServer().getPluginManager().registerEvents(dummies, this);
        try { hitEffects = new HitEffects(this); getServer().getPluginManager().registerEvents(hitEffects, this); } catch (Throwable t) { getLogger().warning("HitEffects disabled: " + t); }
        damageNumbers = new DamageNumbers(this, dummies);
        getServer().getPluginManager().registerEvents(damageNumbers, this);
        try { raid = new RaidDeepDark(this, town, damageNumbers); getServer().getPluginManager().registerEvents(raid, this); } catch (Throwable t) { raid = null; getLogger().warning("레이드(딥 다크 시티)를 시작하지 못했습니다: " + t); }
        try { sorrow = new RaidSorrow(this, town, damageNumbers); getServer().getPluginManager().registerEvents(sorrow, this); } catch (Throwable t) { sorrow = null; getLogger().warning("레이드(통곡의 왕좌)를 시작하지 못했습니다: " + t); }
        ahamkaraMobs = new AhamkaraMobs(this, damageNumbers); getServer().getPluginManager().registerEvents(ahamkaraMobs, this);
        try { ahamkaraHeart = new AhamkaraHeart(this, ahamkaraMap, ahamkaraMobs); getServer().getPluginManager().registerEvents(ahamkaraHeart, this); } catch (Throwable t) { ahamkaraHeart = null; getLogger().warning("심장런을 시작하지 못했습니다: " + t); }
        try { ahamkaraGate = new AhamkaraGate(this, ahamkaraMap, ahamkaraMobs); getServer().getPluginManager().registerEvents(ahamkaraGate, this); } catch (Throwable t) { ahamkaraGate = null; getLogger().warning("아함카라 1관문을 불러오지 못했습니다: " + t); }
        try { ahamkaraRift = new AhamkaraRift(this, ahamkaraMap, ahamkaraMobs); getServer().getPluginManager().registerEvents(ahamkaraRift, this); } catch (Throwable t) { ahamkaraRift = null; getLogger().warning("소원의 틈을 시작하지 못했습니다: " + t); }
        if (ahamkaraGate != null) { ahamkaraGate.rift(ahamkaraRift); ahamkaraGate.heartRun(ahamkaraHeart); }
        try { getServer().getPluginManager().registerEvents(new EffectSweep(this, ahamkaraMobs, ahamkaraGate), this); } catch (Throwable t) { getLogger().warning("남은 이펙트 정리를 시작하지 못했습니다: " + t); }
        try { AhamkaraRewards ar = new AhamkaraRewards(this, town); if (ahamkaraGate != null) ahamkaraGate.rewards(ar); if (ahamkaraHeart != null) ahamkaraHeart.rewards(ar); ahamkaraEntry = new AhamkaraEntry(this, town, sorrow, ahamkaraMap, ahamkaraGate, ahamkaraRift, ahamkaraHeart, ar); getServer().getPluginManager().registerEvents(ahamkaraEntry, this); } catch (Throwable t) { getLogger().warning("아함카라 보상을 불러오지 못했습니다: " + t); }   // 구간별 보상   // 2관문: 5%에서 소원의 틈, 입속 심장을 부수면 3관문 심장런
        try { returnStone = new ReturnStone(this); getServer().getPluginManager().registerEvents(returnStone, this); } catch (Throwable t) { returnStone = null; getLogger().warning("귀환석을 시작하지 못했습니다: " + t); }
        try { escape = new EmergencyEscape(this); getServer().getPluginManager().registerEvents(escape, this); } catch (Throwable t) { escape = null; getLogger().warning("긴급 탈출을 시작하지 못했습니다: " + t); }
        try { getServer().getPluginManager().registerEvents(new EndDragonOff(this), this); } catch (Throwable t) { getLogger().warning("엔더 드래곤 끄기를 시작하지 못했습니다: " + t); }
        try { voidTower = new VoidTower(this, town, damageNumbers); getServer().getPluginManager().registerEvents(voidTower, this); } catch (Throwable t) { voidTower = null; getLogger().warning("공허의 탑을 시작하지 못했습니다: " + t); }
        try { deepDarkFinder = new DeepDarkFinder(this); getServer().getPluginManager().registerEvents(deepDarkFinder, this); } catch (Throwable t) { deepDarkFinder = null; getLogger().warning("심층 나침반을 시작하지 못했습니다: " + t); }
        getServer().getScheduler().runTaskTimer(this, this::previewStations, 5, 5);
        getServer().getScheduler().runTaskTimer(this, this::hungerTick, 40, 20);
        getServer().getScheduler().runTaskTimer(this, this::refreshLumber, 20, 20);
        getServer().getScheduler().runTaskTimer(this, this::keepPlotsLoaded, 100, 1200);
    }

    /** "world:cx:cz" chunks this plugin holds a load ticket on (owned residence plots). */
    private final Set<String> plotTickets = new HashSet<>();

    /**
     * Owned residence plots stay loaded while the server runs (plugin chunk tickets, refreshed every minute), so stations,
     * feeders and worker pets keep going with nobody nearby. Tickets of plots that lost their owner are released.
     */
    private void keepPlotsLoaded() {
        if (!getConfig().getBoolean("keep-plots-loaded", true)) { releasePlotTickets(); return; }
        Set<String> want = new HashSet<>();
        for (String plot : allPlotIds()) {
            if (data.getString(plotPath(plot) + ".owner") == null) continue;
            World w;
            try { w = plotWorld(plot); } catch (RuntimeException ex) { continue; }
            if (w == null) continue;
            int x = plotX(plot), z = plotZ(plot);
            for (int cx = x >> 4; cx <= (x + 43) >> 4; cx++)
                for (int cz = z >> 4; cz <= (z + 43) >> 4; cz++) {
                    String key = w.getName() + ":" + cx + ":" + cz;
                    want.add(key);
                    if (plotTickets.add(key)) w.addPluginChunkTicket(cx, cz, this);
                }
        }
        for (Iterator<String> it = plotTickets.iterator(); it.hasNext(); ) {
            String key = it.next();
            if (want.contains(key)) continue;
            it.remove();
            releaseTicket(key);
        }
    }

    private void releasePlotTickets() { for (String key : plotTickets) releaseTicket(key); plotTickets.clear(); }

    private void releaseTicket(String key) {
        String[] p = key.split(":");
        World w = Bukkit.getWorld(p[0]);
        if (w != null) w.removePluginChunkTicket(Integer.parseInt(p[1]), Integer.parseInt(p[2]), this);
    }

    private void unassignPlacement(String key) {
        data.set(key + ".active", false);
        data.set(key + ".facility-bound", false);
        data.set(key + ".production-facility", null);
        data.set(key + ".production-anchor", null);
        data.set(key + ".lumber-slot", null);
    }

    private boolean badProducerPlacement(Pet pet, String key) {
        String saved = data.getString(key + ".production-facility");
        if (saved == null) return false;
        Facility facility;
        try { facility = Facility.valueOf(saved); } catch (IllegalArgumentException ex) { facility = null; }
        return pet == null || facility == null || aptitude(null, pet, facility) < 1;
    }

    /** Unassign saved placements that reference removed species or aptitude-mismatched facilities. */
    private void sanitizePlacements() {
        boolean changed = false;
        var players = data.getConfigurationSection("players");
        if (players != null) for (String id : players.getKeys(false)) {
            var section = data.getConfigurationSection("players." + id);
            if (section == null) continue;
            for (String name : section.getKeys(false)) {
                String key = "players." + id + "." + name;
                if (!data.isConfigurationSection(key)) continue;
                Pet pet = petBySkin(name);
                boolean placed = data.contains(key + ".production-facility");
                if (pet == null ? placed : badProducerPlacement(pet, key)) {
                    unassignPlacement(key);
                    changed = true;
                }
            }
        }
        var storage = data.getConfigurationSection("pet-storage");
        if (storage != null) for (String id : storage.getKeys(false)) {
            for (String saved : data.getStringList("pet-storage." + id + ".slots")) {
                if (saved.indexOf(':') < 0) continue;
                String key = "pet-storage." + id + ".workers." + saved.split(":", 2)[1];
                if (!data.isConfigurationSection(key)) continue;
                if (badProducerPlacement(entryPet(saved), key)) { unassignPlacement(key); changed = true; }
            }
        }
        var town = data.getConfigurationSection("town");
        if (town != null) for (String key : town.getKeys(true)) {
            if (!key.equals("craft-worker") && !key.endsWith(".craft-worker")) continue;
            String full = "town." + key;
            String entry = data.getString(full);
            Pet pet = entryPet(entry);
            if (entry != null && (pet == null || !sameAptitudeKind(Facility.CRAFT, pet.aptitude))) {
                data.set(full, null);
                changed = true;
            }
        }
        if (changed) {
            getLogger().warning("유효하지 않은 펫 배치를 해제했습니다.");
            if (data.getKeys(true).stream().anyMatch(k -> "GOLD_MINE".equals(data.getString(k)))) getLogger().warning("삭제된 금광석 채석장 배치가 있어 펫을 창고로 되돌렸습니다.");
            persist();
        }
    }

    private boolean migrateFacilities() {
        if (data.getBoolean("typed-facilities-migrated")) return true;
        var players = data.getConfigurationSection("players");
        long now = System.currentTimeMillis();
        if (players != null) {
            for (String id : players.getKeys(false)) {
                for (Pet pet : Pet.values()) {
                    String key = "players." + id + "." + pet.name().toLowerCase(Locale.ROOT);
                    if (!data.isConfigurationSection(key) || !data.getBoolean(key + ".active")) continue;
                    Workshop previous = new Workshop(data.getInt(key + ".food"), data.getInt(key + ".stock"),
                        data.getLong(key + ".since"), true).settle(now, CYCLE);
                    data.set(key + ".food", previous.food());
                    data.set(key + ".stock", previous.stock());
                    data.set(key + ".since", now);
                    data.set(key + ".active", false);
                }
            }
        }
        data.set("typed-facilities-migrated", true);
        return persist();
    }

    static final NamespacedKey TUTORIAL_TRAP = NamespacedKey.fromString("pipilife:tutorial_trap");
    /** 별빛 포획틀: a 기본 포획틀 that always catches, only on the 별빛 섬, never more than one in the bag (TutorialIsle). */
    ItemStack tutorialTrap() {
        ItemStack t = trapItem(0);
        var meta = t.getItemMeta();
        meta.setDisplayName("§d✦ 별빛 포획틀");
        meta.setLore(List.of("§7우클릭을 누른 채 조준 · 놓으면 투척", "§d포획률 100% §7· 별빛 섬 전용", "§c섬 밖으로 가져갈 수 없어요 (1개만 가질 수 있음)"));
        meta.getPersistentDataContainer().set(TUTORIAL_TRAP, PersistentDataType.BYTE, (byte) 1);
        t.setItemMeta(meta);
        return t;
    }
    static boolean isTutorialTrap(ItemStack item) {
        return item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(TUTORIAL_TRAP, PersistentDataType.BYTE);
    }

    ItemStack trapItem(int tier) {
        ItemStack result = new ItemStack(ModItems.trap(tier));
        var meta = result.getItemMeta();
        meta.setDisplayName(tier == 0 ? "§f기본 포획틀" : tier == 1 ? "§f철 포획틀" : tier == 2 ? "§b다이아몬드 포획틀" : tier == 3 ? "§6호박석 포획틀" : "§c홍옥석 포획틀");
        meta.setLore(List.of("§7우클릭을 누른 채 조준 · 놓으면 투척","§7몽둥이로 체력을 낮추면 포획 확률 증가","§7야생 성체 펫 전용 · 3회 흔들림 판정"));
        meta.getPersistentDataContainer().set(trapKey, PersistentDataType.INTEGER, tier);
        result.setItemMeta(meta);
        return result;
    }

    private void registerTrap(int tier, Material frame) {
        var recipe = new ShapedRecipe(new NamespacedKey(this, "trap_" + tier), trapItem(tier));
        recipe.shape("FSF", "SHS", "FSF");
        recipe.setIngredient('F', frame);
        recipe.setIngredient('S', Material.STRING);
        recipe.setIngredient('H', Material.TRIPWIRE_HOOK);
        Bukkit.addRecipe(recipe);
    }

    private String path(OfflinePlayer player, Pet pet) {
        return "players." + player.getUniqueId() + "." + pet.name().toLowerCase(Locale.ROOT);
    }

    private boolean save(String path, Workshop next) {
        Object before = data.get(path);
        Map<String, Object> old = new HashMap<>();
        for (String field : List.of("food", "stock", "since", "active")) old.put(field, data.get(path + "." + field));
        if (before == null) data.createSection(path);
        data.set(path + ".food", next.food());
        data.set(path + ".stock", next.stock());
        data.set(path + ".since", next.since());
        data.set(path + ".active", next.active());
        if (persist()) return true;
        if (before == null) data.set(path, null);
        else old.forEach((field, value) -> data.set(path + "." + field, value));
        return false;
    }


    private String saleKey(Player player, Pet pet) {
        return saleKey(player, switch (pet.aptitude) {
            case FARM, CARROT_FARM, POTATO_FARM, CABBAGE_FARM, CHILI_FARM -> "wheat";
            case LUMBER, REDWOOD_LUMBER -> "wood";
            case MINE, DIAMOND_MINE, AMBER_QUARRY, RED_JADE_QUARRY -> "iron";
            default -> pet.name().toLowerCase(Locale.ROOT);
        });
    }

    private int soldThisHour(Player player, Pet pet, long now) {
        return soldThisHour(saleKey(player, pet), now);
    }

    private int soldThisHour(String key, long now) {
        List<Long> quota = data.getLongList(key);
        return quota.size() == 2 && quota.get(0) == now / 3_600_000L
            ? Math.max(0, quota.get(1).intValue()) : 0;
    }

    private int saleRemaining(Player player, Pet pet, long now) {
        int limit = hourlySaleLimit();
        return Math.max(0, limit - soldThisHour(player, pet, now));
    }

    boolean persist() {
        Path temp = stateFile.resolveSibling("workshops.tmp");
        try {
            data.save(temp.toFile());
            Files.move(temp, stateFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException ex) {
            getLogger().severe("Failed to save data: " + ex);
            return false;
        }
    }

    String wildWorldName() { return getConfig().getString("wild-world", WILD); }

    String wildNetherWorldName() {
        String configured = getConfig().getString("wild-nether-world", "");
        if (configured != null && !configured.isBlank()) return configured;
        String wild = wildWorldName();
        String village = getConfig().getString("village-world", "village");
        for (World w : Bukkit.getWorlds())
            if (w.getEnvironment() == World.Environment.NETHER && !w.getName().equals(wild)
                && !w.getName().equals(village) && !w.getName().equals(Village2.WORLD) && !w.getName().equals("pipi_tutorial") && !w.getName().equals(TutorialIsle.WORLD)) return w.getName();
        return null;
    }

    boolean isWildWorld(String name) {
        return name != null && (name.equals(wildWorldName()) || name.equals(wildNetherWorldName()));
    }

    /** Wild overworlds (capture, ore cores ...): the main wild world. */
    boolean isWildOverworld(String name) {
        return name != null && name.equals(wildWorldName());
    }

    boolean inWild(Player player) {
        return isWildOverworld(player.getWorld().getName()) && player.getGameMode() == GameMode.SURVIVAL;
    }

    boolean canUseTrap(Player player) {
        if (inWild(player)) return true;
        if (player.getWorld().getName().equals(DeepDarkMap.WORLD) && player.getGameMode() == GameMode.SURVIVAL) return true; // 두류 lives in the 딥 다크 시티
        String world = getConfig().getString("wild-world", WILD);
        if (!isWildWorld(player.getWorld().getName()))
            player.sendMessage("포획은 야생 월드(" + world + ")에서만 가능합니다.");
        else player.sendMessage("포획은 서바이벌 모드에서만 가능합니다. 관리자 테스트: /gamemode survival");
        return false;
    }

    Integer trapTier(ItemStack item) {
        return item != null && item.hasItemMeta()
            ? item.getItemMeta().getPersistentDataContainer().get(trapKey, PersistentDataType.INTEGER) : null;
    }

    private Pet eligible(LivingEntity entity) {
        if (entity.getScoreboardTags().contains("pipi_pet_worker") || Mounts.isMount(entity) || entity.isDead()) return null;
        NamespacedKey key = NamespacedKey.fromString("pipilife:pet_species");
        String species = entity.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        // The species tag of a mod pet can be lost on a chunk reload: recover it from the entity type and re-tag.
        if (species == null && entity.getType().name().startsWith("PIPIFACILITIES_PET_")) {
            species = entity.getType().name().substring("PIPIFACILITIES_PET_".length()).toLowerCase(Locale.ROOT);
            if (petBySkin(species) != null) entity.getPersistentDataContainer().set(key, PersistentDataType.STRING, species);
        }
        return petBySkin(species);
    }

    boolean captureEligible(LivingEntity entity) { return eligible(entity) != null; }
    /** Label of a Lv.2/Lv.3 wild pet (which may flee after a failed capture), else null. */
    String captureFleeLabel(LivingEntity entity) {
        Pet pet = eligible(entity);
        return pet != null && (pet.level >= 2 && pet.level <= 3 || CustomPets.isShiny(entity)) ? pet.label : null;
    }
    /** 포획 실패 시 도망 확률: 빛나는 개체 30%, 그 외(Lv.2·3) 5%. */
    double captureFleeChance(LivingEntity entity) { return CustomPets.isShiny(entity) ? .30 : .05; }
    double captureRate(LivingEntity entity) {
        Pet pet = eligible(entity);
        return pet == null ? 0 : pet.captureRate() * (CustomPets.isShiny(entity) ? .5 : 1);   // 빛나는 개체: half the capture rate
    }
    int petMaxHp(String skin) {
        Pet pet = petBySkin(skin);
        return pet == null ? 20 : pet.maxHp();
    }
    boolean captureHasRoom(Player player) { return storageEntries(player).contains(""); }
    int captureFreeSlots(Player player) { return (int) storageEntries(player).stream().filter(String::isEmpty).count(); }
    /** 기본 작업대에 배치된 펫이 빛나는 개체인지. */
    boolean craftShiny(Player player) { return shinyEntry(player, data.getString(craftWorkerKey(player))); }
    /** 빛나는 개체: stored on the pet entry (captured shiny), work speed +20%, label prefixed with ✦. */
    boolean shinyEntry(OfflinePlayer player, String entry) { return entry != null && !entry.isEmpty() && data.getBoolean(craftEntryPath(player, entry) + ".shiny"); }
    String entryLabel(OfflinePlayer player, String entry) { Pet pet = entryPet(entry); return pet == null ? "" : (shinyEntry(player, entry) ? "§e✦ " : "") + pet.label; }

    boolean completeCapture(Player player, LivingEntity entity) {
        boolean ok = completeCapture0(player, entity);
        if (ok && quests != null) quests.count(player, "capture", 1);
        return ok;
    }

    private boolean completeCapture0(Player player, LivingEntity entity) {
        Pet pet = eligible(entity);
        if (pet == null) return false;
        boolean shiny = CustomPets.isShiny(entity);
        String path = path(player, pet);
        boolean alreadyOwned = data.isConfigurationSection(path);
        List<String> box = storageEntries(player);
        int free = box.indexOf("");
        if (free < 0) { player.sendMessage("펫 창고가 가득 찼습니다."); return false; }
        if (alreadyOwned) {
            String entry = pet.name() + ":" + UUID.randomUUID();
            box.set(free, entry);
            if (shiny) data.set(craftEntryPath(player, entry) + ".shiny", true);
            data.set(craftEntryPath(player, entry) + ".food", MAX_FOOD);   // 새로 잡은 펫은 포만감 100으로 시작 (바로 작업 가능)
            if (!store(storageKey(player), box)) { player.sendMessage("펫 저장에 실패했습니다."); return false; }
            entity.remove();
            player.sendMessage((shiny ? "§e✦ 빛나는 " : "") + pet.label + " 포획 성공. 펫 창고에서 확인하세요.");
            return true;
        }
        long now = System.currentTimeMillis();
        if (!save(path, new Workshop(MAX_FOOD, 0, now, false))) {   // 새로 잡은 펫은 포만감 100으로 시작 (바로 작업 가능)
            data.set(path, null);
            player.sendMessage("펫 저장에 실패했습니다.");
            return false;
        }
        if (shiny) store(path + ".shiny", true);
        entity.remove();
        player.sendMessage((shiny ? "§e✦ 빛나는 " : "") + pet.label + " 포획 성공. /pipilife pets");
        return true;
    }

    String plotAt(Location location) {
        String worldName = location.getWorld().getName();
        boolean v2 = worldName.equals(Village2.WORLD);
        if (!v2 && (retiredVillage() || !worldName.equals(getConfig().getString("village-world", "village")))) return null;
        var plots = data.getConfigurationSection(v2 ? "plots-v2" : "plots");
        if (plots == null) return null;
        for (String name : plots.getKeys(false)) {
            int x = plots.getInt(name + ".x"), z = plots.getInt(name + ".z");
            if (location.getBlockX() >= x && location.getBlockX() < x + 44
                && location.getBlockZ() >= z && location.getBlockZ() < z + 44) return v2 ? V2_PREFIX + name : name;
        }
        return null;
    }

    private boolean plotCommand(Player player, String[] args) {
        String uuid = player.getUniqueId().toString();
        if (args[0].equalsIgnoreCase("register") && args.length == 2 && player.isOp()
            && args[1].matches("[a-z0-9_-]{1,32}")) {
            if (player.getWorld().getName().equals(Village2.WORLD)) {
                player.sendMessage("새 거주지의 부지는 /pipilife maps buildv2 로 만들 때 등록됩니다.");
                return true;
            }
            if (retiredVillage()) {
                player.sendMessage("옛 마을은 폐쇄되어 부지를 등록할 수 없습니다. 거주지는 새 거주지 월드만 사용합니다.");
                return true;
            }
            if (!player.getWorld().getName().equals(getConfig().getString("village-world", "village"))) {
                player.sendMessage("마을 월드에서 등록하세요.");
                return true;
            }
            String path = "plots." + args[1];
            int x = player.getLocation().getBlockX(), z = player.getLocation().getBlockZ();
            var plots = data.getConfigurationSection("plots");
            if (plots != null) for (String name : plots.getKeys(false)) {
                int ox = plots.getInt(name + ".x"), oz = plots.getInt(name + ".z");
                if (name.equals(args[1]) || Math.abs((long) x - ox) < 44 && Math.abs((long) z - oz) < 44) {
                    player.sendMessage("이미 등록된 이름이거나 기존 부지와 겹칩니다.");
                    return true;
                }
            }
            data.createSection(path, Map.of("x", x, "z", z));
            if (!persist()) {
                data.set(path, null);
                player.sendMessage("부지 저장 실패.");
            } else player.sendMessage("44×44 부지 등록 완료 " + args[1]);
            return true;
        }
        if (args.length != 1 || args[0].equalsIgnoreCase("register")) {
            player.sendMessage("관리자 부지 등록: /pipilife register <이름>");
            return true;
        }
        String plot = plotAt(player.getLocation());
        if (plot == null) {
            player.sendMessage(retiredVillage() && player.getWorld().getName().equals(maps.village())
                ? "옛 마을은 폐쇄되었습니다. 새 거주지의 빈 부지에서 땅 문서를 사용하세요."
                : "등록된 거주지 안에서 사용하세요.");
            return true;
        }
        String path = plotPath(plot) + ".owner";
        String owner = data.getString(path);
        if (args[0].equalsIgnoreCase("plot")) {
            player.sendMessage(plotLabel(plot) + (owner == null ? " · 빈 부지" : owner.equals(uuid) ? " · 내 부지" : " · 배정됨"));
            return true;
        }
        if (ownedPlot(player) != null) {
            player.sendMessage("이미 거주지가 있습니다.");
            return true;
        }
        if (owner != null) {
            player.sendMessage("이미 선점된 거주지입니다.");
            return true;
        }
        data.set(path, uuid);
        if (!persist()) {
            data.set(path, null);
            player.sendMessage("선점 저장 실패.");
        } else {
            player.sendMessage(plotLabel(plot) + " 부지를 선점했습니다. 이제 내 땅이라 다른 사람은 건드릴 수 없어요.");
            if (regions != null) regions.claimPlot(plot, uuid, player.getDisplayName(), player.getWorld(), plotX(plot), plotZ(plot));
            if (warps != null) warps.refreshPlots();
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("capture", "pets", "petstorage", "skill", "workstation", "warp", "raid", "party", "auction", "quest", "dungeon"));
            out.add("tutorial");
            out.add("mount");
            out.add("escape");
            out.add("accessory");
            if (sender.isOp()) out.addAll(List.of("petspawn", "petpreview", "spawninfo", "armory", "bossclear", "bossreward", "upgradelog"));
            if (regions != null && (sender.isOp() || sender.hasPermission("pipilife.admin"))) out.add("region");
            if (sender.isOp() || sender.hasPermission("pipilife.admin")) out.add("dummy");
            if (sender.isOp() || sender.hasPermission("pipilife.admin")) out.add("item");
        } else if (args[0].equalsIgnoreCase("item") && (sender.isOp() || sender.hasPermission("pipilife.admin"))) {
            if (args.length == 2) out.add("deepdarkfinder");
            else if (args.length == 3) for (Player online : Bukkit.getOnlinePlayers()) out.add(online.getName());
        } else if (dummies != null && args[0].equalsIgnoreCase("dummy") && (sender.isOp() || sender.hasPermission("pipilife.admin"))) {
            out.addAll(dummies.complete(args));
        } else if (args[0].equalsIgnoreCase("station") && (sender.isOp() || sender.hasPermission("pipilife.admin"))) {
            if (args.length == 2) out.add("forceremove");
            else if (args.length <= 5 && args[1].equalsIgnoreCase("forceremove") && sender instanceof Player p) {
                var hit = p.rayTraceBlocks(6);
                if (hit != null && hit.getHitBlock() != null) {
                    var b = hit.getHitBlock();
                    out.add(String.valueOf(args.length == 3 ? b.getX() : args.length == 4 ? b.getY() : b.getZ()));
                }
            }
        } else if (args[0].equalsIgnoreCase("accessory") && sender.isOp()) {
            if (args.length == 2) out.add("give");
            else if (args.length == 3 && args[1].equals("give")) out.addAll(List.of("necklace", "earring", "bracelet", "1", "2", "3"));
            else if (args.length == 4 && args[1].equals("give") && args[2].matches("[123]")) out.add("boss");
        } else if (args[0].equalsIgnoreCase("mount")) {
            if (args.length == 2) out.addAll(sender.isOp() ? List.of("set", "list", "off", "test") : List.of("set", "list", "off"));
            else if (args.length == 3 && (args[1].equals("set") || args[1].equals("test")))
                for (Pet pet : Pet.values()) out.add(pet.cmd());
        } else if (raid != null && args[0].equalsIgnoreCase("raid")) {
            out.addAll(raid.complete(sender, args));
        } else if (args[0].equalsIgnoreCase("bossreward") && sender.isOp()) {
            if (args.length == 2) out.addAll(List.of("deepdark", "sorrow"));
            else if (args.length == 3 && args[1].equalsIgnoreCase("sorrow")) out.addAll(List.of("1", "2", "3"));
            else if (args.length >= 3) { out.add("loot"); for (Player online : Bukkit.getOnlinePlayers()) out.add(online.getName()); }
        } else if (args[0].equalsIgnoreCase("bossclear") && sender.isOp()) {
            if (args.length == 2) for (Player online : Bukkit.getOnlinePlayers()) out.add(online.getName());
            else if (args.length == 3) out.addAll(TownSystems.BOSSES);
            else if (args.length == 4) out.add("remove");
        } else if (args[0].equalsIgnoreCase("party")) {
            out.addAll(town.partySystem.complete(sender, args));
        } else if (warps != null && args[0].equalsIgnoreCase("warp")) {
            out.addAll(warps.complete(sender, args));
        } else if (regions != null && args[0].equalsIgnoreCase("region")) {
            out.addAll(regions.complete(sender, args));
        } else if (sender.isOp() && args[0].equals("petpreview")) {
            if (args.length == 2) { out.addAll(CustomPets.PREVIEW.keySet()); out.add("all"); out.add("clear"); }
            else if (args.length == 3) out.add("shiny");
        } else if (sender.isOp() && args[0].equals("petspawn")) {
            if (args.length == 2) for (Pet p : Pet.values()) out.add(p.cmd());
            else if (args.length == 3) out.addAll(List.of("1", "2", "3", "4", "5"));
        } else if (args[0].equalsIgnoreCase("tutorial")) {
            boolean admin = sender.isOp() || sender.hasPermission("pipilife.admin");
            if (args.length == 2) { out.add("pet"); if (admin) out.add("reset"); }
            else if (args.length == 3 && admin && args[1].equalsIgnoreCase("reset"))
                for (Player online : Bukkit.getOnlinePlayers()) out.add(online.getName());
        } else if (sender.isOp() && args[0].equals("spawninfo") && args.length == 2) {
            out.add("all");
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length > 0 && args[0].equalsIgnoreCase("region")) {
            if (regions == null) { player.sendMessage("보호 구역 기능을 불러오지 못했습니다."); return true; }
            return regions.command(player, args);
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("dummy")) return dummies.command(player, args);
        if (args.length > 0 && args[0].equalsIgnoreCase("dungeon")) {
            if (voidTower == null) { player.sendMessage("공허의 탑 기능을 불러오지 못했습니다."); return true; }
            return voidTower.command(player, args);
        }
        if (args.length > 1 && args[0].equalsIgnoreCase("raid") && args[1].equalsIgnoreCase("vote") && voidTower != null && voidTower.voting(player)) {   // 공허의 탑 투표 (Y / N 키)
            String v = args.length > 2 ? args[2].toLowerCase(java.util.Locale.ROOT) : "";
            voidTower.castVote(player, v.equals("yes") || v.equals("y") || v.equals("찬성"));
            return true;
        }
        if (args.length > 2 && args[0].equalsIgnoreCase("raid") && args[1].equalsIgnoreCase("test") && args[2].equalsIgnoreCase("ahamkara")) {
            if (args.length > 3 && args[3].equalsIgnoreCase("gate1")) { if (ahamkaraGate == null) player.sendMessage("아함카라 1관문을 불러오지 못했습니다."); else ahamkaraGate.test(player, args); }
            else if (args.length > 3 && args[3].equalsIgnoreCase("heart")) { if (ahamkaraHeart == null) player.sendMessage("심장런을 불러오지 못했습니다."); else ahamkaraHeart.test(player, args); }
            else if (ahamkaraRift == null) player.sendMessage("소원의 틈을 불러오지 못했습니다."); else ahamkaraRift.test(player, args);
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("raid") && ahamkaraEntry != null && ahamkaraEntry.owns(player) && !(args.length > 1 && args[1].equalsIgnoreCase("test"))) return ahamkaraEntry.command(player, args);
        if (args.length > 0 && args[0].equalsIgnoreCase("raid") && sorrow != null && (sorrow.owns(player) || args.length > 1 && args[1].equalsIgnoreCase("test"))) return sorrow.command(player, args);
        if (args.length > 0 && args[0].equalsIgnoreCase("raid")) {
            if (raid == null) { player.sendMessage("레이드 기능을 불러오지 못했습니다."); return true; }
            return raid.command(player, args);
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("auction")) { // 전리품 경매: open | bid <amount> | instant
            if (raid == null) { player.sendMessage("레이드 기능을 불러오지 못했습니다."); return true; }
            return raid.auctionCommand(player, args);
        }
        if(args.length>0 && args[0].equals("petpreview")){if(customPets!=null)return customPets.preview(player,args);player.sendMessage("전용 펫 모델을 먼저 로드하세요.");return true;}
        if(args.length>0 && args[0].equals("petspawn")){if(customPets!=null)return customPets.command(player,args);player.sendMessage("ModelEngine과 전용 펫 모델을 먼저 로드하세요.");return true;}
        if(args.length>0 && args[0].equals("spawninfo")){if(!player.isOp()){player.sendMessage("§c관리자 전용 명령어입니다.");return true;}if(customPets!=null)return customPets.spawnInfo(player,args);player.sendMessage("ModelEngine과 전용 펫 모델을 먼저 로드하세요.");return true;}
        if(args.length>0 && args[0].equals("capture")) return captures.command(player,args);
        if (args.length > 0 && args[0].equalsIgnoreCase("brag")) return social.brag(player);
        if (args.length > 0 && args[0].equals("social")) return social.command(player, args);
        if (args.length > 0 && args[0].equals("petstorage")) return storageCommand(player, args);
        if (args.length > 0 && args[0].equals("market")) return marketCommand(player, args);
        if (args.length > 0 && args[0].equals("camp")) return expedition == null || expedition.command(player, args);
        if (args.length > 0 && extras != null && Set.of("title", "rank").contains(args[0])) return extras.command(player, args);
        if (args.length > 0 && args[0].equals("casino")) return casino == null || casino.command(player, args);
        if (args.length > 0 && args[0].equals("cosmetic")) { if (cosmetics != null) cosmetics.open(player, args.length > 1 && (args[1].equals("shop") || args[1].equals("상점"))); return true; }
        if (args.length > 0 && args[0].equals("escape")) { if (escape != null) return escape.command(player, args); player.sendMessage("긴급 탈출을 사용할 수 없습니다."); return true; }
        if (args.length > 0 && args[0].equals("mount")) { if (mounts != null) return mounts.command(player, args); player.sendMessage("ModelEngine과 전용 펫 모델을 먼저 로드하세요."); return true; }
        if (args.length > 0 && args[0].equals("accessory")) return accessories.command(player, args);
        if (args.length > 0 && args[0].equals("armory")) return armory.command(player, args);
        if (args.length > 1 && args[0].equals("trade") && tradeWindow != null && tradeWindow.command(player, args)) return true;
        if (args.length > 0 && args[0].equals("combat")) return armory.combatCommand(player, args);
        if (args.length > 0 && args[0].equals("skill")) {
            if (args.length >= 2 && args[1].equals("loadout")) return skills.loadoutCommand(player, args);
            if (args.length >= 3 && (args[1].equals("learn") || args[1].equals("book")) && player.isOp()) return skills.adminCommand(player, args);
            if (args.length == 2 && args[1].equals("basic")) return skills.cast(player, 5);
            if (args.length == 2 && args[1].equals("dodge")) { skills.dashInput(player, 0, 0); return skills.cast(player, 6); }
            if (args.length == 4 && args[1].equals("dodge")) {
                double strafe = 0, forward = 0;
                try { strafe = Double.parseDouble(args[2]); forward = Double.parseDouble(args[3]); } catch (NumberFormatException ignored) { }
                skills.dashInput(player, strafe, forward);
                return skills.cast(player, 6);
            }
            if (args.length == 2 && args[1].equals("heal")) return skills.cast(player, 0);
            if (args.length == 2 && args[1].equals("ult")) return skills.cast(player, 4);
            if (args.length == 2 && args[1].equals("shield")) return skills.cast(player, 7);
            if (args.length == 2 && args[1].equals("attack")) return skills.cast(player, 1);
            if (args.length == 3 && args[1].equals("attack") && Set.of("1", "2", "3").contains(args[2]))
                return skills.cast(player, Integer.parseInt(args[2]));
            player.sendMessage("/pipilife skill attack <1|2|3> · heal · shield · ult · basic · dodge");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("bossclear")) return town.bossClearCommand(player, args);
        if (args.length > 0 && args[0].equalsIgnoreCase("bossreward")) return bossRewardCommand(player, args);
        if (args.length > 0 && args[0].equalsIgnoreCase("upgradelog")) return town.upgradeLog.command(player, args);   // 강화 기록 요약 (op)
        if (args.length > 0 && args[0].equalsIgnoreCase("quest") && quests != null) return quests.command(player, args);
        if (args.length > 0 && args[0].equalsIgnoreCase("item")) return itemCommand(player, args);
        if (args.length > 0 && args[0].equals("testgive")) return town.testGive(player, args);
        if (args.length > 0 && args[0].equals("workstation")) return workstation(player, args);
        if (args.length > 0 && args[0].equals("cook")) return cooking.command(player, args);
        if (warps != null && args.length > 0 && args[0].equalsIgnoreCase("warp") && warps.handles(args)) return warps.command(player, args);
        if (args.length > 0 && Set.of("deed","home","warp","shop","research","process","forge","heal","party","trade","smelt","alchemy","inherit").contains(args[0].toLowerCase(Locale.ROOT)))
            return town.command(player, args);
        if (args.length == 1 && Set.of("profile", "pets").contains(args[0])) return args[0].equals("pets") ? openPetStorage(player) : openStatus(player, false);
        if (args.length == 1 && args[0].equalsIgnoreCase("travel")) {
            player.sendMessage("이동 메뉴는 없어졌습니다. 워프석을 이용하세요.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("compass")) {
            giveCompass(player);
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("nick")) return isle == null || isle.command(player, args);
        if (args.length > 0 && args[0].equalsIgnoreCase("tutorial")) {
            if (tutorial == null) { player.sendMessage("튜토리얼 기능을 불러오지 못했습니다."); return true; }
            return tutorial.command(player, args);
        }
        if (args.length > 0 && Set.of("maps", "finish").contains(args[0].toLowerCase(Locale.ROOT))) return mapCommand(player, args);
        if (args.length > 0 && Set.of("register", "claim", "plot").contains(args[0].toLowerCase(Locale.ROOT)))
            return plotCommand(player, args);
        if (args.length >= 2 && args[0].equalsIgnoreCase("station") && args[1].equalsIgnoreCase("forceremove")) return forceRemoveStation(player, args);
        if (args.length == 1 && args[0].equalsIgnoreCase("station")) {
            player.sendMessage("제작한 식량·벌목·채광·기본 작업대를 내 부지에 설치하고 우클릭하세요.");
            return true;
        }
        if (args.length == 0) {
            player.sendMessage("/pipilife home · warp · shop · research · process · forge · alchemy · inherit · party · trade · heal");
            player.sendMessage("/pipilife claim · /pipilife plot · 관리자: /pipilife register <이름>");
            player.sendMessage("/pipilife <assign|stop|feed|collect|sell|status> <sparrow|cat|rabbit|fox|mole>");
            player.sendMessage("펫의 적성 레벨은 /pipilife pets에서 확인하세요.");
            return true;
        }
        Pet pet;
        try {
            if (args.length != 2) throw new IllegalArgumentException();
            pet = Pet.byCommand(args[1]);
            if (pet == null) throw new IllegalArgumentException();
        } catch (IllegalArgumentException ex) {
            player.sendMessage("/pipilife 로 사용법을 확인하세요.");
            return true;
        }
        String path = path(player, pet);
        if (!data.isConfigurationSection(path)) {
            player.sendMessage("아직 " + pet.label + "를 포획하지 않았습니다.");
            return true;
        }
        String plot = plotAt(player.getLocation());
        if (!args[0].equalsIgnoreCase("status") && (plot == null
            || !player.getUniqueId().toString().equals(data.getString(plotPath(plot) + ".owner")))) {
            player.sendMessage("내 거주지 안에서 작업장을 이용하세요.");
            return true;
        }
        long now = System.currentTimeMillis();
        Workshop state = workshop(player, pet, now);
        Workshop next;
        String saleKey = saleKey(player, pet);
        Object previousSale = data.get(saleKey);
        Object previousBinding = data.get(path + ".facility-bound");
        Runnable apply = () -> {};
        String message;
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "assign" -> {
                if (pet.aptitude == Facility.CRAFT || pet.aptitude.isProducer() || !hasFacility(plot, pet.aptitude)) {
                    player.sendMessage("해당 적성의 작업대를 먼저 설치하세요. 가공 배치는 기본 작업대에서 합니다.");
                    return true;
                }
                if (pet.name().equals(data.getString(craftWorkerKey(player)))) {
                    player.sendMessage("기본 작업대에 배치된 펫입니다. 먼저 가공 배치를 해제하세요.");
                    return true;
                }
                for (Pet other : Pet.values()) {
                    if (other != pet && other.aptitude == pet.aptitude && workshop(player, other, now).active()) {
                        player.sendMessage("이 작업대에는 이미 펫이 배치되어 있습니다.");
                        return true;
                    }
                }
                data.set(path + ".facility-bound", true);
                next = state.active() ? state : new Workshop(state.food(), state.stock(), now, true);
                message = pet.label + "를 작업에 배치했습니다.";
                questCount(player, "assign");
            }
            case "stop" -> {
                if (pet.aptitude.isProducer()) { player.sendMessage("생산 시설 화면에서 작업을 중단하세요."); return true; }
                next = new Workshop(state.food(), state.stock(), now, false);
                message = "작업을 중단했습니다.";
            }
            case "feed" -> {
                ItemStack hand = player.getInventory().getItemInMainHand();
                int nutrition = town.nutrition(hand);
                if (nutrition == 0 || MAX_FOOD - state.food() < nutrition) {
                    player.sendMessage("펫 전용 먹이(" + town.foodSummary() + ")를 손에 드세요. 포만감 용량은 100입니다.");
                    return true;
                }
                int count = Math.min((MAX_FOOD - state.food()) / nutrition, hand.getAmount());
                next = new Workshop(state.food() + count * nutrition, state.stock(),
                    state.food() == 0 ? now : state.since(), state.active());
                apply = () -> hand.setAmount(hand.getAmount() - count);
                message = "먹이 " + count + "개를 넣었습니다. 포만감 +" + count * nutrition;
            }
            case "collect" -> {
                if (pet.aptitude.isProducer()) { player.sendMessage("생산 시설에서 Shift+좌클릭으로 수령하세요."); return true; }
                int slot = player.getInventory().firstEmpty();
                if (slot < 0 || state.stock() == 0) {
                    player.sendMessage("생산품을 수령하려면 재고와 빈 인벤토리 칸이 필요합니다.");
                    return true;
                }
                next = new Workshop(state.food(), 0, state.stock() >= state.cap() ? now : state.since(), state.active());
                apply = () -> player.getInventory().setItem(slot, new ItemStack(pet.product(), state.stock()));
                message = "생산품 " + state.stock() + "개를 받았습니다.";
            }
            case "sell" -> {
                if (pet.aptitude.isProducer()) { player.sendMessage("생산품을 수령한 뒤 상점에서 판매하세요."); return true; }
                var board = Bukkit.getScoreboardManager().getMainScoreboard();
                var money = board.getObjective("en_money");
                if (money == null) money = board.registerNewObjective("en_money", "dummy", "골드");
                if (state.stock() == 0) {
                    player.sendMessage("판매할 재고가 없습니다.");
                    return true;
                }
                var score = money.getScore(player.getName());
                int sold = soldThisHour(player, pet, now);
                int count = Math.min(state.stock(), saleRemaining(player, pet, now));
                if (count == 0) {
                    player.sendMessage("이번 시간의 판매 한도에 도달했습니다. 정각에 초기화됩니다.");
                    return true;
                }
                int amount = count * pet.salePrice();
                long total = (long) score.getScore() + amount;
                if (total > Integer.MAX_VALUE) {
                    player.sendMessage("잔액 한도를 초과합니다.");
                    return true;
                }
                next = new Workshop(state.food(), state.stock() - count, state.stock() >= state.cap() ? now : state.since(), state.active());
                data.set(saleKey, List.of(now / 3_600_000L, sold + count));
                apply = () -> score.setScore((int) total);
                message = "생산품 " + count + "개를 판매해 " + amount + "원을 받았습니다." +
                    (count < state.stock() ? " 나머지 " + (state.stock() - count) + "개는 작업장에 남겼습니다." : "");
            }
            case "status" -> {
                player.sendMessage(pet.label + " · " + (state.active() ? "배치됨" : "대기") +
                    " · 먹이 " + state.food() + "/64 · 생산품 " + state.stock() + "/" + state.cap());
                return true;
            }
            default -> {
                player.sendMessage("/pipilife 로 사용법을 확인하세요.");
                return true;
            }
        }
        if (!save(path, next)) {
            data.set(saleKey, previousSale);
            data.set(path + ".facility-bound", previousBinding);
            player.sendMessage("작업장 저장에 실패했습니다.");
            return true;
        }
        apply.run();
        player.sendMessage(message);
        return true;
    }

    boolean owns(OfflinePlayer player, String plot) {
        return plot != null && player.getUniqueId().toString().equals(data.getString(plotPath(plot) + ".owner"));
    }


    static String aptitudeLabel(Facility facility) {
        return switch (facility) {
            case FARM, CARROT_FARM, POTATO_FARM, CABBAGE_FARM, CHILI_FARM -> "농사";
            case LUMBER, REDWOOD_LUMBER -> "벌목";
            case CRAFT -> "제작";
            case MINE, DIAMOND_MINE, AMBER_QUARRY, RED_JADE_QUARRY -> "채광";
            case TRANSPORT, TRANSPORT_BOX -> "운반";
            case RANCH -> "방목";
            default -> "";
        };
    }

    private static boolean sameAptitudeKind(Facility facility, Facility aptitude) {
        String label = aptitudeLabel(aptitude);
        return !label.isEmpty() && label.equals(aptitudeLabel(facility));
    }

    private int aptitude(OfflinePlayer player, Pet pet, Facility facility) {
        if (facility == Facility.RANCH) return pet != null && pet.grazes() ? 1 : 0;   // 방목 has no levels
        if (facility == Facility.TRANSPORT_BOX) return pet != null && pet.carries() ? pet.level : 0;   // 운반은 둘째 적성이라 pet.aptitude 로 판단하지 않음
        if (facility == null || pet == null || !sameAptitudeKind(facility, pet.aptitude)) return 0;
        return pet.level;
    }

    private Workshop workshop(Player player, Pet pet, long now) {
        String key = path(player, pet);
        if (pet.aptitude.isProducer()) return productionState(player, pet.name(), now);
        boolean active = pet.aptitude != Facility.CRAFT && !pet.aptitude.isProducer() && data.getBoolean(key + ".active")
            && data.getBoolean(key + ".facility-bound") && hasFacility(ownedPlot(player), pet.aptitude);
        Workshop state = new Workshop(data.getInt(key + ".food"), data.getInt(key + ".stock"),
            data.getLong(key + ".since"), active);
        int level = aptitude(player, pet, pet.aptitude);
        return level < 1 ? state : state.settle(now, Facility.duration(CYCLE, level));
    }

    private String facilityKey(String plot, Facility facility) {
        return plotPath(plot) + ".facilities." + facility.name();
    }

    private List<List<Integer>> facilityPositions(String plot, Facility facility) {
        if (plot == null) return new ArrayList<>();
        Object raw = data.get(facilityKey(plot, facility));
        List<List<Integer>> positions = new ArrayList<>();
        if (raw instanceof List<?> list) {
            if (list.size() == 3 && list.stream().allMatch(Number.class::isInstance))
                positions.add(list.stream().map(value -> ((Number) value).intValue()).toList());
            else for (Object entry : list) if (entry instanceof List<?> point && point.size() == 3
                && point.stream().allMatch(Number.class::isInstance))
                positions.add(point.stream().map(value -> ((Number) value).intValue()).toList());
        }
        return positions;
    }

    private List<org.bukkit.block.Block> facilityBlocks(String plot, Facility facility) {
        if (plot == null) return List.of();
        World world = Bukkit.getWorld(plotWorldName(plot));
        if (world == null) return List.of();
        return facilityPositions(plot, facility).stream()
            .map(point -> world.getBlockAt(point.get(0), point.get(1), point.get(2)))
            .filter(block -> facility.matches(block.getType())).toList();
    }

    private org.bukkit.block.Block facilityBlock(String plot, Facility facility) {
        return facilityBlocks(plot, facility).stream().findFirst().orElse(null);
    }

    private boolean hasFacility(String plot, Facility facility) { return facilityBlock(plot, facility) != null; }

    Facility facilityAt(org.bukkit.block.Block block) {
        if (block == null) return null;
        String plot = plotAt(block.getLocation());
        if (plot == null) return null;
        for (Facility facility : Facility.values()) {
            if (facility.matches(block.getType()) && facilityPositions(plot, facility)
                .contains(List.of(block.getX(), block.getY(), block.getZ()))) return facility;
        }
        return null;
    }

    boolean legacyStation(org.bukkit.block.Block block, String plot) {
        return plot != null && block.getType() == Material.BARREL && data.getIntegerList(plotPath(plot) + ".station")
            .equals(List.of(block.getX(), block.getY(), block.getZ()));
    }

    ItemStack stationItem(Facility facility) {
        facility = facility.refund(); // retired -> replacement blueprint
        ItemStack result = statusIcon(facility.blueprintMaterial(), facility.label + " 청사진", facility.comingSoon() ? "기능 준비 중 · 아직 설치할 수 없음" : "내 거주지 바닥을 우클릭하여 설치");
        var meta = result.getItemMeta();
        meta.getPersistentDataContainer().set(stationKey, PersistentDataType.STRING, facility.name());
        result.setItemMeta(meta);
        return result;
    }

    /** Blueprint that keeps the dismantled facility's level (>= 2); the plain item for level 1. */
    ItemStack stationItem(Facility facility, int level) {
        facility = facility.refund(); // retired -> replacement blueprint
        ItemStack result = stationItem(facility);
        if (level < 2) return result;
        level = Math.min(level, MAX_FACILITY_LEVEL);
        var meta = result.getItemMeta();
        meta.setDisplayName("§f" + level + "레벨 " + facility.label);
        meta.setLore(List.of("§7레벨 " + level + " 유지", "§7내 거주지 바닥을 우클릭하여 설치"));
        meta.getPersistentDataContainer().set(facilityLevelKey, PersistentDataType.INTEGER, level);
        result.setItemMeta(meta);
        return result;
    }

    /** Level carried by a leveled blueprint item, or 0 for plain/non-blueprint items. */
    static int facilityLevel(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        Integer level = facilityLevelKey == null ? null
            : item.getItemMeta().getPersistentDataContainer().get(facilityLevelKey, PersistentDataType.INTEGER);
        return level == null ? 0 : level;
    }

    private String facilityLevelDataKey(Player player, String plot, Facility facility, org.bukkit.block.Block anchor) {
        if (facility == Facility.PET_STORAGE) return storageLevelKey(player);
        if (!facility.isProducer()) return null;
        return producerKey(plot, facility, coordinates(anchor)) + ".level";
    }

    private int storedFacilityLevel(Player player, String plot, Facility facility, org.bukkit.block.Block anchor) {
        String key = facilityLevelDataKey(player, plot, facility, anchor);
        return key == null ? 1 : data.getInt(key, 1);
    }

    private void applyFacilityLevel(Player player, String plot, Facility facility, org.bukkit.block.Block anchor, ItemStack item) {
        int level = facilityLevel(item);
        String key = facilityLevelDataKey(player, plot, facility, anchor);
        if (level < 2 || key == null) return;
        data.set(key, Math.clamp(level, 1, facility == Facility.PET_STORAGE ? LEGACY_STORAGE_LEVEL : MAX_FACILITY_LEVEL));
        persist();
    }

    private void registerStationRecipe(Facility facility) {
        ItemStack result = stationItem(facility);
        var recipe = new ShapedRecipe(new NamespacedKey(this, "facility_" + facility.name().toLowerCase(Locale.ROOT)), result);
        recipe.shape(" I ", " B ", " I ");
        recipe.setIngredient('I', facility.ingredient);
        recipe.setIngredient('B', facility.block);
        Bukkit.addRecipe(recipe);
    }

    private static final Material FEEDER_WALL = Material.DARK_OAK_PLANKS;
    private static Material footprintMaterial;
    /** Filler for the non-anchor cells of a facility: PipiFacilities' walk-through (no collision, still clickable) block, barrier on an older mod. */
    static Material footprint() {
        if (footprintMaterial == null) { Material m = Material.matchMaterial("PIPIFACILITIES_FACILITY_FOOTPRINT"); footprintMaterial = m == null ? Material.BARRIER : m; }
        return footprintMaterial;
    }
    static boolean isFootprint(Material m) { return m == Material.BARRIER || m == footprint(); }

    /** Turns the old barrier cells of a (non-ranch) wide facility into walk-through footprint cells. */
    private void fixFootprint(org.bukkit.block.Block anchor, Facility facility) {
        Material fp = footprint();
        if (fp == Material.BARRIER || !(facility == Facility.FEEDER ? wideFeeder(anchor) : wideStation(anchor))) return;
        String view = facilityViewKey(anchor);
        int wd = data.getInt(view + ".width", facility.width()), dp = data.getInt(view + ".depth", facility.depth());
        for (int x = 0; x < wd; x++) for (int z = 0; z < dp; z++) {
            if (x == 0 && z == 0) continue;
            var cell = anchor.getRelative(x, 0, z);
            if (!cell.getWorld().isChunkLoaded(cell.getX() >> 4, cell.getZ() >> 4)) continue;
            if (cell.getType() == Material.BARRIER) cell.setType(fp, false);
        }
    }

    private Facility blueprint(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String kind = item.getItemMeta().getPersistentDataContainer().get(stationKey, PersistentDataType.STRING);
        if (kind == null) return null;
        try { Facility f = Facility.valueOf(kind); return f.retired() ? null : f; }
        catch (IllegalArgumentException ignored) { return null; }
    }

    boolean isBlueprintItem(ItemStack item) { return blueprint(item) != null; }

    private void migrateBlueprintInventory(Player player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack old = inventory.getItem(slot);
            if (old != null && old.hasItemMeta()) {
                String retiredKind = old.getItemMeta().getPersistentDataContainer().get(stationKey, PersistentDataType.STRING);
                if ("CARROT_FARM".equals(retiredKind) || "POTATO_FARM".equals(retiredKind)) { // retired farms: exchange for a wheat farm blueprint
                    ItemStack farm = stationItem(Facility.FARM);
                    farm.setAmount(old.getAmount());
                    inventory.setItem(slot, farm);
                    continue;
                }
                if ("GOLD_MINE".equals(retiredKind)) { // retired gold quarry: exchange for an iron quarry blueprint, keeping the level
                    Integer keptLevel = old.getItemMeta().getPersistentDataContainer().get(facilityLevelKey, PersistentDataType.INTEGER);
                    ItemStack mine = stationItem(Facility.MINE, keptLevel == null ? 1 : keptLevel);
                    mine.setAmount(old.getAmount());
                    inventory.setItem(slot, mine);
                    continue;
                }
            }
            Facility facility = blueprint(old);
            if (facility == null || old.getType() == facility.blueprintMaterial()) continue;
            ItemStack replacement = new ItemStack(facility.blueprintMaterial(), old.getAmount());
            replacement.setItemMeta(old.getItemMeta());
            inventory.setItem(slot, replacement);
        }
    }

    @EventHandler
    public void migrateBlueprintsOnJoin(PlayerJoinEvent event) {
        migrateBlueprintInventory(event.getPlayer());
        town.convertOld(event.getPlayer());
    }

    @EventHandler
    public void migrateBlueprintsOnOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            var opened = event.getInventory();
            Bukkit.getScheduler().runTask(this, () -> {
                migrateBlueprintInventory(player);
                town.convertOld(player);
                town.convertOld(opened);
            });
        }
    }

    @EventHandler
    public void convertOldOnPickup(org.bukkit.event.entity.EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        var stack = event.getItem().getItemStack();
        if (town.isRemovedItem(stack)) {
            event.setCancelled(true);
            event.getItem().remove();
            return;
        }
        ItemStack replacement = town.convertOld(stack);
        if (replacement != null) event.getItem().setItemStack(replacement);
    }

    private void keepFull(Player player) {
        if (player.getFoodLevel() != FIXED_FOOD) player.setFoodLevel(FIXED_FOOD);
        if (player.getSaturation() != 0f) player.setSaturation(0f);
        if (player.getExhaustion() != 0f) player.setExhaustion(0f);
    }

    /** Food bar is pinned at 17 (full minus half a shank): no natural regeneration (needs 18), sprinting still works. */
    private static final int FIXED_FOOD = 19;

    private void keepEveryoneFull() {
        for (Player player : Bukkit.getOnlinePlayers()) keepFull(player);
    }

    @EventHandler(ignoreCancelled = true)
    public void noHunger(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        event.setCancelled(true);
        keepFull(player);
    }

    @EventHandler
    public void noHungerOnJoin(PlayerJoinEvent event) {
        keepFull(event.getPlayer());
    }

    @EventHandler
    public void noHungerOnRespawn(PlayerRespawnEvent event) {
        keepFull(event.getPlayer());
    }

    @EventHandler
    public void noHungerOnWorldChange(PlayerChangedWorldEvent event) {
        keepFull(event.getPlayer());
    }
    private boolean validFootprint(org.bukkit.block.Block anchor, String plot, int width, boolean placed) {
        return validFootprint(anchor, plot, width, width, placed);
    }
    private boolean validFootprint(org.bukkit.block.Block anchor, String plot, int width, int depth, boolean placed) {
        for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++) {
            var cell = anchor.getRelative(x, 0, z);
            if (!Objects.equals(plot, plotAt(cell.getLocation()))
                || (!(placed && x == 0 && z == 0) && !cell.getType().isAir())) return false;
            if (!cell.getRelative(0, -1, 0).getType().isSolid()
                || width == 2 && !cell.getRelative(0, 1, 0).getType().isAir()) return false;
        }
        return true;
    }

    private void previewStations() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Facility facility = blueprint(player.getInventory().getItemInMainHand());
            if (facility == null || !owns(player, plotAt(player.getLocation()))) continue;
            var hit = player.rayTraceBlocks(5);
            if (hit == null || hit.getHitBlock() == null || hit.getHitBlockFace() == null) continue;
            var anchor = hit.getHitBlock().getRelative(hit.getHitBlockFace());
            String plot = plotAt(anchor.getLocation());
            if (!owns(player, plot)) continue;
            int width = facility.width(); int depth = facility.depth();
            boolean allowed = hit.getHitBlockFace() == org.bukkit.block.BlockFace.UP
                && validFootprint(anchor, plot, width, depth, false);
            var dust = new Particle.DustOptions(allowed ? Color.LIME : Color.RED, .9f);
            var base = anchor.getLocation();
            for(int step=0;step<=width*4;step++) for(int edge:new int[]{0,depth}) player.spawnParticle(Particle.DUST,base.clone().add(step/4.0,.06,edge),1,dust);
            for(int step=0;step<=depth*4;step++) for(int edge:new int[]{0,width}) player.spawnParticle(Particle.DUST,base.clone().add(edge,.06,step/4.0),1,dust);
        }
    }

    private boolean wideFeeder(org.bukkit.block.Block anchor) {
        return wideStation(anchor) || anchor.getState() instanceof org.bukkit.block.Barrel barrel
            && barrel.getPersistentDataContainer().has(new NamespacedKey(this, "wide_feeder"), PersistentDataType.BYTE);
    }

    private org.bukkit.block.Block feederAnchor(org.bukkit.block.Block wall) {
        if (wall == null || wall.getType() != FEEDER_WALL && !isFootprint(wall.getType())) return null;
        for (int x = 0; x < Facility.RANCH_SIZE; x++) for (int z = 0; z < Facility.RANCH_SIZE; z++) {
            if (x == 0 && z == 0) continue;
            var anchor = wall.getRelative(-x, 0, -z);
            Facility facility = facilityAt(anchor);
            if (facility != null && x < data.getInt(facilityViewKey(anchor)+".width",2) && z < data.getInt(facilityViewKey(anchor)+".depth",2) && (isFootprint(wall.getType()) ? wideStation(anchor) : facility == Facility.FEEDER && wideFeeder(anchor))) return anchor;
        }
        return null;
    }

    private NamespacedKey wideStationKey(org.bukkit.block.Block anchor) {
        return new NamespacedKey(this, "wide_station/" + (anchor.getX() & 15) + "/" + anchor.getY() + "/" + (anchor.getZ() & 15));
    }

    private String facilityViewKey(org.bukkit.block.Block anchor) {
        return "facility-views." + anchor.getWorld().getName() + "." + anchor.getX() + "_" + anchor.getY() + "_" + anchor.getZ();
    }

    private boolean wideStation(org.bukkit.block.Block anchor) {
        return data.getBoolean(facilityViewKey(anchor) + ".wide") || anchor.getChunk().getPersistentDataContainer().has(wideStationKey(anchor), PersistentDataType.BYTE);
    }

    private String feederModelTag(org.bukkit.block.Block anchor) {
        return "pipi_feeder_" + anchor.getX() + "_" + anchor.getY() + "_" + anchor.getZ();
    }

    private static final String STATION_V2_TAG = "pipi_station_v2";
    private static final String STATION_V3_TAG = "pipi_station_v3"; // quarry rock-pile models (3x3, scale = footprint/3)

    private Material stationModelItem(Facility facility) {
        return switch (facility) {
            case FARM, CARROT_FARM, POTATO_FARM, CABBAGE_FARM, MINE, DIAMOND_MINE, AMBER_QUARRY, GOLD_MINE, LUMBER, REDWOOD_LUMBER, RANCH, RED_JADE_QUARRY, CHILI_FARM, TRANSPORT_BOX, SEARCH_CAMP ->
                Material.matchMaterial("PIPIFACILITIES_STATION_" + facility.name());
            default -> null;
        };
    }

    /** Replace old (ItemsAdder) displays of farm/quarry/lumber stations in this chunk with the new mod models. */
    private void refreshStationModels(org.bukkit.Chunk chunk) {
        // drop leftover station displays whose facility is gone (e.g. dismantled before the removal radius covered 3x3 quarries)
        for (var entity : chunk.getEntities()) {
            if (!(entity instanceof org.bukkit.entity.ItemDisplay) || !entity.getScoreboardTags().contains(STATION_V2_TAG)) continue;
            for (String t : entity.getScoreboardTags()) {
                if (!t.startsWith("pipi_feeder_")) continue;
                String[] c = t.substring("pipi_feeder_".length()).split("_");
                try {
                    if (c.length == 3 && chunk.getWorld().isChunkLoaded(Integer.parseInt(c[0]) >> 4, Integer.parseInt(c[2]) >> 4) && facilityAt(chunk.getWorld().getBlockAt(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]))) == null) entity.remove();
                } catch (NumberFormatException ignored) { }
            }
        }
        var section = data.getConfigurationSection("facility-views." + chunk.getWorld().getName());
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            String[] p = key.split("_");
            if (p.length != 3) continue;
            try {
                int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]), z = Integer.parseInt(p[2]);
                if ((x >> 4) != chunk.getX() || (z >> 4) != chunk.getZ()) continue;
                var block = chunk.getWorld().getBlockAt(x, y, z);
                Facility facility = facilityAt(block);
                if (facility == null || stationModelItem(facility) == null) continue;
                showStationModel(block, facility);
            } catch (NumberFormatException ignored) { }
        }
    }

    @EventHandler
    public void stationEntitiesLoaded(org.bukkit.event.world.EntitiesLoadEvent event) {
        if (data != null) refreshStationModels(event.getChunk());
    }

    private final Map<String, Integer> stationRetries = new HashMap<>();

    /** True when every chunk touching the box around c (radius r) is loaded with its entities. */
    private boolean stationEntitiesReady(Location c, int r) {
        World w = c.getWorld();
        for (int cx = (c.getBlockX() - r) >> 4; cx <= (c.getBlockX() + r) >> 4; cx++)
            for (int cz = (c.getBlockZ() - r) >> 4; cz <= (c.getBlockZ() + r) >> 4; cz++)
                if (!w.isChunkLoaded(cx, cz) || !w.getChunkAt(cx, cz).isEntitiesLoaded()) return false;
        return true;
    }

    private void showStationModel(org.bukkit.block.Block anchor, Facility facility) {
        if (facility == Facility.RANCH) fixRanch(anchor); else fixFootprint(anchor, facility);
        Material modItem = stationModelItem(facility);
        if (modItem == null && !Bukkit.getPluginManager().isPluginEnabled("ItemsAdder")) return;
        boolean wide = facility == Facility.FEEDER ? wideFeeder(anchor) : wideStation(anchor);
        Location center = anchor.getLocation().add(wide ? facility.width()/2.0 : .5, 1, wide ? facility.depth()/2.0 : .5);
        String tag = feederModelTag(anchor);
        // The display can sit in a neighbouring chunk. If any chunk of the search box has not loaded its entities yet, the old
        // display is invisible to getNearbyEntities and a duplicate would be spawned on every visit (618 stacked lumber trees).
        if (!stationEntitiesReady(center, 8)) {
            int tries = stationRetries.merge(tag, 1, Integer::sum);
            if (tries <= 20) Bukkit.getScheduler().runTaskLater(this, () -> {
                if (facilityAt(anchor) == facility) showStationModel(anchor, facility);
            }, 40L);
            return;
        }
        stationRetries.remove(tag);
        var existing = center.getWorld().getNearbyEntities(center, 8, 8, 8).stream()
            .filter(entity -> entity.getScoreboardTags().contains(tag)).toList();
        if (!existing.isEmpty()) {
            String need = facility == Facility.RANCH ? RANCH_MODEL_TAG : facility.isQuarry() ? STATION_V3_TAG : STATION_V2_TAG;
            if (modItem == null || existing.stream().allMatch(entity -> entity.getScoreboardTags().contains(need))) {
                for (int i = 1; i < existing.size(); i++) existing.get(i).remove(); // drop stacked duplicates, keep one
                return;
            }
            existing.forEach(Entity::remove); // old ItemsAdder model -> replaced below
        }
        if (modItem != null) {
            int fw = wide ? data.getInt(facilityViewKey(anchor) + ".width", facility.width()) : 1;
            int fd = wide ? data.getInt(facilityViewKey(anchor) + ".depth", facility.depth()) : 1;
            // wheat field model is 24x16 px (x -4..20, centred on the 0..16 cube): scale 2 -> exactly 3x2 blocks, no offset needed
            // quarry rock pile is 48x48 px (-16..32): scale footprint/3 -> fills the 3x3 (or an older 2x2) area
            float scale = !wide ? 1f : facility == Facility.FARM ? 2f : facility.isQuarry() ? Math.max(fw, fd) / 3f : Math.max(fw, fd);
            Location at = anchor.getLocation().add(wide ? fw/2.0 : .5, scale / 2.0, wide ? fd/2.0 : .5);
            at.getWorld().spawn(at, org.bukkit.entity.ItemDisplay.class, display -> {
                display.setItemStack(new ItemStack(modItem));
                display.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.FIXED);
                var transform = display.getTransformation();
                transform.getScale().set(scale);
                display.setTransformation(transform);
                display.setDisplayWidth(scale * 3f);
                display.setDisplayHeight(scale * 3f);
                display.addScoreboardTag(tag);
                display.addScoreboardTag(STATION_V2_TAG);
                if (facility.isQuarry()) display.addScoreboardTag(STATION_V3_TAG);
                if (facility == Facility.RANCH) display.addScoreboardTag(RANCH_MODEL_TAG);
            });
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("ItemsAdder")) return;
        try {
            Class<?> api = Class.forName("dev.lone.itemsadder.api.CustomStack");
            Object model = api.getMethod("getInstance", String.class).invoke(null, "pipi_station:" + (facility == Facility.FEEDER ? "feeder_produce" : switch (facility) {
                case AMBER_QUARRY, RED_JADE_QUARRY -> "diamond_mine";
                case CABBAGE_FARM, CHILI_FARM -> "carrot_farm";
                case REDWOOD_LUMBER -> "lumber";
                case COOKING_TABLE -> "craft";
                case RANCH -> "farm";
                default -> facility.name().toLowerCase(Locale.ROOT);
            }));
            if (model == null) return;
            ItemStack stack = (ItemStack) api.getMethod("getItemStack").invoke(model);
            center.getWorld().spawn(center, org.bukkit.entity.ItemDisplay.class, display -> {
                display.setItemStack(stack);
                display.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.FIXED);
                if (wide && facility != Facility.FEEDER) {
                    var transform = display.getTransformation();
                    transform.getScale().set(2);
                    display.setTransformation(transform);
                    display.setDisplayWidth(6f);
                    display.setDisplayHeight(6f);
                }
                display.addScoreboardTag(tag);
            });
        } catch (ReflectiveOperationException | LinkageError ex) {
            getLogger().warning("시설 모델을 불러오지 못했습니다: " + ex.getMessage());
        }
    }

    // ---- ranch (목장): one 15x15 item model + invisible barriers on Facility.ranchSolid cells ----
    static final String RANCH_MODEL_TAG = "pipi_station_ranch15";
    /**
     * Makes the barrier cells match the current layout and converts older ranches: the 6x6 barrier version (size data 6) and the
     * short-lived real-block version (oak fences, hay blocks, dirt path) are cleared first.
     */
    private void fixRanch(org.bukkit.block.Block anchor) {
        int n = Facility.RANCH_SIZE;
        String view = facilityViewKey(anchor);
        boolean convert = data.getInt(view + ".width", n) != n || data.contains(view + ".facing");
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
            if (x == 0 && z == 0) continue;
            var cell = anchor.getRelative(x, 0, z);
            if (!cell.getWorld().isChunkLoaded(cell.getX() >> 4, cell.getZ() >> 4)) continue;
            Material m = cell.getType();
            if (convert) {
                if (m == Material.OAK_FENCE || m == Material.HAY_BLOCK) { cell.setType(Material.AIR, false); m = Material.AIR; }
                var ground = cell.getRelative(0, -1, 0);
                if (ground.getType() == Material.DIRT_PATH) ground.setType(Material.GRASS_BLOCK, false);
            }
            if (Facility.ranchSolid(x, z)) { if (m.isAir() || m == Material.BARRIER) cell.setType(footprint(), false); } // fence: walk-through (pets go out to eat)
            else if (isFootprint(m)) cell.setType(Material.AIR, false);
        }
        if (convert) { data.set(view + ".width", n); data.set(view + ".depth", n); data.set(view + ".facing", null); persist(); }
    }

    private void buildFeeder(org.bukkit.block.Block anchor) {
        data.set(facilityViewKey(anchor) + ".wide", true);
        persist();
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
            if (x != 0 || z != 0) anchor.getRelative(x, 0, z).setType(footprint(), false);
        feederInventory(anchor);
        showStationModel(anchor, Facility.FEEDER);
    }
    @EventHandler(priority = EventPriority.HIGH)
    public void placeBlueprint(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        Facility facility = blueprint(item);
        if (facility == null || !acceptsBlueprintMaterial(item.getType().name(), facility)) return;
        var ground = event.getClickedBlock();
        if (ground == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (facility.comingSoon()) { player.sendMessage("§e" + facility.label + "§f 기능은 준비 중이라 아직 설치할 수 없습니다. 청사진은 그대로 보관하세요."); return; }
        var anchor = ground.getRelative(event.getBlockFace());
        String plot = plotAt(anchor.getLocation());
        int width = facility.width(); int depth = facility.depth();
        if (event.getBlockFace() != org.bukkit.block.BlockFace.UP || !ground.getType().isSolid()
            || !owns(player, plot) || !validFootprint(anchor, plot, width, depth, false)) {
            player.sendMessage("내 거주지의 비어 있는 바닥에 설치하세요.");
            return;
        }
        for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++) {
            var block = anchor.getRelative(x, 0, z);
            var bounds = org.bukkit.util.BoundingBox.of(block);
            if (block.getWorld().getNearbyEntities(bounds).stream().anyMatch(entity -> entity instanceof LivingEntity)) {
                player.sendMessage("설치 공간에서 비켜 주세요.");
                return;
            }
        }
        var previous = anchor.getState();
        anchor.setType(facility.installedBlock(), false);
        if (!recordStation(anchor, plot, facility)) {
            previous.update(true, false);
            player.sendMessage("시설을 저장하지 못했습니다.");
            return;
        }
        if (player.getGameMode() != GameMode.CREATIVE) {
            if (item.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
            else item.setAmount(item.getAmount() - 1);
        }
        if (facility != Facility.FEEDER) {
            anchor.getChunk().getPersistentDataContainer().set(wideStationKey(anchor), PersistentDataType.BYTE, (byte) 1);
            for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++)
                if ((x != 0 || z != 0) && (facility != Facility.RANCH || Facility.ranchSolid(x, z))) anchor.getRelative(x, 0, z).setType(footprint(), false);
        }
        applyFacilityLevel(player, plot, facility, anchor, item);
        finishStation(player, anchor, facility);
    }

    static boolean acceptsBlueprintMaterial(String material, Facility facility) {
        return facility != null && (material.equals("PAPER") || material.equals("PIPIFACILITIES_" + facility.name() + "_BLUEPRINT"));
    }
    private boolean recordStation(org.bukkit.block.Block anchor, String plot, Facility facility) {
        data.set(facilityViewKey(anchor) + ".width", facility.width());
        data.set(facilityViewKey(anchor) + ".depth", facility.depth());
        List<List<Integer>> positions = facilityPositions(plot, facility);
        positions.add(List.of(anchor.getX(), anchor.getY(), anchor.getZ()));
        data.set(facilityViewKey(anchor) + ".wide", true);
        return store(facilityKey(plot, facility), positions);
    }

    private void finishStation(Player player, org.bukkit.block.Block anchor, Facility facility) {
        if (facility == Facility.FEEDER) buildFeeder(anchor);
        else showStationModel(anchor, facility);
        player.sendMessage(facility.label + " 설치 완료. 우클릭하여 이용하세요.");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void placeStation(BlockPlaceEvent event) {
        var item = event.getItemInHand();
        if (!item.hasItemMeta() || !item.getItemMeta().getPersistentDataContainer().has(stationKey, PersistentDataType.STRING)) return;
        String kind = item.getItemMeta().getPersistentDataContainer().get(stationKey, PersistentDataType.STRING);
        if (kind == null) return;
        Facility facility;
        try { facility = Facility.valueOf(kind); if (facility.retired()) throw new IllegalArgumentException(); }
        catch (IllegalArgumentException ex) { event.setCancelled(true); return; }
        var block = event.getBlockPlaced();
        Player player = event.getPlayer();
        String plot = plotAt(block.getLocation());
        if (!owns(player, plot) || !facility.matches(block.getType())) {
            event.setCancelled(true);
            player.sendMessage("내 거주지에 설치하세요.");
            return;
        }
        if (!validFootprint(block, plot, facility.width(), facility.depth(), true) || event.getBlockAgainst().getY() != block.getY() - 1) {
            event.setCancelled(true);
            player.sendMessage("내 부지의 평평하고 비어 있는 공간에 설치하세요.");
            return;
        }
        if (!recordStation(block, plot, facility)) {
            event.setCancelled(true);
            player.sendMessage("시설을 저장하지 못했습니다.");
        } else {
            if (facility != Facility.FEEDER) for (int x=0;x<facility.width();x++) for(int z=0;z<facility.depth();z++)
                if((x!=0 || z!=0) && (facility != Facility.RANCH || Facility.ranchSolid(x, z))) block.getRelative(x,0,z).setType(footprint(),false);
            applyFacilityLevel(player, plot, facility, block, item);
            finishStation(player, block, facility);
        }
    }

/** Admin: /pipilife station forceremove [x y z] - tears down a (possibly broken) facility ignoring busy checks. */
    private boolean forceRemoveStation(Player admin, String[] args) {
        if (!admin.isOp() && !admin.hasPermission("pipilife.admin")) { admin.sendMessage("§c관리자 전용 명령어입니다."); return true; }
        org.bukkit.block.Block target;
        if (args.length == 5) {
            try { target = admin.getWorld().getBlockAt(Integer.parseInt(args[2]), Integer.parseInt(args[3]), Integer.parseInt(args[4])); }
            catch (NumberFormatException ex) { admin.sendMessage("§c좌표가 잘못됐습니다. /pipilife station forceremove [x y z]"); return true; }
        } else if (args.length == 2) {
            var hit = admin.rayTraceBlocks(6);
            if (hit == null || hit.getHitBlock() == null) { admin.sendMessage("§c6칸 이내의 시설 블록을 바라보세요. (또는 /pipilife station forceremove <x> <y> <z>)"); return true; }
            target = hit.getHitBlock();
        } else { admin.sendMessage("§c/pipilife station forceremove [x y z]"); return true; }

        // 1) resolve anchor + facility
        org.bukkit.block.Block anchor = feederAnchor(target);
        Facility facility = anchor == null ? null : facilityAt(anchor);
        if (anchor == null) {
            search:
            for (int dx = 0; dx <= 2; dx++) for (int dz = 0; dz <= 2; dz++) {
                var cand = target.getRelative(-dx, 0, -dz);
                String candPlot = plotAt(cand.getLocation());
                List<Integer> candPoint = List.of(cand.getX(), cand.getY(), cand.getZ());
                boolean viewed = data.contains(facilityViewKey(cand));
                for (Facility f : Facility.values()) {
                    if (candPlot == null || !facilityPositions(candPlot, f).contains(candPoint)) continue;
                    int w = Math.max(f.width(), data.getInt(facilityViewKey(cand) + ".width", 1));
                    int d = Math.max(f.depth(), data.getInt(facilityViewKey(cand) + ".depth", 1));
                    if (dx < w && dz < d) { anchor = cand; facility = f; break search; }
                }
                if (viewed && dx < Math.max(1, data.getInt(facilityViewKey(cand) + ".width", 1))
                    && dz < Math.max(1, data.getInt(facilityViewKey(cand) + ".depth", 1))) { anchor = cand; break search; }
            }
        }
        if (anchor == null) { admin.sendMessage("§c그 위치에서 시설 데이터를 찾지 못했습니다. (" + target.getX() + "," + target.getY() + "," + target.getZ() + ")"); return true; }

        String plot = plotAt(anchor.getLocation());
        String ownerId = plot == null ? null : data.getString(plotPath(plot) + ".owner");
        String coords = coordinates(anchor);
        String viewKey = facilityViewKey(anchor);
        List<Integer> point = List.of(anchor.getX(), anchor.getY(), anchor.getZ());
        List<String> report = new ArrayList<>();
        report.add("기준 블록 " + anchor.getX() + "," + anchor.getY() + "," + anchor.getZ() + " (" + anchor.getType() + ")"
            + (facility == null ? " - 시설 종류 불명(배치 목록에 없음)" : " - " + facility.label));

        // 2) level (must be read before position / legacy anchor changes)
        int keptLevel = 1;
        String levelKey = null;
        if (facility != null && plot != null) {
            if (facility == Facility.PET_STORAGE) { if (ownerId != null) levelKey = "pet-storage." + ownerId + ".level"; }
            else if (facility.isProducer()) levelKey = producerKey(plot, facility, coords) + ".level";
            if (levelKey != null) keptLevel = data.getInt(levelKey, 1);
        }

        // 3) craft process / worker data
        if (facility == Facility.CRAFT && ownerId != null) {
            String base = "town." + ownerId;
            List<Integer> pinned = data.getIntegerList(base + ".craft-anchor");
            var craftPositions = facilityPositions(plot, Facility.CRAFT);
            boolean primary = pinned.isEmpty() ? !craftPositions.isEmpty() && craftPositions.getFirst().equals(point) : pinned.equals(point);
            if (primary && pinned.isEmpty() && craftPositions.size() > 1) data.set(base + ".craft-anchor", point); // keep other stations on their own keys
            String prefix = primary ? base : base + ".craft-stations." + coords;
            List<String> job = data.getStringList(prefix + ".process");
            if (!job.isEmpty()) report.add("제작 주문 삭제됨: " + job + " (재료/완성품은 환급되지 않습니다. 필요하면 수동 보상)");
            String worker = data.getString(prefix + ".craft-worker");
            if (worker != null && !worker.isEmpty()) report.add("제작 펫 배치 해제: " + worker);
            for (String suffix : List.of(".process", ".process-hungry", ".process-hpause", ".process-paused", ".craft-worker")) data.set(prefix + suffix, null);
            if (!primary) data.set(prefix, null);
        }

        // 4) legacy producer anchor / station data
        if (facility != null && facility.staffed() && plot != null) {
            String legacy = legacyProducerKey(plot, facility);
            if (coords.equals(data.getString(legacy + ".anchor"))) { data.set(legacy + ".anchor", null); report.add("레거시 생산 기준점 해제"); }
            data.set(legacy + ".stations." + coords, null);
        }
        if (levelKey != null) data.set(levelKey, null);

        // 5) remove from every facility position list
        if (plot != null) for (Facility f : Facility.values()) {
            var positions = facilityPositions(plot, f);
            if (positions.remove(point)) {
                data.set(facilityKey(plot, f), positions.isEmpty() ? null : positions);
                report.add("배치 목록에서 제거: " + f.label);
            }
        }

        // 6) view entry (+ stored food)
        int width = Math.max(facility == null ? 1 : facility.width(), data.getInt(viewKey + ".width", 1));
        int depth = Math.max(facility == null ? 1 : facility.depth(), data.getInt(viewKey + ".depth", 1));
        width = Math.min(width, 4); depth = Math.min(depth, 4);
        int droppedFood = 0;
        if (data.contains(viewKey + ".food")) {
            for (Object o : data.getList(viewKey + ".food", List.of())) if (o instanceof ItemStack stack && !stack.getType().isAir()) {
                anchor.getWorld().dropItemNaturally(anchor.getLocation().add(.5, 1, .5), stack);
                droppedFood++;
            }
        }
        if (data.contains(viewKey)) report.add("시설 뷰 데이터 삭제" + (droppedFood > 0 ? " (보관 식량 " + droppedFood + "스택 드롭)" : ""));
        data.set(viewKey, null);
        foodInventories.remove(viewKey + ".food");
        if (!persist()) report.add("§c경고: 데이터 파일 저장에 실패했습니다. 서버 로그를 확인하세요.");

        // 7) world: wide barrier cells, chunk marker, anchor, displays
        int cells = 0;
        for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++) {
            var cell = anchor.getRelative(x, 0, z);
            if ((x != 0 || z != 0) && (isFootprint(cell.getType()) || cell.getType() == FEEDER_WALL)) { cell.setType(Material.AIR, false); cells++; }
        }
        var pdc = anchor.getChunk().getPersistentDataContainer();
        if (pdc.has(wideStationKey(anchor), PersistentDataType.BYTE)) { pdc.remove(wideStationKey(anchor)); report.add("청크 wide 마커 삭제"); }
        report.add("보조 장벽 블록 " + cells + "개 제거");
        if (!anchor.getType().isAir()) { anchor.setType(Material.AIR, false); report.add("기준 블록 제거"); }
        String tag = feederModelTag(anchor);
        int removedDisplays = 0;
        for (var entity : anchor.getWorld().getNearbyEntities(anchor.getLocation().add(.5, 1, .5), 8, 8, 8)) {
            if (entity.getScoreboardTags().contains(tag)) { entity.remove(); removedDisplays++; }
        }
        report.add("표시 엔티티 " + removedDisplays + "개 제거");

        // 8) hand the item to the admin
        if (facility != null) {
            var left = admin.getInventory().addItem(stationItem(facility, keptLevel));
            left.values().forEach(rest -> admin.getWorld().dropItemNaturally(admin.getLocation(), rest));
            report.add(facility.label + (keptLevel >= 2 ? " Lv." + keptLevel : "") + " 아이템 지급" + (left.isEmpty() ? "" : " (가방이 가득 차 바닥에 드롭)"));
        }
        admin.sendMessage("§e[강제 철거] 완료");
        for (String line : report) admin.sendMessage("§7 - " + line);
        getLogger().info("[forceremove] " + admin.getName() + " -> " + String.join(" | ", report));
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectStation(BlockBreakEvent event) {
        if(facilityAt(event.getBlock())!=null||feederAnchor(event.getBlock())!=null){event.setCancelled(true);event.getPlayer().sendMessage("건설망치로 우클릭하여 철거하세요.");}
    }
    private void removeStation(BlockBreakEvent event) {
        var anchor = event.getBlock();
        if (feederAnchor(anchor) != null) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("시설의 기준 블록을 부수면 철거할 수 있습니다.");
            return;
        }
        Facility facility = facilityAt(anchor);
        if (facility == null) return;
        if (facility == Facility.FEEDER && !feederInventory(anchor).isEmpty()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("식량 저장소를 비운 후 철거하세요.");
            return;
        }
        if (facility == Facility.TRANSPORT_BOX && !boxInventory(anchor).isEmpty()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("운반상자 안의 물건을 모두 꺼낸 후 철거하세요.");
            return;
        }
        if (facility == Facility.SEARCH_CAMP && expedition != null && expedition.busy(event.getPlayer(), anchor)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("원정을 마치고 보상을 받은 뒤 철거하세요.");
            return;
        }
        Player player = event.getPlayer();
        String plot = plotAt(event.getBlock().getLocation());
        if (!owns(player, plot)) { event.setCancelled(true); return; }
        int keptLevel = storedFacilityLevel(player, plot, facility, anchor);
        String levelKey = facilityLevelDataKey(player, plot, facility, anchor);
        boolean busy = facility == Facility.CRAFT ? craftWorkerEntry(player, event.getBlock()) != null
            || craftBusy(craftKey(player, event.getBlock(), "process"))
            : facility.staffed() && craftEntries(player).stream().anyMatch(entry -> productionFacility(player, entry) == facility
                && assignedProducer(player, entry, facility).equals(coordinates(anchor))
                && (productionSlot(player, entry) > 0 || data.getInt(craftEntryPath(player, entry) + ".stock") > 0));
        List<List<Integer>> positions = facilityPositions(plot, facility);
        positions.remove(List.of(event.getBlock().getX(), event.getBlock().getY(), event.getBlock().getZ()));
        if (busy
            || facility.staffed() && !store(legacyProducerKey(plot, facility) + ".anchor", legacyProducerAnchor(plot, facility))
            || facility == Facility.CRAFT && !pinCraftAnchor(player, plot) || !store(facilityKey(plot, facility), positions.isEmpty() ? null : positions)) {
            event.setCancelled(true);
            player.sendMessage("작업을 중단하고 배치를 해제한 뒤 철거하세요.");
        } else {
            if (facility == Facility.FEEDER && wideFeeder(anchor)) {
                for (int x = 0; x <= 1; x++) for (int z = 0; z <= 1; z++) {
                    var cell = anchor.getRelative(x, 0, z);
                    if ((x != 0 || z != 0) && cell.getType() == FEEDER_WALL) cell.setType(Material.AIR, false);
                }
            }
            if (wideStation(anchor)) {
                for (int x = 0; x < data.getInt(facilityViewKey(anchor)+".width",2); x++) for (int z = 0; z < data.getInt(facilityViewKey(anchor)+".depth",2); z++) {
                    var cell = anchor.getRelative(x, 0, z);
                    if ((x != 0 || z != 0) && isFootprint(cell.getType())) cell.setType(Material.AIR, false);
                }
                anchor.getChunk().getPersistentDataContainer().remove(wideStationKey(anchor));
            }
            data.set(facilityViewKey(anchor), null);
            if (levelKey != null) data.set(levelKey, null);
            foodInventories.remove(facilityViewKey(anchor) + ".food");
            foodInventories.remove(facilityViewKey(anchor) + ".box");
            persist();
            String tag = feederModelTag(anchor);
            double reach = facility == Facility.RANCH ? Facility.RANCH_SIZE / 2.0 + 1 : 4;
            anchor.getWorld().getNearbyEntities(anchor.getLocation().add(facility == Facility.RANCH ? Facility.RANCH_SIZE / 2.0 : 1.5, 1, facility == Facility.RANCH ? Facility.RANCH_SIZE / 2.0 : 1.5), reach, reach, reach).stream() // tag is per-anchor; wide box covers 3x3 quarry displays (lifted by scale/2)
                .filter(entity -> entity.getScoreboardTags().contains(tag)).forEach(org.bukkit.entity.Entity::remove);
            event.setDropItems(false);
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), stationItem(facility, keptLevel)).setOwner(player.getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void facilityExplosion(org.bukkit.event.entity.EntityExplodeEvent event) {
        event.blockList().removeIf(block -> facilityAt(block) != null || feederAnchor(block) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void facilityBlockExplosion(org.bukkit.event.block.BlockExplodeEvent event) {
        event.blockList().removeIf(block -> facilityAt(block) != null || feederAnchor(block) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void facilityPistonExtend(org.bukkit.event.block.BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> facilityAt(block) != null || feederAnchor(block) != null)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void facilityPistonRetract(org.bukkit.event.block.BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> facilityAt(block) != null || feederAnchor(block) != null)) event.setCancelled(true);
    }

    // ---- worker hunger: time-based decay while working, walk to the nearest stocked feeder to eat ----
    private static final int EAT_THRESHOLD = 20;
    /** 한 번에 1개, 다음 1개까지 쉬는 시간. MEAL_SLACK = 1초 틱의 오차. */
    private static final long EAT_MILLIS = 3000L, MEAL_SLACK = 250L;
    private static final long MAX_CATCH_UP = 12L * 3_600_000L;
    private enum Meal { WORK, GO, EAT, BACK, WAIT }
    private static final class Eater { Meal phase = Meal.WORK; long until; org.bukkit.block.Block feeder; }
    private record WCtx(OfflinePlayer player, String entry, String path, Facility facility, org.bukkit.block.Block block, String anchor, String plot, int slot) {
        String key() { return player.getUniqueId() + ":" + entry; }
    }
    private final Map<String, Eater> eaters = new HashMap<>();
    private boolean hungerDirty;
    private long lastHungerPersist;

    /** Food lost per minute while a pet is actually working: Lv.1 3, Lv.2 6, Lv.3 12. */
    static int hungerPerMinute(int level) { return level >= 3 ? 12 : level == 2 ? 6 : 3; }

    private Location feederSpot(org.bukkit.block.Block feeder) { return feeder.getLocation().add(.5, 0, -.5); }

    private Location stationSpot(WCtx c) {
        return c.facility() == Facility.CRAFT ? c.block().getLocation().add(1.5, 0, -.7)
            : c.block().getLocation().add(.4 + c.slot() * .45, 0, -.7);
    }

    private static long travelMillis(Location from, Location to) {
        if (from.getWorld() == null || !from.getWorld().equals(to.getWorld())) return 1500L;
        return Math.min(40_000L, Math.max(1500L, (long) (from.distance(to) / 3.0 * 1000.0)));
    }

    private boolean feederHasFood(org.bukkit.block.Block feeder) {
        if (!feeder.getWorld().isChunkLoaded(feeder.getX() >> 4, feeder.getZ() >> 4)) return false;
        for (ItemStack stack : feederInventory(feeder).getStorageContents())
            if (stack != null && town.storageNutrition(stack) > 0) return true;
        return false;
    }

    /** Nearest feeder (by distance from {@code from}) on the owner's plot that currently has food; null when none has. */
    private org.bukkit.block.Block pickFeeder(WCtx c, Location from) {
        org.bukkit.block.Block best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var feeder : facilityBlocks(c.plot(), Facility.FEEDER)) {
            if (!feeder.getWorld().equals(from.getWorld())) continue;
            double distance = feederSpot(feeder).distanceSquared(from);
            if (distance < bestDistance && feederHasFood(feeder)) { best = feeder; bestDistance = distance; }
        }
        return best;
    }

    /** One bite: exactly one food item. */
    private boolean eatFrom(WCtx c, org.bukkit.block.Block feeder) {
        Inventory inventory = feederInventory(feeder);
        ItemStack[] contents = inventory.getStorageContents();
        int food = data.getInt(c.path() + ".food");
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            int nutrition = town.storageNutrition(stack);
            if (nutrition <= 0) continue;
            contents[i] = stack.getAmount() == 1 ? null : stack.clone();
            if (contents[i] != null) contents[i].setAmount(stack.getAmount() - 1);
            data.set(c.path() + ".food", Math.min(MAX_FOOD, food + nutrition));
            inventory.setStorageContents(contents);
            if (inventory.getHolder() instanceof FoodHolder holder) data.set(holder.key, Arrays.asList(inventory.getContents()));   // 저장은 30초마다 한꺼번에
            hungerDirty = true;
            return true;
        }
        return false;
    }

    /** True when one more item from this feeder still fits without wasting 포만감. */
    private boolean wantsMore(WCtx c, org.bukkit.block.Block feeder) {
        if (!feederHasFood(feeder)) return false;
        for (ItemStack stack : feederInventory(feeder).getStorageContents()) {
            int nutrition = town.storageNutrition(stack);
            if (nutrition > 0) return data.getInt(c.path() + ".food") + nutrition <= MAX_FOOD;   // eatFrom takes the first food it finds
        }
        return false;
    }

    private void hungerTick() {
        long now = System.currentTimeMillis();
        Set<String> seen = new HashSet<>();
        Set<UUID> owners = new LinkedHashSet<>();
        for (String id : allPlotIds()) {
            String owner = data.getString(plotPath(id) + ".owner");
            if (owner == null) continue;
            try { owners.add(UUID.fromString(owner)); }
            catch (IllegalArgumentException ex) { /* invalid owner id: skip */ }
        }
        for (UUID ownerId : owners) {
            OfflinePlayer player = Bukkit.getOfflinePlayer(ownerId);
            try {
                String plot = ownedPlot(player);
                if (plot == null) continue;
                for (var station : facilityBlocks(plot, Facility.CRAFT)) {
                    String entry = craftWorkerEntry(player, station);
                    if (entry == null) continue;
                    stepGroup(List.of(new WCtx(player, entry, craftEntryPath(player, entry), Facility.CRAFT, station, coordinates(station), plot, 0)), now, seen);
                }
                Map<String, List<WCtx>> groups = new LinkedHashMap<>();
                for (String entry : craftEntries(player)) {
                    Facility facility = productionFacility(player, entry);
                    int slot = productionSlot(player, entry);
                    if (facility == null || slot <= 0 || productionAptitude(player, entry, facility) < 1) continue;
                    String anchor = assignedProducer(player, entry, facility);
                    var block = facilityBlocks(plot, facility).stream().filter(b -> coordinates(b).equals(anchor)).findFirst().orElse(null);
                    if (block == null) continue;
                    groups.computeIfAbsent(facility.name() + "/" + anchor, k -> new ArrayList<>())
                        .add(new WCtx(player, entry, craftEntryPath(player, entry), facility, block, anchor, plot, slot));
                }
                for (List<WCtx> group : groups.values()) stepGroup(group, now, seen);
                carryToBoxes(player, plot, now);
            } catch (RuntimeException ex) {
                String name = player.getName();
                getLogger().warning("펫 포만감 처리 오류 (" + (name == null ? ownerId.toString() : name) + "): " + ex);
            }
        }
        eaters.keySet().retainAll(seen);
        if (hungerDirty && now - lastHungerPersist >= 30_000L) {
            hungerDirty = false;
            lastHungerPersist = now;
            persist();
        }
    }

    /** Advances one station (craft table: one pet, producer facility: its pet group) from its saved timestamp up to {@code now}. */
    private void stepGroup(List<WCtx> group, long now, Set<String> seen) {
        WCtx first = group.get(0);
        boolean producer = first.facility() != Facility.CRAFT;
        long last = Long.MAX_VALUE;
        for (WCtx c : group) {
            seen.add(c.key());
            long stamp = data.getLong(c.path() + ".hts");
            if (stamp <= 0) { long since = data.getLong(c.path() + ".since"); stamp = producer && since > 0 ? since : now; }
            last = Math.min(last, stamp);
        }
        last = Math.max(last, now - MAX_CATCH_UP);
        if (!producer) {
            String legacy = craftKey(first.player(), first.block(), "process") + "-hungry";
            if (data.contains(legacy)) data.set(legacy, null);
        }
        while (last < now) {
            long t = now - last > 60_000L ? last + 10_000L : now;
            long step = t - last;
            Eater[] eating = new Eater[group.size()];
            boolean[] working = new boolean[group.size()];
            int groupStock = 0, cap = CAPACITY;
            long paused = 0;
            if (producer) {
                for (WCtx c : group) groupStock += data.getInt(c.path() + ".stock");
                cap = facilityCapacity(first.player(), first.facility(), first.anchor());
                paused = data.getLong(producerKey(first.plot(), first.facility(), first.anchor()) + ".paused");
            }
            for (int i = 0; i < group.size(); i++) {
                WCtx c = group.get(i);
                eating[i] = eaterOf(c, t);
                working[i] = eating[i].phase == Meal.WORK && !data.getBoolean(c.path() + ".away") && data.getInt(c.path() + ".food") > 0
                    && (first.facility() == Facility.TRANSPORT_BOX ? paused == 0 && carrying(first.anchor(), t) : producer ? paused == 0 && groupStock < cap : craftRunning(c, t));
            }
            if (producer) settleFacilityRaw(first.player(), first.facility(), first.anchor(), paused > 0 ? Math.min(paused, t) : t);
            double idleRate = getConfig().getDouble("pet-hunger.idle-per-minute", 1.0);   // 작업 대기 중(배치됐지만 쉬는 중)에도 천천히 배고파짐
            for (int i = 0; i < group.size(); i++) {
                WCtx c = group.get(i);
                if (working[i]) decay(c, step);
                else if (idleRate > 0 && eating[i].phase == Meal.WORK && !data.getBoolean(c.path() + ".away") && data.getInt(c.path() + ".food") > 0) decayAt(c, step, idleRate);
            }
            for (int i = 0; i < group.size(); i++) mealStep(group.get(i), eating[i], t);
            last = t;
            hungerDirty = true;
        }
        for (WCtx c : group) data.set(c.path() + ".hts", last);
    }

    /** True while the craft table's order is progressing (not finished and not paused by anyone). */
    private boolean craftRunning(WCtx c, long t) {
        List<String> job = data.getStringList(craftKey(c.player(), c.block(), "process"));
        if (job.size() < 6) return false;
        try {
            long ready = Long.parseLong(job.get(1));
            long paused = job.size() >= 7 ? Long.parseLong(job.get(6)) : 0;
            return paused == 0 && t < ready;
        } catch (NumberFormatException ex) { return false; }
    }

    private Eater eaterOf(WCtx c, long t) {
        Eater eater = eaters.get(c.key());
        if (eater != null) return eater;
        eater = new Eater();
        eaters.put(c.key(), eater);
        if (data.getBoolean(c.path() + ".away")) {   // restarted while the pet was out: head for a feeder again (or just come back)
            var target = pickFeeder(c, stationSpot(c));
            eater.phase = target != null ? Meal.GO : Meal.BACK;
            eater.feeder = target;
            eater.until = t;
        }
        return eater;
    }

    private void decay(WCtx c, long step) {
        int level = Math.max(1, c.facility() == Facility.CRAFT ? craftAptitude(c.player(), c.entry()) : productionAptitude(c.player(), c.entry(), c.facility()));
        decayAt(c, step, hungerPerMinute(level));
    }

    /** Food loss at perMinute (working: by level, idle: config pet-hunger.idle-per-minute); fractions carry over in food-acc. */
    private void decayAt(WCtx c, long step, double perMinute) {
        double acc = data.getDouble(c.path() + ".food-acc", 0) + perMinute * step / 60000.0;
        int drop = (int) acc;
        acc -= drop;
        int food = data.getInt(c.path() + ".food");
        if (drop >= food) { drop = food; acc = 0; }
        if (drop > 0) data.set(c.path() + ".food", food - drop);
        data.set(c.path() + ".food-acc", acc == 0 ? null : acc);
    }

    /** Pauses / resumes the craft order of a hunger-stopped pet (progress is kept, the finish time is pushed back by the pause). */
    private void setWorkPaused(WCtx c, boolean pause, long t) {
        if (c.facility() != Facility.CRAFT) return;
        String processKey = craftKey(c.player(), c.block(), "process"), flag = processKey + "-hpause";
        List<String> job = data.getStringList(processKey);
        if (job.size() < 6) { if (data.contains(flag)) data.set(flag, null); return; }
        try {
            long ready = Long.parseLong(job.get(1)), paused = job.size() >= 7 ? Long.parseLong(job.get(6)) : 0;
            if (pause) {
                if (paused > 0 || t >= ready) return;
                data.set(processKey, List.of(job.get(0), job.get(1), job.get(2), job.get(3), job.get(4), job.get(5), Long.toString(t)));
                data.set(flag, true);
            } else if (data.getBoolean(flag)) {
                if (paused > 0) data.set(processKey, List.of(job.get(0), Long.toString(ready + Math.max(0, t - paused)),
                    job.get(2), job.get(3), job.get(4), job.get(5), "0"));
                data.set(flag, null);
            }
        } catch (NumberFormatException ex) { data.set(flag, null); }
    }

    private void goEat(WCtx c, Eater eater, org.bukkit.block.Block feeder, Location from, long t) {
        data.set(c.path() + ".away", true);
        setWorkPaused(c, true, t);
        eater.phase = Meal.GO;
        eater.feeder = feeder;
        eater.until = t + travelMillis(from, feederSpot(feeder));
    }

    /**
     * Meal state machine. WORK: at hunger <= 20 walk to the nearest feeder that has food (none: keep working, stop at 0 and WAIT).
     * GO: on arrival, eat if the feeder still has food, else try the next nearest, else walk back. EAT: one item every 3 s until full, then BACK.
     * BACK: on arrival resume work. WAIT: idle at the station until any feeder gets food.
     */
    private void mealStep(WCtx c, Eater eater, long t) {
        int food = data.getInt(c.path() + ".food");
        Location home = stationSpot(c);
        switch (eater.phase) {
            case WORK, WAIT -> {
                if (food <= EAT_THRESHOLD) {
                    var target = pickFeeder(c, home);
                    if (target != null) { goEat(c, eater, target, home, t); return; }
                    if (food <= 0) { eater.phase = Meal.WAIT; setWorkPaused(c, true, t); return; }
                }
                eater.phase = Meal.WORK;
                if (food > 0) setWorkPaused(c, false, t);
            }
            case GO -> {
                if (t < eater.until) return;
                if (eater.feeder != null && feederHasFood(eater.feeder)) { eater.phase = Meal.EAT; eater.until = t + EAT_MILLIS; return; }
                Location at = eater.feeder == null ? home : feederSpot(eater.feeder);
                var next = pickFeeder(c, at);
                if (next != null) { eater.feeder = next; eater.until = t + travelMillis(at, feederSpot(next)); }
                else { eater.phase = Meal.BACK; eater.until = t + travelMillis(at, home); }
            }
            case EAT -> {
                if (t < eater.until - MEAL_SLACK) return;
                while (t >= eater.until - MEAL_SLACK) {   // 3초에 1개씩, 배가 찰 때까지
                    if (eater.feeder == null || !feederHasFood(eater.feeder) || !eatFrom(c, eater.feeder)) {
                        if (data.getInt(c.path() + ".food") <= EAT_THRESHOLD) { eater.phase = Meal.GO; eater.until = t; return; }
                        break;
                    }
                    if (!wantsMore(c, eater.feeder)) break;
                    eater.until += EAT_MILLIS;
                    if (t < eater.until - MEAL_SLACK) return;
                }
                eater.phase = Meal.BACK;
                eater.until = t + (eater.feeder == null ? 0 : travelMillis(feederSpot(eater.feeder), home));
            }
            case BACK -> {
                if (t < eater.until) return;
                data.set(c.path() + ".away", null);
                eater.phase = Meal.WORK;
                eater.feeder = null;
                if (food > 0) setWorkPaused(c, false, t);
                else if (pickFeeder(c, home) == null) { eater.phase = Meal.WAIT; setWorkPaused(c, true, t); }
            }
        }
    }

    /** HUD text for an assigned worker: 작업 중 / 식사하러 가는 중 / 식사 중 / 복귀 중 / 식량 없음 - 대기 중. */
    String workerStatus(Player player, String entry) {
        Eater eater = eaters.get(player.getUniqueId() + ":" + entry);
        if (eater != null) switch (eater.phase) {
            case GO -> { return "식사하러 가는 중"; }
            case EAT -> { return "식사 중"; }
            case BACK -> { return "작업대로 복귀 중"; }
            case WAIT -> { return "식량 없음 - 대기 중"; }
            default -> { }
        }
        if (data.getInt(craftEntryPath(player, entry) + ".food") <= 0) return "식량 없음 - 대기 중";
        return "작업 중";
    }

    private final Map<String, Inventory> foodInventories = new HashMap<>();

    private static final class FoodHolder implements InventoryHolder {
        final String key;
        Inventory inventory;
        FoodHolder(String key) { this.key = key; }
        @Override public Inventory getInventory() { return inventory; }
    }

    /** 식량 저장소 usable slots (was 6). Stored food from the old extra slots is folded into these on load. */
    private static final int FEEDER_SLOTS = 3;

    private void compactFeeder(Inventory inventory, org.bukkit.block.Block block) {
        ItemStack[] contents = inventory.getStorageContents();
        List<ItemStack> extra = new ArrayList<>();
        for (int i = FEEDER_SLOTS; i < contents.length; i++)
            if (contents[i] != null && !contents[i].getType().isAir()) { extra.add(contents[i]); contents[i] = null; }
        if (extra.isEmpty()) return;
        Location drop = block.getLocation().add(.5, 1, .5);
        for (ItemStack item : extra) {
            ItemStack rest = item.clone();
            for (int i = 0; i < FEEDER_SLOTS && rest.getAmount() > 0; i++) {
                ItemStack existing = contents[i];
                if (existing == null || existing.getType().isAir()) { contents[i] = rest.clone(); rest.setAmount(0); }
                else if (existing.isSimilar(rest)) {
                    int move = Math.min(rest.getAmount(), existing.getMaxStackSize() - existing.getAmount());
                    if (move > 0) { existing.setAmount(existing.getAmount() + move); rest.setAmount(rest.getAmount() - move); }
                }
            }
            if (rest.getAmount() > 0) block.getWorld().dropItemNaturally(drop, rest);
        }
        inventory.setStorageContents(contents);
        getLogger().info("식량 저장소 칸 축소: " + block.getX() + "," + block.getY() + "," + block.getZ() + " 의 4~6번 칸 식량을 이전했습니다.");
    }

    private Inventory feederInventory(org.bukkit.block.Block block) {
        if (block.getState() instanceof org.bukkit.block.Barrel barrel) { compactFeeder(barrel.getInventory(), block); return barrel.getInventory(); }
        String key = facilityViewKey(block) + ".food";
        return foodInventories.computeIfAbsent(key, ignored -> {
            FoodHolder holder = new FoodHolder(key);
            holder.inventory = Bukkit.createInventory(holder, 27, "식량 저장소");
            List<?> items = data.getList(key, List.of());
            for (int i = 0; i < Math.min(items.size(), 27); i++)
                if (items.get(i) instanceof ItemStack item) holder.inventory.setItem(i, item);
            compactFeeder(holder.inventory, block);
            saveFeederInventory(holder.inventory);
            return holder.inventory;
        });
    }

    /** 운반상자: 54칸. 내용은 시설 기록(facility-views ... .box)에 저장되고, 열기·닫기 저장은 식량 저장소와 같은 길을 쓴다. */
    private Inventory boxInventory(org.bukkit.block.Block block) {
        return foodInventories.computeIfAbsent(facilityViewKey(block) + ".box", key -> {
            FoodHolder holder = new FoodHolder(key);
            holder.inventory = Bukkit.createInventory(holder, 54, "운반상자");
            List<?> items = data.getList(key, List.of());
            for (int i = 0; i < Math.min(items.size(), 54); i++)
                if (items.get(i) instanceof ItemStack item) holder.inventory.setItem(i, item);
            return holder.inventory;
        });
    }

    /** Puts up to amount of the item into the plot's boxes (first box with room first); returns how many fitted. */
    private int putInBoxes(List<org.bukkit.block.Block> boxes, ItemStack item, int amount) {
        int left = amount;
        for (var box : boxes) {
            if (left <= 0) break;
            Inventory inventory = boxInventory(box);
            int before = left;
            while (left > 0) {
                ItemStack part = item.clone();
                int size = Math.min(left, item.getMaxStackSize());
                part.setAmount(size);
                int rest = inventory.addItem(part).values().stream().mapToInt(ItemStack::getAmount).sum();
                left -= size - rest;
                if (rest > 0) break;   // this box is full
            }
            if (left != before) { data.set(((FoodHolder) inventory.getHolder()).key, Arrays.asList(inventory.getContents())); hungerDirty = true; }
        }
        return amount - left;
    }

    /** One carrying trip of a 운반상자's pets, and how many items one pet brings per trip (Lv.1 4, Lv.2 8, Lv.3 16). */
    private static final long CARRY_MILLIS = 5000L;
    static int carryLoad(int level) { return level >= 3 ? 16 : level == 2 ? 8 : 4; }
    /** Box anchor -> last trip / last trip that actually moved something (the pets idle when there is nothing to fetch). */
    private final Map<String, Long> boxTrips = new HashMap<>(), boxMoved = new HashMap<>();
    private boolean carrying(String anchor, long now) { return now - boxMoved.getOrDefault(anchor, 0L) < CARRY_MILLIS * 2; }

    private int carryPerTrip(OfflinePlayer player, String anchor) {
        int load = 0;
        for (String entry : facilityGroup(player, Facility.TRANSPORT_BOX, anchor)) {
            String path = craftEntryPath(player, entry);
            Eater eater = eaters.get(player.getUniqueId() + ":" + entry);
            if (data.getInt(path + ".food") <= 0 || data.getBoolean(path + ".away") || eater != null && eater.phase != Meal.WORK) continue;
            int one = carryLoad(productionAptitude(player, entry, Facility.TRANSPORT_BOX));
            load += shinyEntry(player, entry) ? (int) Math.ceil(one * (1 + SHINY_SPEED)) : one;
        }
        return load;
    }

    /** 운반상자에 배치된 운반 펫들이 5초마다 부지의 생산 시설·목장 생산품과 기본 작업대의 완성품을 자기 상자로 옮긴다 (주인이 접속 중이 아니어도). */
    private void carryToBoxes(OfflinePlayer player, String plot, long now) {
        for (var box : facilityBlocks(plot, Facility.TRANSPORT_BOX)) {
            String anchor = coordinates(box);
            if (now - boxTrips.getOrDefault(anchor, 0L) < CARRY_MILLIS - MEAL_SLACK) continue;
            boxTrips.put(anchor, now);
            if (data.getLong(producerKey(plot, Facility.TRANSPORT_BOX, anchor) + ".paused") > 0) continue;
            int load = carryPerTrip(player, anchor);
            if (load > 0) carryTrip(player, plot, now, List.of(box), load);
        }
    }

    /** Moves up to load items into the boxes. */
    private void carryTrip(OfflinePlayer player, String plot, long now, List<org.bukkit.block.Block> boxes, int load) {
        int[] left = {load};
        for (String entry : craftEntries(player)) {
            String path = craftEntryPath(player, entry);
            if (left[0] <= 0) break;
            int stock = data.getInt(path + ".stock");
            Facility facility = stock > 0 ? productionFacility(player, entry) : null;
            if (facility == null || !facility.isProducer()) continue;
            ItemStack item = switch (facility) {
                case RANCH -> ranchItem(entryPet(entry));
                case FARM -> town.foodItem("straw");
                case CARROT_FARM -> town.foodItem("pet_carrot");
                default -> new ItemStack(product(facility));
            };
            int moved = putInBoxes(boxes, item, Math.min(stock, left[0]));
            if (moved > 0) { data.set(path + ".stock", stock - moved); left[0] -= moved; }
        }
        Player online = player.getPlayer();
        for (var station : facilityBlocks(plot, Facility.CRAFT)) {
            String key = craftKey(player, station, "process");
            List<String> job = data.getStringList(key);
            if (job.size() < 3) continue;
            List<String> next = town.carryCraft(job, now, item -> {
                if (left[0] <= 0 || putInBoxes(boxes, item, 1) != 1) return false;
                left[0]--;
                return true;
            });
            if (next == null) continue;
            data.set(key, next);
            hungerDirty = true;
            if (online != null) { tutorialCrafted(online, job.get(0)); refreshCraft(online); }
        }
        if (left[0] < load) for (var box : boxes) boxMoved.put(coordinates(box), now);
    }

    /** True while a craft order still holds the station; an order whose items were all taken (only waiting for the 제작 완료 reset) is cleared here. */
    private boolean craftBusy(String key) {
        if (!data.contains(key)) return false;
        if (!TownSystems.craftTaken(data.getStringList(key))) return true;
        data.set(key, null);
        data.set(key + "-hpause", null);
        return false;
    }

    private void saveFeederInventory(Inventory inventory) {
        if (inventory.getHolder() instanceof FoodHolder holder)
            store(holder.key, Arrays.asList(inventory.getContents()));
    }

    @EventHandler
    public void closeFoodInventory(InventoryCloseEvent event) {
        saveFeederInventory(event.getInventory());
    }

    @Override public void onDisable() {
        PartySystem.clearVoice();
        if(wildRegions!=null)wildRegions.shutdown();
        if(raid!=null)raid.shutdown();
        if(sorrow!=null)sorrow.shutdown();
        if(ahamkaraEntry!=null)ahamkaraEntry.shutdown();
        if(ahamkaraRift!=null)ahamkaraRift.shutdown();
        if(ahamkaraGate!=null)ahamkaraGate.shutdown();
        if(ahamkaraHeart!=null)ahamkaraHeart.shutdown();
        if(voidTower!=null)voidTower.shutdown();
        if(casino!=null)casino.close();
        if(tutorial!=null)tutorial.close();
        if(customPets!=null)customPets.close();
        if(damageNumbers!=null)damageNumbers.shutdown();
        if(hitEffects!=null)hitEffects.shutdown();
        if(dummies!=null)dummies.shutdown();
        if(captures!=null)captures.close();
        if(healthBars!=null)healthBars.close();
        if(resourceNodes!=null)resourceNodes.close();
        if (mounts != null) mounts.close();
        if (armory != null) armory.close();
        if (tradeWindow != null) tradeWindow.close();
        if (skills != null) skills.shutdown();
        if (combat != null) combat.removeModifiers();
        if (town != null) town.close();
        for (Inventory inventory : foodInventories.values()) saveFeederInventory(inventory);
        if (data != null) persist();
    }

    private void migrateFacilityBlocks(World world) {
        var plots = data.getConfigurationSection("plots");
        if (plots == null) return;
        for (String plot : plots.getKeys(false)) for (Facility facility : Facility.values())
            for (List<Integer> point : facilityPositions(plot, facility)) {
                var anchor = world.getBlockAt(point.get(0), point.get(1), point.get(2));
                if (anchor.getType() != facility.block) continue;
                if (anchor.getState() instanceof org.bukkit.block.Barrel barrel) {
                    data.set(facilityViewKey(anchor) + ".food", Arrays.asList(barrel.getInventory().getContents()));
                    if (!persist()) throw new IllegalStateException("시설 식량 이전 저장에 실패했습니다.");
                    barrel.getInventory().clear();
                }
                anchor.setType(facility.installedBlock(), false);
                data.set(facilityViewKey(anchor) + ".wide", true);
                for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
                    if ((x != 0 || z != 0) && (isFootprint(anchor.getRelative(x,0,z).getType())
                        || facility == Facility.FEEDER && anchor.getRelative(x,0,z).getType() == FEEDER_WALL))
                        anchor.getRelative(x,0,z).setType(footprint(), false);
            }
        persist();
    }

    private boolean foodStorage(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof FoodHolder food && !food.key.endsWith(".box") || inventory != null && inventory.getHolder() instanceof org.bukkit.block.Barrel barrel
            && facilityAt(barrel.getBlock()) == Facility.FEEDER;
    }

    @EventHandler
    public void foodStorageClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!foodStorage(top)) return;
        int slot = event.getRawSlot();
        if (event.isShiftClick()) {
            if (slot < top.getSize()) return;
            event.setCancelled(true);
            ItemStack input = event.getCurrentItem();
            if (town.storageNutrition(input) == 0) return;
            int remaining = input.getAmount();
            for (int i = 0; i < FEEDER_SLOTS && remaining > 0; i++) {
                ItemStack existing = top.getItem(i);
                if (existing != null && !existing.getType().isAir() && !existing.isSimilar(input)) continue;
                int previous = existing == null || existing.getType().isAir() ? 0 : existing.getAmount();
                int transfer = Math.min(remaining, input.getMaxStackSize() - previous);
                if (transfer <= 0) continue;
                ItemStack stack = input.clone();
                stack.setAmount(previous + transfer);
                top.setItem(i, stack);
                remaining -= transfer;
            }
            input.setAmount(remaining);
            event.setCurrentItem(remaining == 0 ? null : input);
        } else if (event.getClick() == ClickType.DOUBLE_CLICK
            || slot >= 0 && slot < top.getSize() && (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT
                || !event.getCursor().getType().isAir() && (slot >= FEEDER_SLOTS || town.storageNutrition(event.getCursor()) == 0))) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void foodStorageDrag(InventoryDragEvent event) {
        if (foodStorage(event.getView().getTopInventory())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void foodStorageHopper(InventoryMoveItemEvent event) {
        if (foodStorage(event.getDestination())) event.setCancelled(true);
    }

    private org.bukkit.block.Block craftContext;

    private void withCraftStation(org.bukkit.block.Block station, Runnable action) {
        var previous = craftContext;
        craftContext = station;
        try { action.run(); }
        finally { craftContext = previous; }
    }

    private org.bukkit.block.Block craftStation(Player player) {
        if (craftContext != null) return craftContext;
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof StationMenu menu
            && facilityAt(menu.station) == Facility.CRAFT) return menu.station;
        return facilityBlocks(ownedPlot(player), Facility.CRAFT).stream()
            .filter(block -> block.getWorld().equals(player.getWorld()))
            .min(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(player.getLocation())))
            .orElse(null);
    }

    private String craftBase(OfflinePlayer player) { return "town." + player.getUniqueId(); }

    private boolean pinCraftAnchor(Player player, String plot) {
        String key = craftBase(player) + ".craft-anchor";
        if (data.contains(key)) return true;
        var positions = facilityPositions(plot, Facility.CRAFT);
        return positions.isEmpty() || store(key, positions.getFirst());
    }

    private String craftKey(OfflinePlayer player, org.bukkit.block.Block station, String suffix) {
        String base = craftBase(player);
        if (station == null) return base + "." + suffix;
        var position = List.of(station.getX(), station.getY(), station.getZ());
        var anchor = data.getIntegerList(base + ".craft-anchor");
        if (anchor.isEmpty()) {
            var positions = facilityPositions(ownedPlot(player), Facility.CRAFT);
            if (!positions.isEmpty()) anchor = positions.getFirst();
        }
        if (position.equals(anchor)) return base + "." + suffix;
        return base + ".craft-stations." + station.getX() + "_" + station.getY() + "_" + station.getZ() + "." + suffix;
    }

    private Set<String> craftWorkers(Player player) {
        Set<String> workers = new HashSet<>();
        for (var block : facilityBlocks(ownedPlot(player), Facility.CRAFT)) {
            String entry = craftWorkerEntry(player, block);
            if (entry != null) workers.add(entry);
        }
        return workers;
    }

    /** Saved craft-worker entry for a station, or null when absent/invalid (removed species, wrong aptitude). */
    private String craftWorkerEntry(OfflinePlayer player, org.bukkit.block.Block station) {
        String entry = data.getString(craftKey(player, station, "craft-worker"));
        if (entry == null || entry.isEmpty()) return null;
        Pet pet = entryPet(entry);
        return pet == null || !sameAptitudeKind(Facility.CRAFT, pet.aptitude) ? null : entry;
    }

    private String craftWorkerKey(Player player) { return craftKey(player, craftStation(player), "craft-worker"); }
    String processKey(Player player) { return craftKey(player, craftStation(player), "process"); }

    private Pet craftWorker(Player player) {
        String value = data.getString(craftWorkerKey(player));
        return Arrays.stream(Pet.values()).filter(pet -> pet.name().equals(value)).findFirst().orElse(null);
    }

    boolean atCraftStation(Player player) {
        var station = craftStation(player);
        return station != null && facilityAt(station) == Facility.CRAFT
            && owns(player, plotAt(station.getLocation())) && station.getWorld().equals(player.getWorld())
            && station.getLocation().add(.5,.5,.5).distanceSquared(player.getLocation()) <= 36;
    }

    boolean nearFacility(Player player, Facility facility) {
        return owns(player, plotAt(player.getLocation())) && facilityBlocks(ownedPlot(player), facility).stream()
            .anyMatch(block -> block.getWorld().equals(player.getWorld())
                && nearStation(player, block));
    }

    /**
     * Within 6 blocks of the facility's footprint (not just its anchor corner): a 15x15 ranch opened from its middle or far side
     * used to fail the anchor-distance check, so pet clicks and drags in its menu were silently ignored.
     */
    boolean nearStation(Player player, org.bukkit.block.Block anchor) {
        if (!player.getWorld().equals(anchor.getWorld())) return false;
        String view = facilityViewKey(anchor);
        int w = Math.max(1, data.getInt(view + ".width", 1)), d = Math.max(1, data.getInt(view + ".depth", 1));
        var at = player.getLocation();
        double dx = Math.max(0, Math.max(anchor.getX() - at.getX(), at.getX() - (anchor.getX() + w)));
        double dz = Math.max(0, Math.max(anchor.getZ() - at.getZ(), at.getZ() - (anchor.getZ() + d)));
        double dy = at.getY() - (anchor.getY() + .5);
        return dx * dx + dz * dz + dy * dy <= 36;
    }

    int craftLevel(Player player) {
        String worker = data.getString(craftWorkerKey(player));
        return worker == null ? 0 : craftAptitude(player, worker);
    }

    int craftFood(Player player) {
        String worker = data.getString(craftWorkerKey(player));
        return worker == null ? 0 : data.getInt(craftEntryPath(player, worker) + ".food");
    }

    void refreshCraft(Player player) {
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof StationMenu menu
            && facilityAt(menu.station) == Facility.CRAFT && menu.station.equals(craftStation(player)) && atCraftStation(player))
            openMenu(player, menu.selected, menu.station, menu.craftPage, menu.craftSelection);
    }

    boolean startCraft(Player player, String recipe, long ready, int count, long interval) {
        String worker = data.getString(craftWorkerKey(player));
        if (worker == null || !atCraftStation(player) || craftBusy(processKey(player))) return false;
        long now = System.currentTimeMillis();
        Workshop state = productionState(player, worker, now);
        if (state.active()) return false;
        data.set(processKey(player), List.of(recipe, Long.toString(ready), worker, Integer.toString(count), Long.toString(interval), "0"));
        data.set(processKey(player) + "-hpause", null);
        data.set(processKey(player) + "-hungry", null);
        if (save(craftEntryPath(player, worker), new Workshop(state.food(), state.stock(), now, false))) return true;
        data.set(processKey(player), null);
        return false;
    }
    private void changeCraftWorker(Player player, Pet pet, boolean assign) {
        if (!atCraftStation(player)) return;
        if (craftBusy(processKey(player))) {
            player.sendMessage("기존 주문을 수령한 뒤 배치를 변경하세요.");
            return;
        }
        if (assign && (aptitude(player, pet, Facility.CRAFT) == 0 || craftWorkers(player).contains(pet.name()) || workshop(player, pet, System.currentTimeMillis()).active())) {
            player.sendMessage("가공 적성이 있고 다른 작업에 배치되지 않은 펫을 선택하세요.");
            return;
        }
        if (assign && expedition != null && expedition.away(player, pet.name())) { player.sendMessage("원정 중인 펫입니다. 수색캠프에서 돌아온 뒤 배치하세요."); return; }
        if (!assign && craftWorker(player) != pet) {
            player.sendMessage("기본 작업대에 배치된 펫을 선택하세요.");
            return;
        }
        if (store(craftWorkerKey(player), assign ? pet.name() : null))
            player.sendMessage(assign ? pet.label + "를 기본 작업대에 배치했습니다." : "가공 배치를 해제했습니다.");
            if (assign) questCount(player, "assign");
        else player.sendMessage("가공 배치를 저장하지 못했습니다.");
    }

    /** Unassigns the pet placed at a craft station. Returns false when nothing is placed there. */
    private boolean releaseCraftWorkerAt(Player player, org.bukkit.block.Block station) {
        String entry = craftWorkerEntry(player, station);
        if (entry == null) return false;
        if (craftBusy(craftKey(player, station, "process"))) {
            player.sendMessage("기존 주문을 수령한 뒤 배치를 변경하세요.");
            return true;
        }
        if (store(craftKey(player, station, "craft-worker"), null))
            player.sendMessage("§a" + entryPet(entry).label + "의 제작대 배치를 해제했습니다.");
        else player.sendMessage("가공 배치를 저장하지 못했습니다.");
        return true;
    }

    /** Unassigns the pet entry from a producer facility. */
    private boolean releaseProducerEntry(Player player, String entry) {
        Pet pet = entryPet(entry);
        if (pet == null) return false;
        Workshop state = productionState(player, entry, System.currentTimeMillis());
        data.set(craftEntryPath(player, entry) + ".away", null);
        if (save(craftEntryPath(player, entry), new Workshop(state.food(), state.stock(), System.currentTimeMillis(), false)))
            player.sendMessage("§a" + pet.label + "의 배치를 해제했습니다.");
        return true;
    }

    /** Right-click on a worker pet entity (scene key "ownerUuid:entry"); only the owner may release it. */
    boolean releaseWorkerByClick(Player player, String sceneKey) {
        int cut = sceneKey.indexOf(':');
        if (cut < 0 || !sceneKey.substring(0, cut).equals(player.getUniqueId().toString())) return false;
        String entry = sceneKey.substring(cut + 1);
        String plot = ownedPlot(player);
        if (plot == null) return false;
        for (var block : facilityBlocks(plot, Facility.CRAFT))
            if (entry.equals(craftWorkerEntry(player, block))) return releaseCraftWorkerAt(player, block);
        Facility facility = productionFacility(player, entry);
        if (facility != null && productionSlot(player, entry) > 0) return releaseProducerEntry(player, entry);
        return false;
    }

    private static final class StationMenu implements InventoryHolder {
        private final UUID owner;
        private final Pet selected;
        private final org.bukkit.block.Block station;
        private Inventory inventory;
        private int craftPage;
        private String craftSelection;
        private StationMenu(UUID owner, Pet selected, org.bukkit.block.Block station) {
            this.owner = owner;
            this.selected = selected;
            this.station = station;
        }
        @Override public Inventory getInventory() { return inventory; }
    }

    @EventHandler(ignoreCancelled = true)
    public void openStation(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        var block = event.getClickedBlock();
        Facility held = blueprint(event.getItem());
        if (held != null) return;
        var feederBase = feederAnchor(block);
        if (feederBase != null) block = feederBase;
        String plot = block == null ? null : plotAt(block.getLocation());
        if (block == null || facilityAt(block) == null && !legacyStation(block, plot)) return;
        if (plot == null) return;
        event.setCancelled(true);
        if (owns(event.getPlayer(), plot)) {
            if(isConstructionHammer(event.getItem())) {
                var dismantle=new BlockBreakEvent(block,event.getPlayer());removeStation(dismantle);if(!dismantle.isCancelled())block.setType(Material.AIR,false);return;
            }
            Facility installed = facilityAt(block);
            if (installed != null && (installed != Facility.FEEDER || wideFeeder(block))) showStationModel(block, installed);
            if (facilityAt(block) == Facility.FEEDER) event.getPlayer().openInventory(feederInventory(block));
            else if (facilityAt(block) == Facility.PET_MARKET) openPetMarket(event.getPlayer(),0);
            else if (facilityAt(block) == Facility.PET_STORAGE) openPetStorage(event.getPlayer());
            else if (facilityAt(block) == Facility.RESEARCH) town.openSmith(event.getPlayer(), true);
            else if (facilityAt(block) == Facility.COOKING_TABLE) cooking.open(event.getPlayer());
            else if (installed == Facility.SEARCH_CAMP) { if (expedition != null) expedition.open(event.getPlayer(), block, 0); }
            else if (installed != null && installed.retired()) event.getPlayer().sendMessage("§e" + installed.label + "은(는) 더 이상 사용하지 않는 시설입니다. 철거하면 " + installed.refund().label + " 청사진으로 돌려받습니다.");
            else if (installed != null && installed.comingSoon()) event.getPlayer().sendMessage(installed.label + " 기능은 준비 중입니다.");
            else openMenu(event.getPlayer(), null, block);
        }
        else if (facilityAt(block) == Facility.PET_MARKET) openPetMarketBuyer(event.getPlayer(), plot, 0);
        else event.getPlayer().sendMessage("이 작업장은 거주지 주인만 이용할 수 있습니다.");
    }

    boolean hasHomeWarp(Player player) { return warps != null && ownedPlot(player) != null && warps.hasHome(ownedPlot(player)); }
    ItemStack warpBlueprint() { return warps == null ? null : warps.blueprintItem(); }

    /** One residence warp stone blueprint per player (data flag); backfill requires an owned plot. */
    private void giveWarpBlueprint(Player player, boolean requirePlot) {
        String key = tutorialPath(player) + ".warp-blueprint";
        if (data.getBoolean(key) || requirePlot && ownedPlot(player) == null) return;
        ItemStack item = warpBlueprint();
        if (item == null) return;
        if (!store(key, true)) return;
        for (ItemStack remaining : player.getInventory().addItem(item).values())
            player.getWorld().dropItemNaturally(player.getLocation(), remaining).setOwner(player.getUniqueId());
        player.sendMessage("거주지 워프석 청사진을 받았습니다. 내 거주지에서 우클릭하여 설치하세요.");
    }

    boolean isConstructionHammer(ItemStack item) { return item!=null&&item.hasItemMeta()&&"hammer".equals(item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(this,"processed_product"),PersistentDataType.STRING)); }
    // 가판대: 슬롯 0-4 = 판매 목록(lore 첫 줄 = 가격 숫자), 5 = 대금(lore 첫 줄 = 금액, 주인 화면만), 53 = 모드 표식(이름 "주인"/"구매자", lore 첫 줄 = 가판대 주인 이름),
    // 9-38 = 내 펫 창고 목록(주인 화면, 창고 인덱스 = page*30+slot-9), 48/50 = 이전/다음, 49 = 닫기.
    // 명령: market page <n> | list <row0-4> <slot9-38> <price> | stop <row> | collect | sell <slot9-38> | buy <row> <price>
    private static final class PetMarket implements InventoryHolder {
        final int page; final UUID owner; final String plot; final boolean mine; Inventory inventory;
        PetMarket(int page,UUID owner,String plot,boolean mine){this.page=page;this.owner=owner;this.plot=plot;this.mine=mine;}
        public Inventory getInventory(){return inventory;}
    }
    private static final int MARKET_ROWS=5,MARKET_MAX_PRICE=100_000_000;
    private String marketKey(UUID o){return "pet-market."+o;}
    private String marketRow(UUID o,int row){return marketKey(o)+".rows."+row;}
    private Map<String,Object> plainMap(org.bukkit.configuration.ConfigurationSection s){Map<String,Object> m=new LinkedHashMap<>();for(String k:s.getKeys(false)){Object v=s.get(k);m.put(k,v instanceof org.bukkit.configuration.ConfigurationSection c?plainMap(c):v);}return m;}
    private Object snap(String path){Object v=data.get(path);return v instanceof org.bukkit.configuration.ConfigurationSection s?plainMap(s):v;}
    private void restore(String path,Object v){if(v instanceof Map<?,?> m)data.createSection(path,m);else data.set(path,v);}
    private boolean marketNear(Player p,PetMarket h){
        if(h.mine&&!owns(p,h.plot))return false;
        return facilityBlocks(h.plot,Facility.PET_MARKET).stream().anyMatch(b->b.getWorld().equals(p.getWorld())&&b.getLocation().add(.5,.5,.5).distanceSquared(p.getLocation())<=36);
    }
    private void fillMarketRows(Inventory inv,UUID owner,boolean mine){
        for(int i=0;i<MARKET_ROWS;i++){
            String rp=marketRow(owner,i),entry=data.getString(rp+".entry","");Pet pet=entryPet(entry);if(entry.isEmpty()||pet==null)continue;
            int food=data.getInt(rp+".data.food");
            inv.setItem(i,statusIcon(petIcon(pet),pet.label,String.valueOf(data.getInt(rp+".price")),aptitudeLabel(pet.aptitude)+(pet.aptitude==Facility.RANCH?" 적성":" 적성 Lv."+pet.level),"포만도 "+food+"/100",mine?"판매 중 · 판매 중지로 회수":"클릭하여 구매"));
        }
    }
    private void openPetMarket(Player p,int page){
        String plot=ownedPlot(p);if(plot==null)return;
        List<String> entries=storageEntries(p);int pages=storagePages(p);page=Math.clamp(page,0,pages-1);
        PetMarket h=new PetMarket(page,p.getUniqueId(),plot,true);h.inventory=Bukkit.createInventory(h,54,"삐삐서버 · 펫 가판대");
        fillMarketRows(h.inventory,h.owner,true);
        for(int i=0;i<STORAGE_PAGE_SIZE;i++){
            String e=entries.get(page*STORAGE_PAGE_SIZE+i);Pet pet=entryPet(e);if(e.isEmpty()||pet==null)continue;
            h.inventory.setItem(9+i,statusIcon(petIcon(pet),pet.label,petAssignment(p,e),TownSystems.fmt(petSalePrice(p,e))+" 골드",aptitudeLabel(pet.aptitude)+(pet.aptitude==Facility.RANCH?" 적성":" 적성 Lv."+pet.level)));
        }
        h.inventory.setItem(5,statusIcon(Material.GOLD_INGOT,"판매 대금",String.valueOf(data.getLong(marketKey(h.owner)+".proceeds"))));
        h.inventory.setItem(53,statusIcon(Material.NAME_TAG,"주인",p.getName()));h.inventory.setItem(52,statusIcon(Material.BOOK,"페이지",String.valueOf(page+1)));
        if(page>0)h.inventory.setItem(48,statusIcon(Material.ARROW,"이전"));if(page+1<pages)h.inventory.setItem(50,statusIcon(Material.ARROW,"다음"));h.inventory.setItem(49,statusIcon(Material.BARRIER,"닫기"));
        p.openInventory(h.inventory);
    }
    private void openPetMarketBuyer(Player p,String plot,int page){
        String ownerId=data.getString(plotPath(plot)+".owner");UUID owner;try{owner=UUID.fromString(ownerId);}catch(RuntimeException ex){p.sendMessage("가판대 주인을 확인할 수 없습니다.");return;}
        String name=TutorialIsle.display(owner,Bukkit.getOfflinePlayer(owner).getName());
        PetMarket h=new PetMarket(0,owner,plot,false);h.inventory=Bukkit.createInventory(h,54,"삐삐서버 · 펫 가판대");
        fillMarketRows(h.inventory,owner,false);
        h.inventory.setItem(53,statusIcon(Material.NAME_TAG,"구매자",name==null?"알 수 없음":name));h.inventory.setItem(49,statusIcon(Material.BARRIER,"닫기"));
        p.openInventory(h.inventory);
    }
    /** 목록의 펫 하나를 to 의 창고로 옮긴다(판매 중지/구매 공용). 0=성공 1=이미 없음 2=창고 가득 3=동종 중복 4=저장 실패 */
    private int marketTransfer(Player to,UUID owner,int row,long proceedsAdd){
        String rp=marketRow(owner,row),entry=data.getString(rp+".entry","");if(entry.isEmpty()||entryPet(entry)==null)return 1;
        List<String> entries=storageEntries(to);int free=entries.indexOf("");if(free<0)return 2;
        String dp=craftEntryPath(to,entry);
        if(!entry.contains(":")&&(entries.contains(entry)||data.isConfigurationSection(dp)))return 3;
        String sk=storageKey(to),mk=marketKey(owner);Object s1=snap(sk),s2=snap(dp),s3=snap(mk);Object rowData=snap(rp+".data");
        entries.set(free,entry);data.set(sk,entries);
        if(rowData instanceof Map<?,?> m)data.createSection(dp,m);
        data.set(rp,null);if(proceedsAdd>0)data.set(mk+".proceeds",data.getLong(mk+".proceeds")+proceedsAdd);
        if(persist())return 0;
        restore(sk,s1);restore(dp,s2);restore(mk,s3);return 4;
    }
    private boolean marketCommand(Player p,String[] a){
        if(!(p.getOpenInventory().getTopInventory().getHolder() instanceof PetMarket h))return true;
        if(!marketNear(p,h)){p.closeInventory();return true;}
        try{
            String sub=a.length>1?a[1]:"";
            if(h.mine&&sub.equals("page")&&a.length==3)openPetMarket(p,Integer.parseInt(a[2])-1);
            else if(h.mine&&sub.equals("collect")){
                String key=marketKey(h.owner)+".proceeds";long sum=data.getLong(key);var balance=town.gold(p);
                if(sum<=0){p.sendMessage("수령할 대금이 없습니다.");return true;}
                long pay=Math.min(sum,(long)Integer.MAX_VALUE-balance.getScore());
                if(pay<=0){p.sendMessage("골드 보유 한도를 초과합니다.");return true;}
                if(!store(key,sum-pay)){p.sendMessage("저장 실패 · 다시 시도하세요.");return true;}
                balance.setScore(balance.getScore()+(int)pay);p.sendMessage("판매 대금 "+TownSystems.fmt(pay)+"골드를 받았습니다.");openPetMarket(p,h.page);
            }else if(h.mine&&sub.equals("stop")&&a.length==3){
                int row=Integer.parseInt(a[2]);if(row<0||row>=MARKET_ROWS)return true;
                String name=data.getString(marketRow(h.owner,row)+".entry","");
                switch(marketTransfer(p,h.owner,row,0)){
                    case 0->p.sendMessage((entryPet(name)==null?"펫":entryPet(name).label)+" 판매를 중지하고 펫 창고로 돌려받았습니다.");
                    case 2->p.sendMessage("펫 창고에 빈 칸이 없어 판매를 중지할 수 없습니다.");
                    case 3->p.sendMessage("같은 종의 펫이 이미 창고에 있어 회수할 수 없습니다.");
                    case 4->p.sendMessage("저장 실패 · 다시 시도하세요.");
                    default->{}
                }
                openPetMarket(p,h.page);
            }else if(h.mine&&sub.equals("list")&&a.length==5){
                int row=Integer.parseInt(a[2]),slot=Integer.parseInt(a[3]),price=Integer.parseInt(a[4]);
                if(row<0||row>=MARKET_ROWS||slot<9||slot>=9+STORAGE_PAGE_SIZE)return true;
                if(price<1||price>MARKET_MAX_PRICE){p.sendMessage("가격은 1~"+TownSystems.fmt(MARKET_MAX_PRICE)+" 골드여야 합니다.");return true;}
                String rp=marketRow(h.owner,row);if(!data.getString(rp+".entry","").isEmpty()){p.sendMessage("이미 판매 중인 칸입니다.");return true;}
                List<String> entries=storageEntries(p);int idx=h.page*STORAGE_PAGE_SIZE+slot-9;
                if(idx<0||idx>=entries.size()||entries.get(idx).isEmpty())return true;
                String entry=entries.get(idx);Pet pet=entryPet(entry);if(pet==null)return true;
                if(!petAssignment(p,entry).equals("창고 대기")){p.sendMessage("배치된 펫은 해제 후 판매하세요.");return true;}
                String sk=storageKey(p),dp=craftEntryPath(p,entry),mk=marketKey(h.owner);Object s1=snap(sk),s2=snap(dp),s3=snap(mk);Object petData=snap(dp);
                data.set(rp+".entry",entry);data.set(rp+".price",price);if(petData instanceof Map<?,?> m)data.createSection(rp+".data",m);
                entries.set(idx,"");data.set(sk,entries);data.set(dp,null);
                if(persist())p.sendMessage(pet.label+" 판매 시작 · "+TownSystems.fmt(price)+"골드");
                else{restore(sk,s1);restore(dp,s2);restore(mk,s3);p.sendMessage("저장 실패 · 다시 시도하세요.");}
                openPetMarket(p,h.page);
            }else if(h.mine&&sub.equals("sell")&&a.length==3){
                int slot=Integer.parseInt(a[2]);if(slot<9||slot>=9+STORAGE_PAGE_SIZE)return true;
                List<String> entries=storageEntries(p);int index=h.page*STORAGE_PAGE_SIZE+slot-9;
                if(index<0||index>=entries.size()||entries.get(index).isEmpty())return true;
                String entry=entries.get(index);
                if(!petAssignment(p,entry).equals("창고 대기")){p.sendMessage("배치된 펫은 해제 후 판매하세요.");return true;}
                int price=petSalePrice(p,entry);var balance=town.gold(p);if(balance.getScore()>Integer.MAX_VALUE-price){p.sendMessage("골드 보유 한도를 초과합니다.");return true;}
                String path=craftEntryPath(p,entry);var section=data.getConfigurationSection(path);Map<String,Object> old=section==null?null:section.getValues(true);var previous=new ArrayList<>(entries);
                entries.set(index,"");data.set(storageKey(p),entries);data.set(path,null);
                if(!persist()){data.set(storageKey(p),previous);if(old!=null)data.createSection(path,old);p.sendMessage("판매 저장 실패 · 다시 시도하세요.");return true;}
                balance.setScore(balance.getScore()+price);p.sendMessage("펫 판매 완료 · "+TownSystems.fmt(price)+"골드");openPetMarket(p,h.page);
            }else if(!h.mine&&sub.equals("buy")&&a.length==4){
                int row=Integer.parseInt(a[2]),expect=Integer.parseInt(a[3]);if(row<0||row>=MARKET_ROWS)return true;
                String rp=marketRow(h.owner,row),entry=data.getString(rp+".entry","");int price=data.getInt(rp+".price");
                if(entry.isEmpty()||entryPet(entry)==null){p.sendMessage("이미 판매되었거나 중지된 펫입니다.");openPetMarketBuyer(p,h.plot,0);return true;}
                if(price!=expect){p.sendMessage("가격이 변경되었습니다. 다시 확인하세요.");openPetMarketBuyer(p,h.plot,0);return true;}
                var balance=town.gold(p);if(balance.getScore()<price){p.sendTitle("§c골드 부족","골드 "+TownSystems.fmt((long)price-balance.getScore())+" 부족",5,40,10);return true;}
                Pet pet=entryPet(entry);
                switch(marketTransfer(p,h.owner,row,price)){
                    case 0->{balance.setScore(balance.getScore()-price);p.sendMessage(pet.label+"을(를) "+TownSystems.fmt(price)+"골드에 구매했습니다. 펫 창고를 확인하세요.");
                        Player owner=Bukkit.getPlayer(h.owner);if(owner!=null)owner.sendMessage("가판대에서 "+pet.label+"이(가) "+p.getDisplayName()+"님에게 "+TownSystems.fmt(price)+"골드에 판매되었습니다. 가판대에서 대금을 수령하세요.");}
                    case 1->p.sendMessage("이미 판매되었거나 중지된 펫입니다.");
                    case 2->p.sendMessage("펫 창고에 빈 칸이 없어 구매할 수 없습니다.");
                    case 3->p.sendMessage("같은 종의 기본 펫이 이미 창고에 있어 구매할 수 없습니다.");
                    default->p.sendMessage("저장 실패 · 다시 시도하세요.");
                }
                openPetMarketBuyer(p,h.plot,0);
            }
        }catch(NumberFormatException ignored){}
        return true;
    }
    private int petSalePrice(Player p,String entry) {
        int total=0;
        if(entry.contains(":")){for(String field:entry.split(":"))if(field.contains("="))try{total+=Integer.parseInt(field.split("=")[1]);}catch(NumberFormatException ignored){}}
        else{Pet pet=entryPet(entry);return pet==null?0:pet.salePrice();}
        return 100+Math.max(0,total)*50;
    }
    @EventHandler public void petMarketDrag(org.bukkit.event.inventory.InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof PetMarket)e.setCancelled(true);}
    @EventHandler public void petMarketClick(InventoryClickEvent event) {
        if(!(event.getView().getTopInventory().getHolder() instanceof PetMarket h))return;event.setCancelled(true);
        if(!(event.getWhoClicked() instanceof Player p)||!event.isLeftClick())return;int slot=event.getRawSlot();
        Bukkit.getScheduler().runTask(this,()->{
            if(p.getOpenInventory().getTopInventory().getHolder()!=h)return;
            if(slot==49){p.closeInventory();return;}
            // 기본 상자 화면 대체 조작: 판매 중인 칸 클릭 = 구매(구매자)/판매 중지(주인), 5 = 대금 수령, 48/50 = 페이지. 판매 시작(가격 입력)은 클라이언트 화면 필요.
            if(slot>=0&&slot<MARKET_ROWS&&h.inventory.getItem(slot)!=null){
                if(h.mine)marketCommand(p,new String[]{"market","stop",String.valueOf(slot)});
                else marketCommand(p,new String[]{"market","buy",String.valueOf(slot),String.valueOf(data.getInt(marketRow(h.owner,slot)+".price"))});
            }else if(h.mine&&slot==5)marketCommand(p,new String[]{"market","collect"});
            else if(h.mine&&(slot==48||slot==50)&&h.inventory.getItem(slot)!=null)marketCommand(p,new String[]{"market","page",String.valueOf(h.page+(slot==48?0:2))});
        });
    }

    private boolean openPetStorage(Player player) {
        if (!nearFacility(player, Facility.PET_STORAGE)) {
            player.sendMessage("내 거주지에 설치한 펫 창고를 우클릭하세요.");
            return true;
        }
        openStoragePage(player, 0);
        return true;
    }

    private static final int STORAGE_PAGE_SIZE = 30, MAX_STORAGE_LEVEL = 3, LEGACY_STORAGE_LEVEL = 5;
    private static final class StorageHolder implements InventoryHolder {
        final int page;
        Inventory inventory;
        StorageHolder(int page) { this.page = page; }
        @Override public Inventory getInventory() { return inventory; }
    }

    private String storageKey(OfflinePlayer player) { return "pet-storage." + player.getUniqueId() + ".slots"; }
    private String storageLevelKey(OfflinePlayer player) { return "pet-storage." + player.getUniqueId() + ".level"; }
    private int storageLevel(OfflinePlayer player) { return Math.clamp(data.getInt(storageLevelKey(player), 1), 1, LEGACY_STORAGE_LEVEL); }
    private int storagePages(OfflinePlayer player) { return 1 + 2 * (storageLevel(player) - 1); }

    List<String> storageEntries(OfflinePlayer player) {
        int capacity = storagePages(player) * STORAGE_PAGE_SIZE;
        List<String> entries = new ArrayList<>();
        for (String saved : data.getStringList(storageKey(player))) {
            if (saved.isEmpty()) { entries.add(""); continue; }
            if (entryPet(saved) == null) {
                if (!warnedRemovedSpecies) {
                    warnedRemovedSpecies = true;
                    getLogger().warning("제거된 펫 종의 저장 데이터를 건너뜁니다: " + saved);
                }
                entries.add("");
            } else entries.add(saved);
        }
        while (entries.size() < capacity) entries.add("");
        for (Pet pet : Pet.values()) {
            if (!data.isConfigurationSection(path(player, pet)) || entries.contains(pet.name())) continue;
            int free = entries.indexOf("");
            if (free >= 0) entries.set(free, pet.name());
        }
        return entries;
    }

    private void openStoragePage(Player player, int page) {
        if (tutorial != null) tutorial.storageOpened(player);
        int pages = storagePages(player);
        page = Math.clamp(page, 0, pages - 1);
        StorageHolder holder = new StorageHolder(page);
        Inventory inventory = Bukkit.createInventory(holder, 54, "삐삐서버 · 펫 창고");
        holder.inventory = inventory;
        List<String> entries = storageEntries(player);
        for (int i = 0; i < STORAGE_PAGE_SIZE; i++) {
            String saved = entries.get(page * STORAGE_PAGE_SIZE + i);
            if (saved.isEmpty()) continue;
            Pet pet = entryPet(saved);
            if (pet == null) continue;
            List<String> details = new ArrayList<>();
            details.add(aptitudeLabel(pet.aptitude) + (pet.aptitude == Facility.RANCH ? " 적성" : " 적성 Lv." + pet.level));
            if (pet.rideLevel() > 0) details.add("탑승 적성 Lv." + pet.rideLevel());
            if (pet.carries() && pet.aptitude != Facility.TRANSPORT) details.add("운반 적성 Lv." + pet.level);
            if (pet.grazes() && pet.aptitude != Facility.RANCH) details.add("방목 적성");
            if (pet.rideLevel() <= 0 && rideable(pet)) details.add("탑승 적성");
            details.add(aptitudeIcons(pet));   // PipiTravel 펫 창고: aptitude icon row (the text lines above are the plain-tooltip fallback)
            if (levelBonusText(pet.level, pet.aptitude) != null) details.add(levelBonusText(pet.level, pet.aptitude));
            if (saved.indexOf(':') < 0) {
                Workshop state = workshop(player, pet, System.currentTimeMillis());
                details.add("포만도 " + state.food() + "/100");
            } else {
                details.add("포만도 " + data.getInt(craftEntryPath(player, saved) + ".food") + "/100");
            }
            details.add(petAssignment(player, saved));
            if (shinyEntry(player, saved)) details.add(0, "§e✦ 빛나는 개체 · 작업 속도 +20%");
            inventory.setItem(i, statusIcon(petIcon(pet), entryLabel(player, saved), details.toArray(String[]::new)));
        }
        int level = storageLevel(player);
        long owned = entries.stream().filter(entry -> !entry.isEmpty()).count();
        inventory.setItem(49, statusIcon(Material.BOOK, "펫 창고",
            level + "," + (page + 1) + "," + pages + "," + owned + "," + (level * 100)));
        inventory.setItem(45, statusIcon(Material.ARROW, "이전 페이지"));
        inventory.setItem(53, statusIcon(Material.ARROW, "다음 페이지"));
        inventory.setItem(50, statusIcon(Material.GOLD_INGOT, "레벨업", level >= MAX_STORAGE_LEVEL ? "최대 레벨" : "클릭하면 확인 창이 열립니다"));
        player.openInventory(inventory);
    }

    private boolean storageCommand(Player player, String[] args) {
        if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof StorageHolder menu)
            || !nearFacility(player, Facility.PET_STORAGE)) return true;
        try {
            if (args.length == 2 && args[1].equals("upgrade")) {
                int level = storageLevel(player);
                if (level < MAX_STORAGE_LEVEL)
                    town.openFacilityUpgrade(player, Facility.PET_STORAGE, storageLevelKey(player), level,
                        () -> storageLevel(player), () -> openStoragePage(player, menu.page));
                else openStoragePage(player, menu.page);
            } else if (args.length == 3 && args[1].equals("page")) {
                openStoragePage(player, Integer.parseInt(args[2]) - 1);
            } else if (args.length == 3 && args[1].equals("release")) {
                int index = Integer.parseInt(args[2]);
                List<String> entries = storageEntries(player);
                int capacity = storagePages(player) * STORAGE_PAGE_SIZE;
                if (index < 0 || index >= capacity || entries.get(index).isEmpty()) return true;
                String entry = entries.get(index);
                Pet pet = entryPet(entry);
                if (pet == null) return true;
                if (!petAssignment(player, entry).equals("창고 대기")) {
                    player.sendMessage(pet.label + "은(는) 작업 중이라 방출할 수 없습니다. 먼저 배치를 해제하세요.");
                    return true;
                }
                String dataPath = craftEntryPath(player, entry);
                Object previous = data.get(dataPath);
                data.set(dataPath, null);
                entries.set(index, "");
                if (store(storageKey(player), entries)) {
                    player.sendMessage(pet.label + "을(를) 방출했습니다.");
                    openStoragePage(player, index / STORAGE_PAGE_SIZE);
                } else {
                    data.set(dataPath, previous);
                    player.sendMessage("저장에 실패해 방출하지 못했습니다.");
                }
            } else if (args.length == 4 && args[1].equals("move")) {
                int from = Integer.parseInt(args[2]), to = Integer.parseInt(args[3]);
                List<String> entries = storageEntries(player);
                int capacity = storagePages(player) * STORAGE_PAGE_SIZE;
                if (from < 0 || to < 0 || from >= capacity || to >= capacity || from == to || entries.get(from).isEmpty()) return true;
                Collections.swap(entries, from, to);
                if (store(storageKey(player), entries)) openStoragePage(player, to / STORAGE_PAGE_SIZE);
            }
        } catch (NumberFormatException ignored) {}
        return true;
    }

    @EventHandler
    public void storageClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof StorageHolder menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !event.isLeftClick()) return;
        String action = switch (event.getRawSlot()) {
            case 45 -> "page " + menu.page;
            case 53 -> "page " + (menu.page + 2);
            case 50 -> "upgrade";
            default -> null;
        };
        if (action != null) getServer().getScheduler().runTask(this, () -> {
            if (player.getOpenInventory().getTopInventory().getHolder() == menu) player.performCommand("pipilife petstorage " + action);
        });
    }

    @EventHandler
    public void storageDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof StorageHolder) event.setCancelled(true);
    }

    private static final List<Integer> PET_SLOTS = List.of(9, 10, 18, 19, 27, 28, 36, 37, 45, 46, 47, 38);

    private static final Map<Integer, String> STATION_ACTIONS =
        Map.of(21, "assign", 22, "feed", 23, "collect", 31, "sell", 32, "stop");

    record PetScene(String key,String species,Location station,Location focus,boolean working,int food,Location feeder,int task,String soundGroup,boolean eating,String status,boolean shiny){}
    /** Status shown on the pet label: a plain "작업 중" is only kept while the pet really works; otherwise the reason it idles. */
    private static String idleStatus(String status,boolean working,String idle){return "작업 중".equals(status)&&!working?idle:status;}
    private String petSkin(Pet pet){return pet==null?null:pet.name().toLowerCase(Locale.ROOT);}
    private String petSkin(String entry){return petSkin(entryPet(entry));}
    private Location stationFocus(org.bukkit.block.Block b,Facility facility){boolean wide=facility==Facility.FEEDER?wideFeeder(b):wideStation(b);return b.getLocation().add(wide?facility.width()/2.0:.5,0,wide?facility.depth()/2.0:.5);}
    /** Where a carrying pet walks to right now: 6 s at a workplace, 6 s at its box, staggered by slot. */
    private Location carrySpot(String plot,org.bukkit.block.Block box,int slot,long now){
        if((now/6000+slot)%2==0)return box.getLocation().add(.4+slot*.45,0,-.7);
        List<org.bukkit.block.Block> places=new ArrayList<>();
        for(Facility f:Facility.values())if(f.isProducer()&&f!=Facility.RANCH||f==Facility.CRAFT)places.addAll(facilityBlocks(plot,f));
        return places.isEmpty()?box.getLocation().add(.4+slot*.45,0,-.7):places.get((int)((now/12000+slot)%places.size())).getLocation().add(.5,0,-1.2);
    }
    List<PetScene> petScenes(){
        List<PetScene> scenes=new ArrayList<>();long now=System.currentTimeMillis();
        for(Player p:Bukkit.getOnlinePlayers()){
            String plot=ownedPlot(p);if(plot==null)continue;
            for(var b:facilityBlocks(plot,Facility.CRAFT)){
                String entry=craftWorkerEntry(p,b);if(entry==null)continue;
                String path=craftEntryPath(p,entry);int food=data.getInt(path+".food");var process=data.getStringList(craftKey(p,b,"process"));boolean work=false;
                Eater er=eaters.get(p.getUniqueId()+":"+entry);boolean out=er!=null&&(er.phase==Meal.GO||er.phase==Meal.EAT)&&er.feeder!=null;
                try{work=food>0&&!data.getBoolean(path+".away")&&(er==null||er.phase==Meal.WORK)&&process.size()>=6&&Long.parseLong(process.get(1))>now&&(process.size()<7||Long.parseLong(process.get(6))==0);}catch(NumberFormatException ignored){}
                scenes.add(new PetScene(p.getUniqueId()+":"+entry,petSkin(entry),b.getLocation().add(1.5,0,-.7),stationFocus(b,Facility.CRAFT),work,food,out?feederSpot(er.feeder):null,4,b.getWorld().getUID()+":"+coordinates(b),er!=null&&er.phase==Meal.EAT,idleStatus(workerStatus(p,entry),work,"대기 중"),shinyEntry(p,entry)));
            }
            for(String entry:craftEntries(p)){
                String skin=petSkin(entry);Facility f=productionFacility(p,entry);if(f==null||productionSlot(p,entry)<=0)continue;
                String anchor=assignedProducer(p,entry,f);var block=facilityBlocks(plot,f).stream().filter(b->coordinates(b).equals(anchor)).findFirst().orElse(null);if(block==null)continue;
                Workshop state=productionState(p,entry,now);Eater er=eaters.get(p.getUniqueId()+":"+entry);boolean out=er!=null&&(er.phase==Meal.GO||er.phase==Meal.EAT)&&er.feeder!=null;
                if(f==Facility.TRANSPORT_BOX){   // 나르는 동안 시설과 상자 사이를 오감
                    boolean moving=carrying(anchor,now)&&state.food()>0&&(er==null||er.phase==Meal.WORK)&&data.getLong(producerKey(plot,f,anchor)+".paused")==0;String st=workerStatus(p,entry);int slot=productionSlot(p,entry);
                    scenes.add(new PetScene(p.getUniqueId()+":"+entry,skin,moving?carrySpot(plot,block,slot,now):block.getLocation().add(.4+slot*.45,0,-.7),stationFocus(block,f),false,state.food(),out?feederSpot(er.feeder):null,1,block.getWorld().getUID()+":"+anchor,er!=null&&er.phase==Meal.EAT,!"작업 중".equals(st)?st:moving?"운반 중":data.getLong(producerKey(plot,f,anchor)+".paused")>0?"작업 대기 중":"옮길 물건 기다리는 중",shinyEntry(p,entry)));
                    continue;
                }
                boolean work=state.food()>0&&!data.getBoolean(craftEntryPath(p,entry)+".away")&&(er==null||er.phase==Meal.WORK)&&state.stock()<state.cap()&&data.getLong(producerKey(plot,f,anchor)+".paused")==0;
                scenes.add(new PetScene(p.getUniqueId()+":"+entry,skin,f==Facility.RANCH?block.getLocation().add(Facility.RANCH_SIZE/2,0,Facility.RANCH_SIZE/2):block.getLocation().add(.4+productionSlot(p,entry)*.45,0,-.7),stationFocus(block,f),work,state.food(),out?feederSpot(er.feeder):null,f==Facility.RANCH?5:f==Facility.LUMBER||f==Facility.REDWOOD_LUMBER?2:aptitudeLabel(f).equals("농사")?0:1,block.getWorld().getUID()+":"+coordinates(block),er!=null&&er.phase==Meal.EAT,idleStatus(workerStatus(p,entry),work,data.getLong(producerKey(plot,f,anchor)+".paused")>0||lumberPause(p,f)>0?"작업 대기 중":state.stock()>=state.cap()?"보관함 가득 참":"대기 중"),shinyEntry(p,entry)));
            }
        }return scenes;
    }
    Material petIcon(Pet pet) {
        return Material.valueOf(pet.type.name() + "_SPAWN_EGG");
    }

    private List<Pet> menuPets(Player player, Facility facility) {
        return Arrays.stream(Pet.values())
            .filter(pet -> data.isConfigurationSection(path(player, pet)))
            .filter(pet -> facility == null || facility == Facility.CRAFT || aptitude(player, pet, facility) > 0).toList();
    }

    private String legacyProducerKey(String plot, Facility facility) {
        return plotPath(plot) + (facility == Facility.LUMBER ? ".lumber" : ".production." + facility.name());
    }

    String coordinates(org.bukkit.block.Block block) {
        return block.getX() + "_" + block.getY() + "_" + block.getZ();
    }

    private String legacyProducerAnchor(String plot, Facility facility) {
        String pinned = data.getString(legacyProducerKey(plot, facility) + ".anchor");
        if (pinned != null) return pinned;
        var positions = facilityPositions(plot, facility);
        if (positions.isEmpty()) return "";
        var first = positions.getFirst();
        return first.get(0) + "_" + first.get(1) + "_" + first.get(2);
    }

    private String producerKey(String plot, Facility facility, String anchor) {
        String base = legacyProducerKey(plot, facility);
        return anchor.equals(legacyProducerAnchor(plot, facility)) ? base : base + ".stations." + anchor;
    }

    private org.bukkit.block.Block currentProducer(Player player, Facility facility) {
        if (craftContext != null && facilityAt(craftContext) == facility) return craftContext;
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof StationMenu menu
            && facilityAt(menu.station) == facility) return menu.station;
        return facilityBlocks(ownedPlot(player), facility).stream().findFirst().orElse(null);
    }

    private String lumberKey(Player player, Facility facility) {
        var station = currentProducer(player, facility);
        String plot = ownedPlot(player);
        return producerKey(plot, facility, station == null ? legacyProducerAnchor(plot, facility) : coordinates(station));
    }

    private String assignedProducer(OfflinePlayer player, String entry, Facility facility) {
        return data.getString(craftEntryPath(player, entry) + ".production-anchor", legacyProducerAnchor(ownedPlot(player), facility));
    }

    private boolean assignedHere(Player player, String entry, Facility facility) {
        var station = currentProducer(player, facility);
        return station != null && productionFacility(player, entry) == facility
            && assignedProducer(player, entry, facility).equals(coordinates(station));
    }

    private long lumberPause(Player player, Facility facility) { return data.getLong(lumberKey(player, facility) + ".paused"); }
    private int lumberLevel(Player player, Facility facility) { return Math.clamp(data.getInt(lumberKey(player, facility) + ".level", 1), 1, MAX_FACILITY_LEVEL); }

    private final Map<UUID, Integer> catalogPages = new java.util.HashMap<>();
    int catalogPage(Player player) {
        return Math.clamp(catalogPages.getOrDefault(player.getUniqueId(), 0), 0, town.catalogPages(player) - 1);
    }

    private boolean workstation(Player player, String[] args) {
        if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof StationMenu menu)) return true;
        Facility facility = facilityAt(menu.station);
        if (facility == null || !facility.staffed() && facility != Facility.CRAFT || !owns(player, plotAt(menu.station.getLocation()))
            || !player.getWorld().equals(menu.station.getWorld())
            || !nearStation(player, menu.station)) return true;
        if (args.length >= 2 && (Set.of("page", "select", "assign").contains(args[1])
            || facility == Facility.CRAFT && Set.of("release", "feed").contains(args[1])))
            return stationStorageAction(player, menu, args);
        if (facility == Facility.CRAFT && args.length == 3 && args[1].equals("catalog")) {
            try { catalogPages.put(player.getUniqueId(), Math.clamp(Integer.parseInt(args[2]), 0, town.catalogPages(player) - 1)); }
            catch (NumberFormatException ex) { return true; }
            openMenu(player, menu.selected, menu.station, menu.craftPage, menu.craftSelection);
            return true;
        }
        if (facility == Facility.CRAFT && args.length == 2 && args[1].equals("claim")) {
            town.collectCraft(player, true, false);
            refreshCraft(player);
            return true;
        }
        if (facility == Facility.CRAFT && args.length == 2 && args[1].equals("cancel")) {
            town.cancelCraft(player);
            refreshCraft(player);
            return true;
        }
        if (facility == Facility.TRANSPORT_BOX && args.length == 2 && args[1].equals("box")) {
            player.openInventory(boxInventory(menu.station));
            return true;
        }
        Pet selected = menu.selected;
        if (args.length == 2 && args[1].equals("toggle")) {
            if (facility == Facility.CRAFT) town.toggleCraft(player);
            else toggleLumber(player, facility);
        } else if (args.length == 2 && args[1].equals("upgrade") && facility.isProducer() && facility != Facility.RANCH) {
            int level = lumberLevel(player, facility);
            if (level < MAX_FACILITY_LEVEL) {
                final Pet backPet = selected;
                final String upgradeKey = lumberKey(player, facility) + ".level";
                town.openFacilityUpgrade(player, facility, upgradeKey, level, () -> Math.clamp(data.getInt(upgradeKey, 1), 1, MAX_FACILITY_LEVEL),   // 확인 창이 열리면 시설 메뉴가 닫혀 lumberLevel은 같은 종류 첫 시설을 읽는다: 고른 시설의 키로 직접 읽음
                    () -> openMenu(player, backPet, menu.station, menu.craftPage, menu.craftSelection));
                return true;
            }
        } else if (args.length == 3 && args[1].equals("remove") && facility.staffed()) {
            int target;
            try { target = Integer.parseInt(args[2]); } catch (NumberFormatException ex) { return true; }
            if (target < 1 || target > 5) return true;
            for (String entry : craftEntries(player)) if (assignedHere(player, entry, facility) && productionSlot(player, entry) == target) {
                Workshop state = productionState(player, entry, System.currentTimeMillis());
                if (save(craftEntryPath(player, entry), new Workshop(state.food(), state.stock(), System.currentTimeMillis(), false)))
                    player.sendMessage(entryPet(entry).label + "를 창고로 돌려보냈습니다.");
                break;
            }
        } else if (args.length == 4 && args[1].equals("assign")) {
            int source, target;
            try { source = Integer.parseInt(args[2]); target = Integer.parseInt(args[3]); }
            catch (NumberFormatException ex) { return true; }
            List<Pet> pets = menuPets(player, facility);
            int index = PET_SLOTS.indexOf(source);
            if (index < 0 || index >= pets.size()) return true;
            selected = pets.get(index);
            if (facility == Facility.CRAFT && target == 1) changeCraftWorker(player, selected, true);
            else if (facility.staffed()) assignLumber(player, selected.name(), target, facility);
        }
        openMenu(player, selected, menu.station, menu.craftPage, menu.craftSelection);
        return true;
    }

    static Pet entryPet(String entry) { return entry == null ? null : petBySkin(entry.split(":", 2)[0]); }

    private String craftEntryPath(OfflinePlayer player, String entry) {
        return entry.contains(":") ? "pet-storage." + player.getUniqueId() + ".workers." + entry.split(":")[1]
            : entry == null || entryPet(entry) == null ? "invalid-pets." + player.getUniqueId() + "." + entry : path(player, entryPet(entry));
    }

    private int craftAptitude(OfflinePlayer player, String entry) {
        if (entryPet(entry) == null) return 0;
        return aptitude(player, entryPet(entry), Facility.CRAFT);
    }

    private List<String> craftEntries(OfflinePlayer player) {
        return storageEntries(player).stream().filter(entry -> !entry.isEmpty()).toList();
    }

    private void drawStationStorage(Player player, StationMenu menu, int page, String selection) {
        List<String> entries = craftEntries(player);
        int pages = Math.max(1, (entries.size() + PET_SLOTS.size() - 1) / PET_SLOTS.size());
        menu.craftPage = Math.clamp(page, 0, pages - 1);
        menu.craftSelection = selection != null && entries.contains(selection) ? selection : null;
        Inventory inventory = menu.inventory;
        Facility facility = facilityAt(menu.station);
        for (int i = 0; i < PET_SLOTS.size(); i++) {
            int index = menu.craftPage * PET_SLOTS.size() + i;
            String entry = index < entries.size() ? entries.get(index) : null;
            inventory.setItem(PET_SLOTS.get(i), entry == null ? null : statusIcon(petIcon(entryPet(entry)),
                (entry.equals(menu.craftSelection) ? "§e▶ " : "") + entryLabel(player, entry),
                stationPetStatus(player, entry, facility), petAssignment(player, entry)));
        }
        inventory.setItem(0, statusIcon(Material.CHEST, "펫 창고", (menu.craftPage + 1) + "," + pages + "," + entries.size()));
        inventory.setItem(21, null);
        inventory.setItem(22, null);
        inventory.setItem(25, null);
        if (menu.craftSelection == null) {
            inventory.setItem(16, statusIcon(Material.BARRIER, "펫을 선택하세요"));
            return;
        }
        String entry = menu.craftSelection;
        Pet pet = entryPet(entry);
        List<String> details = new ArrayList<>();
        details.add(aptitudeIcons(pet));   // client draws this as the aptitude icon row (all aptitudes, own ones lit, level below)
        if (levelBonusText(pet.level, facility) != null) details.add(levelBonusText(pet.level, facility));
        details.add(stationPetStatus(player, entry, facility));
        details.add(petAssignment(player, entry));
        if (shinyEntry(player, entry)) details.add(1, "§e✦ 빛나는 개체 · 작업 속도 +20%");
        inventory.setItem(16, statusIcon(petIcon(pet), entryLabel(player, entry), details.toArray(String[]::new)));
        inventory.setItem(25, statusIcon(Material.CARROT, "먹이 " + data.getInt(craftEntryPath(player, entry) + ".food") + "/100"));
        if (facility == Facility.CRAFT && craftAptitude(player, entry) > 0) inventory.setItem(21, statusIcon(Material.LEAD, "제작대에 배치"));
    }

    /**
     * Hidden data line for PipiTravel's pet info: APT:farm=L,lumber=L,mine=L,craft=L,transport=L,ranch=L,mount=L
     * (L = level, 0 = not this pet's aptitude, -1 = has it without levels: 방목 / 탑승).
     */
    String aptitudeIcons(Pet pet) {
        String kind = aptitudeLabel(pet.aptitude);
        java.util.function.Function<String, Integer> lv = k -> k.equals(kind) ? pet.level : 0;
        return "APT:farm=" + lv.apply("농사") + ",lumber=" + lv.apply("벌목") + ",mine=" + lv.apply("채광") + ",craft=" + lv.apply("제작")
            + ",transport=" + (pet.carries() ? pet.level : 0)
            + ",ranch=" + (pet.grazes() || pet.aptitude == Facility.RANCH ? -1 : 0)
            + ",mount=" + (pet.rideLevel() > 0 ? pet.rideLevel() : rideable(pet) ? -1 : 0);
    }

    String petAssignment(Player player, String entry) {
        if (expedition != null && expedition.away(player, entry)) return "원정 중 (수색캠프)";
        for (var block : facilityBlocks(ownedPlot(player), Facility.CRAFT)) {
            if (entry.equals(craftWorkerEntry(player, block)))
                return "기본 작업대 (" + block.getX() + ", " + block.getY() + ", " + block.getZ() + ") 배치 중 · " + workerStatus(player, entry);
        }
        Facility facility = productionFacility(player, entry);
        if (facility != null && productionSlot(player, entry) > 0) {
            String anchor = assignedProducer(player, entry, facility);
            long pause = data.getLong(producerKey(ownedPlot(player), facility, anchor) + ".paused");
            return facility.label + " (" + anchor.replace("_", ", ") + ")" + (pause > 0 ? " 작업 대기 중" : " 배치 중 · " + workerStatus(player, entry));
        }
        return "창고 대기";
    }

    private String stationPetStatus(Player player, String entry, Facility facility) {
        if (facility == Facility.CRAFT) return craftAptitude(player, entry) > 0 ? "배치 가능" : "적성 불일치";
        return productionAptitude(player, entry, facility) == 0 ? "적성 불일치" : "배치 가능";
    }

    private boolean stationStorageAction(Player player, StationMenu menu, String[] args) {
        int page = menu.craftPage;
        String entry = menu.craftSelection;
        try {
            if (args[1].equals("page") && args.length == 3) page = Integer.parseInt(args[2]);
            if ((args[1].equals("select") || args[1].equals("assign")) && args.length >= 3) {
                int index = PET_SLOTS.indexOf(Integer.parseInt(args[2]));
                List<String> entries = craftEntries(player);
                int absolute = page * PET_SLOTS.size() + index;
                if (index < 0 || absolute >= entries.size()) return true;
                entry = entries.get(absolute);
            }
            Facility facility = facilityAt(menu.station);
            if (args[1].equals("assign") && facility != Facility.CRAFT) {
                if (entry != null && args.length == 4 && stationPetStatus(player, entry, facility).equals("배치 가능"))
                    assignLumber(player, entry, Integer.parseInt(args[3]), facility);
                else player.sendMessage("이 개체는 해당 시설에 배치할 수 없습니다.");
            } else if (args[1].equals("assign") || args[1].equals("release")) {
                if (craftBusy(processKey(player))) player.sendMessage("기존 주문을 수령한 뒤 배치를 변경하세요.");
                else if (args[1].equals("release")) store(craftWorkerKey(player), null);
                else if (entry != null && expedition != null && expedition.away(player, entry)) player.sendMessage("원정 중인 펫입니다. 수색캠프에서 돌아온 뒤 배치하세요.");
                else if (entry != null && craftAptitude(player, entry) > 0
                    && (!craftWorkers(player).contains(entry) || entry.equals(data.getString(craftWorkerKey(player))))
                    && !productionState(player, entry, System.currentTimeMillis()).active()) {
                    if (store(craftWorkerKey(player), entry)) questCount(player, "assign");   // 기본 작업대 배치도 퀘스트에 센다
                }
                else player.sendMessage("제작 적성이 있고 다른 작업에 배치되지 않은 펫을 선택하세요.");
            } else if (args[1].equals("feed") && entry != null) {
                ItemStack hand = player.getInventory().getItemInMainHand();
                int nutrition = town.nutrition(hand);
                String key = craftEntryPath(player, entry) + ".food";
                int food = data.getInt(key);
                int count = nutrition == 0 ? 0 : Math.min(hand.getAmount(), (100 - food) / nutrition);
                if (count > 0 && store(key, food + count * nutrition)) hand.setAmount(hand.getAmount() - count);
                else player.sendMessage("주 손에 먹이를 들고 펫의 포만도를 확인하세요.");
            }
        } catch (NumberFormatException ignored) { return true; }
        openMenu(player, menu.selected, menu.station, page, entry);
        return true;
    }

    private Facility productionFacility(OfflinePlayer player, String entry) {
        String saved = data.getString(craftEntryPath(player, entry) + ".production-facility");
        if (saved != null) {
            try { return Facility.valueOf(saved); } catch (IllegalArgumentException ex) { return null; }
        }
        Pet species = entryPet(entry);
        if (species == null) return null;
        Facility primary = species.aptitude;
        return primary.isProducer() ? primary : null;
    }

    private int productionAptitude(OfflinePlayer player, String entry, Facility facility) {
        if (facility == null) return 0;
        Pet pet = entryPet(entry);
        return pet != null && (pet.aptitude.isProducer() || facility == Facility.TRANSPORT_BOX) ? aptitude(player, pet, facility) : 0;
    }

    private int productionSlot(OfflinePlayer player, String entry) {
        String key = craftEntryPath(player, entry);
        if (!data.getBoolean(key + ".active") || !data.getBoolean(key + ".facility-bound")) return 0;
        return data.getInt(key + ".lumber-slot", entry.contains(":") ? 0 : 1);
    }

    private Workshop productionState(Player player, String entry, long now) {
        String key = craftEntryPath(player, entry);
        Facility facility = productionFacility(player, entry);
        int aptitude = productionAptitude(player, entry, facility);
        String plot = ownedPlot(player);
        String anchor = facility == null ? "" : assignedProducer(player, entry, facility);
        boolean active = aptitude > 0 && productionSlot(player, entry) > 0
            && facilityBlocks(plot, facility).stream().anyMatch(block -> coordinates(block).equals(anchor));
        if (active) {
            long paused = data.getLong(producerKey(plot, facility, anchor) + ".paused");
            settleFacility(player, facility, anchor, paused > 0 ? Math.min(paused, now) : now);
        }
        int cap = active ? (facility == Facility.RANCH ? RANCH_CAP : facilityCapacity(player, facility, anchor)) : CAPACITY;
        return new Workshop(data.getInt(key + ".food"), data.getInt(key + ".stock"), data.getLong(key + ".since"), active, cap);
    }

    /** Facility stock capacity: 64 + sum over the placed pets of (aptitude level x 64). */
    private int facilityCapacity(OfflinePlayer player, Facility facility, String anchor) {
        if (facility == null) return CAPACITY;
        int cap = CAPACITY;
        for (String entry : facilityGroup(player, facility, anchor))
            cap += Math.max(1, productionAptitude(player, entry, facility)) * 64;
        return cap;
    }

    /** Aptitude level multiplier: 0.7^(level-1) (Lv1 x1.0, Lv2 x0.7, Lv3 x0.49); used by the crafting station. */
    static double levelMultiplier(double level) { return Math.pow(0.7, Math.max(1.0, level) - 1.0); }
    /** 생산 시설: 개당 시간 = 시설 기본 시간(Facility.basePeriod, 60~80초) - 일하는 펫마다 적성만큼 (Lv.1 5초, Lv.2 8초, Lv.3 10초). 최소 3초. */
    static final long MIN_PERIOD = 3_000L;
    /** Ms one working pet takes off; level + 10 = 빛나는 개체 (20% more). */
    static long producerCut(int level) { if (level >= 10) return Math.round(producerCut(level - 10) * (1 + SHINY_SPEED)); return level >= 3 ? 10_000L : level == 2 ? 8_000L : 5_000L; }
    /** 빛나는 개체 작업 속도 보너스. */
    static final double SHINY_SPEED = 0.20;
    /** Period in ms of the working pets together: every one of them, the first included, takes its seconds off the base. */
    static long facilityPeriod(long base, int[] workingLevels) {
        for (int level : workingLevels) base -= producerCut(level);
        return Math.max(MIN_PERIOD, base);
    }
    /** Seconds text, one decimal only when not an integer. */
    static String formatSeconds(long millis) {
        if (millis % 1000L == 0) return Long.toString(millis / 1000L);
        return String.format(java.util.Locale.ROOT, "%.1f", millis / 1000.0);
    }
    static String levelBonusText(int level, Facility kind) {
        if (kind != null && kind.isProducer() && kind != Facility.RANCH) return "개당 -" + producerCut(level) / 1000 + "초";
        if (kind == Facility.TRANSPORT_BOX) return "5초마다 " + carryLoad(level) + "개 운반";
        long pct = Math.round((1.0 - levelMultiplier(level)) * 100.0);
        return pct > 0 ? "적성 보너스 -" + pct + "%" : null;
    }
    static int facilitySlots(int level) { return 2 * Math.clamp(level, 1, MAX_FACILITY_LEVEL) - 1; }
    private static final int MAX_FACILITY_LEVEL = 3;

    /** Pets placed at one producer station (valid species, slot > 0), ordered by slot. */
    private List<String> facilityGroup(OfflinePlayer player, Facility facility, String anchor) {
        List<String> group = new ArrayList<>();
        for (String entry : craftEntries(player)) {
            if (productionFacility(player, entry) != facility || !assignedProducer(player, entry, facility).equals(anchor)) continue;
            if (productionAptitude(player, entry, facility) < 1 || productionSlot(player, entry) < 1) continue;
            group.add(entry);
        }
        group.sort(Comparator.comparingInt(entry -> productionSlot(player, entry)));
        return group;
    }

    /**
     * Facility-level production: the placed pets work as one unit, producing 1 item per facilityPeriod(n) where n is the
     * number of pets with food that are at the station. Food is not spent per item: it decays with time (see {@link #hungerTick}). Settles (in memory) up to {@code end}.
     */
    private void settleFacility(Player player, Facility facility, String anchor, long end) {
        // never settle past the time the hunger engine has processed (hunger decay / meals are applied up to that stamp)
        for (String entry : facilityGroup(player, facility, anchor)) {
            long stamp = data.getLong(craftEntryPath(player, entry) + ".hts");
            if (stamp > 0) end = Math.min(end, stamp);
        }
        settleFacilityRaw(player, facility, anchor, end);
    }

    private void settleFacilityRaw(OfflinePlayer player, Facility facility, String anchor, long end) {
        List<String> group = facilityGroup(player, facility, anchor);
        int size = group.size();
        if (size == 0) return;
        if (facility == Facility.TRANSPORT_BOX) return;   // carries, never produces
        if (facility == Facility.RANCH) { settleRanch(player, group, end); return; }
        int[] food = new int[size], stock = new int[size], lvl = new int[size];
        boolean[] away = new boolean[size];
        long clock = end;
        int cap = facilityCapacity(player, facility, anchor);
        for (int i = 0; i < size; i++) {
            lvl[i] = Math.max(1, productionAptitude(player, group.get(i), facility)) + (shinyEntry(player, group.get(i)) ? 10 : 0);
            String key = craftEntryPath(player, group.get(i));
            food[i] = data.getInt(key + ".food");
            away[i] = data.getBoolean(key + ".away");
            stock[i] = data.getInt(key + ".stock");
            long since = data.getLong(key + ".since");
            clock = Math.min(clock, since > 0 ? since : end);
        }
        while (true) {
            int working = 0, target = -1, held = 0;
            int[] levels = new int[size];
            for (int i = 0; i < size; i++) held += stock[i];
            for (int i = 0; i < size; i++) if (food[i] > 0 && !away[i]) {
                levels[working++] = lvl[i];
                if (target < 0 && held < cap) target = i;
            }
            if (working == 0 || target < 0) { clock = Math.max(clock, end); break; }
            long period = facilityPeriod(facility.basePeriod(), Arrays.copyOf(levels, working));
            if (clock + period > end) break;
            clock += period;
            stock[target]++;
        }
        for (int i = 0; i < size; i++) {
            String key = craftEntryPath(player, group.get(i));
            data.set(key + ".stock", stock[i]);
            data.set(key + ".since", clock);
        }
    }

    /** Ranch stock per grazing pet (each pet keeps its own product and clock). */
    static final int RANCH_CAP = 64;
    /** Menu slots of the per-pet ranch outputs (work slot 1..5); free of pet slots and dividers. Mirrored in PipiTravel CraftScreen. */
    static final int[] RANCH_OUT = {39, 40, 41, 43, 44};
    /** Ms per ranch product for one pet: 20 s for every grazing pet (방목 has no levels). */
    static long ranchPeriod(int level) { return 20_000L; }

    /** Each grazing pet that has food and is not away fills its own stock (RANCH_CAP) on its own clock. */
    private void settleRanch(OfflinePlayer player, List<String> group, long end) {
        for (String entry : group) {
            String key = craftEntryPath(player, entry);
            int stock = data.getInt(key + ".stock");
            long since = data.getLong(key + ".since");
            if (since <= 0 || since > end) { data.set(key + ".since", end); continue; }
            boolean working = data.getInt(key + ".food") > 0 && !data.getBoolean(key + ".away") && stock < RANCH_CAP;
            if (!working) { data.set(key + ".since", end); continue; }
            long period = ranchPeriod(Math.max(1, productionAptitude(player, entry, Facility.RANCH))) * 10 / (shinyEntry(player, entry) ? 12 : 10);
            long made = Math.min((end - since) / period, RANCH_CAP - stock);
            stock += (int) made;
            data.set(key + ".stock", stock);
            data.set(key + ".since", stock >= RANCH_CAP ? end : since + made * period);
        }
    }

    private ItemStack ranchItem(Pet pet) {
        Material m = ModItems.byIdOrNull(pet.ranchProduct());
        return new ItemStack(m != null ? m : Material.WHITE_WOOL);
    }

    private void assignLumber(Player player, String entry, int slot, Facility facility) {
        if (currentProducer(player, facility) == null || productionAptitude(player, entry, facility) == 0 || slot < 1 || slot > (facility.noLevels() ? 5 : facilitySlots(lumberLevel(player, facility)))) {
            player.sendMessage("시설에 맞는 적성의 펫을 열린 슬롯에 배치하세요.");
            return;
        }
        if (expedition != null && expedition.away(player, entry)) { player.sendMessage("원정 중인 펫입니다. 수색캠프에서 돌아온 뒤 배치하세요."); return; }
        if (craftWorkers(player).contains(entry)) {
            player.sendMessage("먼저 제작대에서 펫 배치를 해제하세요."); return;
        }
        for (String other : craftEntries(player)) if (!other.equals(entry) && assignedHere(player, other, facility)
            && productionSlot(player, other) == slot) {
            player.sendMessage("이미 펫이 배치된 슬롯입니다."); return;
        }
        String key = craftEntryPath(player, entry);
        long now = System.currentTimeMillis();
        {   // settle the facility with its current pet count before the pet count changes
            long paused = lumberPause(player, facility);
            settleFacility(player, facility, coordinates(currentProducer(player, facility)), paused > 0 ? Math.min(paused, now) : now);
        }
        Workshop state = productionState(player, entry, now);
        if (!assignedHere(player, entry, facility) && (state.active() || state.stock() > 0)) {
            player.sendMessage("기존 시설에서 배치를 해제하고 생산품을 먼저 수령하세요."); return;
        }
        Map<String, Object> previous = new HashMap<>();
        for (String field : List.of("production-facility", "production-anchor", "lumber-slot", "facility-bound"))
            previous.put(key + "." + field, data.get(key + "." + field));
        data.set(key + ".production-facility", facility.name());
        data.set(key + ".production-anchor", coordinates(currentProducer(player, facility)));
        data.set(key + ".lumber-slot", slot);
        data.set(key + ".facility-bound", true);
        if (!save(key, new Workshop(state.food(), state.stock(), state.active() ? state.since() : now, true)))
            previous.forEach(data::set);
        else questCount(player, "assign");   // 생산 시설(밀 농장·벌목장 등) 배치도 "펫을 작업에 배치하기" 퀘스트에 센다
    }

    private void refreshLumber() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof StationMenu menu
                && facilityAt(menu.station) != null && facilityAt(menu.station).staffed() && nearFacility(player, facilityAt(menu.station)))
                updateLumber(player, menu.inventory, facilityAt(menu.station));
        }
    }

    /** 운반상자 창: 배치된 운반 펫 + 상자 사용량(34번: 이름 = 사용 칸, 설명 = 한 번에 옮기는 양). */
    private void updateBox(Player player, Inventory inventory) {
        var box = currentProducer(player, Facility.TRANSPORT_BOX);
        if (box == null) return;
        String anchor = coordinates(box);
        long paused = lumberPause(player, Facility.TRANSPORT_BOX);
        boolean moving = carrying(anchor, System.currentTimeMillis());
        for (String entry : facilityGroup(player, Facility.TRANSPORT_BOX, anchor)) {
            Pet pet = entryPet(entry);
            String status = workerStatus(player, entry);
            inventory.setItem(10 + productionSlot(player, entry), statusIcon(petIcon(pet), pet.label, "먹이 " + data.getInt(craftEntryPath(player, entry) + ".food") + "/100",
                paused > 0 ? "작업 대기 중" : !"작업 중".equals(status) ? status : moving ? "운반 중" : "옮길 물건 기다리는 중"));
        }
        int used = (int) Arrays.stream(boxInventory(box).getContents()).filter(i -> i != null && !i.getType().isAir()).count();
        inventory.setItem(34, statusIcon(Material.CHEST, "상자 " + used + "/54칸", used + ",0,0," + paused,
            Integer.toString(carryPerTrip(player, anchor)), moving ? "운반 중" : "옮길 물건을 기다립니다"));
    }

    private void updateLumber(Player player, Inventory inventory, Facility facility) {
        if (facility == Facility.TRANSPORT_BOX) { updateBox(player, inventory); return; }
        long paused = lumberPause(player, facility), now = System.currentTimeMillis();
        int total = 0, working = 0, cap = CAPACITY;
        List<Integer> workLevels = new ArrayList<>();
        long start = 0, cycle = 0;
        boolean room = false;
        List<String[]> shown = new ArrayList<>();
        for (String entry : craftEntries(player)) {
            if (!assignedHere(player, entry, facility)) continue;
            Pet pet = entryPet(entry);
            if (pet == null || productionAptitude(player, entry, facility) < 1) continue;
            Workshop state = productionState(player, entry, now);
            total += state.stock();
            int slot = productionSlot(player, entry);
            if (slot == 0) continue;
            shown.add(new String[]{entry, Integer.toString(slot)});
            if (state.food() == 0 || data.getBoolean(craftEntryPath(player, entry) + ".away")) continue;
            working++;
            workLevels.add(Math.max(1, productionAptitude(player, entry, facility)) + (shinyEntry(player, entry) ? 10 : 0));
            cap = Math.max(cap, state.cap());
            start = state.since();
        }
        room = working > 0 && total < cap;
        long perItem = facility == Facility.RANCH ? ranchPeriod(1) : facilityPeriod(facility.basePeriod(), workLevels.stream().mapToInt(Integer::intValue).toArray());
        if (working > 0 && room) cycle = perItem;
        for (String[] item : shown) {
            Pet pet = entryPet(item[0]);
            Workshop state = productionState(player, item[0], now);
            inventory.setItem(10 + Integer.parseInt(item[1]), statusIcon(petIcon(pet), pet.label,
                "작업 중인 펫 " + working + "마리 · 개당 " + formatSeconds(perItem) + "초",
                "먹이 " + state.food() + "/100", "생산품 " + state.stock() + "/" + state.cap(),
                paused > 0 ? "작업 대기 중" : workerStatus(player, item[0])));
        }
        if (facility == Facility.RANCH) {
            // per-pet output boxes (client draws them under the pets): name = product, lore = stock,since,period,paused
            for (int s : RANCH_OUT) inventory.setItem(s, null);
            for (String[] item : shown) {
                Pet pet = entryPet(item[0]);
                Workshop state = productionState(player, item[0], now);
                String path = craftEntryPath(player, item[0]);
                boolean grazing = state.food() > 0 && !data.getBoolean(path + ".away") && state.stock() < RANCH_CAP;
                ItemStack out = ranchItem(pet);
                var meta = out.getItemMeta();
                meta.setDisplayName("§f" + pet.label + " 생산품 " + state.stock() + "/" + RANCH_CAP);
                meta.setLore(List.of(state.stock() + "," + state.since() + "," + (grazing ? ranchPeriod(Math.max(1, productionAptitude(player, item[0], facility))) : 0) + "," + paused));
                out.setItemMeta(meta);
                int at = Integer.parseInt(item[1]);
                if (at >= 1 && at <= RANCH_OUT.length) inventory.setItem(RANCH_OUT[at - 1], out);
            }
        }
        inventory.setItem(34, statusIcon(product(facility), "생산품 " + total + "개",
            total + "," + start + "," + cycle + "," + paused));
    }

    private static Material product(Facility facility) {
        return switch (facility) {
            case FARM -> ModItems.byId("straw");
            case CARROT_FARM -> ModItems.byId("pet_carrot");
            case POTATO_FARM -> Material.POTATO;
            case MINE -> Material.IRON_INGOT;
            case DIAMOND_MINE -> Material.DIAMOND;
            case AMBER_QUARRY -> modOr("amber", Material.AMETHYST_SHARD);
            case CABBAGE_FARM -> modOr("cabbage", Material.CARROT);
            case RED_JADE_QUARRY -> modOr("red_jade", Material.REDSTONE);
            case CHILI_FARM -> modOr("chili", Material.BEETROOT);
            case REDWOOD_LUMBER -> modOr("redwood_log", Material.DARK_OAK_LOG);
            case RANCH -> modOr("wool", Material.WHITE_WOOL);
            default -> Material.OAK_LOG;
        };
    }

    private static Material modOr(String id, Material fallback) {
        Material mod = ModItems.byIdOrNull(id);
        return mod != null ? mod : fallback;
    }

    /** 전체수령 of a ranch: every grazing pet hands over its own product (털 / 가죽 / 우유); what does not fit stays in the ranch. */
    private void collectRanch(Player player) {
        long now = System.currentTimeMillis();
        int given = 0;
        boolean full = false;
        for (String entry : craftEntries(player)) {
            if (!assignedHere(player, entry, Facility.RANCH)) continue;
            Pet pet = entryPet(entry);
            if (pet == null) continue;
            Workshop state = productionState(player, entry, now);
            if (state.stock() <= 0) continue;
            ItemStack out = ranchItem(pet);
            out.setAmount(Math.min(state.stock(), out.getMaxStackSize()));
            int offered = out.getAmount();
            int rest = player.getInventory().addItem(out).values().stream().mapToInt(ItemStack::getAmount).sum();
            int taken = offered - rest;
            if (rest > 0) full = true;
            if (taken <= 0) continue;
            String key = craftEntryPath(player, entry);
            data.set(key + ".food", state.food());
            data.set(key + ".stock", state.stock() - taken);
            data.set(key + ".since", state.stock() >= state.cap() ? now : state.since());
            given += taken;
        }
        if (given > 0) persist();
        if (full) player.sendMessage("가방에 빈 칸이 더 필요합니다.");
        else if (given == 0) player.sendMessage("§7아직 수령할 생산품이 없어요.");
    }

    private void collectLumber(Player player, Facility facility) {
        if (facility == Facility.RANCH) { collectRanch(player); return; }
        ItemStack output = switch (facility) {
            case FARM -> town.foodItem("straw");
            case CARROT_FARM -> town.foodItem("pet_carrot");
            default -> new ItemStack(product(facility));
        };
        int capacity = 0;
        {
            for (ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack == null || stack.getType().isAir()) capacity += 64;
                else if (stack.isSimilar(output)) capacity += Math.max(0, 64 - stack.getAmount());
            }
        }
        int taken = 0;
        long now = System.currentTimeMillis();
        Map<String, Object> previous = new HashMap<>();
        for (String entry : craftEntries(player)) {
            if (taken == capacity) break;
            String key = craftEntryPath(player, entry);
            if (!assignedHere(player, entry, facility)) continue;
            Workshop state = productionState(player, entry, now);
            int amount = Math.min(state.stock(), capacity - taken);
            if (amount == 0) continue;
            for (String field : List.of("food", "stock", "since")) previous.put(key + "." + field, data.get(key + "." + field));
            data.set(key + ".food", state.food());
            data.set(key + ".stock", state.stock() - amount);
            data.set(key + ".since", state.stock() >= state.cap() ? now : state.since());
            taken += amount;
        }
        if (taken == 0) { if (capacity == 0) player.sendMessage("가방에 빈 칸이 더 필요합니다."); return; }
        if (!persist()) { previous.forEach(data::set); return; }
        while (taken > 0) {
            ItemStack stack = output.clone();
            stack.setAmount(Math.min(taken, stack.getMaxStackSize()));
            player.getInventory().addItem(stack);
            taken -= Math.min(taken, stack.getMaxStackSize());
        }
    }

    private void toggleLumber(Player player, Facility facility) {
        String key = lumberKey(player, facility) + ".paused";
        long paused = lumberPause(player, facility), now = System.currentTimeMillis();
        if (paused == 0) { store(key, now); return; }
        Map<String, Object> original = new HashMap<>();
        for (String entry : craftEntries(player)) if (assignedHere(player, entry, facility) && productionSlot(player, entry) > 0) {
            String since = craftEntryPath(player, entry) + ".since";
            long value = data.getLong(since);
            original.put(since, data.get(since));
            data.set(since, value + Math.max(0, now - Math.max(value, paused)));
        }
        if (!store(key, null)) original.forEach(data::set);
    }

    private void openMenu(Player player, Pet selection, org.bukkit.block.Block station) {
        openMenu(player, selection, station, 0, null);
    }

    private void openMenu(Player player, Pet selection, org.bukkit.block.Block station, int craftPage, String craftSelection) {
        withCraftStation(station, () -> renderStationMenu(player, selection, station, craftPage, craftSelection));
    }

    private void renderStationMenu(Player player, Pet selection, org.bukkit.block.Block station, int craftPage, String craftSelection) {
        Facility facility = facilityAt(station);
        List<Pet> pets = menuPets(player, facility);
        if (selection == null || !pets.contains(selection)) {
            selection = facility == Facility.CRAFT ? craftWorker(player) : null;
            if (selection == null && !pets.isEmpty()) selection = pets.getFirst();
        }
        var holder = new StationMenu(player.getUniqueId(), selection, station);
        String title = facility != null && facility.staffed() ? "삐삐서버 · " + (facility == Facility.LUMBER ? "벌목장" : facility.label) : facility == Facility.CRAFT ? "삐삐서버 · 기본 작업대" : facility == null ? "펫 창고   ·   펫 정보" : facility.label + "   ·   펫 정보";
        MenuArt.View view = new MenuArt.View(Bukkit.createInventory(holder, 54, title), null);
        Inventory inventory = view.inventory();
        holder.inventory = inventory;
        ItemStack divider = statusIcon(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int row = 0; row < 6; row++) {
            if (facility != Facility.CRAFT && (facility == null || !facility.staffed()) && !PET_SLOTS.contains(row * 9 + 2)) inventory.setItem(row * 9 + 2, divider);
            if (!PET_SLOTS.contains(row * 9 + 6)) inventory.setItem(row * 9 + 6, divider);
        }
        inventory.setItem(0, statusIcon(Material.CHEST, "§b펫 창고", "펫을 클릭하면 상세 정보를 봅니다."));
        inventory.setItem(4, statusIcon(facility == null ? Material.BARREL : facility.block, facility == null ? "§e펫 작업대" : "§e" + facility.label,
            facility == null ? "종류별 작업대에서 펫을 배치하세요." : "작업대 적성과 펫의 적성이 맞아야 합니다."));
        inventory.setItem(7, statusIcon(Material.BOOK, "§b펫 정보"));
        for (int i = 0; i < Math.min(pets.size(), PET_SLOTS.size()); i++) {
            Pet pet = pets.get(i);
            boolean captured = data.isConfigurationSection(path(player, pet));
            inventory.setItem(PET_SLOTS.get(i), statusIcon(petIcon(pet),
                (pet == selection ? "§e▶ " : "") + pet.label, captured ? "보유 · 클릭하여 선택" : "미포획"));
        }
        if (selection == null) {
            inventory.setItem(16, statusIcon(Material.BARRIER, "보유 펫 없음", "야생에서 펫을 포획하세요."));
        } else {
            long now = System.currentTimeMillis();
            Workshop state = workshop(player, selection, now);
            String status = selection.aptitude.isProducer() && state.active() && lumberPause(player, selection.aptitude) > 0 ? "작업 대기 중" : !state.active() ? "대기 중" : state.stock() >= state.cap() ? "보관함 가득 참"
                : state.food() == 0 ? "먹이 부족" : "작업 중";
            List<String> details = new ArrayList<>();
            for (Facility kind : Facility.values()) {
                if (kind.retired()) continue;
                int level = aptitude(player, selection, kind);
                if (level > 0) {
                    details.add(aptitudeLabel(kind) + " 적성 Lv." + level);
                    if (levelBonusText(level, kind) != null) details.add(levelBonusText(level, kind));
                }
            }
            if (facility == Facility.CRAFT) status = selection == craftWorker(player) ? "기본 작업대 배치"
                : state.active() ? "다른 작업대에 배치됨" : "가공 배치 가능";
            else if (facility == null && selection == craftWorker(player)) status = "기본 작업대 배치";
            details.add("상태: " + status);
            inventory.setItem(16, statusIcon(petIcon(selection), "§f" + selection.label, details.toArray(String[]::new)));
            inventory.setItem(25, statusIcon(Material.CARROT, "먹이 " + state.food() + "/100"));
            if (facility != Facility.CRAFT) inventory.setItem(34, statusIcon(selection.product(), "생산품 " + state.stock() + "/" + state.cap()));
            inventory.setItem(13, statusIcon(petIcon(selection), selection.label + " · " + status));
            if (station != null) {
                if (facility != null && aptitude(player, selection, facility) > 0)
                    inventory.setItem(21, statusIcon(Material.LEAD, "작업 배치"));
                inventory.setItem(22, statusIcon(Material.CARROT, "먹이 넣기", "펫 전용 먹이(" + town.foodSummary() + ")를 주 손에 들고 클릭"));
                if (facility != Facility.CRAFT) inventory.setItem(23, statusIcon(Material.CHEST, "생산품 수령"));
                if (facility != Facility.CRAFT) inventory.setItem(31, statusIcon(Material.GOLD_INGOT, "생산품 판매", "이번 시간 판매 가능: " + saleRemaining(player, selection, now) + "개", "매시 정각 초기화"));
                inventory.setItem(32, statusIcon(Material.BARRIER, "작업 중단"));
            }
        }
        if (facility == Facility.CRAFT) {
            String worker = data.getString(craftWorkerKey(player));
            inventory.setItem(13, worker == null ? statusIcon(Material.BARRIER, "배치된 펫 없음")
                : statusIcon(petIcon(entryPet(worker)), entryPet(worker).label, "제작 적성 Lv." + craftLevel(player), "포만도 " + craftFood(player) + "/100", workerStatus(player, worker)));
            inventory.setItem(32, worker == null ? null : statusIcon(Material.BARRIER, "다시 선택"));
            inventory.setItem(34, town.craftJobIcon(player));
            drawStationStorage(player, holder, craftPage, craftSelection);
            int catalogPage = catalogPage(player);
            town.catalogPage(player, catalogPage).forEach((slot, key) -> inventory.setItem(slot, town.recipeIcon(player, key)));
            inventory.setItem(23, statusIcon(Material.BOOK, "제작 목록", (catalogPage + 1) + "," + town.catalogPages(player), Integer.toString(town.visibleCatalog(player).size()), Integer.toString(TownSystems.CATALOG_SLOTS.length)));
            
        }
        if (facility != null && facility.staffed()) {
            int level = lumberLevel(player, facility);
            inventory.setItem(4, statusIcon(facility == Facility.TRANSPORT_BOX ? Material.CHEST : product(facility), "Lv. " + level));
            inventory.setItem(32, statusIcon(Material.LEVER, lumberPause(player, facility) == 0 ? "작업 중단" : "작업 개시"));
            for (int i = 0; i < 5; i++)
                inventory.setItem(11 + i, i < (facility.noLevels() ? 5 : facilitySlots(level)) ? null : statusIcon(Material.IRON_BARS, "잠긴 슬롯"));
            drawStationStorage(player, holder, craftPage, craftSelection);
            updateLumber(player, inventory, facility);
        }
        view.open(player);
    }

    @EventHandler
    public void stationClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof StationMenu menu)) return;
        if (event.getRawSlot() >= 54 && facilityAt(menu.station) == Facility.CRAFT
            && event.getWhoClicked().getUniqueId().equals(menu.owner)
            && event.getClick() == ClickType.LEFT && event.getAction() != InventoryAction.COLLECT_TO_CURSOR) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !menu.owner.equals(player.getUniqueId())) return;
        int slot = event.getRawSlot();
        Facility kind = facilityAt(menu.station);
        if ((event.isLeftClick() || event.isRightClick()) && !event.isShiftClick() && kind != null
            && (kind == Facility.CRAFT && (slot == 13 || slot == 16 && menu.craftSelection != null
                    && menu.craftSelection.equals(craftWorkerEntry(player, menu.station)))
                || kind.staffed() && slot >= 11 && slot <= 15)) {
            final int clicked = slot;
            getServer().getScheduler().runTask(this, () -> {
                if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder() != menu) return;
                if (!owns(player, plotAt(menu.station.getLocation())) || facilityAt(menu.station) != kind
                    || !player.getWorld().equals(menu.station.getWorld())
                    || !nearStation(player, menu.station)) {
                    player.closeInventory();
                    return;
                }
                if (kind == Facility.CRAFT) releaseCraftWorkerAt(player, menu.station);
                else for (String entry : craftEntries(player))
                    if (assignedHere(player, entry, kind) && productionSlot(player, entry) == clicked - 10) {
                        releaseProducerEntry(player, entry);
                        break;
                    }
                openMenu(player, menu.selected, menu.station, menu.craftPage, menu.craftSelection);
            });
            return;
        }
        if (!event.isLeftClick()) return;
        List<Pet> pets = menuPets(player, kind);
        int petIndex = PET_SLOTS.indexOf(slot);
        boolean selecting = petIndex >= 0 && petIndex < pets.size();
        Pet selected = selecting ? pets.get(petIndex) : menu.selected;
        String action = STATION_ACTIONS.get(slot);
        String order = kind == Facility.CRAFT ? ((slot == 49 || slot == 34) ? "collect" : town.catalogPage(player, catalogPage(player)).get(slot)) : null;
        boolean lumberOutput = kind != null && kind.staffed() && slot == 34;
        if (!((kind == Facility.CRAFT || kind != null && kind.staffed()) && petIndex >= 0) && !lumberOutput && order == null && (selected == null || !pets.contains(selected) || !selecting && (menu.station == null || action == null))) return;
        if (kind == Facility.CRAFT && ("collect".equals(action) || "sell".equals(action))) return;
        getServer().getScheduler().runTask(this, () -> {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder() != menu) return;
            if (menu.station != null && (!owns(player, plotAt(menu.station.getLocation()))
                || facilityAt(menu.station) != kind
                || facilityAt(menu.station) == null && !legacyStation(menu.station, plotAt(menu.station.getLocation()))
                || !player.getWorld().equals(menu.station.getWorld())
                || !nearStation(player, menu.station))) {
                player.closeInventory();
                return;
            }
            if ((kind == Facility.CRAFT || kind != null && kind.staffed()) && petIndex >= 0) {
                stationStorageAction(player, menu, new String[]{"workstation", "select", Integer.toString(slot)});
                return;
            }
            if (lumberOutput && kind == Facility.TRANSPORT_BOX) { player.openInventory(boxInventory(menu.station)); return; }
            if (lumberOutput) {
                if (event.isShiftClick()) collectLumber(player, kind);
                updateLumber(player, menu.inventory, kind);
                player.updateInventory();
                return;
            }
            if (kind != null && kind.staffed() && slot == 32 && !selecting) {
                toggleLumber(player, kind);
                openMenu(player, selected, menu.station, menu.craftPage, menu.craftSelection);
                return;
            }
            if (!selecting) {
                Facility facility = facilityAt(menu.station);
                if (order != null) {
                    if (facility == Facility.CRAFT) {
                        if (slot == 34) {
                            if (event.isShiftClick()) Bukkit.getScheduler().runTask(this, () -> {
                                if (player.getOpenInventory().getTopInventory().getHolder() != menu) return;
                                town.collectCraft(player, true, false);
                                refreshCraft(player);
                            });
                            return;
                        } else player.performCommand("pipilife process " + order);
                    }
                } else if (action.equals("assign") || action.equals("stop")) {
                    if (facility == Facility.CRAFT) {
                        Pet target = action.equals("assign") ? selected : craftWorker(player);
                        if (target != null) changeCraftWorker(player, target, action.equals("assign"));
                    }
                    else if (facility == selected.aptitude) player.performCommand("pipilife " + action + " " + selected.name().toLowerCase(Locale.ROOT));
                    else player.sendMessage("이 펫을 배치할 수 있는 작업대에서 사용하세요.");
                } else {
                    player.performCommand("pipilife " + action + " " + selected.name().toLowerCase(Locale.ROOT));
                }
            }
            openMenu(player, selected, menu.station, menu.craftPage, menu.craftSelection);
        });
    }

    @EventHandler
    public void stationDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof StationMenu) event.setCancelled(true);
    }

    boolean tutorialComplete(Player player) {
        return data.getBoolean(tutorialPath(player) + ".done");
    }

    private void giveStarterKit(Player player) {
        String key = tutorialPath(player) + ".starter-kit";
        String installKey = tutorialPath(player) + ".installable-starter-kit";
        if (data.getBoolean(installKey)) { giveStarterFarm(player); giveStarterPapers(player); return; }
        boolean upgrading = data.getBoolean(key);
        List<ItemStack> kit = new ArrayList<>(List.of(stationItem(Facility.PET_STORAGE), stationItem(Facility.RESEARCH),
            stationItem(Facility.FEEDER), stationItem(Facility.FARM)));   // 식량 저장소 1 + 밀밭 1: 첫 펫 작업용
        if (!upgrading) {
            kit.add(stationItem(Facility.CRAFT));
            ItemStack pickaxe = new ItemStack(ModGear.mod(Material.IRON_PICKAXE, "철 곡괭이"));
            GearModels.apply(pickaxe);
            kit.add(pickaxe);
            kit.add(starterFish());
            kit.add(starterPapers());
        }
        if (!upgrading) data.set(tutorialPath(player) + ".starter-papers", true);
        if (!store(installKey, true)) {
            player.sendMessage("시작 보상을 저장하지 못했습니다. 다시 접속하면 재시도합니다.");
            return;
        }
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer()
                .has(new NamespacedKey(this, "starter_menu"), PersistentDataType.STRING)) item.setAmount(0);
        }
        for (ItemStack remaining : player.getInventory().addItem(kit.toArray(ItemStack[]::new)).values())
            player.getWorld().dropItemNaturally(player.getLocation(), remaining).setOwner(player.getUniqueId());
        if (!upgrading) giveFarmPet(player);
        player.sendMessage(upgrading ? "설치형 펫 창고, 연구소, 식량 저장소, 밀 농장을 받았습니다." : "기본 가공 제작대, 펫 창고, 연구소, 식량 저장소, 밀 농장, 철 곡괭이, 생 연어 " + starterFish().getAmount() + "개, 하급 도면 " + starterPapers().getAmount() + "장을 받았습니다.");
    }

    /** 튜토리얼을 마치면 밀 농장에서 일할 농사 펫 한 마리 (tutorial.starter-farm-pet, 기본 짱새) · 포만감 100. 이미 그 종이 있으면 주지 않는다. */
    private void giveFarmPet(Player player) {
        Pet pet;
        try { pet = Pet.valueOf(getConfig().getString("tutorial.starter-farm-pet", "SPARROW").toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { pet = Pet.SPARROW; }
        if (data.isConfigurationSection(path(player, pet))) return;
        if (!grantStarterPet(player, pet, MAX_FOOD)) { player.sendMessage("농사 펫을 저장하지 못했습니다. 관리자에게 알려 주세요."); return; }
        player.sendMessage("§a" + pet.label + "§f를 받았습니다! 농사 적성 펫이에요. 밀 농장에 배치하면 밀을 길러요. (펫 창고에서 확인)");
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
    }

    /** 튜토리얼을 마치면 받는 하급 도면 (tutorial.starter-papers, 기본 7장). */
    private ItemStack starterPapers() {
        ItemStack paper = town.blueprintPaper();
        paper.setAmount(Math.clamp(getConfig().getInt("tutorial.starter-papers", 7), 1, 64));
        return paper;
    }
    /** 하급 도면이 시작 보상에 들어가기 전에 튜토리얼을 마친 사람: tutorial.backfill-starter-papers 가 켜진 서버(테스트 서버)에서만 한 번 보충. */
    private void giveStarterPapers(Player player) {
        String key = tutorialPath(player) + ".starter-papers";
        if (data.getBoolean(key) || !getConfig().getBoolean("tutorial.backfill-starter-papers", false)) return;
        if (!store(key, true)) return;
        for (ItemStack left : player.getInventory().addItem(starterPapers()).values())
            player.getWorld().dropItemNaturally(player.getLocation(), left).setOwner(player.getUniqueId());
        player.sendMessage("시작 보상에 빠져 있던 하급 도면 " + starterPapers().getAmount() + "장을 받았습니다.");
    }

    /** 튜토리얼을 마치면 받는 첫 펫 먹이: 생 연어 (tutorial.starter-fish, 기본 30). */
    private ItemStack starterFish() {
        ItemStack fish = town.foodItem("raw_salmon");
        fish.setAmount(Math.clamp(getConfig().getInt("tutorial.starter-fish", 30), 1, fish.getMaxStackSize()));
        return fish;
    }

    /** 식량 저장소·밀 농장이 키트에 들어가기 전에 시작한 사람: 아직 설치하지도, 들고 있지도 않은 것만 한 번 보충한다. */
    private void giveStarterFarm(Player player) {
        String key = tutorialPath(player) + ".starter-farm-kit";
        if (data.getBoolean(key)) return;
        String plot = ownedPlot(player);
        List<ItemStack> add = new ArrayList<>();
        for (Facility f : List.of(Facility.FEEDER, Facility.FARM)) {
            boolean held = false;
            for (ItemStack it : player.getInventory().getContents()) if (blueprint(it) == f) { held = true; break; }
            if (!held && !hasFacilityIn(plot, f)) add.add(stationItem(f));
        }
        if (add.isEmpty() || !store(key, true)) return;
        add.add(starterFish());
        for (ItemStack left : player.getInventory().addItem(add.toArray(ItemStack[]::new)).values())
            player.getWorld().dropItemNaturally(player.getLocation(), left).setOwner(player.getUniqueId());
        player.sendMessage("시작 보상에 빠져 있던 식량 저장소·밀 농장과 펫 먹이 생 연어를 받았습니다.");
        giveFarmPet(player);
    }

    String tutorialPath(Player player) { return "tutorial." + player.getUniqueId(); }

    private boolean mapCommand(Player player, String[] args) {
        String path = tutorialPath(player);
        if (args[0].equalsIgnoreCase("maps")) {
            if (!player.isOp()) return true;
            if (args.length == 2 && args[1].equalsIgnoreCase("build")) {
                if (data.getBoolean("maps-ready")) {
                    player.sendMessage("튜토리얼 맵이 이미 있습니다.");
                    return true;
                }
                maps.build(player, () -> { // tutorial only: the old village world is retired
                    data.set("maps-ready", true);
                    if (persist()) return true;
                    data.set("maps-ready", null);
                    return false;
                });
            } else if (args.length == 2 && args[1].equalsIgnoreCase("wildstones")) {
                String result = wildRegions.ensureStones();
                player.sendMessage(result == null ? "워프석 블록(모드 pipifacilities)이 아직 로드되지 않았습니다." : result);
            } else if (args.length == 2 && args[1].equalsIgnoreCase("basecamp")) {
                String result = wildRegions.baseCamp(player);
                player.sendMessage(result == null ? "워프석 블록(모드 pipifacilities)이 아직 로드되지 않았습니다." : result);
            } else if ((args.length == 3 || args.length == 4) && args[1].equalsIgnoreCase("thintrees")) {
                int keep = 35;
                if (args.length == 4) try { keep = Math.max(0, Math.min(100, Integer.parseInt(args[3].replace("%", "")))); } catch (NumberFormatException ignored) {}
                wildRegions.thinTrees(player, args[2], keep);
            } else if ((args.length == 3 || args.length == 4) && args[1].equalsIgnoreCase("buildregion")) {
                wildRegions.build(player, args[2], args.length == 4 && args[3].equalsIgnoreCase("force"));
            } else if (args.length == 4 && args[1].equalsIgnoreCase("visit") && args[2].equalsIgnoreCase("region")) {
                wildRegions.visit(player, args[3]);
            } else if (args.length == 2 && args[1].equalsIgnoreCase("buildv2")) {
                if (data.isConfigurationSection("plots-v2")) {
                    player.sendMessage("거주지(v2) 부지가 이미 등록돼 있습니다.");
                    return true;
                }
                village2.build(player, list -> {
                    for (Village2.Plot plot : list)
                        data.createSection("plots-v2." + plot.name(), Map.of("x", plot.x(), "z", plot.z(), "y", plot.y(), "raised", plot.raised()));
                    data.set("maps-v2-ready", true);
                    if (persist()) {
                        World built = village2.open();
                        if (built != null) { getLogger().info(installV2Npcs(built)); scheduleGateway(0); }
                        return true;
                    }
                    data.set("plots-v2", null);
                    data.set("maps-v2-ready", null);
                    return false;
                });
            } else if (args.length == 2 && args[1].equalsIgnoreCase("warpv2")) {
                World world = village2.open();
                String result = world == null ? "먼저 /pipilife maps buildv2를 실행하세요."
                    : warps == null ? "워프석 시스템이 꺼져 있습니다." : warps.ensureGateway(world, true);
                player.sendMessage(result == null ? "워프석 블록(모드 pipifacilities)이 아직 로드되지 않았습니다." : result);
            } else if (args.length == 2 && args[1].equalsIgnoreCase("npcsv2")) {
                World world = village2.open();
                player.sendMessage(world == null ? "먼저 /pipilife maps buildv2를 실행하세요." : installV2Npcs(world));
            } else if (args.length == 2 && args[1].equalsIgnoreCase("builddeepdark")) {
                if (raid == null) player.sendMessage("레이드 기능을 불러오지 못했습니다."); else raid.build(player);
            } else if (args.length >= 2 && (args[1].equalsIgnoreCase("relight") || args[1].equalsIgnoreCase("unlight"))) {
                player.sendMessage(Relight.run(this, player, args));   // 숨은 조명: 보스방 · 파밍지 밝기
            } else if (args.length == 2 && args[1].equalsIgnoreCase("buildisle")) {
                if (isle != null) isle.build(player);   // 별빛 섬 튜토리얼 월드
            } else if (args.length == 3 && args[1].equalsIgnoreCase("visit") && args[2].equalsIgnoreCase("isle")) {
                World iw = isle == null ? null : isle.open();
                if (iw != null) player.teleport(TutorialIsle.arrival(iw)); else player.sendMessage("먼저 /pipilife maps buildisle 을 실행하세요.");
            } else if (args.length == 2 && args[1].equalsIgnoreCase("buildvoidtower")) {
                if (voidTower == null) player.sendMessage("공허의 탑 기능을 불러오지 못했습니다."); else voidTower.build(player);
            } else if (args.length == 3 && args[1].equalsIgnoreCase("visit") && args[2].equalsIgnoreCase("voidtower")) {
                World vw = voidTower == null ? null : voidTower.world();
                if (vw != null) player.teleport(voidTower.roomEntry(vw, 1)); else player.sendMessage("먼저 /pipilife maps buildvoidtower 를 실행하세요.");
            } else if (args.length == 2 && args[1].equalsIgnoreCase("buildsorrow")) {
                if (sorrow == null) player.sendMessage("레이드 기능을 불러오지 못했습니다."); else sorrow.build(player);
            } else if (args.length == 3 && args[1].equalsIgnoreCase("visit") && args[2].toLowerCase(java.util.Locale.ROOT).matches("sorrow[1-3]?")) {
                String g = args[2].substring(6);
                Location spawn = sorrow == null ? null : sorrow.visitSpawn(g.isEmpty() ? 1 : Integer.parseInt(g)); // sorrow = 1관문 홀, sorrow2 · sorrow3 = 2·3관문이 함께 쓰는 홀
                if (spawn != null) player.teleport(spawn); else player.sendMessage("먼저 /pipilife maps buildsorrow 를 실행하세요.");
            } else if (args.length == 2 && args[1].equalsIgnoreCase("buildahamkara")) {
                ahamkaraMap.build(player);   // 세 번째 레이드 (아함카라) 맵
            } else if (args.length == 3 && args[1].equalsIgnoreCase("visit") && AhamkaraMap.VISIT.containsKey(args[2].toLowerCase(java.util.Locale.ROOT))) {
                Location spawn = ahamkaraMap.visit(args[2].toLowerCase(java.util.Locale.ROOT));
                if (spawn != null) player.teleport(spawn); else player.sendMessage(ahamkaraMap.building() ? "맵을 만드는 중입니다." : "먼저 /pipilife maps buildahamkara 를 실행하세요.");
            } else if (args.length == 2 && args[1].equalsIgnoreCase("repairdeepdark")) {
                if (raid == null) player.sendMessage("레이드 기능을 불러오지 못했습니다."); else raid.repair(player);
            } else if (args.length == 3 && args[1].equalsIgnoreCase("visit") && args[2].equalsIgnoreCase("deepdark")) {
                Location spawn = raid == null ? null : raid.visitSpawn();
                if (spawn != null) player.teleport(spawn); else player.sendMessage("먼저 /pipilife maps builddeepdark 를 실행하세요.");
            } else if (args.length == 2 && args[1].equalsIgnoreCase("buildtown")) {
                townMap.build(player, () -> {
                    data.set("maps-town-ready", true);
                    if (!persist()) { data.set("maps-town-ready", null); return false; }
                    World built = townMap.open();
                    if (built != null) getLogger().info(setupTown(built));
                    return built != null;
                });
            } else if (args.length == 2 && args[1].equalsIgnoreCase("repairtown")) {
                townMap.repair(player);
            } else if (args.length == 2 && args[1].equalsIgnoreCase("chiefhouse")) {
                World world = townMap.open();
                if (world == null || chiefHouse == null) player.sendMessage("먼저 /pipilife maps buildtown을 실행하세요.");
                else { player.sendMessage(chiefHouse.build(world, true)); if (chief != null) chief.schedule(world, 0); }
            } else if (args.length == 2 && args[1].equalsIgnoreCase("npcstown")) {
                World world = townMap.open();
                player.sendMessage(world == null ? "먼저 /pipilife maps buildtown을 실행하세요." : setupTown(world));
            } else if (args.length == 2 && args[1].equalsIgnoreCase("warptown")) {
                World world = townMap.open();
                String result = world == null ? "먼저 /pipilife maps buildtown을 실행하세요."
                    : warps == null ? "워프석 시스템이 꺼져 있습니다." : warps.ensureTownStones(world, townMap.stones());
                player.sendMessage(result == null ? "워프석 블록(모드 pipifacilities)이 아직 로드되지 않았습니다." : result);
            } else if (args.length == 3 && args[1].equalsIgnoreCase("visit") && args[2].equalsIgnoreCase("town")) {
                World world = townMap.open();
                if (world != null) player.teleport(townMap.spawn(world));
                else player.sendMessage("먼저 /pipilife maps buildtown을 실행하세요.");
            } else if (args.length == 3 && args[1].equalsIgnoreCase("visit") && args[2].equalsIgnoreCase("village2")) {
                World world = village2.open();
                if (world != null) player.teleport(village2.spawn(world));
                else player.sendMessage("먼저 /pipilife maps buildv2를 실행하세요.");
            } else if (args.length == 3 && args[1].equalsIgnoreCase("visit") && args[2].equalsIgnoreCase("tutorial")) {
                World world = maps.open(VillageMaps.TUTORIAL);
                if (world != null && data.getBoolean("maps-ready")) player.teleport(world.getSpawnLocation());
                else player.sendMessage("먼저 /pipilife maps build를 실행하세요.");
            } else if (args.length == 2 && args[1].equalsIgnoreCase("refresh-tutorial")) {
                player.sendMessage(maps.refreshTutorial()
                    ? "튜토리얼 맵을 새 구성(펫 안내소)으로 갱신했습니다."
                    : "튜토리얼 맵을 찾지 못했거나 맵을 만드는 중입니다.");
            } else player.sendMessage("/pipilife maps build · buildv2 · buildtown · repairtown · npcsv2 · npcstown · warpv2 · warptown · wildstones · basecamp · buildregion <nw|ne|se|status> [force] · thintrees <nw|ne|se|all> [남길%] · builddeepdark · repairdeepdark · refresh-tutorial · visit <tutorial|village2|town|deepdark> · visit region <nw|ne|se>");
            return true;
        }
        if (!player.getWorld().getName().equals(VillageMaps.TUTORIAL) || !data.getBoolean("maps-ready")) {
            player.sendMessage("튜토리얼 마을에서 사용하세요.");
            return true;
        }
        if (args[0].equalsIgnoreCase("finish") && args.length == 1) {
            if (TutorialIsle.isIsle(player.getWorld()) && !player.isOp() && !tutorialComplete(player)) {
                player.sendMessage("§d별빛 섬 가운데 §e⑦ 별의 안내자§d에게 말을 걸면 닉네임을 정하고 마을로 갈 수 있어요.");
                return true;
            }
            finishTutorial(player);
        } else player.sendMessage("/pipilife finish");
        return true;
    }

    /** 튜토리얼 마무리: 공동 마을로 이동, 완료 기록, 땅 문서·시작 키트·워프 청사진, 거주지 가이드 시작 (별의 안내자 / op finish). */
    boolean finishTutorial(Player player) {
        String path = tutorialPath(player);
        {
            boolean firstFinish = !tutorialComplete(player);
            if (tutorial != null && firstFinish && !tutorial.hasStarterPet(player)) {
                player.sendMessage("§e먼저 펫 안내소의 바라를 우클릭해 첫 펫으로 데려가세요.");
                return true;
            }
            Location residence = residenceSpawn();
            if (residence == null || !player.teleport(residence)) {
                player.sendMessage("공동 마을로 이동하지 못했습니다.");
                return true;
            }
            data.set(path + ".done", true);
            if (!persist()) { data.set(path + ".done", null); player.sendMessage("튜토리얼 완료 상태 저장 실패."); }
            else {
                this.town.giveDeed(player); giveStarterKit(player); giveWarpBlueprint(player, false);
                if (tutorial != null && firstFinish) tutorial.startGuide(player);
            }
        }
        return true;
    }

    @EventHandler public void tutorialJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!data.getBoolean("maps-ready")) return;
        if (tutorialComplete(player)) {
            giveStarterKit(player);
            giveWarpBlueprint(player, true);
            town.giveDeed(player);
            return;
        }
        // 다른 플러그인(Multiverse 첫 스폰 등)이 접속 직후 옮긴 뒤에도 튜토리얼 맵으로 오도록 조금 늦게 확인한다
        getServer().getScheduler().runTaskLater(this, () -> {
            if (!player.isOnline() || tutorialComplete(player)) return;
            World world = maps.open(VillageMaps.TUTORIAL);
            if (world != null && !world.equals(player.getWorld())) player.teleport(world.getSpawnLocation());
        }, 5L);
    }

    private static final class TravelMenu implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    boolean canTravel(Player player) {
        return data.getBoolean("maps-ready") && data.getBoolean(tutorialPath(player) + ".done");
    }

    private boolean openTravel(Player player) {
        if (!canTravel(player)) {
            player.sendMessage("튜토리얼을 완료한 뒤 이동 메뉴를 이용할 수 있습니다.");
            return true;
        }
        TravelMenu menu = new TravelMenu();
        menu.inventory = Bukkit.createInventory(menu, 27, "삐삐서버 · 지역 이동");
        menu.inventory.setItem(11, travelIcon(Material.OAK_DOOR, "§a공동 마을", "상점 · 대장간 · 거주지"));
        menu.inventory.setItem(13, travelIcon(Material.WHITE_BED, "§b내 거주지", "선점한 부지로 이동"));
        menu.inventory.setItem(15, travelIcon(Material.GRASS_BLOCK, "§2야생", "사냥 · 채집 · 펫 포획"));
        player.openInventory(menu.inventory);
        return true;
    }

    private ItemStack travelIcon(Material material, String title, String description) {
        ItemStack icon = new ItemStack(material);
        var meta = icon.getItemMeta();
        meta.setDisplayName(title);
        meta.setLore(List.of(description, "§e클릭하여 이동"));
        icon.setItemMeta(meta);
        return icon;
    }

    @EventHandler public void travelClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof TravelMenu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !event.isLeftClick() || !canTravel(player)) return;
        int slot = event.getRawSlot();
        if (slot != 11 && slot != 13 && slot != 15) return;
        String name = slot == 11 ? residenceWorldName() : getConfig().getString("wild-world", WILD);
        getServer().getScheduler().runTask(this, () -> {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder() != menu || !canTravel(player)) return;
            if (slot == 13) { player.closeInventory(); player.performCommand("pipilife home"); return; }
            World destination = maps.open(name);
            if (destination == null) { player.sendMessage("이동할 월드를 찾지 못했습니다."); return; }
            player.closeInventory();
            if (player.teleport(destination.getName().equals(Village2.WORLD) ? village2.spawn(destination) : destination.getSpawnLocation())) player.setFallDistance(0);
            else player.sendMessage("이동이 취소되었습니다.");
        });
    }

    @EventHandler public void travelDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof TravelMenu) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void tutorialSpawn(org.spigotmc.event.player.PlayerSpawnLocationEvent event) {
        Player player = event.getPlayer();
        if (!data.getBoolean("maps-ready")) return;
        if (data.getBoolean(tutorialPath(player) + ".done")) {
            // logged out in the retired old village: arrive at the pipi_village2 gateway instead
            if (event.getSpawnLocation().getWorld() != null && isLegacyVillage(event.getSpawnLocation().getWorld().getName())) {
                Location residence = residenceSpawn();
                if (residence != null) event.setSpawnLocation(residence);
            }
            return;
        }
        World world = Bukkit.getWorld(VillageMaps.TUTORIAL);
        if (world != null && (!player.hasPlayedBefore() || !world.equals(event.getSpawnLocation().getWorld()))) {
            event.setSpawnLocation(world.getSpawnLocation());
        }
    }

    private boolean isTravelCompass(ItemStack item) {
        return item != null && item.getType() == Material.COMPASS && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(compassKey, PersistentDataType.BYTE);
    }

    private void giveCompass(Player player) {
        if (!canTravel(player)) {
            player.sendMessage("튜토리얼을 완료하면 이동 나침반을 받을 수 있습니다.");
            return;
        }
        for (ItemStack item : player.getInventory().getContents()) {
            if (isTravelCompass(item)) return;
        }
        int slot = player.getInventory().firstEmpty();
        if (slot < 0) {
            player.sendMessage("빈 칸을 만든 뒤 /pipilife compass로 이동 나침반을 받으세요.");
            return;
        }
        ItemStack compass = travelIcon(Material.COMPASS, "§b이동 나침반", "우클릭하여 지역 이동 메뉴 열기");
        var meta = compass.getItemMeta();
        meta.getPersistentDataContainer().set(compassKey, PersistentDataType.BYTE, (byte) 1);
        compass.setItemMeta(meta);
        player.getInventory().setItem(slot, compass);
        player.sendMessage("이동 나침반을 받았습니다. 손에 들고 우클릭하세요.");
    }

    /** 관리자 지급: /pipilife item deepdarkfinder [player] */
    private boolean itemCommand(Player player, String[] args) {
        if (!player.isOp() && !player.hasPermission("pipilife.admin")) {
            player.sendMessage("§c관리자 전용 명령어입니다.");
            return true;
        }
        if (args.length < 2 || !args[1].equalsIgnoreCase("deepdarkfinder")) {
            player.sendMessage("/pipilife item deepdarkfinder [player]");
            return true;
        }
        if (deepDarkFinder == null) {
            player.sendMessage("심층 나침반 기능을 불러오지 못했습니다.");
            return true;
        }
        Player receiver = player;
        if (args.length >= 3) {
            receiver = Bukkit.getPlayerExact(args[2]);
            if (receiver == null) {
                player.sendMessage("플레이어를 찾을 수 없습니다: " + args[2]);
                return true;
            }
        }
        int slot = receiver.getInventory().firstEmpty();
        if (slot < 0) {
            player.sendMessage("빈 인벤토리 칸이 없습니다.");
            return true;
        }
        receiver.getInventory().setItem(slot, deepDarkFinder.create());
        if (receiver == player) player.sendMessage("§3심층 나침반을 받았습니다.");
        else {
            player.sendMessage("§3심층 나침반을 " + receiver.getDisplayName() + "님에게 지급했습니다.");
            receiver.sendMessage("§3심층 나침반을 받았습니다.");
        }
        return true;
    }

    @EventHandler
    public void useTravelCompass(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !isTravelCompass(event.getItem())
            || event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        event.setCancelled(true);
        openTravel(event.getPlayer());
    }

    private static final class StatusMenu implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    private boolean openStatus(Player player, boolean pets) {
        return combat.open(player);
    }

    ItemStack displayIcon(ItemStack prototype,String label,String... lore) {
        ItemStack icon=prototype.clone();icon.setAmount(1);var meta=icon.getItemMeta();meta.setDisplayName(label);meta.setLore(List.of(lore));icon.setItemMeta(meta);return icon;
    }
    ItemStack statusIcon(Material material, String label, String... lore) {
        ItemStack icon = new ItemStack(material);
        var meta = icon.getItemMeta();
        meta.setDisplayName(label);
        int visual=switch(org.bukkit.ChatColor.stripColor(label)) {case "참새" -> 48200;case "개구리" -> 48201;case "까만 고양이" -> 48202;case "마법사 토끼" -> 48203;case "빨간 후드 여우" -> 48204;case "수줍은 래서판다" -> 48205;case "해적 수달" -> 48206;case "가시 육지거북" -> 48207;case "통통 너구리" -> 48208;case "작은뿔 흰 토끼" -> 48209;case "큰발톱 두더지" -> 48210;case "전기 양" -> 48211;case "아기 반달가슴곰" -> 48212;case "장난꾸러기 페럿" -> 48213;case "천사 돼지" -> 48214;default -> 0;};if(visual>0)meta.setCustomModelData(visual);
        if(label.equals("잠금 해제"))meta.setCustomModelData(48107);
        if(label.equals("옵션 잠금"))meta.setCustomModelData(48106);
        if (material == Material.GOLD_INGOT && (label.contains("골드") || label.matches("[0-9]+"))) meta.setCustomModelData(48104);
        meta.setLore(List.of(lore));
        icon.setItemMeta(meta);
        return icon;
    }

    @EventHandler public void statusClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof StatusMenu) event.setCancelled(true);
    }

    @EventHandler public void statusDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof StatusMenu) event.setCancelled(true);
    }

    /** The player's residence plot centre (or the residence gateway when they own no plot); null when no residence world exists. */
    Location homeFor(Player player) {
        String plot = ownedPlot(player);
        World hw = plot == null ? null : plotWorld(plot);
        if (hw != null) {
            int hx = plotX(plot) + 22, hz = plotZ(plot) + 22;
            return new Location(hw, hx + .5, hw.getHighestBlockYAt(hx, hz) + 1, hz + .5);
        }
        return residenceSpawn();
    }

    /**
     * Every death, in every world, respawns at the residence (plot centre, else the gateway); beds and respawn anchors are ignored.
     * Exceptions: players who have not finished the tutorial keep the vanilla/tutorial respawn, and raid participants return to the raid prep room.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void respawnToResidence(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (sorrow != null && sorrow.respawn(event)) return;
        if (ahamkaraEntry != null && ahamkaraEntry.respawn(event)) return;
        if (raid != null && raid.respawn(event)) return;
        if (!canTravel(player)) return;
        Location home = homeFor(player);
        if (home != null) event.setRespawnLocation(home);
    }

    // ---- one-time retirement of the old village residence (pipi_village2 replaces it) ----

    /** Copies a data file to "<name>.bak-<yyyyMMdd-HHmmss>-<tag>" next to it. Returns the copy or null. */
    File backupData(String name, String tag) {
        File src = new File(getDataFolder(), name);
        if (!src.isFile()) return null;
        File dst = new File(getDataFolder(), name + ".bak-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()) + "-" + tag);
        try {
            Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
            getLogger().info("데이터 백업: " + dst.getName());
            return dst;
        } catch (IOException ex) {
            getLogger().warning("데이터 백업 실패 (" + name + "): " + ex);
            return null;
        }
    }

    /**
     * Runs once, when pipi_village2 is built (maps-v2-ready): backs up workshops.yml, releases every old-village plot owner
     * (the plots section itself, with its facilities/production data, is kept untouched and only logged as orphaned) and marks
     * the old village retired. Former owners get a fresh 땅문서 (deed) on their next join and a new warp blueprint once they own a v2 plot.
     */
    private void retireOldVillage() {
        if (data.getBoolean("village-retired") || !data.getBoolean("maps-v2-ready")) return;
        var plots = data.getConfigurationSection("plots");
        if (plots == null) return;
        if (backupData("workshops.yml", "village-retire") == null) {
            getLogger().warning("옛 마을 폐쇄 마이그레이션을 건너뜁니다 (workshops.yml 백업 실패). 다음 시작 때 다시 시도합니다.");
            return;
        }
        Map<String, String> released = new LinkedHashMap<>();
        Map<String, Object> keptBlueprint = new LinkedHashMap<>();
        for (String name : plots.getKeys(false)) {
            String owner = plots.getString(name + ".owner");
            if (owner == null || owner.isEmpty()) continue;
            released.put(name, owner);
            keptBlueprint.put(owner, data.get("tutorial." + owner + ".warp-blueprint"));
            var section = plots.getConfigurationSection(name);
            List<String> orphaned = new ArrayList<>();
            if (section != null) for (String key : section.getKeys(false)) if (!Set.of("x", "z", "owner").contains(key)) orphaned.add(key);
            getLogger().warning("[옛 마을 폐쇄] " + name + " 소유자 " + owner + " 해제. 보존된 고아 데이터: plots." + name + "." + orphaned
                + " (삭제하지 않았습니다. 월드 폴더 '" + maps.village() + "'도 그대로입니다)");
        }
        for (var entry : released.entrySet()) {
            data.set("retired-village.owners." + entry.getKey(), entry.getValue());
            data.set("plots." + entry.getKey() + ".owner", null);
            data.set("tutorial." + entry.getValue() + ".warp-blueprint", null);
        }
        data.set("village-retired", true);
        data.set("village-retired-at", System.currentTimeMillis());
        if (!persist()) {
            for (var entry : released.entrySet()) {
                data.set("plots." + entry.getKey() + ".owner", entry.getValue());
                data.set("retired-village.owners." + entry.getKey(), null);
                data.set("tutorial." + entry.getValue() + ".warp-blueprint", keptBlueprint.get(entry.getValue()));
            }
            data.set("village-retired", null);
            data.set("village-retired-at", null);
            getLogger().severe("옛 마을 폐쇄 상태를 저장하지 못해 되돌렸습니다.");
            return;
        }
        getLogger().warning("[옛 마을 폐쇄] 완료: 소유자 " + released.size() + "명 해제 (백업: workshops.yml.bak-*-village-retire). "
            + "해당 플레이어는 다음 접속 시 새 땅문서를 받습니다.");
    }

    /** After regions/warps exist: drop the retired village's plot regions and home waypoints (their files are backed up first). */
    private void retireVillageAux() {
        if (!retiredVillage()) return;
        try {
            if (regions != null) {
                int removed = regions.removeWorldPlotRegions(maps.village());
                if (removed > 0) getLogger().warning("[옛 마을 폐쇄] 부지 보호 구역 " + removed + "개 제거 (regions.yml 백업됨).");
            }
            if (warps != null) {
                List<String> gone = warps.retireWorld(maps.village());
                if (!gone.isEmpty()) getLogger().warning("[옛 마을 폐쇄] 옛 마을 웨이포인트 제거: " + gone + " (warps.yml 백업됨, 월드의 블록은 그대로).");
            }
        } catch (RuntimeException ex) {
            getLogger().warning("옛 마을 정리 중 오류: " + ex);
        }
    }

    /** Places the public "마을 입구" warp stone at the pipi_village2 plaza; retries while the mod's stone block is not registered yet. */
    private void scheduleGateway(int attempt) {
        getServer().getScheduler().runTaskLater(this, () -> {
            if (warps == null) return;
            World world = village2.open();
            if (world == null) return;
            String result;
            try { result = warps.ensureGateway(world, false); }
            catch (RuntimeException ex) { getLogger().warning("마을 입구 워프석 설치 실패: " + ex); return; }
            if (result == null) {
                if (attempt < 12) scheduleGateway(attempt + 1);
                else getLogger().warning("마을 입구 워프석: 워프석 블록(모드 pipifacilities)을 찾지 못했습니다. /pipilife maps warpv2 로 다시 시도하세요.");
            } else getLogger().info(result);
        }, attempt == 0 ? 60L : 100L);
    }

    ReturnStone returnStone;
    EmergencyEscape escape;
    /** Boss clear record (TownSystems), e.g. for boss skills unlocked by the first warden clear. */
    RaidDeepDark deepDarkRaid() { return raid; }

    /**
     * 관리자 테스트: 보스 클리어 보상을 바로 지급. 클리어 기록·하루 1회 기록은 남기지 않음.
     * /pipilife bossreward deepdark [loot] [플레이어]  ·  /pipilife bossreward sorrow <1|2|3> [loot] [플레이어]
     * loot = 경매품(영혼석·스킬북)도 같이, 플레이어 생략 = 나.
     */
    private boolean bossRewardCommand(Player player, String[] args) {
        if (!player.isOp()) { player.sendMessage("§c관리자 전용 명령어입니다."); return true; }
        String boss = args.length > 1 ? args[1].toLowerCase(java.util.Locale.ROOT) : "";
        int gate = 0, i = 2;
        if (boss.equals("sorrow")) {
            try { gate = Integer.parseInt(args.length > 2 ? args[2] : ""); } catch (NumberFormatException ex) { gate = 0; }
            if (gate < 1 || gate > 3) { player.sendMessage("§c/pipilife bossreward sorrow <1|2|3> [loot] [플레이어]"); return true; }
            i = 3;
        } else if (!boss.equals("deepdark")) {
            player.sendMessage("§e/pipilife bossreward deepdark [loot] [플레이어] §7- 깊은 어둠(워든) 클리어 보상");
            player.sendMessage("§e/pipilife bossreward sorrow <1|2|3> [loot] [플레이어] §7- 통곡의 왕좌 관문 보상");
            player.sendMessage("§8loot = 경매품(영혼석·스킬북)도 같이 지급 · 클리어 기록은 남지 않습니다.");
            return true;
        }
        boolean loot = false;
        Player target = player;
        for (; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("loot")) { loot = true; continue; }
            target = Bukkit.getPlayerExact(args[i]);
            if (target == null) { player.sendMessage("§c접속 중인 플레이어가 아닙니다: " + args[i]); return true; }
        }
        if (boss.equals("deepdark")) {
            if (raid == null) { player.sendMessage("§c레이드(깊은 어둠) 기능을 불러오지 못했습니다."); return true; }
            raid.adminReward(target, loot);
        } else {
            if (sorrow == null) { player.sendMessage("§c레이드(통곡의 왕좌) 기능을 불러오지 못했습니다."); return true; }
            sorrow.adminReward(target, gate, loot);
        }
        if (target != player) player.sendMessage("§a" + target.getName() + "에게 " + (gate > 0 ? "통곡의 왕좌 " + gate + "관문" : "깊은 어둠") + " 보상을 지급했습니다.");
        return true;
    }
    boolean bossCleared(UUID id, String boss) { return town != null && town.bossCleared(id, boss); }
    /** Extra 탑승 적성 beyond Pet.rideLevel: pets listed in config mounts.allowed (empty list = none). */
    boolean rideable(Pet pet) {
        List<String> list = getConfig().getStringList("mounts.allowed");
        return list.contains(pet.name().toLowerCase(Locale.ROOT));
    }

    /** Wild only: the residence is reachable just through a 귀환석 (starts its channel). False when not started. */
    boolean returnHomeWithStone(Player player) { return returnStone != null && returnStone.start(player); }

    boolean townHome(Player player) { return town.command(player, new String[]{"home"}); }

    boolean townHomeFromStone(Player player) { return town.homeFromStone(player); }
    YamlConfiguration data() { return data; }
    Accessories accessories() { return accessories; }
    String villageName() { return maps.village(); }
    World openWorld(String name) { return maps.open(name); }

    // ---- residence worlds: the old village ("plots.<name>") and pipi_village2 ("plots-v2.<name>", plot id "v2_<name>") ----
    static final String V2_PREFIX = "v2_";

    /** True for both residence worlds (old village world and pipi_village2). */
    boolean isResidenceWorld(String name) {
        return name != null && (name.equals(Village2.WORLD) || name.equals(TownMap.WORLD) || !retiredVillage() && name.equals(maps.village()));
    }

    /** The old village world after the one-time retirement (see retireOldVillage). */
    boolean retiredVillage() { return data != null && data.getBoolean("village-retired"); }

    boolean isLegacyVillage(String name) { return name != null && retiredVillage() && name.equals(maps.village()) && !name.equals(Village2.WORLD); }

    /** Worlds whose terrain is protected for everyone but their plot owners: pipi_village2 plus the (retired) old village. */
    boolean isTownWorld(String name) {
        return name != null && (name.equals(Village2.WORLD) || name.equals(TownMap.WORLD) || name.equals(maps.village()));
    }

    String plotPath(String plot) {
        return plot != null && plot.startsWith(V2_PREFIX) ? "plots-v2." + plot.substring(V2_PREFIX.length()) : "plots." + plot;
    }

    String plotWorldName(String plot) { return plot != null && plot.startsWith(V2_PREFIX) ? Village2.WORLD : maps.village(); }
    World plotWorld(String plot) { return maps.open(plotWorldName(plot)); }
    int plotX(String plot) { return data.getInt(plotPath(plot) + ".x"); }
    int plotZ(String plot) { return data.getInt(plotPath(plot) + ".z"); }
    String plotLabel(String plot) { return plot != null && plot.startsWith(V2_PREFIX) ? plot.substring(V2_PREFIX.length()) + "(새 거주지)" : plot; }

    List<String> allPlotIds() {
        List<String> ids = new ArrayList<>();
        var old = retiredVillage() ? null : data.getConfigurationSection("plots");
        if (old != null) ids.addAll(old.getKeys(false));
        var v2 = data.getConfigurationSection("plots-v2");
        if (v2 != null) for (String name : v2.getKeys(false)) ids.add(V2_PREFIX + name);
        return ids;
    }

    /** Config residence-default-world: "village" (default, the old village-world) or "pipi_village2". */
    String residenceWorldName() {
        String configured = getConfig().getString("residence-default-world", Village2.WORLD);
        boolean v2Exists = Bukkit.getWorld(Village2.WORLD) != null || new File(Bukkit.getWorldContainer(), Village2.WORLD + "/level.dat").isFile();
        boolean wantsV2 = configured != null && (configured.equalsIgnoreCase(Village2.WORLD) || configured.equalsIgnoreCase("village2"));
        if (v2Exists && (wantsV2 || retiredVillage())) return Village2.WORLD;
        return Village2.WORLD; // the old village world is retired: pipi_village2 is the only residence
    }

    /** Where new players arrive after the tutorial / from the travel menu (null when that world is missing). */
    Location residenceSpawn() {
        World world = maps.open(residenceWorldName());
        if (world == null) return null;
        return world.getName().equals(Village2.WORLD) ? village2.spawn(world) : world.getSpawnLocation();
    }

    boolean townReady() { return data != null && data.getBoolean("maps-town-ready"); }
    private VillageChief chief;
    private ChiefHouse chiefHouse;
    boolean saveData() { return persist(); }
    private TownNpcModels npcModels;
    private QuestSystem quests;
    QuestSystem quests() { return quests; }
    void questCount(Player player, String type) { if (quests != null) quests.count(player, type, 1); }
    /** Upgrade level of a producer facility (or the pet storage) of the player, 1 = not upgraded. */
    int facilityLevelOf(Player player, Facility facility) {
        return facility == Facility.PET_STORAGE ? Math.clamp(data.getInt("pet-storage." + player.getUniqueId() + ".level", 1), 1, 99) : lumberLevel(player, facility);
    }
    /** Objective panel lines (title first) of the tracked quest, or null. */
    List<String> questHud(Player player) { return quests == null ? null : quests.hud(player); }

    /** Town NPCs (market, smith, alchemist, armory) live in pipi_town once it is built; the temporary village2 plaza NPCs are removed then. */
    String setupTown(World world) {
        if (world == null) return "마을 월드를 찾지 못했습니다.";
        int added = 0;
        for (TownMap.Npc n : townMap.npcSpots()) if (town.spawnTownNpc(world, n.role(), n.x(), n.y(), n.z(), n.yaw())) added++;
        if (chiefHouse != null) { String built = chiefHouse.build(world, false); if (built != null) getLogger().info(built); }   // 촌장의 집 (once)
        String hall = CasinoHall.build(this, world, false); if (hall != null) getLogger().info(hall);   // 지하 도박장 (once)
        if (chief != null) chief.schedule(world, 0);   // 촌장 (in the house, a few seconds later)
        if (npcModels != null) npcModels.schedule(world, 0);   // 3D looks for the town NPCs
        World v2 = Bukkit.getWorld(Village2.WORLD);
        String removed = v2 != null ? " / " + removeV2Npcs(v2) : "";
        scheduleTownStones(0);
        return "마을 NPC 새로 설치 " + added + "명 (이미 있는 NPC는 그대로 둡니다)" + removed;
    }

    /** Removes the temporary NPCs (and the brewing stand) from the pipi_village2 gateway plaza. */
    String removeV2Npcs(World world) {
        for (int cx = -2; cx <= 1; cx++) for (int cz = -2; cz <= 1; cz++) world.getChunkAt(cx, cz).load();
        Location plaza = new Location(world, 0.5, 64, 4.5);
        int n = 0;
        for (String role : List.of("merchant", "npc", "alchemist", "armory")) n += town.npcs().remove(world, role, plaza, 14);
        org.bukkit.block.Block stand = world.getBlockAt(3, 64, 5);
        if (stand.getType() == Material.BREWING_STAND) stand.setType(Material.AIR, false);
        return "거주지 광장의 임시 NPC " + n + "명 제거.";
    }

    /** The warp-stone system (null when it failed to start). */
    Warps warpSystem() { return warps; }

    private void scheduleTownStones(int attempt) {
        getServer().getScheduler().runTaskLater(this, () -> {
            if (warps == null) return;
            World world = townMap.open();
            if (world == null) return;
            String result;
            try { result = warps.ensureTownStones(world, townMap.stones()); }
            catch (RuntimeException ex) { getLogger().warning("마을 워프석 설치 실패: " + ex); return; }
            if (result == null) {
                if (attempt < 12) scheduleTownStones(attempt + 1);
                else getLogger().warning("마을 워프석: 워프석 블록(모드 pipifacilities)을 찾지 못했습니다. /pipilife maps warptown 으로 다시 시도하세요.");
            } else getLogger().info(result);
        }, attempt == 0 ? 80L : 100L);
    }

    /** Town NPCs (market, smith, alchemist, armory) around the pipi_village2 gateway plaza until pipi_town is built. Safe to run repeatedly. */
    String installV2Npcs(World world) {
        if (world == null) return "거주지(v2) 월드를 찾지 못했습니다.";
        if (townReady()) return removeV2Npcs(world);
        int count = town.installResidenceNpcs(world) + (armory.installNpcAt(world, -2, 5) ? 1 : 0);
        return "거주지(v2) 광장 NPC 새로 설치 " + count + "명 (이미 있는 NPC는 그대로 둡니다).";
    }

    String ownedPlot(OfflinePlayer player) {
        var plots = retiredVillage() ? null : data.getConfigurationSection("plots");
        if (plots != null) for (String plot : plots.getKeys(false)) if (owns(player, plot)) return plot;
        var v2 = data.getConfigurationSection("plots-v2");
        if (v2 != null) for (String plot : v2.getKeys(false)) if (owns(player, V2_PREFIX + plot)) return V2_PREFIX + plot;
        return null;
    }

    // ------------------------------------------------------------------ 튜토리얼 지원

    /**
     * 새 서버 자동 설정: workshops.yml(서버별 데이터, Git 제외)이 비어 있어도 village·pipi_tutorial 맵이 있으면
     * 맵 준비 완료와 기본 부지 10개를 채워 바로 튜토리얼·부지 선점이 동작하게 한다. 이미 설정된 서버는 건드리지 않는다.
     */
    /**
     * pipi_village2 can arrive without its plot data (the world folder is shared through git, workshops.yml is not).
     * When the world exists but plots-v2 is missing, register the plots from the bundled layout instead of rebuilding.
     */
    private void adoptVillage2() {
        if (data.isConfigurationSection("plots-v2")) return;
        if (!new File(Bukkit.getWorldContainer(), Village2.WORLD + "/level.dat").isFile()) return;
        List<Village2.Plot> list = village2.layoutPlots();
        if (list == null || list.isEmpty()) return;
        for (Village2.Plot plot : list)
            data.createSection("plots-v2." + plot.name(), Map.of("x", plot.x(), "z", plot.z(), "y", plot.y(), "raised", plot.raised()));
        data.set("maps-v2-ready", true);
        if (persist()) {
            getLogger().info("기존 " + Village2.WORLD + " 월드를 찾아 부지 " + list.size() + "개를 등록했습니다.");
            return;
        }
        data.set("plots-v2", null);
        data.set("maps-v2-ready", null);
        getLogger().warning(Village2.WORLD + " 부지 등록을 저장하지 못했습니다.");
    }

    private void autoSetupMaps() {
        if (data.getBoolean("maps-ready")) return;
        File container = Bukkit.getWorldContainer();
        if (!new File(container, VillageMaps.TUTORIAL + "/level.dat").isFile()) return; // the old village world is retired: tutorial only
        data.set("maps-ready", true);
        if (persist()) {
            getLogger().info("맵을 찾아 튜토리얼을 자동으로 켰습니다.");
            return;
        }
        data.set("maps-ready", null);
        getLogger().warning("맵 자동 설정을 저장하지 못했습니다.");
    }

    /** 튜토리얼 기본 펫 지급. 처음 얻는 종이면 포만감을 채워 등록하고, 이미 있으면 그대로 둔다. */
    boolean grantStarterPet(Player player, Pet pet, int food) {
        String key = path(player, pet);
        if (data.isConfigurationSection(key)) return true;
        if (save(key, new Workshop(Math.clamp(food, 0, MAX_FOOD), 0, System.currentTimeMillis(), false))) return true;
        data.set(key, null);
        return false;
    }

    boolean hasFacilityIn(String plot, Facility facility) { return plot != null && hasFacility(plot, facility); }
    boolean hasCraftWorker(Player player) { return ownedPlot(player) != null && !craftWorkers(player).isEmpty(); }
    LivingEntity spawnDisplayPet(Location at, String skin) { return customPets == null ? null : customPets.spawnDisplay(at, skin); }
    /** A capturable wild pet (별빛 섬 바라 들판). */
    LivingEntity spawnWildPet(Location at, String skin) { return customPets == null ? null : customPets.spawnWild(at, skin); }
    TutorialIsle isle() { return isle; }
    void tutorialCrafted(Player player, String recipe) { if (tutorial != null) tutorial.crafted(player, recipe); }
    /** 퀘스트 패널용 튜토리얼 목록 (첫 줄은 제목). 튜토리얼 중이 아니면 null. */
    List<String> tutorialQuest(Player player) { return tutorial == null ? null : tutorial.questLines(player); }

    Cosmetics cosmetics() { return cosmetics; }
    void refreshMountLook(Player player) { if (mounts != null) mounts.relook(player); }

    boolean store(String path, Object value) {
        Object previous = data.get(path);
        data.set(path, value);
        if (persist()) return true;
        data.set(path, previous);
        return false;
    }

    private int hourlySaleLimit() { return Math.max(1, getConfig().getInt("hourly-sale-limit-per-pet", 16)); }

    private String saleKey(Player player, String goods) {
        return "sales." + player.getUniqueId() + "." + goods;
    }

    boolean reserveSale(Player player, String goods, int amount) {
        long now = System.currentTimeMillis();
        String key = saleKey(player, goods);
        int sold = soldThisHour(key, now);
        return amount > 0 && amount <= hourlySaleLimit() - sold
            && store(key, List.of(now / 3_600_000L, sold + amount));
    }
}






