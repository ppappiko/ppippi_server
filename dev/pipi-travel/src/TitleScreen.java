package dev.pipi.travel;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.lwjgl.glfw.GLFW;

/**
 * 칭호 창 (F1 왼쪽 바의 칭호 버튼, /칭호): left = my character with the picked title over the head, its details and 달기/떼기; right = every title in groups.
 * Server PipiLife Extras: slots 0~44 = titles, name = coloured title, lore = how / now, PublicBukkitValues["pipilife:title"] = "group:state[:badge]"
 * (state 0 not earned, 1 earned, 2 worn); slot 49 = take the title off. The server refreshes the slots in place after a click.
 */
final class TitleScreen extends ContainerScreen {
    static final String TITLE = "삐삐서버 · 칭호";
    private static final int W = 620, H = 340, TEXT = 0xFFE4EAF0, MUTED = 0xFFA5BACA, DIM = 0xFF6C7A86, GOLD = 0xFFE3C385, GREEN = 0xFF8EE08E, RED = 0xFFE08A7A, EDGE = 0xFF476276;
    private static final int LX = 184, LY = 42, LW = 426, LH = 286;   // the list on the right
    private static final int CW = 134, CH = 36, GAP = 4, HEAD = 15, OFF = 49;
    private static final String[] GROUPS = {"서버 최초", "서버 1위", "레이드", "섬 생활"};
    private static final int[] ACCENT = {0xFFC79BF2, 0xFFE8B84E, 0xFF62C3CF, 0xFF8FC46E};

    private record Entry(int slot, ItemStack stack, int group, int state, int badge) {}
    private record Card(Entry entry, int x, int y) {}

    private float scale, left, top;
    private int picked = -1, scroll;
    private long lastSend;

    TitleScreen(ChestMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected void init() {
        scale = Math.max(.01f, Math.min((width - 20f) / W, (height - 20f) / H));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }

    private ItemStack item(int slot) { return menu.getSlot(slot).getItem(); }

    private List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        for (int slot = 0; slot < 45; slot++) {
            ItemStack stack = item(slot);
            if (stack.isEmpty()) continue;
            String tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound("PublicBukkitValues").getString("pipilife:title");
            if (tag.length() >= 3) out.add(new Entry(slot, stack, Math.clamp(tag.charAt(0) - '0', 0, GROUPS.length - 1), tag.charAt(2) - '0', tag.length() == 5 ? Math.clamp(tag.charAt(4) - '0', 0, TitleBadge.COUNT - 1) : -1));
        }
        return out;
    }

    /** Cards with their place in the unscrolled list; heads gets the y of each group's heading (-1 = no such group). Returns the content height. */
    private int layout(List<Entry> entries, List<Card> cards, int[] heads) {
        int y = 6;
        for (int group = 0; group < GROUPS.length; group++) {
            int n = 0;
            heads[group] = -1;
            for (Entry e : entries) {
                if (e.group() != group) continue;
                if (n == 0) { heads[group] = y; y += HEAD; }
                cards.add(new Card(e, 8 + n % 3 * (CW + GAP), y + n / 3 * (CH + GAP)));
                n++;
            }
            if (n > 0) y += (n + 2) / 3 * (CH + GAP) + 1;
        }
        return y;
    }

    private Entry shown(List<Entry> entries) {
        Entry worn = null;
        for (Entry e : entries) { if (e.slot() == picked) return e; if (e.state() == 2) worn = e; }
        return worn != null ? worn : entries.isEmpty() ? null : entries.get(0);
    }

