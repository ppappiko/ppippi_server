package dev.pipi.travel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.lwjgl.glfw.GLFW;

/**
 * 아함카라 1관문 소원의 정수: 정수는 무기라서, 드는 동안 아래 칸(아이템 · 스킬)이 정수 전용 칸으로 바뀐다. HudBar draws it in place of
 * the ten slots. Server PipiLife (AhamkaraGate.essenceHud) sends PIPI_ESSENCE:&lt;seconds&gt;|&lt;all seconds&gt;|&lt;1 = a symbol is within reach&gt;
 * and PIPI_ESSENCE:off. Gone after 2.5 s without an update. Icons: dev/art/make-essence-icons.mjs.
 */
final class EssenceHud {
    private static final String PREFIX = "PIPI_ESSENCE:";
    private static int secs, all = 1;
    private static boolean near;
    private static long seenAt;
    private static Object owner;

    private EssenceHud() {}

    static void receive(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        if (!text.startsWith(PREFIX)) return;
        event.setCanceled(true);
        String[] p = text.substring(PREFIX.length()).split("\\|");
        if (p.length != 3) { seenAt = 0; return; }
        try {
            secs = Integer.parseInt(p[0]);
            all = Math.max(1, Integer.parseInt(p[1]));
            near = p[2].equals("1");
            seenAt = System.currentTimeMillis();
            owner = Minecraft.getInstance().player;
        } catch (NumberFormatException ignored) { }
    }

    static boolean on() { return System.currentTimeMillis() - seenAt < 2500 && owner == Minecraft.getInstance().player; }

    /** The item name of the essence would lie over the bar. */
    static void layerPre(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.SELECTED_ITEM_NAME) && on()) event.setCanceled(true);
    }

    private static void icon(GuiGraphics g, String id, int x, int y, int size) {
        g.blit(ResourceLocation.fromNamespaceAndPath("pipitravel", "textures/gui/skills/" + id + ".png"), x, y, size, size, 0, 0, 32, 32, 32, 32);
    }
    private static void small(GuiGraphics g, String text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(.75f, .75f, 1);
        g.drawString(Minecraft.getInstance().font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    /** left, right = the two halves of the bar (each w wide), top = upper edge of the slots, tab = height of the key labels over them. */
    static void draw(GuiGraphics g, int left, int right, int w, int top, int slot, int tab) {
        var mc = Minecraft.getInstance();
        var font = mc.font;
        long now = System.currentTimeMillis();
        int y = top - tab, h = slot + tab;
        // left: the essence and the time it has left
        boolean hurry = secs <= 15, blink = hurry && now / 250 % 2 == 0;
        int edge = blink ? 0xffff6a5a : 0xff3fb4c8;
        g.fill(left, y, left + w, y + h, 0xd0081422);
        g.renderOutline(left, y, w, h, edge);
        icon(g, "e_orb", left + 2, y + 2, 24);
        g.drawString(font, "소원의 정수", left + 30, y + 4, 0xffa8f4f6, true);
        String time = secs + "초";
        g.drawString(font, time, left + w - 4 - font.width(time), y + 4, hurry ? 0xffff7a6a : 0xffffffff, true);
        int bx = left + 30, bw = w - 34, by = y + h - 9;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 5, 0xff04090f);
        int fill = (int) Math.round(bw * Math.clamp(secs / (double) all, 0, 1));
        g.fill(bx, by, bx + fill, by + 4, hurry ? 0xffd8483c : 0xff2ba9c2);
        g.fill(bx, by, bx + fill, by + 1, hurry ? 0xffff9a86 : 0xff8cf0ee);
        // right: its two skills
        int sw = (w - 2) / 2;
        boolean firing = mc.screen == null && GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        skill(g, right, y, sw, h, tab, "e_laser", "좌클릭", "레이저", "", firing ? 0xffe6ffff : 0xff3fb4c8, firing);
        boolean pulse = near && now / 300 % 2 == 0;
        skill(g, right + w - sw, y, sw, h, tab, "e_release", "Q", "방출", "", near ? pulse ? 0xfffff0b0 : 0xffffc84a : 0xff3fb4c8, near);
    }

    private static void skill(GuiGraphics g, int x, int y, int w, int h, int tab, String icon, String key, String name, String note, int edge, boolean lit) {
        g.fill(x, y, x + w, y + h, 0xd0081422);
        g.fill(x, y, x + w, y + tab, lit ? 0xd02a4a58 : 0xd0122636);
        g.renderOutline(x, y, w, h, edge);
        g.fill(x, y + tab, x + w, y + tab + 1, edge);
        if (lit) g.renderOutline(x - 1, y - 1, w + 2, h + 2, edge & 0x80ffffff);
        small(g, key, x + 3, y + 2, 0xffd4f6fa);
        if (!note.isEmpty()) small(g, note, x + w - 3 - (int) Math.ceil(Minecraft.getInstance().font.width(note) * .75), y + 2, 0xffffe08a);
        icon(g, icon, x + 2, y + tab + 2, 17);
        g.drawString(Minecraft.getInstance().font, name, x + 22, y + tab + 7, 0xffffffff, true);
    }
}
