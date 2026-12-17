package dev.pipi.facilities;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Client: tells the server plugin's chest menus (plain text title) from real chests (translated title). */
public final class PluginMenus {
    private PluginMenus() {}

    public static boolean isMenu(Object screen) {
        return screen instanceof ContainerScreen s && !(((Screen) s).getTitle().getContents() instanceof TranslatableContents);
    }
}
