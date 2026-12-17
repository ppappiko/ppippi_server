package dev.pipi.facilities;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Inventory Sorter sorts by clicking slots one after another: in a plugin menu that would press its buttons, so the sort key is ignored there. */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class SortGuard {
    private SortGuard() {}

    private static KeyMapping sortKey() {
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) if (k.getName().equals("key.inventorysorter.sort")) return k;
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouse(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!PluginMenus.isMenu(event.getScreen())) return;
        KeyMapping key = sortKey();
        if (key != null && key.matchesMouse(event.getButton())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        if (!PluginMenus.isMenu(event.getScreen())) return;
        KeyMapping key = sortKey();
        if (key != null && key.matches(event.getKeyCode(), event.getScanCode())) event.setCanceled(true);
    }
}
