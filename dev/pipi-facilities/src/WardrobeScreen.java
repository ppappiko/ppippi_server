package dev.pipi.facilities;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.component.CustomData;
import org.lwjgl.glfw.GLFW;

/**
 * 치장 꾸미기 (F1 바의 치장 버튼, /치장) and 치장 상점 (/치장 상점): one screen class, two windows with a button to each other. Left = my character (or the mount skin walking).
 * 꾸미기, right = one row per kind (모자 · 옷 · 신발 · 등 · 탈것) and one column per set: one click wears / takes off what I own, the rest is a dark shape.
 * 상점, right = one row per set with prices; the picked piece is tried on at the left before buying. Chest slots and tags: see PipiLife Cosmetics.
 * The server refreshes the slots in place after a click.
 */
final class WardrobeScreen extends ContainerScreen {
    static final String TITLE = "삐삐서버 · 치장", SHOP_TITLE = "삐삐서버 · 치장 상점";
    private static final int W = 620, H = 340, TEXT = 0xFFE4EAF0, MUTED = 0xFFA5BACA, DIM = 0xFF6C7A86, GOLD = 0xFFE3C385, GREEN = 0xFF8EE08E, RED = 0xFFE08A7A, PINK = 0xFFF0A8C8, EDGE = 0xFF476276;
    private static final int LX = 184, LY = 42, LW = 426, LH = 286, ROW = 84, CELL = 64, CX = 88, SETS = 8, KINDS = 5, SET = 40, MONEY = 48, OFF = 49, OTHER = 50, ACC = 51;
    private static final int DX = LX + 44, DW = 47, DH = 26, DR = 51;   // 꾸미기: first column, column width, header height, row height
    private static final String[] KIND_NAMES = {"모자", "옷", "신발", "등", "탈것"};
    private static final String[] IDS = {"redpanda", "thundersheep", "ostrich", "penguin", "rhino", "fairy", "tortoise", "deer"};
    private static final int[] ACCENT = {0xFFFFB0D0, 0xFFE2525F, 0xFFFF8FB0, 0xFF7FC4EE, 0xFFE8B64A, 0xFF9FE0C8, 0xFF8A6AD8, 0xFF8FE0FF};

    private final boolean shop;
    private float scale, left, top;
    private int picked = -1, scroll;   // picked: 0..39 a piece, 40..47 a whole set, -1 what I wear
    private boolean confirm;           // the buy button was pressed once
    private long lastSend;

