package dev.pipi.travel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import org.lwjgl.glfw.GLFW;

/**
 * 지하 도박장: betting window for 광물 슬롯 and 닭 도박, and the door to StockScreen (server: PipiLife Casino, which draws every result; the reels here only show it).
 * Hidden chat lines "PIPI_CASINO:" open | gold | msg | spin | round | stock..., see Casino.java and StockExchange.java. Commands: pipilife casino spin n | cock i n | buy / sell i n price
 */
final class CasinoScreen extends Screen {
    private static final String P = "PIPI_CASINO:";
    private static final int W = 440, H = 238;
    private static final int TEXT = 0xffe6eef6, MUTED = 0xff9fb4ca, GOLD = 0xffe6c588, RED = 0xffff7a7a, GREEN = 0xff82d99a;
    private static final Item[] SYMBOLS = {Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT, Items.COPPER_INGOT, Items.COAL};
    private static final int[] PAY = {100, 25, 10, 5, 3, 2};
    private static final String[] CHANCE = {"0.1%", "0.4%", "1%", "3%", "5%", "20%"};
    private static final int[] STOP = {1200, 1900, 2700};          // ms, same moments as the machine in the hall
    private static final String[] QUICK = {"+1천", "+1만", "+10만", "+100만", "2배", "전부", "지우기"};
    private static final int[] QX = {166, 203, 240, 282, 330, 362, 394}, QW = {35, 35, 40, 46, 30, 30, 38};

    private static final String[] STATS = {"체력", "공격", "방어", "공격속도", "치명타확률"};
    /** pay in hundredths; a stat of -1 is hidden */
    private record Option(String name, int pay, long pot, int[] stats) {
        String times() { return pay % 100 == 0 ? pay / 100 + "배" : "%.2f배".formatted(pay / 100.0); }
    }
    private static final class Table { String phase = "rest"; long until; List<Option> options = List.of(); int mine = -1, winner = -1; long bet; }

    private static long gold, stakeSpin, winSpin, spinAt, msgAt;
    private static int[] show = {0, 1, 2};
    private static String msg = "";
    private static final Map<String, Table> TABLES = new HashMap<>();

    private final String game;
    private String amount = "0";         // of this window only: every game starts from nothing
    private int pick = -1;
    private float scale = 1, left, top;

    CasinoScreen(String game) { super(Component.literal("지하 도박장")); this.game = game; }

