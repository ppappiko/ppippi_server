package dev.pipi.travel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * 파티 창 (P): the party members as cards (class, leader star, HP, online, where they are and how far), leader tools
 * (위임 / 강퇴), 파티 나가기 / 파티 만들기, a toggle for the small party list on the left of the HUD, and 닉네임 검색 초대:
 * type a name (any online player, any region), pick a suggestion or press Enter / 초대.
 * Same look as the other PipiTravel windows (ResearchScreen colours). Data: PartyHud.members (PIPI_PARTY from PipiLife).
 * Layout rule: every text is clipped to its own column so nothing runs into the buttons or the panel borders.
 */
final class PartyScreen extends Screen {
    private static final int WIDTH = 560, HEIGHT = 324;
    private static final int TEXT = 0xFFE7EEF6, MUTED = 0xFF9AAEC3, BLUE = 0xFF87BEE8, GOLD = 0xFFE5BB7C, RED = 0xFFE57373, DIM = 0xFF54677A;
    private static final int CARD_X = 18, CARD_Y = 70, CARD_W = 350, CARD_H = 52, CARD_GAP = 6, SIDE_X = 382, SIDE_W = 160;
    private static final int LIST_H = 4 * CARD_H + 3 * CARD_GAP;   // 226: cards and side panel end at y 296
    private static final int BTN_W = 52;                            // 위임 / 강퇴 column on a card
    // invite search (side panel)
    private static final int FIELD_X = SIDE_X + 10, FIELD_Y = CARD_Y + 26, FIELD_W = SIDE_W - 20 - 40, FIELD_H = 18;
    private static final int INV_X = FIELD_X + FIELD_W + 4, INV_W = 36, SUG_Y = FIELD_Y + FIELD_H + 4, SUG_H = 14, SUG_MAX = 4;
    private float scale, originX, originY;
    private String query = "";
    private boolean focused;
    private long opened = System.currentTimeMillis();

    PartyScreen() { super(Component.literal("파티")); }

    @Override protected void init() {
        scale = Math.max(.01f, Math.min((width - 12f) / WIDTH, (height - 12f) / HEIGHT));
        originX = (width - WIDTH * scale) / 2;
        originY = (height - HEIGHT * scale) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) { }

    private String me() { var p = Minecraft.getInstance().player; return p == null ? "" : p.getGameProfile().getName(); }
    private boolean iLead(List<PartyHud.Member> ms) { for (PartyHud.Member m : ms) if (m.leader() && m.name().equals(me())) return true; return false; }

    /** Text cut to fit maxW pixels (with … when cut). */
    private String fit(String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        return font.plainSubstrByWidth(s, Math.max(0, maxW - font.width("…"))) + "…";
    }

