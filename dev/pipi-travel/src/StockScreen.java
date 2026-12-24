package dev.pipi.travel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * 지하 도박장 주식장: six companies, a candle chart as in a broker's app (1 / 5 / 15 / 30 minute candles or a line, moving averages of 5 and 20, cross hair,
 * wheel = zoom, drag = back in time) and buying / selling at the price on show. Red = up, blue = down. Server: PipiLife StockExchange; lines arrive through CasinoScreen.
 */
final class StockScreen extends Screen {
    private static final int W = 560, H = 300, TEXT = 0xffe6eef6, MUTED = 0xff9fb4ca, DIM = 0xff6d7f90, GOLD = 0xffe6c588, UP = 0xffff5a5a, DOWN = 0xff5aa2ff, SHORT = 0xfff2c14e, LONG = 0xffb57bee, MINE = 0xff6fe0b0;
    /** plot area of the chart */
    private static final int PX = 150, PY = 62, PW = 350, PH = 136;
    private static final int[] FRAMES = {1, 5, 15, 30};
    private static final String[] QUICK = {"+1", "+10", "+100", "최대", "전량", "지우기"};
    private static final int[] QX = {270, 302, 338, 380, 416, 452}, QW = {30, 34, 40, 34, 34, 42};
    /** every bar: open, high, low, close */
    private static final class Company { String name = "", risk = ""; int price, crisis; long count, paid; final List<int[]> bars = new ArrayList<>(); }
    private record View(List<int[]> all, int from, int to, int lo, int hi, double slot) {}

    private static final Company[] LIST = new Company[6];
    static { for (int i = 0; i < LIST.length; i++) LIST[i] = new Company(); }
    private static List<String> news = List.of();
    private static long next, msgAt, minutes;
    private static String msg = "";
    private static boolean good, line;               // good = the message says something was done; line = line chart
    private static int pick, frame;                  // frame = index of FRAMES
    private static double visible = 60;

    private String amount = "0";
    private double back;                             // candles the view is moved into the past
    private float scale = 1, left, top;

    StockScreen() { super(Component.literal("주식장")); msg = ""; }

    // ------------------------------------------------------------------ lines from the server
    static void stock(String[] p) {
        Company c = LIST[Integer.parseInt(p[1])];
        c.name = p[2]; c.risk = p[3]; c.price = Integer.parseInt(p[4]); c.crisis = Integer.parseInt(p[5]); c.count = Long.parseLong(p[6]); c.paid = Long.parseLong(p[7]);
    }
    private static int[] one(String text) { return Arrays.stream(text.split(",")).mapToInt(Integer::parseInt).toArray(); }
    static void bars(String[] p) { Company c = LIST[Integer.parseInt(p[1])]; c.bars.clear(); for (String b : p[2].split(";")) c.bars.add(one(b)); }
    static void bar(String[] p) { Company c = LIST[Integer.parseInt(p[1])]; c.bars.add(one(p[2])); while (c.bars.size() > 480) c.bars.removeFirst(); minutes = Long.parseLong(p[3]); }
    static void news(String text) { news = text.isEmpty() ? List.of() : List.of(text.split("\\|")); }
    static void clock(String[] p) { next = System.currentTimeMillis() + Integer.parseInt(p[1]) * 1000L; minutes = Long.parseLong(p[2]); }
    static void note(String text) { message(text); good = true; }
    static void message(String text) { good = false; msg = text; msgAt = System.currentTimeMillis(); }

