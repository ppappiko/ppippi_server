package dev.pipi.travel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import org.lwjgl.glfw.GLFW;

/**
 * 닉네임 정하기 (별빛 섬 ⑦ 별의 안내자). Server: PIPI_NICK_OPEN opens it, PIPI_NICK_ERR:&lt;text&gt; shows why a name was refused,
 * PIPI_NICK_OK closes it. 확인 / Enter sends /pipilife nick &lt;name&gt;. A vanilla EditBox, so Korean IME input works.
 */
final class NickScreen extends Screen {
    private static final int TEXT = 0xFFE7EEF6, MUTED = 0xFF9AAEC3, LILAC = 0xFFC9B6FF, RED = 0xFFFF7A6A;
    private static final int W = 300, H = 170;
    private EditBox box;
    private String error = "";
    private long sentAt;

    NickScreen() { super(Component.literal("닉네임")); }

    static void receive(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        var mc = Minecraft.getInstance();
        if (text.equals("PIPI_NICK_OPEN")) { event.setCanceled(true); mc.execute(() -> mc.setScreen(new NickScreen())); }
        else if (text.startsWith("PIPI_NICK_ERR:")) {
            event.setCanceled(true);
            String why = text.substring("PIPI_NICK_ERR:".length());
            mc.execute(() -> { if (mc.screen instanceof NickScreen s) { s.error = why; s.sentAt = 0; } });
        } else if (text.equals("PIPI_NICK_OK")) {
            event.setCanceled(true);
            mc.execute(() -> { if (mc.screen instanceof NickScreen) mc.setScreen(null); });
        }
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    @Override protected void init() {
        String keep = box == null ? "" : box.getValue();
        box = new EditBox(font, left() + 30, top() + 74, W - 60, 20, Component.literal("닉네임"));
        box.setMaxLength(10);
        box.setValue(keep);
        addRenderableWidget(box);
        setInitialFocus(box);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) { g.fill(0, 0, width, height, 0xC0060814); }

    private boolean hit(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        renderBackground(g, mx, my, delta);
        int x = left(), y = top();
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF8A6FE8);
        g.fill(x, y, x + W, y + H, 0xF0141228);
        g.fillGradient(x, y, x + W, y + 40, 0xFF2A2150, 0xFF161330);
        g.drawCenteredString(font, "✦ 별의 안내자", x + W / 2, y + 10, LILAC);
        g.drawCenteredString(font, "이 세계에서 불릴 닉네임을 정해 주세요", x + W / 2, y + 25, TEXT);
        g.drawCenteredString(font, "2~10자 · 한글 / 영문 / 숫자 / _", x + W / 2, y + 54, MUTED);
        super.render(g, mx, my, delta);
        if (!error.isEmpty()) g.drawCenteredString(font, error, x + W / 2, y + 102, RED);
        boolean waiting = sentAt > 0 && System.currentTimeMillis() - sentAt < 3000;
        int bx = x + W / 2 - 50, by = y + 120;
        boolean hov = hit(mx, my, bx, by, 100, 22);
        g.fill(bx - 1, by - 1, bx + 101, by + 23, 0xFF8A6FE8);
        g.fill(bx, by, bx + 100, by + 22, hov ? 0xFF3A2E70 : 0xFF241D48);
        g.drawCenteredString(font, waiting ? "확인 중…" : "이 이름으로 출발", bx + 50, by + 7, TEXT);
        g.drawCenteredString(font, "§8마을에서는 채팅과 목록에 이 이름이 보여요", x + W / 2, y + 152, MUTED);
    }

    private void submit() {
        var conn = Minecraft.getInstance().getConnection();
        String name = box.getValue().trim();
        if (conn == null) return;
        if (name.length() < 2) { error = "두 글자 이상 입력하세요."; return; }
        error = "";
        sentAt = System.currentTimeMillis();
        conn.sendCommand("pipilife nick " + name);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && hit(mx, my, left() + W / 2 - 50, top() + 120, 100, 22)) { submit(); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { submit(); return true; }
        if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
