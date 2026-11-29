package dev.pipi.facilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 레이드 배경음악: while a raid fight runs the server sends "PIPI_BGM:<n>" every 5 s (통곡의 왕좌 1~3관문 = bgm_gate1..3, sounds.json).
 * The track loops (music volume slider), vanilla background music is held off meanwhile, and it stops 8 s after the last message
 * (raid over, left the raid, disconnected) or on "PIPI_BGM:0".
 */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class RaidMusic {
    private static SoundInstance playing;
    private static int track;
    private static long last;
    private static int age;

    private RaidMusic() {}

    @SubscribeEvent
    public static void chat(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        if (!text.startsWith("PIPI_BGM:")) return;
        event.setCanceled(true);
        int n;
        try { n = Integer.parseInt(text.substring(9).trim()); } catch (NumberFormatException e) { return; }
        last = System.currentTimeMillis();
        if (n != track) { stop(); track = n; }
    }

    private static void stop() {
        if (playing != null) Minecraft.getInstance().getSoundManager().stop(playing);
        playing = null;
        track = 0;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (track <= 0) return;
        if (mc.level == null || System.currentTimeMillis() - last > 8000) { stop(); return; }
        mc.getMusicManager().stopPlaying();   // no vanilla music on top of the raid track
        age++;
        if (playing == null || (age > 60 && !mc.getSoundManager().isActive(playing))) {   // (streams take a moment to start)
            age = 0;
            if (playing != null) mc.getSoundManager().stop(playing);
            playing = new SimpleSoundInstance(ResourceLocation.fromNamespaceAndPath("pipifacilities", "bgm_gate" + track), SoundSource.MUSIC,
                1f, 1f, RandomSource.create(), true, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
            mc.getSoundManager().play(playing);
        }
    }
}