    // ------------------------------------------------------------------ numbers
    private long count() { try { return amount.isEmpty() ? 0 : Long.parseLong(amount); } catch (NumberFormatException ex) { return 0; } }
    private void count(long v) { amount = Long.toString(Math.clamp(v, 0, Integer.MAX_VALUE)); }
    private static double change(Company c) { int n = c.bars.size(); return n < 2 ? 0 : (double) c.bars.get(n - 1)[3] / c.bars.get(Math.max(0, n - 11))[3] - 1; }
    private static String percent(double d) { return (d >= .0005 ? "▲" : d <= -.0005 ? "▼" : "") + "%.1f%%".formatted(Math.abs(d) * 100); }
    private static int tint(double d) { return d >= .0005 ? UP : d <= -.0005 ? DOWN : MUTED; }
    private boolean can(boolean buy) { Company c = LIST[pick]; return c.price > 0 && count() > 0 && (buy ? count() * c.price <= CasinoScreen.gold() : count() <= c.count); }
    private void trade(boolean buy) {
        if (!can(buy) || minecraft == null || minecraft.getConnection() == null) return;
        msg = "";
        minecraft.getConnection().sendCommand("pipilife casino " + (buy ? "buy " : "sell ") + pick + " " + count() + " " + LIST[pick].price);
    }
    /** Minute bars joined to candles of f minutes; the joints stay where they are when time goes on. */
    static List<int[]> candles(List<int[]> bars, int f, long minutes) {
        if (f == 1) return bars;
        List<int[]> out = new ArrayList<>();
        long group = Long.MIN_VALUE;
        for (int k = 0; k < bars.size(); k++) {
            int[] b = bars.get(k);
            long g = Math.floorDiv(minutes - (bars.size() - k), f);
            if (g != group) { out.add(b.clone()); group = g; continue; }
            int[] c = out.getLast();
            c[1] = Math.max(c[1], b[1]); c[2] = Math.min(c[2], b[2]); c[3] = b[3];
        }
        return out;
    }
    private View view() {
        List<int[]> all = candles(LIST[pick].bars, FRAMES[frame], minutes);
        int n = all.size(), show = (int) Math.round(visible);
        back = Math.clamp(back, 0, Math.max(0, n - Math.min(n, show)));
        int to = n - (int) Math.round(back), from = Math.max(0, to - show), lo = Integer.MAX_VALUE, hi = 0;
        for (int k = from; k < to; k++) { lo = Math.min(lo, all.get(k)[2]); hi = Math.max(hi, all.get(k)[1]); }
        int room = Math.max(1, (hi - lo) / 14);
        return new View(all, from, to, Math.max(0, lo - room), hi + room, (double) PW / show);
    }
    private static int y(View v, double price) { return PY + PH - (int) Math.round((price - v.lo) / Math.max(1, v.hi - v.lo) * PH); }
    private static int x(View v, int k) { return PX + (int) Math.floor((k - v.from) * v.slot); }

