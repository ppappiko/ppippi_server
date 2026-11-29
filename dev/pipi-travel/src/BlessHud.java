package dev.pipi.travel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/**
 * 통곡의 왕좌 가호 패널 (화면 왼쪽, 파티 목록 아래). Server PipiLife sends PIPI_BLESS:&lt;B|C|N&gt;|&lt;seconds&gt;|&lt;extra&gt; while a gate runs:
 * B = 비탄의 가호 (남은 초), C = 저주 (사망까지 남은 초), N = 가호 없음 (extra = 가호자 · 장판 안내). Hidden after 2.5 s without
 * an update (gate over / left), so it never sits over the hotbar messages.
 */
final class BlessHud {
    private static final String PREFIX = "PIPI_BLESS:";
    private static char state = 0;
    private static int secs, maxSecs = 1;
    private static String extra = "";
    private static long seenAt;

    private BlessHud() {}

    static void receive(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        if (!text.startsWith(PREFIX)) return;
        event.setCanceled(true);
        String[] p = text.substring(PREFIX.length()).split("\\|", 3);
        if (p.length < 2 || p[0].isEmpty()) return;
        char st = p[0].charAt(0);
        int s;
        try { s = Integer.parseInt(p[1].trim()); } catch (NumberFormatException ex) { return; }
        if (st != state || s > maxSecs) maxSecs = Math.max(1, s);   // a new phase: its starting time is the full bar
        state = st;
        secs = s;
        extra = p.length > 2 ? p[2] : "";
        seenAt = System.currentTimeMillis();
    }

    static void draw(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        if (state == 0 || System.currentTimeMillis() - seenAt > 2500) return;
        if (mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;
        if (mc.screen != null && !(mc.screen instanceof ChatScreen)) return;
        var font = mc.font;
        int partyBottom = !PartyHud.members.isEmpty() && PartyHud.shown
            ? Math.max(HudInfo.bottom + 10, (int) (g.guiHeight() * .30f)) + 12 + PartyHud.members.size() * 30 : HudInfo.bottom;
        int x = 8, w = 150, y = Math.max(partyBottom + 8, (int) (g.guiHeight() * .42f));
        boolean blessed = state == 'B', curse = state == 'C';
        long now = System.currentTimeMillis();
        int accent = blessed ? 0xFF7BE08A : curse ? ((now / 250) % 2 == 0 ? 0xFFE05AE0 : 0xFF9A3AA0) : 0xFF7686B1;
        int h = blessed ? (extra.isEmpty() ? 30 : 43) : curse ? 40 : (extra.isEmpty() ? 18 : 32);
        g.fill(x, y, x + w, y + h, 0xDE171D2C);
        g.fill(x, y, x + 3, y + h, accent);
        String title = blessed ? "✦ 비탄의 가호" : curse ? "☠ 저주" : "가호 없음";
        g.drawString(font, title, x + 9, y + 5, blessed ? 0xFFA8F5B4 : curse ? 0xFFF2A8F2 : 0xFFCDD5ED);
        if (blessed || curse) {
            String t = secs + "초";
            g.pose().pushPose();
            g.pose().translate(x + w - 8, y + 3, 0);
            g.pose().scale(1.5f, 1.5f, 1);
            g.drawString(font, t, -font.width(t), 0, curse || secs <= 10 ? 0xFFFF7A6A : 0xFFFFFFFF);
            g.pose().popPose();
            int bw = w - 18, fw = (int) Math.round(bw * Math.clamp(secs / (double) maxSecs, 0, 1));
            g.fill(x + 9, y + 20, x + 9 + bw, y + 25, 0xFF0A1520);
            g.fill(x + 9, y + 20, x + 9 + fw, y + 25, blessed ? 0xFF4FC66A : 0xFFB040B8);
        }
        if (curse) g.drawString(font, font.plainSubstrByWidth("성배·구체에서 가호를 바꾸세요!", w - 14), x + 9, y + 28, 0xFFF2A8F2);
        else if (!extra.isEmpty()) g.drawString(font, font.plainSubstrByWidth(extra, w - 14), x + 9, blessed ? y + 31 : y + 19, 0xFFB8C2DA);
    }
}
