package dev.pipi.travel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.lwjgl.glfw.GLFW;

/**
 * 수색캠프: 왼쪽 원정지 · 가운데 권장 전투력과 보상, 원정대 · 오른쪽 보낼 펫. 펫 전투력은 이 화면에서만 보인다.
 * 슬롯 약속은 서버 Expedition 참고 (0-4 원정지, 5 상태, 6 페이지, 9-33 보상, 34-53 펫).
 */
final class SearchCampScreen extends ContainerScreen {
    static final String TITLE = "삐삐서버 · 수색캠프";
    private static final int W = 620, H = 340, TEXT = 0xFFE4EAF0, MUTED = 0xFFA5BACA, DIM = 0xFF6C7A86, GOLD = 0xFFE3C385, GREEN = 0xFF8EE08E, RED = 0xFFE08A7A, BLUE = 0xFF7CC4EE;
    private static final int PETS_AT = 34, PAGE = 20, REWARDS_AT = 9, TEAM_MAX = 5;
    private static final int PX = 414, PY = 66;   // pet grid
    private static int area;
    /** Picked pets by storage number; survives page turns (the server reopens the window). */
    private static final Map<Integer, ItemStack> TEAM = new LinkedHashMap<>();
    private static boolean turning;

    private float scale, left, top;
    private long lastSend;
    private final long opened = System.currentTimeMillis();
    private boolean recallSure;

    SearchCampScreen(ChestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        if (!turning) TEAM.clear();
        turning = false;
    }

    @Override protected void init() {
        scale = Math.max(.01f, Math.min((width - 20f) / W, (height - 20f) / H));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }

