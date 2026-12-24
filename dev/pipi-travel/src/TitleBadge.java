package dev.pipi.travel;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/**
 * 칭호 명패 (art: dev/art/TitleBadges.java, fonts: dev/art/make-title-fonts.mjs).
 * Small ones are characters of the default font, so the server can put them in chat and the tab list; the big animated ones over the head and
 * in the 칭호 창 use the font pipitravel:title: one character per picture, plus spaces of +-1 .. +-256 to place them.
 */
final class TitleBadge {
    static final int COUNT = 5, FRAMES = 12;
    private static final char SMALL = '\uE7A0', BIG = '\uE800', RIGHT = '\uE900', LEFT = '\uE910';
    private static final Style FONT = Style.EMPTY.withFont(ResourceLocation.fromNamespaceAndPath("pipitravel", "title"));

    private TitleBadge() {}

    /** Which badge a server prefix carries, -1 = a plain text title. */
    static int in(String prefix) {
        for (int i = 0; prefix != null && i < prefix.length(); i++) if (prefix.charAt(i) >= SMALL && prefix.charAt(i) < SMALL + COUNT) return prefix.charAt(i) - SMALL;
        return -1;
    }

    static Component small(int id) { return Component.literal(String.valueOf((char) (SMALL + id))); }

    /** The picture of this moment; its art ends 3 px above the text line it is drawn on. */
    static MutableComponent big(int id) {
        return Component.literal(String.valueOf((char) (BIG + id * 16 + (int) (System.currentTimeMillis() / 90 % FRAMES)))).withStyle(FONT);
    }

    private static String space(int px) {
        StringBuilder out = new StringBuilder();
        for (int bit = 0; bit < 9; bit++) if ((Math.abs(px) >> bit & 1) != 0) out.append((char) ((px < 0 ? LEFT : RIGHT) + bit));
        return out.toString();
    }

    /** The name with the badge centred above it; exactly as wide as the name alone, so the name tag stays centred too. */
    static Component over(int id, String name) {
        var font = Minecraft.getInstance().font;
        MutableComponent badge = big(id);
        int b = font.width(badge), shift = (font.width(name) - b) / 2;
        return Component.literal("").append(Component.literal(space(shift)).withStyle(FONT)).append(badge)
            .append(Component.literal(space(-shift - b)).withStyle(FONT)).append(Component.literal(name));
    }
}
