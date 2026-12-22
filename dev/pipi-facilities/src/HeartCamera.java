package dev.pipi.facilities;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** 심장런: 심장을 든 동안 (왕관 이펙트가 내 머리에 얹힌 동안) 3인칭으로 보여 주고, 내려놓으면 원래 시점으로 돌린다. 그 사이 F5 는 그대로 쓸 수 있다. */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class HeartCamera {
    private static CameraType before;

    private HeartCamera() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        boolean carrying = false;
        if (mc.player != null) for (Entity q : mc.player.getPassengers())
            if (q instanceof Display.ItemDisplay d && BuiltInRegistries.ITEM.getKey(d.getSlot(0).get().getItem()).getPath().equals("fx_w_hrun_crown")) carrying = true;
        if (carrying == (before != null)) return;
        if (carrying) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else {
            mc.options.setCameraType(before);
            before = null;
        }
    }
}
