package dev.pipi.facilities;

import net.minecraft.world.entity.monster.Shulker;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * 레이드 타격 판정용 셜커 숨기기: the raid plugin puts invisible, AI-less shulkers behind crystals, the lord's body / hands, orbs and
 * vessels so every weapon and skill can hit them. They must never show (not even as a see-through shell or a glowing outline):
 * any shulker that is invisible or has no AI is not drawn. Wild shulkers (End cities) have AI and stay visible.
 */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class HideHitboxes {
    private HideHitboxes() {}

    @SubscribeEvent
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof Shulker s && (s.isInvisible() || s.isNoAi())) event.setCanceled(true);
    }
}