    // ------------------------------------------------------------------ drawing
    @Override protected void init() {
        scale = Math.max(.01f, Math.min(1.6f, Math.min((width - 12f) / W, (height - 12f) / H)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) {}
    private void right(GuiGraphics g, String s, int x, int y, int color) { g.drawString(font, s, x - font.width(s), y, color, false); }
    private int text(GuiGraphics g, String s, int x, int y, int color) { g.drawString(font, s, x, y, color, false); return x + font.width(s); }
    private static String money(long v) { return CasinoScreen.money(v); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        g.fill(0, 0, width, height, 0x90081019);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        g.fill(0, 0, W, H, 0xff2c3b4c);
        g.fillGradient(1, 1, W - 1, H - 1, 0xff111a25, 0xff0a1119);
        g.fillGradient(1, 1, W - 1, 24, 0xff1b3140, 0xff101e2a);
        g.fill(1, 24, W - 1, 25, 0xffa78c59);
        g.drawString(font, "주식장", 10, 9, GOLD, false);
        g.drawString(font, "다음 가격까지 " + Math.max(0, (next - System.currentTimeMillis() + 999) / 1000) + "초", 50, 9, MUTED, false);
        right(g, money(CasinoScreen.gold()) + " 골드", W - 32, 9, GOLD);
        CasinoScreen.button(g, font, W - 24, 4, 18, 17, "×", true, false, x, y);
        for (int i = 0; i < LIST.length; i++) row(g, i, x, y);
        news(g);
        if (!LIST[pick].bars.isEmpty()) { chart(g, LIST[pick], x, y); order(g, LIST[pick], x, y); }
        g.pose().popPose();
    }
    private void row(GuiGraphics g, int i, double mx, double my) {
        Company c = LIST[i];
        int y = 30 + i * 28;
        boolean sel = i == pick, over = CasinoScreen.hit(mx, my, 8, y, 132, 26);
        CasinoScreen.panel(g, 8, y, 132, 26, sel ? 0xfff0d59a : c.crisis > 0 ? 0xffb0403c : over ? 0xff6f8dab : 0xff2c3b4c);
        if (sel) g.fill(9, y + 1, 139, y + 25, 0x30c09040);
        g.drawString(font, c.name, 13, y + 4, TEXT, false);
        right(g, money(c.price), 135, y + 4, tint(change(c)));
        g.drawString(font, c.crisis > 0 ? "상폐 위기 " + c.crisis + "분" : c.count > 0 ? money(c.count) + "주" : c.risk, 13, y + 15, c.crisis > 0 ? UP : c.count > 0 ? MINE : DIM, false);
        right(g, percent(change(c)), 135, y + 15, tint(change(c)));
    }
    private void news(GuiGraphics g) {
        g.drawString(font, "주식 소식", 10, 203, GOLD, false);
        int y = 215;
        if (news.isEmpty()) g.drawString(font, "아직 소식이 없어요", 10, y, MUTED, false);
        for (int i = 0; i < news.size() && y < H - 12; i++) {
            String rest = news.get(i);
            while (!rest.isEmpty() && y < H - 12) {
                String part = font.plainSubstrByWidth(rest, 128);
                if (part.isEmpty()) break;
                int cut = part.length() < rest.length() ? part.lastIndexOf(' ') : -1;
                if (cut > 0) part = part.substring(0, cut);
                g.drawString(font, part, 10, y, i == 0 ? TEXT : DIM, false);
                rest = rest.substring(part.length()).strip();
                y += 10;
            }
            y += 4;
        }
    }

    private void chart(GuiGraphics g, Company c, double mx, double my) {
        int at = text(g, c.name, 148, 31, TEXT);
        at = text(g, money(c.price), at + 8, 31, tint(change(c)));
        text(g, percent(change(c)) + " (10분)", at + 6, 31, tint(change(c)));
        for (int i = 0; i < FRAMES.length; i++) CasinoScreen.button(g, font, 380 + i * 34, 27, 32, 15, FRAMES[i] + "분", true, frame == i, mx, my);
        CasinoScreen.button(g, font, 520, 27, 32, 15, line ? "선" : "봉", true, false, mx, my);
        g.fill(146, 45, 552, 214, 0xff2c3b4c);
        g.fill(147, 46, 551, 213, 0xff0b1118);

        View v = view();
        int body = Math.max(1, (int) Math.floor(v.slot * .72));
        // scale on the right, about five round prices
        long raw = Math.max(1, (v.hi - v.lo) / 5), ten = 1;
        while (ten * 10 <= raw) ten *= 10;
        long step = raw >= ten * 5 ? ten * 5 : raw >= ten * 2 ? ten * 2 : ten;
        for (long p = (v.lo / step + 1) * step; p < v.hi; p += step) { int py = y(v, p); g.fill(PX, py, PX + PW, py + 1, 0xff18232f); g.drawString(font, money(p), PX + PW + 5, py - 4, DIM, false); }
        // time below, counted back from now
        int every = Math.max(1, (int) Math.ceil(70 / v.slot)), end = v.all.size() - 1;
        for (int k = end; k >= v.from; k -= every) if (k < v.to) {
            int cx = x(v, k) + body / 2;
            g.fill(cx, PY, cx + 1, PY + PH, 0xff18232f);
            String when = ago((long) (end - k) * FRAMES[frame]);
            g.drawString(font, when, Math.clamp(cx - font.width(when) / 2, PX - 2, PX + PW - font.width(when)), PY + PH + 5, DIM, false);
        }
        int before = Integer.MIN_VALUE;
        for (int k = v.from; k < v.to; k++) {
            int[] b = v.all.get(k);
            int cx = x(v, k), color = b[3] >= b[0] ? UP : DOWN, a = y(v, b[0]), z = y(v, b[3]);
            if (line) {
                g.fill(cx, z, (int) Math.max(cx + 1, x(v, k + 1)), PY + PH, 0x283f8fd0);
                g.fill(cx, before == Integer.MIN_VALUE ? z : Math.min(z, before), (int) Math.max(cx + 1, x(v, k + 1)), (before == Integer.MIN_VALUE ? z : Math.max(z, before)) + 1, 0xff62b4f5);
                before = z;
            } else {
                int mid = cx + body / 2;
                g.fill(mid, y(v, b[1]), mid + 1, y(v, b[2]) + 1, color);
                g.fill(cx, Math.min(a, z), cx + body, Math.max(a, z) + 1, color);
            }
        }
        average(g, v, 5, SHORT);
        average(g, v, 20, LONG);
        if (c.count > 0) level(g, v, (double) c.paid / c.count, MINE, "내 평균");
        level(g, v, c.price, tint(change(c)) == MUTED ? GOLD : tint(change(c)), money(c.price));

        int over = mx >= PX && mx < PX + PW && my >= PY && my < PY + PH ? v.from + (int) ((mx - PX) / v.slot) : -1;
        int[] b = v.all.get(over >= v.from && over < v.to ? over : v.to - 1);
        int color = b[3] >= b[0] ? UP : DOWN;
        at = text(g, "시", 152, 50, DIM); at = text(g, money(b[0]), at + 2, 50, color); at = text(g, "고", at + 7, 50, DIM); at = text(g, money(b[1]), at + 2, 50, color);
        at = text(g, "저", at + 7, 50, DIM); at = text(g, money(b[2]), at + 2, 50, color); at = text(g, "종", at + 7, 50, DIM); at = text(g, money(b[3]), at + 2, 50, color);
        right(g, "20평균", 547, 50, LONG); right(g, "5평균", 547 - font.width("20평균") - 6, 50, SHORT);
        if (over >= 0) {                                                  // cross hair with its price and time
            int cy = (int) my, cx = over < v.to ? x(v, over) + body / 2 : (int) mx;
            for (int q = PX; q < PX + PW; q += 4) g.fill(q, cy, q + 2, cy + 1, 0xff8fa3b8);
            for (int q = PY; q < PY + PH; q += 4) g.fill(cx, q, cx + 1, q + 2, 0xff8fa3b8);
            tag(g, money(Math.round(v.lo + (PY + PH - my) / PH * (v.hi - v.lo))), cy, 0xff3d5369, TEXT);
            if (over < v.to) { String when = ago((long) (end - over) * FRAMES[frame]); int w = font.width(when) + 6, tx = Math.clamp(cx - w / 2, PX - 2, PX + PW - w); g.fill(tx, PY + PH + 3, tx + w, PY + PH + 14, 0xff3d5369); g.drawString(font, when, tx + 3, PY + PH + 5, TEXT, false); }
        }
    }
    private static String ago(long m) { return m <= 0 ? "지금" : m < 60 ? m + "분 전" : m / 60 + "시간" + (m % 60 > 0 ? " " + m % 60 + "분" : "") + " 전"; }
    private void tag(GuiGraphics g, String s, int y, int back, int color) { int ty = Math.clamp(y, PY - 4, PY + PH); g.fill(PX + PW + 1, ty - 6, 551, ty + 6, back); g.drawString(font, s, PX + PW + 5, ty - 4, color, false); }
    /** A dashed line at a price with a tag on the scale. */
    private void level(GuiGraphics g, View v, double price, int color, String label) {
        int py = y(v, price);
        if (py < PY || py > PY + PH) return;
        for (int q = PX; q < PX + PW; q += 6) g.fill(q, py, q + 3, py + 1, color);
        tag(g, label, py, color, 0xff0b1118);
    }
    private void average(GuiGraphics g, View v, int n, int color) {
        int before = Integer.MIN_VALUE;
        for (int k = Math.max(v.from, n - 1); k < v.to; k++) {
            double sum = 0;
            for (int q = 0; q < n; q++) sum += v.all.get(k - q)[3];
            int py = Math.clamp(y(v, sum / n), PY, PY + PH), cx = x(v, k), nx = Math.max(cx + 1, x(v, k + 1));
            g.fill(cx, before == Integer.MIN_VALUE ? py : Math.min(py, before), cx + 1, (before == Integer.MIN_VALUE ? py : Math.max(py, before)) + 1, color);
            g.fill(cx, py, nx, py + 1, color);
            before = py;
        }
    }

    private void order(GuiGraphics g, Company c, double mx, double my) {
        if (c.count > 0) {
            long worth = c.count * c.price, gain = worth - c.paid;
            int at = text(g, "내 주식 " + money(c.count) + "주", 148, 220, MINE);
            at = text(g, "평균 " + money(Math.round((double) c.paid / c.count)), at + 10, 220, MUTED);
            text(g, "가치 " + money(worth), at + 10, 220, TEXT);
            right(g, (gain >= 0 ? "+" : "-") + money(Math.abs(gain)) + (c.paid > 0 ? " (" + percent((double) gain / c.paid) + ")" : ""), 552, 220, gain >= 0 ? UP : DOWN);
        } else g.drawString(font, c.crisis > 0 ? "곧 사라지거나 2배가 돼요. 반반이에요!" : "아직 가진 주식이 없어요", 148, 220, c.crisis > 0 ? UP : MUTED, false);
        CasinoScreen.panel(g, 146, 233, 118, 20, 0xffa78c59);
        g.drawString(font, "수량", 152, 239, MUTED, false);
        right(g, money(count()) + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : " "), 260, 239, GOLD);
        for (int i = 0; i < QUICK.length; i++) CasinoScreen.button(g, font, QX[i], 233, QW[i], 20, QUICK[i], true, false, mx, my);
        boolean told = !msg.isEmpty() && System.currentTimeMillis() - msgAt < 4000;
        g.drawString(font, told ? font.plainSubstrByWidth(msg, 400) : "합계 " + money(count() * c.price) + " 골드", 148, 259, told ? good ? MINE : UP : TEXT, false);
        side(g, 146, "사기", can(true), 0xffb03a3a, 0xff5a1c1c, mx, my);
        side(g, 352, "팔기", can(false), 0xff3a6cb0, 0xff1c335a, mx, my);
    }
    private void side(GuiGraphics g, int x, String label, boolean on, int a, int b, double mx, double my) {
        boolean over = on && CasinoScreen.hit(mx, my, x, 272, 200, 20);
        g.fill(x, 272, x + 200, 292, over ? 0xfff0d59a : on ? a : 0xff2c3b4c);
        g.fillGradient(x + 1, 273, x + 199, 291, on ? a : 0xff16202b, on ? b : 0xff10181f);
        g.drawCenteredString(font, label, x + 100, 278, on ? 0xffffffff : 0xff5d6d7e);
    }

    // ------------------------------------------------------------------ input
    @Override public boolean mouseClicked(double mouseX, double mouseY, int b) {
        if (b != 0) return true;
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        if (CasinoScreen.hit(x, y, W - 24, 4, 18, 17)) { onClose(); return true; }
        for (int i = 0; i < LIST.length; i++) if (CasinoScreen.hit(x, y, 8, 30 + i * 28, 132, 26)) { if (pick != i) { pick = i; amount = "0"; msg = ""; back = 0; } return true; }
        for (int i = 0; i < FRAMES.length; i++) if (CasinoScreen.hit(x, y, 380 + i * 34, 27, 32, 15)) { frame = i; back = 0; return true; }
        if (CasinoScreen.hit(x, y, 520, 27, 32, 15)) { line = !line; return true; }
        Company c = LIST[pick];
        for (int i = 0; i < QUICK.length; i++) if (CasinoScreen.hit(x, y, QX[i], 233, QW[i], 20))
            count(switch (i) { case 0 -> count() + 1; case 1 -> count() + 10; case 2 -> count() + 100; case 3 -> CasinoScreen.gold() / Math.max(1, c.price); case 4 -> c.count; default -> 0; });
        if (CasinoScreen.hit(x, y, 146, 272, 200, 20)) trade(true);
        else if (CasinoScreen.hit(x, y, 352, 272, 200, 20)) trade(false);
        return true;
    }
    private boolean onChart(double mouseX, double mouseY) { return CasinoScreen.hit((mouseX - left) / scale, (mouseY - top) / scale, 146, 45, 406, 169); }
    @Override public boolean mouseDragged(double mouseX, double mouseY, int b, double dx, double dy) {
        if (b == 0 && onChart(mouseX, mouseY)) back = Math.max(0, back + dx / scale / (PW / visible));
        return true;
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double sx, double sy) {
        if (onChart(mouseX, mouseY) && sy != 0) visible = Math.clamp(visible * (sy > 0 ? .85 : 1 / .85), 15, 175);
        return true;
    }
    @Override public boolean charTyped(char ch, int mods) {
        if (ch >= '0' && ch <= '9' && amount.length() < 9) amount = amount.equals("0") ? String.valueOf(ch) : amount + ch;
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE || minecraft != null && minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !amount.isEmpty()) amount = amount.substring(0, amount.length() - 1);
        return true;
    }
}