    /** Online players matching the query (not me, not already in the party), up to SUG_MAX. */
    private List<String> suggestions() {
        List<String> out = new ArrayList<>();
        var conn = Minecraft.getInstance().getConnection();
        if (conn == null) return out;
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<String> inParty = PartyHud.members.stream().map(PartyHud.Member::name).toList();
        for (var info : conn.getOnlinePlayers()) {
            String n = info.getProfile().getName();
            if (n.equals(me()) || inParty.contains(n)) continue;
            if (!q.isEmpty() && !n.toLowerCase(Locale.ROOT).contains(q) && !Nicks.of(n).toLowerCase(Locale.ROOT).contains(q)) continue;   // 아이디나 닉네임으로 검색
            out.add(n);
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out.size() > SUG_MAX ? out.subList(0, SUG_MAX) : out;
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        double x = (mouseX - originX) / scale, y = (mouseY - originY) / scale;
        List<PartyHud.Member> ms = PartyHud.members;
        boolean lead = iLead(ms), full = ms.size() >= 4;
        g.fill(0, 0, width, height, 0xBD070D16);
        g.pose().pushPose();
        g.pose().translate(originX, originY, 0);
        g.pose().scale(scale, scale, 1);
        panel(g, 0, 0, WIDTH, HEIGHT, 0xFF101B27, 0xFF3B5770);
        g.fillGradient(1, 1, WIDTH - 1, 57, 0xFF273E53, 0xFF162534);
        g.fill(20, 15, 23, 44, BLUE);
        g.drawString(font, "삐삐서버   /   모험", 32, 14, BLUE, false);
        g.drawString(font, "파티" + (ms.isEmpty() ? "" : "   §7" + ms.size() + " / 4"), 32, 31, TEXT, false);
        button(g, WIDTH - 41, 15, 23, 24, "×", inside(x, y, WIDTH - 41, 15, 23, 24), true);

        // ---- member cards ----
        if (ms.isEmpty()) {
            panel(g, CARD_X, CARD_Y, CARD_W, LIST_H, 0xFF0A131D, 0xFF283E51);
            int cx = CARD_X + CARD_W / 2;
            g.drawCenteredString(font, "파티에 속해 있지 않습니다", cx, CARD_Y + 66, TEXT);
            g.drawCenteredString(font, "오른쪽에서 닉네임을 검색해 초대하거나", cx, CARD_Y + 86, MUTED);
            g.drawCenteredString(font, "아래 버튼으로 혼자 파티를 만들 수 있습니다", cx, CARD_Y + 98, MUTED);
            button(g, cx - 60, CARD_Y + 124, 120, 22, "파티 만들기", inside(x, y, cx - 60, CARD_Y + 124, 120, 22), true);
        } else for (int k = 0; k < 4; k++) {
            int cy = CARD_Y + k * (CARD_H + CARD_GAP);
            if (k >= ms.size()) {
                panel(g, CARD_X, cy, CARD_W, CARD_H, 0xFF0C1622, 0xFF203242);
                g.drawCenteredString(font, "빈 자리  ·  오른쪽에서 닉네임 검색 초대", CARD_X + CARD_W / 2, cy + CARD_H / 2 - 4, DIM);
                continue;
            }
            PartyHud.Member m = ms.get(k);
            boolean self = m.name().equals(me()), tools = lead && !self;
            panel(g, CARD_X, cy, CARD_W, CARD_H, 0xFF132130, m.leader() ? GOLD : self ? BLUE : 0xFF364E63);
            int ix = CARD_X + 26, iy = cy + CARD_H / 2;
            ClassIcons.diamond(g, ix, iy, 17, m.leader() ? 0xffe8c579 : 0xffb8bcc8, 0xff141a26);
            ClassIcons.diamond(g, ix, iy, 14, 0x00000000, 0xff1e2636);
            if (m.cls() >= 0) ClassIcons.draw(g, m.cls(), ix - 10f, iy - 10f, 20f, m.online() ? 1f : .45f);
            int nx = CARD_X + 52;
            int right = CARD_X + CARD_W - 8 - (tools ? BTN_W + 8 : 0);   // content stops before the button column
            // row 1: name (left) · where (right-aligned), each clipped to its half
            String where = !m.online() ? "§8오프라인" : (m.area().isEmpty() || m.area().equals("-") ? "" : "§b" + m.area())
                + (m.dist() >= 0 && !self ? "§7 · " + m.dist() + "칸" : m.same() || self ? "" : "§7 · 다른 지역");
            String name = (m.leader() ? "§e★ §r" : "") + Nicks.of(m.name()) + (self ? " §7(나)" : "");   // 닉네임 (명령은 아이디로)
            int whereW = Math.min(font.width(where), (right - nx) / 2 - 4);
            g.drawString(font, fit(name, right - nx - whereW - 8), nx, cy + 9, m.online() ? TEXT : MUTED, false);
            if (!where.isEmpty()) { String w2 = fit(where, whereW); g.drawString(font, w2, right - font.width(w2), cy + 9, MUTED, false); }
            // row 2: HP bar + numbers, the numbers sit inside the content column
            String hp = m.online() ? m.hp() + "/" + m.max() : "";
            int hpW = font.width(hp), bw = Math.max(40, right - nx - hpW - 8), by = cy + 31;
            g.fill(nx - 1, by - 1, nx + bw + 1, by + 9, 0xFF000000);
            g.fill(nx, by, nx + bw, by + 8, 0xFF0A1520);
            if (m.online()) {
                int fw = (int) Math.round(bw * Math.clamp(m.hp() / (double) Math.max(1, m.max()), 0, 1));
                g.fill(nx, by, nx + fw, by + 8, m.same() || self ? 0xFFD23A3A : 0xFF5A5F6A);
                g.fill(nx, by, nx + fw, by + 2, 0x40FFFFFF);
                g.drawString(font, hp, right - hpW, by, MUTED, false);
            }
            if (tools) {
                int bx = CARD_X + CARD_W - 8 - BTN_W;
                small(g, bx, cy + 6, BTN_W, 18, "위임", inside(x, y, bx, cy + 6, BTN_W, 18), BLUE);
                small(g, bx, cy + 28, BTN_W, 18, "강퇴", inside(x, y, bx, cy + 28, BTN_W, 18), RED);
            }
        }

        // ---- side panel: invite search, guide, actions ----
        panel(g, SIDE_X, CARD_Y, SIDE_W, LIST_H, 0xFF142333, 0xFF3C5871);
        g.drawString(font, "닉네임으로 초대", SIDE_X + 10, CARD_Y + 10, GOLD, false);
        boolean canInvite = !full && (ms.isEmpty() || lead);
        panel(g, FIELD_X, FIELD_Y, FIELD_W, FIELD_H, 0xFF0A131D, focused ? BLUE : 0xFF3C5871);
        String shown = query.isEmpty() && !focused ? "§8이름 검색…" : query;
        String vis = font.width(shown) > FIELD_W - 8 ? font.plainSubstrByWidth(shown, FIELD_W - 8, true) : shown;
        g.drawString(font, vis, FIELD_X + 4, FIELD_Y + 5, TEXT, false);
        if (focused && (System.currentTimeMillis() - opened) / 500 % 2 == 0) {
            int cx = FIELD_X + 4 + font.width(vis);
            g.fill(cx, FIELD_Y + 4, cx + 1, FIELD_Y + 14, TEXT);
        }
        button(g, INV_X, FIELD_Y, INV_W, FIELD_H, "초대", canInvite && inside(x, y, INV_X, FIELD_Y, INV_W, FIELD_H), canInvite && !query.isBlank());
        List<String> sug = suggestions();
        for (int i = 0; i < sug.size(); i++) {
            int sy = SUG_Y + i * SUG_H;
            boolean hov = inside(x, y, FIELD_X, sy, SIDE_W - 20, SUG_H - 1);
            if (hov) g.fill(FIELD_X, sy, FIELD_X + SIDE_W - 20, sy + SUG_H - 1, 0xFF243D53);
            String sn = sug.get(i);
            g.drawString(font, fit("§a+ §f" + Nicks.of(sn), SIDE_W - 26), FIELD_X + 3, sy + 3, TEXT, false);
        }
        if (sug.isEmpty()) g.drawString(font, query.isBlank() ? "접속 중인 다른 플레이어 없음" : "검색 결과 없음", FIELD_X + 3, SUG_Y + 3, DIM, false);
        if (full) g.drawString(font, "§c파티가 가득 찼습니다 (4명)", FIELD_X, SUG_Y + SUG_MAX * SUG_H + 2, RED, false);
        else if (!canInvite) g.drawString(font, "§7초대는 파티장만 할 수 있습니다", FIELD_X, SUG_Y + SUG_MAX * SUG_H + 2, MUTED, false);

        int ty = CARD_Y + 128;
        for (String line : new String[]{"초대: 검색 또는 플레이어 우클릭", "파티 채팅: §f/p §7메시지", "전체 채팅: §f/a §7메시지", "같은 지역 멤버 체력바는 빨강"}) {
            g.drawString(font, fit(line, SIDE_W - 20), SIDE_X + 10, ty, MUTED, false); ty += 12;
        }
        int bx = SIDE_X + 10, bw2 = SIDE_W - 20;
        button(g, bx, CARD_Y + 180, bw2, 18, "파티 목록 " + (PartyHud.shown ? "숨기기" : "보이기"), inside(x, y, bx, CARD_Y + 180, bw2, 18), true);
        if (!ms.isEmpty()) button(g, bx, CARD_Y + 202, bw2, 18, "§c파티 나가기", inside(x, y, bx, CARD_Y + 202, bw2, 18), true);

        int footY = CARD_Y + LIST_H + 9;
        g.drawString(font, "파티장은 카드의 위임 · 강퇴 버튼 사용", CARD_X + 2, footY, MUTED, false);
        String keys = "P 열기  ·  ESC 닫기";
        g.drawString(font, keys, SIDE_X + SIDE_W - font.width(keys), footY, MUTED, false);
        g.pose().popPose();
    }

    private void invite(String name) {
        var conn = Minecraft.getInstance().getConnection();
        if (conn == null || name.isBlank()) return;
        conn.sendCommand("pipilife party invite " + name.trim());
        click();
        query = "";
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int buttonNo) {
        double x = (mouseX - originX) / scale, y = (mouseY - originY) / scale;
        var conn = Minecraft.getInstance().getConnection();
        if (inside(x, y, WIDTH - 41, 15, 23, 24)) { onClose(); return true; }
        focused = inside(x, y, FIELD_X, FIELD_Y, FIELD_W, FIELD_H);
        if (focused) return true;
        List<PartyHud.Member> ms = PartyHud.members;
        if (inside(x, y, INV_X, FIELD_Y, INV_W, FIELD_H)) { invite(query); return true; }
        List<String> sug = suggestions();
        for (int i = 0; i < sug.size(); i++) if (inside(x, y, FIELD_X, SUG_Y + i * SUG_H, SIDE_W - 20, SUG_H - 1)) { invite(sug.get(i)); return true; }
        if (ms.isEmpty()) {
            if (inside(x, y, CARD_X + CARD_W / 2 - 60, CARD_Y + 124, 120, 22) && conn != null) { conn.sendCommand("pipilife party create"); click(); return true; }
        } else if (iLead(ms)) for (int k = 0; k < ms.size(); k++) {
            PartyHud.Member m = ms.get(k);
            if (m.name().equals(me())) continue;
            int cy = CARD_Y + k * (CARD_H + CARD_GAP), bx = CARD_X + CARD_W - 8 - BTN_W;
            if (inside(x, y, bx, cy + 6, BTN_W, 18) && conn != null) { conn.sendCommand("pipilife party promote " + m.name()); click(); return true; }
            if (inside(x, y, bx, cy + 28, BTN_W, 18) && conn != null) { conn.sendCommand("pipilife party kick " + m.name()); click(); return true; }
        }
        int bx = SIDE_X + 10, bw2 = SIDE_W - 20;
        if (inside(x, y, bx, CARD_Y + 180, bw2, 18)) { PartyHud.shown = !PartyHud.shown; click(); return true; }
        if (!ms.isEmpty() && inside(x, y, bx, CARD_Y + 202, bw2, 18) && conn != null) { conn.sendCommand("pipilife party leave"); click(); onClose(); return true; }
        return super.mouseClicked(mouseX, mouseY, buttonNo);
    }

    @Override public boolean charTyped(char c, int mods) {
        if (!focused) return super.charTyped(c, mods);
        if ((Character.isLetterOrDigit(c) || c == '_') && query.length() < 16) query += c;   // ids and nicknames (한글 included): letters, digits, _
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { if (focused) { focused = false; return true; } onClose(); return true; }
        if (focused) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) { if (!query.isEmpty()) query = query.substring(0, query.length() - 1); return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                List<String> sug = suggestions();
                invite(sug.size() == 1 ? sug.get(0) : query);   // a single match (by id or nickname) invites that id
                return true;
            }
            return true;   // typing: P and other keys go into the field, not the game
        }
        if (PartyHud.TOGGLE_KEY.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, boolean hover, boolean enabled) {
        panel(g, x, y, w, h, enabled && hover ? 0xFF365D7B : 0xFF243D53, enabled ? BLUE : 0xFF42566B);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, enabled ? TEXT : MUTED);
    }

    private void small(GuiGraphics g, int x, int y, int w, int h, String label, boolean hover, int border) {
        panel(g, x, y, w, h, hover ? 0xFF365D7B : 0xFF1B2E40, border);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, TEXT);
    }

    private static void panel(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private static boolean inside(double x, double y, int left, int top, int w, int h) { return x >= left && x < left + w && y >= top && y < top + h; }
}
