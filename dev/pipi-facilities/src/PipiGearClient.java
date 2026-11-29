package dev.pipi.facilities;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Client only: bow pull and fishing-rod cast model predicates for the PipiGear items (same functions as vanilla). */
@EventBusSubscriber(modid = "pipifacilities", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class PipiGearClient {
    private PipiGearClient() {}

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ResourceLocation pull = ResourceLocation.withDefaultNamespace("pull"), pulling = ResourceLocation.withDefaultNamespace("pulling");
            for (var bow : PipiGear.BOWS) {
                ItemProperties.register(bow.get(), pull, (stack, level, entity, seed) -> entity == null || entity.getUseItem() != stack ? 0f
                    : (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()) / 20f);
                ItemProperties.register(bow.get(), pulling, (stack, level, entity, seed) ->
                    entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1f : 0f);
            }
            ResourceLocation cast = ResourceLocation.withDefaultNamespace("cast");
            for (var rod : PipiGear.RODS)
                ItemProperties.register(rod.get(), cast, (stack, level, entity, seed) -> {
                    if (entity == null) return 0f;
                    boolean main = entity.getMainHandItem() == stack;
                    boolean off = entity.getOffhandItem() == stack;
                    if (entity.getMainHandItem().getItem() instanceof FishingRodItem) off = false;
                    return (main || off) && entity instanceof Player p && p.fishing != null ? 1f : 0f;
                });
        });
    }
}
