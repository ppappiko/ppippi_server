package dev.pipi.facilities;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 탑승 효과음: while someone rides a pet, sounds land on the beats of its ride / ride_idle animation (same clock as PetRenderers:
 * loop time = tickCount / 20 % length). Every pet has its own set from vanilla sounds that fit its concept.
 * Cue: at = fraction of the loop, every = only on every Nth loop (ambient calls).
 */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class RideSounds {
    private record Cue(float at, Supplier<SoundEvent> sound, float volume, float pitch, int every) {
        Cue(float at, Supplier<SoundEvent> sound, float volume, float pitch) { this(at, sound, volume, pitch, 1); }
    }
    private record Set(float rideLen, List<Cue> ride, float idleLen, List<Cue> idle) {}

    private static final Map<String, Set> SETS = Map.ofEntries(
        // 바라: 뒷발 차기 깡충 + 앞발 폭신 착지, 멈추면 가끔 작게 낑
        Map.entry("redpanda", new Set(1.1f, List.of(
            new Cue(.04f, () -> SoundEvents.RABBIT_JUMP, .45f, 1.15f),
            new Cue(.56f, () -> SoundEvents.MOSS_STEP, .55f, 1.1f),
            new Cue(.78f, () -> SoundEvents.MOSS_STEP, .35f, 1.3f)),
            3f, List.of(new Cue(.45f, () -> SoundEvents.PANDA_AMBIENT, .25f, 1.7f, 2)))),
        // 썬더쉽: 양털 공이 데굴데굴 + 서커스 종소리 도-미-솔, 가끔 파직
        Map.entry("thundersheep", new Set(.6f, List.of(
            new Cue(.02f, () -> SoundEvents.WOOL_STEP, .5f, .75f),
            new Cue(.52f, () -> SoundEvents.WOOL_STEP, .45f, .8f),
            new Cue(.0f, () -> SoundEvents.NOTE_BLOCK_BELL.value(), .22f, 1f, 4),
            new Cue(.25f, () -> SoundEvents.NOTE_BLOCK_BELL.value(), .22f, 1.26f, 4),
            new Cue(.5f, () -> SoundEvents.NOTE_BLOCK_BELL.value(), .22f, 1.5f, 4),
            new Cue(.3f, () -> SoundEvents.COPPER_BULB_TURN_ON, .2f, 1.8f, 3)),
            2f, List.of(new Cue(.25f, () -> SoundEvents.WOOL_STEP, .25f, 1f), new Cue(.6f, () -> SoundEvents.NOTE_BLOCK_CHIME.value(), .2f, 1.5f, 3), new Cue(.8f, () -> SoundEvents.SHEEP_AMBIENT, .25f, 1.2f, 4)))),
        // 깃털이: 다다다다 빠른 발 + 가끔 꽥
        Map.entry("ostrich", new Set(.42f, List.of(
            new Cue(.05f, () -> SoundEvents.GRASS_STEP, .45f, 1.35f),
            new Cue(.55f, () -> SoundEvents.GRASS_STEP, .45f, 1.45f),
            new Cue(.3f, () -> SoundEvents.CHICKEN_AMBIENT, .3f, .6f, 7)),
            2.4f, List.of(new Cue(.44f, () -> SoundEvents.GRASS_STEP, .3f, 1.4f), new Cue(.54f, () -> SoundEvents.GRASS_STEP, .3f, 1.5f), new Cue(.2f, () -> SoundEvents.CHICKEN_AMBIENT, .3f, .55f, 2)))),
        // 뿔소: 쿵 · 쿵 무거운 발 + 거친 콧김
        Map.entry("rhino", new Set(.9f, List.of(
            new Cue(.02f, () -> SoundEvents.RAVAGER_STEP, .6f, .7f),
            new Cue(.52f, () -> SoundEvents.RAVAGER_STEP, .6f, .72f),
            new Cue(.3f, () -> SoundEvents.HOGLIN_AMBIENT, .3f, .75f, 4)),
            3f, List.of(new Cue(.36f, () -> SoundEvents.HORSE_BREATHE, .5f, .6f), new Cue(.5f, () -> SoundEvents.HORSE_BREATHE, .5f, .55f), new Cue(.74f, () -> SoundEvents.GRAVEL_STEP, .45f, .7f)))),
        // 펭이: 배로 미끄러지는 쉬익 쉬익 + 가끔 삑
        Map.entry("penguin", new Set(.8f, List.of(
            new Cue(.0f, () -> SoundEvents.POWDER_SNOW_STEP, .4f, 1.3f),
            new Cue(.25f, () -> SoundEvents.POWDER_SNOW_STEP, .3f, 1.5f),
            new Cue(.5f, () -> SoundEvents.POWDER_SNOW_STEP, .4f, 1.35f),
            new Cue(.75f, () -> SoundEvents.POWDER_SNOW_STEP, .3f, 1.55f),
            new Cue(.4f, () -> SoundEvents.CHICKEN_AMBIENT, .25f, 1.9f, 6)),
            2.4f, List.of(new Cue(.65f, () -> SoundEvents.SNOW_STEP, .3f, 1.3f), new Cue(.3f, () -> SoundEvents.CHICKEN_AMBIENT, .2f, 1.9f, 2)))),
        // 포포: 파닥파닥 빠른 날갯짓 + 낑낑 + 반짝
        Map.entry("fairy", new Set(.5f, List.of(
            new Cue(.0f, () -> SoundEvents.ENDER_DRAGON_FLAP, .15f, 2f),
            new Cue(.5f, () -> SoundEvents.ENDER_DRAGON_FLAP, .15f, 2f),
            new Cue(.25f, () -> SoundEvents.ALLAY_HURT, .25f, 1.5f, 4),
            new Cue(.7f, () -> SoundEvents.AMETHYST_BLOCK_CHIME, .25f, 1.6f, 3)),
            1f, List.of(new Cue(.0f, () -> SoundEvents.ENDER_DRAGON_FLAP, .12f, 2f), new Cue(.33f, () -> SoundEvents.ENDER_DRAGON_FLAP, .12f, 2f), new Cue(.66f, () -> SoundEvents.ENDER_DRAGON_FLAP, .12f, 2f), new Cue(.5f, () -> SoundEvents.ALLAY_HURT, .22f, 1.6f, 3)))),
        // 딱지 (아기 바위 용): 돌 날개 펄럭 + 가끔 바위 갈리는 소리
        Map.entry("tortoise", new Set(.8f, List.of(
            new Cue(.02f, () -> SoundEvents.ENDER_DRAGON_FLAP, .3f, 1.5f),
            new Cue(.52f, () -> SoundEvents.ENDER_DRAGON_FLAP, .3f, 1.55f),
            new Cue(.3f, () -> SoundEvents.STONE_STEP, .35f, .6f, 4)),
            1.6f, List.of(new Cue(.02f, () -> SoundEvents.ENDER_DRAGON_FLAP, .2f, 1.7f), new Cue(.52f, () -> SoundEvents.ENDER_DRAGON_FLAP, .2f, 1.7f), new Cue(.8f, () -> SoundEvents.STONE_STEP, .25f, .7f, 3)))),
        // 하얀뿔: 힘찬 도약 + 앞발 · 뒷발 착지
        Map.entry("deer", new Set(1.3f, List.of(
            new Cue(.03f, () -> SoundEvents.GOAT_LONG_JUMP, .4f, 1.25f),
            new Cue(.72f, () -> SoundEvents.GRASS_STEP, .6f, 1f),
            new Cue(.8f, () -> SoundEvents.GRASS_STEP, .45f, 1.1f)),
            3f, List.of(new Cue(.3f, () -> SoundEvents.FOX_SNIFF, .3f, 1.2f), new Cue(.35f, () -> SoundEvents.GRASS_STEP, .2f, 1.4f, 2))))
    );


    /** pet id -> last loop time (seconds into the current animation's clock) and which animation it was. */
    private static final Map<Integer, float[]> LAST = new HashMap<>();

    private RideSounds() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) { LAST.clear(); return; }
        Map<Integer, float[]> seen = new HashMap<>();
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof PipiPets.Pet pet) || !pet.isVehicle() || pet.isInvisible() || pet.distanceToSqr(mc.player) > 24 * 24) continue;
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(pet.getType()).getPath();
            Set set = SETS.get(id.startsWith("pet_") ? id.substring(4) : id);
            if (set == null) continue;
            boolean moving = pet.action() == 1 || pet.walkAnimation.speed() > .015f;
            float len = moving ? set.rideLen() : set.idleLen();
            List<Cue> cues = moving ? set.ride() : set.idle();
            float t = pet.tickCount / 20f;
            float loop = (float) Math.floor(t / len), phase = (t % len) / len;
            float[] prev = LAST.get(pet.getId());
            seen.put(pet.getId(), new float[]{phase, loop, moving ? 1 : 0});
            if (prev == null || prev[2] != (moving ? 1 : 0)) continue;   // just started / switched: wait one tick
            for (Cue c : cues) {
                boolean crossed = prev[1] == loop ? prev[0] < c.at() && phase >= c.at() : (prev[0] < c.at() || phase >= c.at());
                if (!crossed || ((int) loop) % c.every() != 0) continue;
                float jitter = 1 + (mc.level.random.nextFloat() - .5f) * .08f;
                mc.level.playLocalSound(pet.getX(), pet.getY(), pet.getZ(), c.sound().get(), SoundSource.NEUTRAL, c.volume(), c.pitch() * jitter, false);
            }
        }
        LAST.clear();
        LAST.putAll(seen);
    }
}