    private ItemStack item(int slot) { return menu.getSlot(slot).getItem(); }
    private static String lore(ItemStack stack, int line) {
        var lines = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
        return line < lines.size() ? lines.get(line).getString() : "";
    }
    private static long num(ItemStack stack, int line) { try { return Long.parseLong(lore(stack, line).trim()); } catch (NumberFormatException e) { return 0; } }
    private String state() { return item(5).isEmpty() ? "대기" : item(5).getHoverName().getString(); }
    private boolean idle() { return state().equals("대기"); }
    private long remaining() { return Math.max(0, num(item(5), 1) - (System.currentTimeMillis() - opened)); }
    private int shownArea() { return idle() ? area : (int) Math.clamp(num(item(5), 0), 0, 4); }
    private int power() {
        if (!idle()) return (int) num(item(5), 3);
        int sum = 0;
        for (ItemStack pet : TEAM.values()) sum += (int) num(pet, 1);
        return sum;
    }
    private static String fmt(long n) { return String.format(java.util.Locale.ROOT, "%,d", n); }
    private static String time(long ms) {
        long s = (ms + 999) / 1000;
        return s >= 3600 ? s / 3600 + "시간 " + s % 3600 / 60 + "분" : s >= 60 ? s / 60 + "분 " + s % 60 + "초" : s + "초";
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h, int fill, int edge) { g.fill(x, y, x + w, y + h, edge); g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill); }
    private void button(GuiGraphics g, String text, int x, int y, int w, int h, boolean on, boolean hover, int accent) {
        panel(g, x, y, w, h, on ? hover ? 0xFF2B4A63 : 0xFF1C3347 : 0xFF131E29, on ? accent : 0xFF2A3A48);
        g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2, on ? TEXT : DIM);
    }
    private static boolean in(double x, double y, int rx, int ry, int rw, int rh) { return x >= rx && x < rx + rw && y >= ry && y < ry + rh; }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        g.fill(0, 0, width, height, 0xB8081018);
        ItemStack tip = ItemStack.EMPTY;
        String tipText = null;
        g.pose().pushPose();
        try {
            g.pose().translate(left, top, 0);
            g.pose().scale(scale, scale, 1);
            panel(g, 0, 0, W, H, 0xFF101B27, 0xFF476276);
            g.fillGradient(1, 1, W - 1, 34, 0xFF273E53, 0xFF162534);
            g.drawString(font, "수색캠프", 16, 13, GOLD, false);
            g.drawString(font, "펫을 원정 보내 부산물을 모아 옵니다. 전투력이 높을수록 많이 가져옵니다.", 66, 13, MUTED, false);
            button(g, "×", W - 32, 7, 22, 20, true, in(mx, my, W - 32, 7, 22, 20), 0xFF476276);

            int shown = shownArea();
            // ---- 원정지
            for (int i = 0; i < 5; i++) {
                ItemStack a = item(i);
                if (a.isEmpty()) continue;
                int y = 42 + i * 58;
                boolean sel = i == shown, hover = idle() && in(mx, my, 10, y, 170, 54);
                panel(g, 10, y, 170, 54, sel ? 0xFF29465F : hover ? 0xFF1B2E40 : 0xFF142230, sel ? BLUE : 0xFF2F4558);
                g.renderItem(a, 18, y + 19);
                g.drawString(font, a.getHoverName().getString(), 42, y + 9, sel ? TEXT : MUTED, false);
                g.drawString(font, "권장 전투력 " + fmt(num(a, 0)), 42, y + 23, GOLD, false);
                g.drawString(font, time(num(a, 1) * 60000), 42, y + 37, DIM, false);
            }
            // ---- 상세
            ItemStack a = item(shown);
            int need = (int) Math.max(1, num(a, 0)), power = power();
            double rate = power == 0 ? 0 : Math.clamp(power / (double) need, .5, 2.0);
            panel(g, 188, 42, 216, 286, 0xFF142230, 0xFF2F4558);
            g.drawString(font, a.getHoverName().getString(), 198, 51, TEXT, false);
            int y = 65;
            for (var line : font.split(Component.literal(lore(a, 2)), 198)) { g.drawString(font, line, 198, y, MUTED, false); y += 10; }
            g.drawString(font, "획득 가능한 보상", 198, 92, GOLD, false);
            for (int i = 0; i < 5; i++) {
                ItemStack r = item(REWARDS_AT + shown * 5 + i);
                int x = 198 + i * 40;
                panel(g, x, 104, 36, 40, 0xFF0C1723, 0xFF3C5871);
                if (r.isEmpty()) continue;
                g.renderItem(r, x + 10, 108);
                long chance = num(r, 0);
                String n = chance >= 100 ? "×" + Math.max(1, Math.round(r.getCount() * (rate == 0 ? 1 : rate))) : Math.round(Math.min(100, chance * (rate == 0 ? 1 : rate))) + "%";
                g.drawCenteredString(font, n, x + 18, 130, chance >= 100 ? TEXT : BLUE);
                if (in(mx, my, x, 104, 36, 40)) tip = r;
            }
            g.drawString(font, "원정대 전투력", 198, 154, GOLD, false);
            String total = fmt(power) + " / " + fmt(need);
            g.drawString(font, total, 394 - font.width(total), 154, power >= need ? GREEN : power == 0 ? DIM : RED, false);
            g.fill(198, 166, 394, 172, 0xFF0A1520);
            g.fill(198, 166, 198 + (int) (196 * Math.min(1, power / (double) need)), 172, power >= need ? 0xFF5FBF74 : 0xFFD08A4A);
            g.drawString(font, power == 0 ? "펫을 골라 원정대를 꾸리세요" : "예상 성과  " + (rate >= 1.5 ? "대성공" : rate >= 1 ? "성공" : "부진") + " · 보상 " + Math.round(rate * 100) + "%", 198, 178, power == 0 ? DIM : rate >= 1 ? GREEN : RED, false);
            List<ItemStack> team = team();
            for (int i = 0; i < TEAM_MAX; i++) {
                int x = 198 + i * 40;
                boolean hover = in(mx, my, x, 194, 36, 46);
                panel(g, x, 194, 36, 46, hover && idle() && i < team.size() ? 0xFF3A2A2E : 0xFF0C1723, i < team.size() ? BLUE : 0xFF2F4558);
                if (i >= team.size()) { g.drawCenteredString(font, "+", x + 18, 213, DIM); continue; }
                g.renderItem(team.get(i), x + 10, 200);
                g.drawCenteredString(font, fmt(num(team.get(i), 1)), x + 18, 226, GOLD);
                if (hover) tipText = team.get(i).getHoverName().getString() + (idle() ? "§7 · 클릭하면 빼기" : "");
            }
            if (idle()) {
                button(g, "자동 편성", 198, 250, 94, 22, true, in(mx, my, 198, 250, 94, 22), 0xFF476276);
                button(g, "모두 빼기", 300, 250, 94, 22, !TEAM.isEmpty(), in(mx, my, 300, 250, 94, 22), 0xFF476276);
                button(g, "원정 시작 · " + time(num(a, 1) * 60000), 198, 286, 196, 32, !TEAM.isEmpty(), in(mx, my, 198, 286, 196, 32), GOLD);
            } else {
                long left = remaining(), all = Math.max(1, num(item(5), 2));
                boolean back = left <= 0;
                g.drawString(font, back ? "원정대가 돌아왔습니다!" : "돌아오기까지  " + time(left), 198, 250, back ? GREEN : TEXT, false);
                g.fill(198, 263, 394, 269, 0xFF0A1520);
                g.fill(198, 263, 198 + (int) (196 * (1 - left / (double) all)), 269, back ? 0xFF5FBF74 : BLUE);
                button(g, back ? "보상 받기" : recallSure ? "정말 부르기 (보상 없음)" : "원정대 불러들이기", 198, 286, 196, 32, true, in(mx, my, 198, 286, 196, 32), back ? GREEN : RED);
            }
            // ---- 펫
            panel(g, 410, 42, 200, 286, 0xFF142230, 0xFF2F4558);
            g.drawString(font, idle() ? "보낼 수 있는 펫" : "원정 중에는 바꿀 수 없습니다", 418, 51, idle() ? GOLD : DIM, false);
            if (idle()) {
                boolean none = true;
                for (int i = 0; i < PAGE; i++) {
                    ItemStack pet = item(PETS_AT + i);
                    int x = PX + 2 + i % 4 * 48, py = PY + i / 4 * 46;
                    boolean has = !pet.isEmpty(), picked = has && TEAM.containsKey((int) num(pet, 0)), hover = has && in(mx, my, x, py, 45, 43);
                    panel(g, x, py, 45, 43, picked ? 0xFF2A4A62 : hover ? 0xFF1B2E40 : 0xFF0F1B27, picked ? BLUE : 0xFF2A3A48);
                    if (!has) continue;
                    none = false;
                    g.renderItem(pet, x + 14, py + 3);
                    g.drawCenteredString(font, font.plainSubstrByWidth(pet.getHoverName().getString(), 42), x + 22, py + 21, TEXT);
                    g.drawCenteredString(font, fmt(num(pet, 1)), x + 22, py + 32, GOLD);
                    if (hover) tipText = pet.getHoverName().getString() + "§7 · " + lore(pet, 2) + " · 전투력 " + fmt(num(pet, 1));
                }
                if (none) { g.drawCenteredString(font, "창고에서 쉬는 펫이 없습니다", 510, 150, MUTED); g.drawCenteredString(font, "작업 배치를 먼저 해제하세요", 510, 164, DIM); }
                long page = num(item(6), 0), pages = num(item(6), 1);
                button(g, "이전", 418, 300, 50, 20, page > 1, in(mx, my, 418, 300, 50, 20), 0xFF476276);
                g.drawCenteredString(font, page + " / " + pages, 510, 306, MUTED);
                button(g, "다음", 552, 300, 50, 20, page < pages, in(mx, my, 552, 300, 50, 20), 0xFF476276);
            }
        } finally { g.pose().popPose(); }
        if (!tip.isEmpty()) g.renderTooltip(font, List.of(tip.getHoverName(), Component.literal(num(tip, 0) >= 100 ? "§7항상 가져옵니다" : "§b기본 확률 " + num(tip, 0) + "%")), java.util.Optional.empty(), mouseX, mouseY);
        else if (tipText != null) g.renderTooltip(font, Component.literal(tipText), mouseX, mouseY);
    }

    private List<ItemStack> team() {
        if (idle()) return new ArrayList<>(TEAM.values());
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < TEAM_MAX; i++) if (!item(PETS_AT + i).isEmpty()) out.add(item(PETS_AT + i));
        return out;
    }

    private boolean send(String command) {
        long now = System.currentTimeMillis();
        if (now - lastSend < 300 || minecraft == null || minecraft.getConnection() == null || !CraftScreen.allow()) return false;
        lastSend = now;
        minecraft.getConnection().sendCommand("pipilife camp " + command);
        return true;
    }
    private void sound() { if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f)); }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return true;
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        if (in(x, y, W - 32, 7, 22, 20)) { onClose(); return true; }
        if (!idle()) {
            if (in(x, y, 198, 286, 196, 32)) {
                sound();
                if (remaining() <= 0) send("claim");
                else if (recallSure) send("recall");
                else recallSure = true;
            } else recallSure = false;
            return true;
        }
        for (int i = 0; i < 5; i++) if (!item(i).isEmpty() && in(x, y, 10, 42 + i * 58, 170, 54)) { area = i; sound(); return true; }
        List<Integer> picked = new ArrayList<>(TEAM.keySet());
        for (int i = 0; i < picked.size(); i++) if (in(x, y, 198 + i * 40, 194, 36, 46)) { TEAM.remove(picked.get(i)); sound(); return true; }
        for (int i = 0; i < PAGE; i++) {
            ItemStack pet = item(PETS_AT + i);
            if (pet.isEmpty() || !in(x, y, PX + 2 + i % 4 * 48, PY + i / 4 * 46, 45, 43)) continue;
            int number = (int) num(pet, 0);
            if (TEAM.remove(number) == null && TEAM.size() < TEAM_MAX) TEAM.put(number, pet.copy());
            sound();
            return true;
        }
        if (in(x, y, 198, 250, 94, 22)) {   // strongest first: the server sorts the list by power
            for (int i = 0; i < PAGE && TEAM.size() < TEAM_MAX; i++) if (!item(PETS_AT + i).isEmpty()) TEAM.putIfAbsent((int) num(item(PETS_AT + i), 0), item(PETS_AT + i).copy());
            sound();
        } else if (in(x, y, 300, 250, 94, 22)) { TEAM.clear(); sound(); }
        else if (in(x, y, 198, 286, 196, 32) && !TEAM.isEmpty()) {
            sound();
            send("start " + Math.clamp(area, 0, 4) + " " + String.join(",", TEAM.keySet().stream().map(String::valueOf).toList()));
        } else {
            long page = num(item(6), 0), pages = num(item(6), 1);
            long to = in(x, y, 418, 300, 50, 20) ? page - 1 : in(x, y, 552, 300, 50, 20) ? page + 1 : 0;
            if (to >= 1 && to <= pages && send("page " + to)) { turning = true; sound(); }
        }
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) { return true; }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return true; }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE || minecraft != null && minecraft.options.keyInventory.matches(key, scan)) onClose();
        return true;
    }
}