    private static String lore(ItemStack stack, int line) {
        var lines = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
        return line < lines.size() ? lines.get(line).getString() : "";
    }
    private void panel(GuiGraphics g, int x, int y, int w, int h, int fill, int edge) { g.fill(x, y, x + w, y + h, edge); g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill); }
    private static boolean in(double x, double y, int rx, int ry, int rw, int rh) { return x >= rx && x < rx + rw && y >= ry && y < ry + rh; }
    /** Text squeezed (never cut) into the width. */
    private void fit(GuiGraphics g, Component text, int x, int y, int max, int color, boolean center) {
        int w = font.width(text);
        float k = Math.min(1, max / (float) Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(center ? x - w * k / 2 : x, y + 4 * (1 - k), 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        List<Entry> entries = entries();
        List<Card> cards = new ArrayList<>();
        int[] heads = new int[GROUPS.length];
        int content = layout(entries, cards, heads);
        scroll = Math.clamp(scroll, 0, Math.max(0, content - LH));
        Entry shown = shown(entries);
        g.fill(0, 0, width, height, 0xB8081018);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        panel(g, 0, 0, W, H, 0xFF101B27, EDGE);
        g.fillGradient(1, 1, W - 1, 34, 0xFF273E53, 0xFF162534);
        g.drawString(font, "칭호", 16, 13, GOLD, false);
        g.drawString(font, "고른 칭호는 채팅과 머리 위 이름 앞에 보입니다.", 46, 13, MUTED, false);
        String have = "보유 " + entries.stream().filter(e -> e.state() > 0).count() + " / " + entries.size();
        g.drawString(font, have, W - 42 - font.width(have), 13, TEXT, false);
        boolean close = in(mx, my, W - 32, 7, 22, 20);
        panel(g, W - 32, 7, 22, 20, close ? 0xFF2B4A63 : 0xFF1C3347, EDGE);
        g.drawCenteredString(font, "×", W - 21, 13, TEXT);

        // ---- left: the character
        panel(g, 10, LY, 166, LH, 0xFF142230, 0xFF2F4558);
        g.fillGradient(16, LY + 6, 170, LY + 164, 0xFF0B141E, 0xFF1C2F41);
        if (shown != null) {
            int accent = ACCENT[shown.group()];
            g.fill(16, LY + 163, 170, LY + 164, accent);
            if (minecraft != null && minecraft.player != null) {
                g.pose().popPose();   // the entity renderer's scissor uses screen coordinates
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, (int) (left + 20 * scale), (int) (top + (LY + (shown.badge() < 0 ? 28 : 68)) * scale), (int) (left + 166 * scale), (int) (top + (LY + 162) * scale),
                    Math.max(8, (int) ((shown.badge() < 0 ? 54 : 38) * scale)), .0625f, mouseX, mouseY, minecraft.player);
                g.pose().pushPose();
                g.pose().translate(left, top, 0);
                g.pose().scale(scale, scale, 1);
                if (shown.badge() >= 0) {   // the badge as it floats over the head, 1.4 times as big
                    var badge = TitleBadge.big(shown.badge());
                    g.pose().pushPose();
                    g.pose().translate(93 - (font.width(badge) - 1) * .7f, LY + 58, 0);
                    g.pose().scale(1.4f, 1.4f, 1);
                    g.drawString(font, badge, 0, 0, 0xFFFFFFFF, false);
                    g.pose().popPose();
                }
                int ny = shown.badge() < 0 ? LY + 11 : LY + 55;
                MutableComponent name = shown.badge() >= 0 ? Component.literal("§f" + Nicks.of(minecraft.player.getGameProfile().getName())) : Component.literal("§7[").append(shown.stack().getHoverName()).append(Component.literal("§7] §f" + Nicks.of(minecraft.player.getGameProfile().getName())));
                int nw = Math.min(150, font.width(name) + 8);
                g.fill(93 - nw / 2, ny, 93 + nw / 2, ny + 13, 0x90000000);
                fit(g, name, 93, ny + 3, 146, 0xFFFFFFFF, true);
            }
            fit(g, shown.stack().getHoverName(), 93, LY + 173, 150, TEXT, true);
            int y = LY + 189;
            for (int i = 0; i < 2; i++) for (var line : font.split(Component.literal(lore(shown.stack(), i)), 148)) {
                if (y > LY + 242) break;
                g.drawString(font, line, 19, y, i == 0 ? MUTED : GOLD, false);
                y += 11;
            }
            int state = shown.state();
            boolean hover = in(mx, my, 18, LY + 256, 150, 24);
            panel(g, 18, LY + 256, 150, 24, state == 0 ? 0xFF131E29 : hover ? 0xFF2B4A63 : 0xFF1C3347, state == 0 ? 0xFF2A3A48 : state == 2 ? RED : GREEN);
            g.drawCenteredString(font, state == 0 ? "아직 얻지 못했습니다" : state == 2 ? "칭호 떼기" : "이 칭호 달기", 93, LY + 264, state == 0 ? DIM : TEXT);
        }

        // ---- right: all titles
        panel(g, LX, LY, LW, LH, 0xFF0F1B27, 0xFF2F4558);
        g.enableScissor((int) Math.ceil(left + (LX + 1) * scale), (int) Math.ceil(top + (LY + 1) * scale), (int) (left + (LX + LW - 1) * scale), (int) (top + (LY + LH - 1) * scale));
        try {
            boolean over = in(mx, my, LX, LY, LW, LH);
            for (int group = 0; group < GROUPS.length; group++) {
                if (heads[group] < 0) continue;
                int y = LY + heads[group] - scroll;
                g.fill(LX + 8, y + 1, LX + 10, y + 11, ACCENT[group]);
                g.drawString(font, GROUPS[group], LX + 15, y + 2, TEXT, false);
                int x = LX + 21 + font.width(GROUPS[group]);
                if (group == 1) {
                    String next = "다음 측정까지 " + Math.max(1, (3_600_000L - System.currentTimeMillis() % 3_600_000L + 59_999) / 60_000) + "분";
                    g.drawString(font, next, x, y + 2, DIM, false);
                    x += font.width(next) + 6;
                }
                g.fill(x, y + 6, LX + LW - 12, y + 7, 0xFF22323F);
            }
            for (Card card : cards) {
                Entry e = card.entry();
                int x = LX + card.x(), y = LY + card.y() - scroll;
                boolean hover = over && in(mx, my, x, y, CW, CH), sel = shown != null && e.slot() == shown.slot(), own = e.state() > 0;
                panel(g, x, y, CW, CH, sel ? 0xFF29465F : hover ? 0xFF1B2E40 : own ? 0xFF16283A : 0xFF111A23, e.state() == 2 ? GREEN : sel ? 0xFF7CC4EE : 0xFF2A3A48);
                g.fill(x + 1, y + 1, x + 3, y + CH - 1, own ? ACCENT[e.group()] : 0xFF2A3A48);
                g.fill(x + 8, y + 7, x + 30, y + 29, 0xFF0A131C);
                g.renderItem(e.stack(), x + 11, y + 10);
                if (!own) { g.pose().pushPose(); g.pose().translate(0, 0, 200); g.fill(x + 8, y + 7, x + 30, y + 29, 0xB00A131C); g.pose().popPose(); }
                if (e.badge() >= 0) g.drawString(font, TitleBadge.small(e.badge()), x + 35, y + 8, own ? 0xFFFFFFFF : 0xFF59616B, false);
                else fit(g, own ? e.stack().getHoverName() : Component.literal(e.stack().getHoverName().getString()), x + 36, y + 8, CW - 41, own ? TEXT : DIM, false);
                g.drawString(font, e.state() == 2 ? "✔ 사용 중" : own ? "보유" : "미획득", x + 36, y + 21, e.state() == 2 ? GREEN : own ? MUTED : 0xFF4E5B66, false);
            }
        } finally { g.disableScissor(); }
        if (content > LH) {
            int bar = Math.max(20, LH * LH / content), y = LY + 2 + (LH - 4 - bar) * scroll / (content - LH);
            g.fill(LX + LW - 5, y, LX + LW - 2, y + bar, EDGE);
        }
        g.pose().popPose();
    }

    private void send(int slot) {
        long now = System.currentTimeMillis();
        if (now - lastSend < 250 || item(slot).isEmpty() || minecraft == null || minecraft.getConnection() == null || !CraftScreen.allow()) return;
        lastSend = now;
        minecraft.getConnection().send(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), slot, 0, ClickType.PICKUP, menu.getCarried().copy(), Int2ObjectMaps.emptyMap()));
    }
    private void sound() { if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f)); }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return true;
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        if (in(x, y, W - 32, 7, 22, 20)) { onClose(); return true; }
        List<Entry> entries = entries();
        Entry shown = shown(entries);
        if (shown != null && shown.state() > 0 && in(x, y, 18, LY + 256, 150, 24)) {
            sound();
            picked = shown.slot();
            send(shown.state() == 2 ? OFF : shown.slot());
            return true;
        }
        if (!in(x, y, LX, LY, LW, LH)) return true;
        List<Card> cards = new ArrayList<>();
        layout(entries, cards, new int[GROUPS.length]);
        for (Card card : cards) if (in(x, y, LX + card.x(), LY + card.y() - scroll, CW, CH)) { picked = card.entry().slot(); sound(); break; }
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { scroll -= (int) Math.round(dy * 24); return true; }
    @Override public boolean mouseReleased(double x, double y, int button) { return true; }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return true; }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE || minecraft != null && minecraft.options.keyInventory.matches(key, scan)) onClose();
        return true;
    }
}