    WardrobeScreen(ChestMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); shop = SHOP_TITLE.equals(title.getString()); }

    @Override protected void init() {
        scale = Math.max(.01f, Math.min((width - 20f) / W, (height - 20f) / H));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }

    private int[] tag(int slot) {
        String text = menu.getSlot(slot).getItem().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound("PublicBukkitValues").getString("pipilife:cos");
        int[] out = new int[3];
        String[] p = text.split(":");
        try { for (int i = 0; i < Math.min(3, p.length); i++) out[i] = Integer.parseInt(p[i]); } catch (NumberFormatException none) { return new int[3]; }
        return out;
    }
    private String name(int slot) { return menu.getSlot(slot).getItem().isEmpty() ? "" : menu.getSlot(slot).getItem().getHoverName().getString(); }
    private int state(int set, int kind) { return tag(set * KINDS + kind)[0]; }
    private boolean allWorn(int set) { for (int k = 0; k < KINDS; k++) if (state(set, k) != 2) return false; return true; }

    /** The picked piece is shown over my clothes; in 꾸미기 only while I do not own it (a set shows only in the shop). */
    private boolean trying(int s, int k) { return shop ? picked == SET + s || picked == s * KINDS + k : picked == s * KINDS + k && state(s, k) == 0; }

    /** What the character on the left has on: my clothes, with the picked piece or set over them. */
    private String[] outfit() {
        String[] on = new String[4];
        for (int s = 0; s < SETS; s++) for (int k = 0; k < 4; k++) if (state(s, k) == 2 || trying(s, k)) if (on[k] == null || trying(s, k)) on[k] = IDS[s];
        return on;
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h, int fill, int edge) { g.fill(x, y, x + w, y + h, edge); g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill); }
    private static boolean in(double x, double y, int rx, int ry, int rw, int rh) { return x >= rx && x < rx + rw && y >= ry && y < ry + rh; }
    private void fit(GuiGraphics g, String text, int x, int y, int max, int color, boolean center) {
        int w = font.width(text);
        float k = Math.min(1, max / (float) Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(center ? x - w * k / 2 : x, y + 4 * (1 - k), 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }
    private static String won(int gold) { return String.format(java.util.Locale.ROOT, "%,d", gold); }
    private void view(GuiGraphics g) { g.pose().pushPose(); g.pose().translate(left, top, 0); g.pose().scale(scale, scale, 1); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        scroll = Math.clamp(scroll, 0, Math.max(0, SETS * ROW + 6 - LH));
        g.fill(0, 0, width, height, 0xB8081018);
        view(g);
        panel(g, 0, 0, W, H, 0xFF101B27, EDGE);
        g.fillGradient(1, 1, W - 1, 34, 0xFF273E53, 0xFF162534);
        String head = shop ? "치장 상점" : "치장 꾸미기";
        g.drawString(font, head, 16, 13, shop ? GOLD : PINK, false);
        g.drawString(font, shop ? "고르면 입어 볼 수 있고, 산 치장은 꾸미기 창에서 입어요." : "누르면 바로 입고, 한 번 더 누르면 벗어요. 능력치는 그대로예요.", 24 + font.width(head), 13, MUTED, false);
        String money = won(tag(MONEY)[0]) + " 골드";
        if (shop) g.drawString(font, money, W - 42 - font.width(money), 13, GOLD, false);
        boolean close = in(mx, my, W - 32, 7, 22, 20);
        panel(g, W - 32, 7, 22, 20, close ? 0xFF2B4A63 : 0xFF1C3347, EDGE);
        g.drawCenteredString(font, "×", W - 21, 13, TEXT);

        // ---- left: trying it on
        panel(g, 10, LY, 166, LH, 0xFF142230, 0xFF2F4558);
        g.fillGradient(16, LY + 6, 170, LY + 190, 0xFF0B141E, 0xFF1C2F41);
        int set = picked < 0 ? -1 : picked >= SET ? picked - SET : picked / KINDS;
        g.fill(16, LY + 189, 170, LY + 190, set < 0 ? EDGE : ACCENT[set]);
        boolean mount = picked >= 0 && picked < SET && picked % KINDS == Cosmetics.MOUNT;
        if (mount) Cosmetics.draw(g, IDS[set], Cosmetics.MOUNT, 93, LY + 102, 130, 140, (float) Math.sin(time * .6) * 40 - 20, time + 1, false);
        else if (minecraft != null && minecraft.player != null) {
            g.pose().popPose();   // the entity renderer's scissor uses screen coordinates
            Cosmetics.preview = outfit();
            try {
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, (int) (left + 17 * scale), (int) (top + (LY + 7) * scale), (int) (left + 169 * scale), (int) (top + (LY + 189) * scale),
                    Math.max(8, (int) (62 * scale)), .19f, mouseX, mouseY, minecraft.player);
            } finally { Cosmetics.preview = null; }
            view(g);
        }
        if (picked < 0) {
            fit(g, "지금 입은 모습", 93, LY + 198, 150, TEXT, true);
            fit(g, shop ? "오른쪽에서 고르면 입어 볼 수 있어요" : "오른쪽에서 입을 것을 고르세요", 93, LY + 212, 150, MUTED, true);
        } else {
            boolean whole = picked >= SET;
            int[] t = tag(picked);
            fit(g, name(picked), 93, LY + 198, 150, TEXT, true);
            boolean own = whole ? t[0] == 0 : t[0] > 0;
            int price = t[1];
            boolean poor = !own && price > tag(MONEY)[0];
            if (shop) {
                fit(g, own ? "보유 중" : whole ? "남은 " + t[0] + "개 묶음 할인가 " + won(price) + " 골드" : won(price) + " 골드", 93, LY + 212, 150, own ? GREEN : poor ? RED : GOLD, true);
                wide(g, mx, my, LY + 238, poor ? "골드가 부족합니다" : own ? "이미 가지고 있어요" : confirm ? "한 번 더 누르면 구매합니다" : whole ? "세트 구매" : "구매", GOLD, own || poor, confirm);
            } else fit(g, t[0] == 2 ? "✔ 입는 중" : t[0] == 1 ? "보유 중" : "아직 없어요 · 상점에서 살 수 있어요", 93, LY + 212, 150, t[0] == 2 ? GREEN : MUTED, true);
            if (mount && t[2] == 0) fit(g, "이 펫을 잡으면 입힐 수 있어요", 93, LY + 225, 150, DIM, true);
        }
        if (!shop) {
            boolean shown = tag(ACC)[0] == 1;
            wide(g, mx, my, LY + 238, "장신구 " + (shown ? "숨기기" : "보이기"), shown ? EDGE : PINK, false, false);
            half(g, mx, my, 18, "모두 벗기", EDGE);
            half(g, mx, my, 95, "치장 상점", GOLD);
        } else wide(g, mx, my, LY + 261, "꾸미기 창으로", PINK, false, false);

        panel(g, LX, LY, LW, LH, 0xFF0F1B27, 0xFF2F4558);
        if (!shop) { dressing(g, mx, my, time); g.pose().popPose(); return; }
        // ---- right, 상점: the sets
        g.enableScissor((int) Math.ceil(left + (LX + 1) * scale), (int) Math.ceil(top + (LY + 1) * scale), (int) (left + (LX + LW - 1) * scale), (int) (top + (LY + LH - 1) * scale));
        try {
            boolean over = in(mx, my, LX, LY, LW, LH);
            for (int s = 0; s < SETS; s++) {
                int y = LY + 6 + s * ROW - scroll;
                if (y > LY + LH || y + ROW < LY) continue;
                int[] st = tag(SET + s);
                boolean sel = picked == SET + s, hov = over && in(mx, my, LX + 6, y, CX - 10, ROW - 6);
                panel(g, LX + 6, y, CX - 10, ROW - 6, sel ? 0xFF29465F : hov ? 0xFF1B2E40 : 0xFF16283A, sel ? 0xFF7CC4EE : 0xFF2A3A48);
                g.fill(LX + 7, y + 1, LX + 9, y + ROW - 7, ACCENT[s]);
                fit(g, name(SET + s), LX + 14, y + 10, CX - 22, TEXT, false);
                fit(g, st[0] == 0 ? "✔ 모두 보유" : "세트 구매", LX + 14, y + 30, CX - 22, st[0] == 0 ? GREEN : MUTED, false);
                if (st[0] > 0) fit(g, won(st[1]), LX + 14, y + 42, CX - 22, GOLD, false);
                fit(g, (KINDS - st[0]) + " / " + KINDS, LX + 14, y + 60, CX - 22, DIM, false);
                for (int k = 0; k < KINDS; k++) {
                    int slot = s * KINDS + k, x = LX + CX + k * (CELL + 2);
                    int[] t = tag(slot);
                    boolean pick = picked == slot, hover = over && in(mx, my, x, y, CELL, ROW - 6);
                    panel(g, x, y, CELL, ROW - 6, pick ? 0xFF29465F : hover ? 0xFF1B2E40 : t[0] > 0 ? 0xFF16283A : 0xFF111A23, pick ? 0xFF7CC4EE : 0xFF2A3A48);
                    Cosmetics.draw(g, IDS[s], k, x + CELL / 2f, y + 29, 48, 44, hover ? time * 90 % 360 : k == Cosmetics.BACK ? 152 : -28, 0, false);
                    fit(g, name(slot), x + CELL / 2, y + 56, CELL - 6, t[0] > 0 ? TEXT : MUTED, true);
                    fit(g, t[0] > 0 ? "✔ 보유" : won(t[1]), x + CELL / 2, y + 66, CELL - 6, t[0] > 0 ? GREEN : GOLD, true);
                }
            }
        } finally { g.disableScissor(); }
        int content = SETS * ROW + 6, bar = Math.max(20, LH * LH / content), y = LY + 2 + (LH - 4 - bar) * scroll / Math.max(1, content - LH);
        g.fill(LX + LW - 5, y, LX + LW - 2, y + bar, EDGE);
        g.pose().popPose();
    }

    private void wide(GuiGraphics g, double mx, double my, int y, String label, int edge, boolean dead, boolean hot) {
        panel(g, 18, y, 150, 19, dead ? 0xFF131E29 : hot ? 0xFF4A3A1C : in(mx, my, 18, y, 150, 19) ? 0xFF2B4A63 : 0xFF1C3347, dead ? 0xFF2A3A48 : edge);
        fit(g, label, 93, y + 6, 142, dead ? DIM : TEXT, true);
    }
    private void half(GuiGraphics g, double mx, double my, int x, String label, int edge) {
        panel(g, x, LY + 261, 73, 19, in(mx, my, x, LY + 261, 73, 19) ? 0xFF2B4A63 : 0xFF1C3347, edge);
        fit(g, label, x + 36, LY + 267, 66, TEXT, true);
    }

    /** 꾸미기, right side: kinds down, sets across. */
    private void dressing(GuiGraphics g, double mx, double my, float time) {
        for (int s = 0; s < SETS; s++) {
            int x = DX + s * DW, missing = tag(SET + s)[0];
            boolean any = missing < KINDS, hover = any && in(mx, my, x, LY + 4, DW - 3, DH - 6);
            panel(g, x, LY + 4, DW - 3, DH - 6, hover ? 0xFF2B4A63 : any ? 0xFF1C3347 : 0xFF111A23, any && allWorn(s) ? GREEN : 0xFF2A3A48);
            g.fill(x + 1, LY + DH - 4, x + DW - 4, LY + DH - 3, any ? ACCENT[s] : 0xFF2A3A48);
            fit(g, name(SET + s).replace(" 세트", ""), x + (DW - 3) / 2, LY + 9, DW - 8, any ? TEXT : DIM, true);
        }
        for (int k = 0; k < KINDS; k++) {
            int y = LY + DH + 2 + k * DR;
            fit(g, KIND_NAMES[k], LX + 23, y + 20, 36, PINK, true);
            for (int s = 0; s < SETS; s++) {
                int slot = s * KINDS + k, x = DX + s * DW, state = tag(slot)[0];
                boolean hover = in(mx, my, x, y, DW - 3, DR - 4);
                panel(g, x, y, DW - 3, DR - 4, state == 2 ? 0xFF21402F : hover ? 0xFF1B2E40 : state == 1 ? 0xFF16283A : 0xFF0C141C, state == 2 ? GREEN : picked == slot ? 0xFF7CC4EE : 0xFF2A3A48);
                Cosmetics.draw(g, IDS[s], k, x + (DW - 3) / 2f, y + (DR - 4) / 2f, 36, 38, state > 0 && hover ? time * 90 % 360 : k == Cosmetics.BACK ? 152 : -28, 0, state == 0);
                if (state == 2) { g.pose().pushPose(); g.pose().translate(0, 0, 300); g.drawString(font, "✔", x + DW - 13, y + 2, GREEN, true); g.pose().popPose(); }
            }
        }
    }

    private void send(int slot) {
        long now = System.currentTimeMillis();
        if (now - lastSend < 300 || minecraft == null || minecraft.getConnection() == null) return;
        lastSend = now;
        minecraft.getConnection().send(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), slot, 0, ClickType.PICKUP, menu.getCarried().copy(), Int2ObjectMaps.emptyMap()));
    }
    private void sound() { if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f)); }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return true;
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        if (in(x, y, W - 32, 7, 22, 20)) { onClose(); return true; }
        if (shop) {
            if (in(x, y, 18, LY + 261, 150, 19)) { sound(); send(OTHER); return true; }
            if (picked >= 0 && in(x, y, 18, LY + 238, 150, 19)) {
                int[] t = tag(picked);
                if ((picked >= SET ? t[0] == 0 : t[0] > 0) || t[1] > tag(MONEY)[0]) return true;
                sound();
                if (!confirm) { confirm = true; return true; }
                confirm = false;
                send(picked);
                return true;
            }
        } else {
            if (in(x, y, 18, LY + 238, 150, 19)) { sound(); send(ACC); return true; }
            if (in(x, y, 18, LY + 261, 73, 19)) { sound(); picked = -1; send(OFF); return true; }
            if (in(x, y, 95, LY + 261, 73, 19)) { sound(); send(OTHER); return true; }
            for (int s = 0; s < SETS; s++) {
                if (in(x, y, DX + s * DW, LY + 4, DW - 3, DH - 6) && tag(SET + s)[0] < KINDS) { sound(); picked = -1; send(SET + s); return true; }
                for (int k = 0; k < KINDS; k++) if (in(x, y, DX + s * DW, LY + DH + 2 + k * DR, DW - 3, DR - 4)) {
                    int slot = s * KINDS + k, state = tag(slot)[0];
                    sound();
                    picked = picked == slot && state != 1 ? -1 : slot;
                    if (state > 0) send(slot);
                    return true;
                }
            }
            return true;
        }
        if (!in(x, y, LX, LY, LW, LH)) return true;
        for (int s = 0; s < SETS; s++) {
            int ry = LY + 6 + s * ROW - scroll, hit = in(x, y, LX + 6, ry, CX - 10, ROW - 6) ? SET + s : -1;
            for (int k = 0; k < KINDS; k++) if (in(x, y, LX + CX + k * (CELL + 2), ry, CELL, ROW - 6)) hit = s * KINDS + k;
            if (hit >= 0) { picked = picked == hit ? -1 : hit; confirm = false; sound(); break; }
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { scroll -= (int) Math.round(dy * 28); return true; }
    @Override public boolean mouseReleased(double x, double y, int button) { return true; }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return true; }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE || minecraft != null && minecraft.options.keyInventory.matches(key, scan)) onClose();
        return true;
    }
}