    // ------------------------------------------------------------------ network
    static void receive(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        if (!text.startsWith(P)) return;
        event.setCanceled(true);
        try { process(text.substring(P.length())); } catch (RuntimeException broken) { com.mojang.logging.LogUtils.getLogger().warn("[PipiTravel] casino message failed: {}", broken.toString()); }
    }
    static void process(String text) {
        Minecraft mc = Minecraft.getInstance();
        String[] p = text.split(":", -1);
        switch (p[0]) {
            case "open" -> { msg = ""; if (mc.screen == null || mc.screen instanceof CasinoScreen || mc.screen instanceof StockScreen) mc.setScreen(p[1].equals("stock") ? new StockScreen() : new CasinoScreen(p[1])); }
            case "stock" -> StockScreen.stock(p);
            case "note" -> StockScreen.note(text.substring(5));
            case "stocknews" -> StockScreen.news(text.substring(10));
            case "stockclock" -> StockScreen.clock(p);
            case "bars" -> StockScreen.bars(p);
            case "bar" -> StockScreen.bar(p);
            case "gold" -> gold = Long.parseLong(p[1]);
            case "msg" -> { msg = text.substring(4); msgAt = System.currentTimeMillis(); StockScreen.message(msg); }
            case "spin" -> {
                String[] s = p[1].split(",");
                show = new int[]{Integer.parseInt(s[0]), Integer.parseInt(s[1]), Integer.parseInt(s[2])};
                winSpin = Long.parseLong(p[2]); stakeSpin = Long.parseLong(p[3]); spinAt = System.currentTimeMillis(); msg = "";
            }
            case "round" -> {
                Table t = new Table();
                t.phase = p[2];
                t.until = System.currentTimeMillis() + Integer.parseInt(p[3]) * 1000L;
                List<Option> list = new ArrayList<>();
                for (String o : p[4].split(";")) { String[] q = o.split("~"); list.add(new Option(q[0], Integer.parseInt(q[1]), Long.parseLong(q[2]), java.util.Arrays.stream(q[3].split(",")).mapToInt(Integer::parseInt).toArray())); }
                t.options = list;
                t.mine = Integer.parseInt(p[5]); t.bet = Long.parseLong(p[6]); t.winner = Integer.parseInt(p[7]);
                TABLES.put(p[1], t);
                if (mc.screen instanceof CasinoScreen c && c.game.equals(p[1])) {
                    if (t.phase.equals("run")) mc.setScreen(null);       // out of the way: watch it
                    else if (t.phase.equals("bet") && t.mine < 0 && c.pick >= list.size()) c.pick = -1;
                }
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ helpers
    static long gold() { return gold; }
    static void panel(GuiGraphics g, int x, int y, int w, int h, int edge) {
        g.fill(x, y, x + w, y + h, edge);
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xff1a2a3a, 0xff0c1721);
    }
    static boolean hit(double x, double y, int bx, int by, int w, int h) { return x >= bx && y >= by && x < bx + w && y < by + h; }
    static void button(GuiGraphics g, net.minecraft.client.gui.Font font, int x, int y, int w, int h, String label, boolean enabled, boolean main, double mx, double my) {
        boolean over = enabled && hit(mx, my, x, y, w, h);
        panel(g, x, y, w, h, over ? 0xfff0d59a : enabled && main ? 0xffa78c59 : 0xff3d5369);
        if (enabled && main) g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, over ? 0xff7a5a24 : 0xff5c431b, 0xff33240e);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, enabled ? TEXT : 0xff5d6d7e);
    }
    private static void icon(GuiGraphics g, ItemStack stack, float x, float y, float size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size, size, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }
    private static ItemStack model(String id) { return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("pipifacilities", id))); }
    static String money(long v) { return "%,d".formatted(v); }
    private long bet() { try { return amount.isEmpty() ? 0 : Long.parseLong(amount); } catch (NumberFormatException ex) { return 0; } }
    private void bet(long v) { amount = Long.toString(Math.clamp(v, 0, Math.min(Math.max(gold, 0), Integer.MAX_VALUE))); }
    private boolean spinning() { return System.currentTimeMillis() - spinAt < STOP[2] + 250; }
    private Table table() { return TABLES.getOrDefault(game, new Table()); }

    private boolean ready() {
        if (bet() < 1 || bet() > gold) return false;
        if (game.equals("slot")) return !spinning();
        Table t = table();
        return t.phase.equals("bet") && t.mine < 0 && pick >= 0 && pick < t.options.size() && t.until > System.currentTimeMillis();
    }
    private void act() {
        if (!ready() || minecraft == null || minecraft.getConnection() == null) return;
        minecraft.getConnection().sendCommand("pipilife casino " + (game.equals("slot") ? "spin " : game + " " + pick + " ") + bet());
    }

    // ------------------------------------------------------------------ drawing
    @Override protected void init() {
        scale = Math.max(.01f, Math.min(1.6f, Math.min((width - 18f) / W, (height - 18f) / H)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) {}

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        g.fill(0, 0, width, height, game.equals("slot") ? 0xa0081019 : 0x80081019);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        g.fill(0, 0, W, H, 0xff4a3420);
        g.fillGradient(1, 1, W - 1, H - 1, 0xff131d29, 0xff0a121b);
        g.fillGradient(1, 1, W - 1, 24, 0xff5a1a22, 0xff321016);
        g.fill(1, 24, W - 1, 25, 0xffa78c59);
        g.drawString(font, "지하 도박장", 10, 9, GOLD, false);
        g.drawString(font, game.equals("slot") ? "광물 슬롯" : "닭 도박", 74, 9, TEXT, false);
        String have = money(gold) + " 골드";
        g.drawString(font, have, W - 32 - font.width(have), 9, GOLD, false);
        button(g, font, W - 24, 4, 18, 17, "×", true, false, x, y);
        if (game.equals("slot")) slot(g); else cock(g, x, y);
        betBar(g, x, y);
        g.pose().popPose();
    }

    private void slot(GuiGraphics g) {
        long at = System.currentTimeMillis() - spinAt;
        panel(g, 10, 32, 250, 128, 0xffa78c59);
        g.fillGradient(11, 33, 259, 159, 0xff7a1c26, 0xff3c0e14);
        for (int r = 0; r < 3; r++) {
            int bx = 20 + r * 78;
            g.fill(bx, 42, bx + 74, 134, 0xffe2b23c);
            g.fillGradient(bx + 2, 44, bx + 72, 132, 0xffd9d0bb, 0xfff7f1e2);
            boolean moving = at >= 0 && at < STOP[r];
            g.enableScissor((int) (left + (bx + 2) * scale), (int) (top + 44 * scale), (int) (left + (bx + 72) * scale), (int) (top + 132 * scale));
            if (moving) {
                double pos = at / 70.0 + r * 2, frac = pos - Math.floor(pos);
                for (int k = -1; k <= 1; k++) icon(g, new ItemStack(SYMBOLS[Math.floorMod((int) Math.floor(pos) * 5 - k * 5 + r, 6)]), bx + 13, (float) (64 + (k + frac) * 56), 3);
            } else icon(g, new ItemStack(SYMBOLS[show[r]]), bx + 13, 64, 3);
            g.disableScissor();
            g.fillGradient(bx + 2, 44, bx + 72, 56, 0x70302010, 0x00302010);
            g.fillGradient(bx + 2, 120, bx + 72, 132, 0x00302010, 0x70302010);
        }
        boolean played = stakeSpin > 0;
        String line = !played ? "같은 광물 3개가 나오면 이겨요" : spinning() ? "돌아가는 중..." : winSpin > 0 ? "+" + money(winSpin) + " 골드!" : "꽝! 다음 기회에";
        g.drawCenteredString(font, line, 135, 143, !played || spinning() ? TEXT : winSpin > 0 ? 0xffffe08a : 0xffd9a0a0);
        panel(g, 268, 32, 162, 128, 0xff3d5369);
        for (int i = 0; i < PAY.length; i++) {
            int ly = 36 + i * 20;
            boolean won = played && !spinning() && winSpin > 0 && show[0] == i;
            if (won) g.fill(270, ly, 428, ly + 19, 0x60e2b23c);
            for (int k = 0; k < 3; k++) icon(g, new ItemStack(SYMBOLS[i]), 274 + k * 16, ly + 1, 1);
            String pay = PAY[i] + "배";
            g.drawString(font, pay, 368 - font.width(pay), ly + 6, GOLD, false);
            g.drawString(font, CHANCE[i], 424 - font.width(CHANCE[i]), ly + 6, MUTED, false);
        }
    }

    private String clock(Table t) {
        long s = Math.max(0, (t.until - System.currentTimeMillis() + 999) / 1000);
        return t.phase.equals("bet") ? "베팅 마감까지 " + s + "초" : t.phase.equals("run") ? "진행 중 · 밖에서 구경하세요!" : t.winner >= 0 && t.winner < t.options.size() ? t.options.get(t.winner).name() + " 승리! 곧 다음 판이 열려요" : "준비 중";
    }

    private void cock(GuiGraphics g, double mx, double my) {
        Table t = table();
        g.drawString(font, clock(t), 12, 31, t.phase.equals("bet") ? GREEN : GOLD, false);
        String hint = "? 는 싸움이 끝나면 공개돼요";
        g.drawString(font, hint, W - 12 - font.width(hint), 31, MUTED, false);
        for (int i = 0; i < t.options.size() && i < 2; i++) {
            Option o = t.options.get(i);
            int bx = 10 + i * 214, tint = i == 0 ? 0xffc8402e : 0xff3f74d0;
            boolean mine = t.mine == i, sel = t.mine < 0 && pick == i, over = t.mine < 0 && hit(mx, my, bx, 43, 206, 118);
            panel(g, bx, 43, 206, 118, mine ? GREEN : sel ? 0xfff0d59a : over ? 0xff8fb0cf : tint);
            g.fillGradient(bx + 1, 44, bx + 205, 160, (tint & 0xffffff) | (sel || mine ? 0x90000000 : 0x48000000), 0x20000000);
            g.drawString(font, o.name(), bx + 8, 50, TEXT, false);
            g.drawString(font, o.times(), bx + 34, 50, GOLD, false);
            icon(g, model(i == 0 ? "fx_casino_cock_red" : "fx_casino_cock_blue"), bx + 6, 64, 4);
            if (o.pot() > 0) { g.drawString(font, "모인 돈", bx + 8, 134, MUTED, false); g.drawString(font, money(o.pot()), bx + 8, 146, mine ? GREEN : TEXT, false); }
            for (int k = 0; k < STATS.length; k++) {
                int v = o.stats()[k], ly = 50 + k * 21;
                g.drawString(font, STATS[k], bx + 74, ly + 4, v < 0 ? 0xff6d7f90 : TEXT, false);
                g.fill(bx + 121, ly + 3, bx + 173, ly + 13, 0xff0b131b);
                if (v < 0) g.drawCenteredString(font, "?", bx + 147, ly + 4, 0xff6d7f90);
                else for (int c = 0; c < v; c++) g.fill(bx + 122 + c * 5, ly + 4, bx + 126 + c * 5, ly + 12, v >= 8 ? 0xffe2b23c : v >= 4 ? 0xff6fbf86 : 0xffc06a5a);
                String value = k == 4 ? v * 5 + "%" : Integer.toString(v);       // 치명타확률 reads as a chance (CockFight.shown)
                if (v >= 0) g.drawString(font, value, bx + 202 - font.width(value), ly + 4, GOLD, false);
            }
        }
    }

    private void betBar(GuiGraphics g, double x, double y) {
        g.fill(10, 167, W - 10, 168, 0xff3d5369);
        panel(g, 10, 173, 150, 22, 0xffa78c59);
        g.drawString(font, "걸 골드", 16, 180, MUTED, false);
        String shown = money(bet()) + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : " ");
        g.drawString(font, shown, 156 - font.width(shown), 180, bet() > gold ? RED : GOLD, false);
        for (int i = 0; i < QUICK.length; i++) button(g, font, QX[i], 173, QW[i], 22, QUICK[i], true, false, x, y);
        Table t = table();
        String info; int color = MUTED;
        if (!msg.isEmpty() && System.currentTimeMillis() - msgAt < 4000) { info = msg; color = RED; }
        else if (!game.equals("slot") && t.mine >= 0 && t.mine < t.options.size()) { info = t.options.get(t.mine).name() + "에 " + money(t.bet) + " 골드를 걸었어요"; color = GREEN; }
        else if (bet() > gold) { info = "가진 골드보다 많아요"; color = RED; }
        else if (!game.equals("slot") && pick >= 0 && pick < t.options.size()) { info = "이기면 " + money(Math.max(bet(), bet() * t.options.get(pick).pay() / 100)) + " 골드"; color = GOLD; }
        else info = game.equals("slot") ? "숫자 키로 금액을 바로 적을 수 있어요" : "먼저 닭을 고르세요";
        g.drawString(font, info, 12, 212, color, false);
        button(g, font, 316, 202, 114, 28, game.equals("slot") ? spinning() ? "돌아가는 중" : "당기기" : t.mine >= 0 ? "걸었어요" : "걸기", ready(), true, x, y);
    }

    // ------------------------------------------------------------------ input
    @Override public boolean mouseClicked(double mouseX, double mouseY, int b) {
        if (b != 0) return true;
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        if (hit(x, y, W - 24, 4, 18, 17)) { onClose(); return true; }
        if (hit(x, y, 316, 202, 114, 28)) { act(); return true; }
        for (int i = 0; i < QUICK.length; i++) if (hit(x, y, QX[i], 173, QW[i], 22)) {
            bet(switch (i) { case 0 -> bet() + 1_000; case 1 -> bet() + 10_000; case 2 -> bet() + 100_000; case 3 -> bet() + 1_000_000; case 4 -> bet() * 2; case 5 -> gold; default -> 0; });
            return true;
        }
        Table t = table();
        if (t.mine >= 0) return true;
        if (game.equals("cock")) for (int i = 0; i < 2; i++) if (hit(x, y, 10 + i * 214, 43, 206, 118)) pick = i;
        return true;
    }
    @Override public boolean charTyped(char c, int mods) {
        if (c >= '0' && c <= '9' && amount.length() < 10) amount = amount.equals("0") ? String.valueOf(c) : amount + c;
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE || minecraft != null && minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        if (key == GLFW.GLFW_KEY_BACKSPACE) { if (!amount.isEmpty()) amount = amount.substring(0, amount.length() - 1); }
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) act();
        return true;
    }
}
