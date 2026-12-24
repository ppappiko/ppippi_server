package dev.pipi.travel;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.lwjgl.glfw.GLFW;

final class CraftScreen extends ContainerScreen {
    static final String TITLE = "삐삐서버 · 기본 작업대";
    static final String LUMBER_TITLE = "삐삐서버 · 벌목장";
    static final String BOX_TITLE = "삐삐서버 · 운반상자";
    static final String RANCH_TITLE = "삐삐서버 · 목장";
    /** Per-pet ranch output slots (work slot 1..5); mirrors PipiLife.RANCH_OUT. Lore: stock,since,period,paused. */
    private static final int[] RANCH_OUT = {39, 40, 41, 43, 44};
    static final net.minecraft.resources.ResourceLocation SADDLE = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("pipitravel", "textures/gui/aptitude_mount.png");
    static boolean isProductionTitle(String title) {
        return java.util.Set.of(LUMBER_TITLE, "삐삐서버 · 밀 농장", "삐삐서버 · 철광석 채석장", "삐삐서버 · 금광석 채석장", "삐삐서버 · 다이아 채석장", "삐삐서버 · 호박석 채석장", "삐삐서버 · 양배추 농장", "삐삐서버 · 홍서나무 벌목장", "삐삐서버 · 홍옥석 채석장", "삐삐서버 · 고추밭", BOX_TITLE, "삐삐서버 · 당근 농장", "삐삐서버 · 감자 농장", RANCH_TITLE).contains(title);
    }
    private final boolean lumber, ranch, box;
    private final String facilityTitle;
    private int draggedPet = -1;
    private static final int W = 720, H = 358, MAX_BATCH = 64;
    private static final int[] PETS = {9, 10, 18, 19, 27, 28, 36, 37, 45, 46, 47, 38};
    private static final int[] RECIPES = java.util.stream.IntStream.range(0,54).toArray();
    private static final int TEXT = 0xffe6eef6, MUTED = 0xff9cb1c7, CYAN = 0xff7cceca;
    private static final java.util.regex.Pattern INGREDIENT = java.util.regex.Pattern.compile("(.+) (\\d+)/(\\d+)");
    private float scale, left, top;
    private int recipe = -1, count = 1, wanted = -1;   // wanted = recipe of the whole list that waits for its page
    /** The whole list, over all pages of the server's menu; a page fills its part when it is open. */
    private ItemStack[] shelf = {};
    private double scrollTo, scrolled;                  // rows; scrolled follows scrollTo
    private boolean dragBar;
    private long drawnAt;
    private boolean sliding, cancelSure;
    private long pendingUntil;

    CraftScreen(ChestMenu menu, Inventory inventory, Component title, CraftScreen previous) {
        super(menu, inventory, title);
        lumber = isProductionTitle(title.getString());
        ranch = RANCH_TITLE.equals(title.getString());
        box = BOX_TITLE.equals(title.getString());
        facilityTitle = title.getString().replace("삐삐서버 · ", "");
        if (previous != null) {
            recipe = previous.recipe;
            count = previous.count;
            wanted = previous.wanted; shelf = previous.shelf; scrollTo = previous.scrollTo; scrolled = previous.scrolled; dragBar = previous.dragBar; drawnAt = previous.drawnAt;
        }
    }

    @Override protected void init() {
        scale = Math.max(.01f, Math.min((width - 16f) / W, (height - 16f) / H));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = (int) ((mouseX - left) / scale), y = (int) ((mouseY - top) / scale);
        g.fill(0, 0, width, height, 0xbb070d15);
        g.pose().pushPose();
        try {
            g.pose().translate(left, top, 0);
            g.pose().scale(scale, scale, 1);
            panel(g, 0, 0, W, H, 0xff101a26, 0xff466078);
            g.fillGradient(1, 1, W - 1, 39, 0xff294155, 0xff162535);
            g.drawString(font, "삐삐서버   /   생활 기술   /   기본 작업대", 16, 15, CYAN, false);
            button(g, 681, 8, 24, 23, "×", x, y, true);
            section(g, 12, 214, "펫 창고");
            section(g, 234, 333, facilityTitle);
            section(g, 575, 133, "펫 정보");
            drawPets(g, x, y);
            g.pose().pushPose(); g.pose().translate(40,0,0); if (lumber) drawLumber(g, (int)inputX(x), y); else drawCraft(g, (int)inputX(x), y); g.pose().popPose();
            drawPetInfo(g,x,y);
            if (draggedPet >= 0) {
                g.pose().translate(0, 0, 350);
                icon(g, item(draggedPet), x - 8, y - 8, 1);
            }
            if (!menu.getCarried().isEmpty()) {
                g.pose().translate(0, 0, 400);
                icon(g, menu.getCarried(), x - 8, y - 8, 1);
                g.renderItemDecorations(font, menu.getCarried(), x - 8, y - 8);
            }
        } finally {
            g.pose().popPose();
        }
    }

    private void section(GuiGraphics g, int x, int w, String title) {
        panel(g, x, 48, w, 298, 0xff121f2d, 0xff344b61);
        g.fillGradient(x + 1, 49, x + w - 1, 76, 0xff253a4c, 0xff1b2c3d);
        g.drawString(font, title, x + 10, 58, TEXT, false);
    }

    private void drawPets(GuiGraphics g, int x, int y) {
        int owned = 0;
        for (int slot : PETS) if (item(slot).getItem() instanceof net.minecraft.world.item.SpawnEggItem) owned++;
        int[] pages = craftPages();
        g.drawString(font, "보유 펫  " + pages[2], 23, 85, MUTED, false);
        if (pages[1] > 1) g.drawString(font, "Q " + pages[0] + "/" + pages[1] + " E", 112, 85, CYAN, false);
        for (int i = 0; i < PETS.length; i++) {
            int px = 23 + i % 4 * 51, py = 103 + i / 4 * 74;
            ItemStack pet = item(PETS[i]);
            if (!(pet.getItem() instanceof net.minecraft.world.item.SpawnEggItem)) pet = ItemStack.EMPTY;
            boolean selected = !pet.isEmpty() && name(pet).startsWith("▶");
            panel(g, px, py, 46, 52, hit(x,y,px,py,46,52) ? 0xff264259 : 0xff101b28,
                selected ? CYAN : 0xff30465a);
            if (!pet.isEmpty()) {
                icon(g, pet, px + 12, py + 5, 1.35f);
                boolean mismatch = lore(pet).contains("적성 불일치");
                if (mismatch) { g.pose().pushPose(); g.pose().translate(0, 0, 250); g.fill(px + 1, py + 1, px + 45, py + 34, 0xbb080f19); g.pose().popPose(); }
                drawAssignment(g,pet,px+16,py+55);
                g.drawCenteredString(font, font.plainSubstrByWidth(name(pet).replace("▶ ", ""), 42), px + 23, py + 35, mismatch ? MUTED : TEXT);
            }
        }
        g.drawString(font, "클릭: 상세 · 드래그: 배치 · 우클릭: 배치 해제", 23, 338, MUTED, false);
    }

    private int[] craftPages() {
        var lines = lore(item(0));
        if (!lines.isEmpty()) {
            String[] values = lines.getFirst().split(",");
            if (values.length == 3) try { return new int[]{Integer.parseInt(values[0]), Integer.parseInt(values[1]), Integer.parseInt(values[2])}; }
            catch (NumberFormatException ignored) {}
        }
        return new int[]{1, 1, 0};
    }

    /** Open page (from 0), pages, recipes in all, recipes on a page; null while the menu is still empty. */
    private int[] catalog() {
        var lines = lore(item(23));
        if (lines.size() < 3 || !item(23).is(Items.BOOK)) return null;
        try { String[] page = lines.getFirst().split(","); return new int[]{Integer.parseInt(page[0]) - 1, Integer.parseInt(page[1]), Integer.parseInt(lines.get(1)), Math.max(1, Integer.parseInt(lines.get(2)))}; }
        catch (NumberFormatException | ArrayIndexOutOfBoundsException broken) { return null; }
    }
    /** Copies the open page into the whole list, fetches a page never seen, and opens the recipe that waited for its page. */
    private void shelve() {
        int[] cat = catalog();
        if (cat == null) return;
        if (shelf.length != cat[2]) { shelf = new ItemStack[cat[2]]; java.util.Arrays.fill(shelf, ItemStack.EMPTY); }
        var here = availableRecipes();
        for (int i = 0; i < here.size() && cat[0] * cat[3] + i < shelf.length; i++) shelf[cat[0] * cat[3] + i] = item(RECIPES[here.get(i)]);
        if (wanted >= shelf.length) wanted = -1;
        if (wanted >= 0) {
            if (wanted / cat[3] != cat[0]) fetch(wanted / cat[3]);
            else if (wanted % cat[3] < here.size()) { recipe = here.get(wanted % cat[3]); count = 1; wanted = -1; }
        } else if (draggedPet < 0) for (int p = 0; p < cat[1]; p++) if (p * cat[3] < shelf.length && shelf[p * cat[3]].isEmpty() && p != cat[0]) { fetch(p); break; }
    }
    private void fetch(int page) { if (request()) minecraft.getConnection().sendCommand("pipilife workstation catalog " + page); }

    private void drawLumber(GuiGraphics g, int x, int y) {
        String level = name(item(4));
        if (!ranch && !box) g.drawString(font, level, 391, 58, CYAN, false);
        if (!ranch && !box) button(g, 435, 53, 81, 19, level.equals("Lv. 3") ? "최대 레벨" : "레벨업", x, y, !level.equals("Lv. 3"));
        // upgrade cost/effect is shown only in the confirm window opened by 레벨업
        for (int i = 0; i < 5; i++) {
            int px = 212 + i * 61;
            ItemStack pet = item(11 + i);
            panel(g, px, 105, 54, 58, 0xff0f1d2a, hit(x,y,px,105,54,58) ? CYAN : 0xff3b556b);
            if (!pet.isEmpty()) {
                icon(g, pet, px + 16, 112, 1.35f);
                
                g.drawCenteredString(font, font.plainSubstrByWidth(name(pet), 48), px + 27, 144, TEXT);
            } else g.drawCenteredString(font, "+", px + 27, 128, MUTED);
        }
        if (ranch) { drawRanch(g, x, y); return; }
        if (box) { drawBox(g, x, y); return; }
        panel(g, 205, 179, 311, 103, 0xff0d1925, 0xff344e64);
        long[] progress = lumberProgress();
        panel(g, 334, 186, 54, 49, 0xff111f2e, progress[0] > 0 ? CYAN : 0xff385166);
        if (progress[0] > 0) {
            icon(g, item(34), 345, 193, 2);
            g.drawString(font, Long.toString(progress[0]), 371, 220, TEXT);
        }
        long clock = progress[3] > 0 ? progress[3] : System.currentTimeMillis();
        int filled = progress[2] == 0 ? 0 : (int) (250 * Math.clamp(clock - progress[1], 0, progress[2]) / progress[2]);
        g.fill(236, 247, 486, 253, 0xff344e64);
        if (filled > 0) g.fill(236, 247, 236 + filled, 253, CYAN);
        g.drawCenteredString(font, progress[3] > 0 ? "작업 대기 중" : progress[2] == 0 ? "작업 대기" : "다음 생산품 준비 중", 361, 262, MUTED);
        g.drawCenteredString(font, "Shift+좌클릭으로 완성품 수령", 361, 287, MUTED);
        button(g, 282, 311, 158, 24, name(item(32)), x, y, !item(32).isEmpty());
    }

    /** Ranch: one output box under each grazing pet (its own 털 / 가죽 / 우유 with count and progress), 전체수령 and 작업 중단. */
    private void drawRanch(GuiGraphics g, int x, int y) {
        panel(g, 205, 172, 311, 120, 0xff0d1925, 0xff344e64);
        long now = System.currentTimeMillis();
        boolean any = false;
        for (int i = 0; i < 5; i++) {
            int px = 212 + i * 61, py = 180;
            ItemStack out = item(RANCH_OUT[i]);
            long[] p = ranchProgress(out);
            panel(g, px, py, 54, 66, 0xff111f2e, p[0] > 0 ? CYAN : 0xff385166);
            if (out.isEmpty()) { g.drawCenteredString(font, "-", px + 27, py + 26, MUTED); continue; }
            icon(g, out, px + 11, py + 6, 2);
            g.drawString(font, Long.toString(p[0]), px + 50 - font.width(Long.toString(p[0])), py + 40, p[0] >= 64 ? 0xffffd27a : TEXT);
            long clock = p[3] > 0 ? p[3] : now;
            int filled = p[2] <= 0 ? 0 : (int) (46 * Math.clamp(clock - p[1], 0, p[2]) / p[2]);
            g.fill(px + 4, py + 55, px + 50, py + 60, 0xff344e64);
            if (filled > 0) g.fill(px + 4, py + 55, px + 4 + filled, py + 60, CYAN);
            if (p[0] > 0) any = true;
        }
        g.drawString(font, "방목 중인 펫이 생산품을 모읍니다", 214, 262, MUTED, false);
        button(g, 424, 256, 86, 22, "전체수령", x, y, any);
        button(g, 282, 311, 158, 24, name(item(32)), x, y, !item(32).isEmpty());
    }

    /** 운반상자: the carried goods chest, how much its pets bring per trip, and the button that opens it. */
    private void drawBox(GuiGraphics g, int x, int y) {
        panel(g, 205, 179, 311, 108, 0xff0d1925, 0xff344e64);
        ItemStack chest = item(34);
        var info = lore(chest);
        boolean paused = lumberProgress()[3] > 0;
        panel(g, 334, 186, 54, 49, 0xff111f2e, hit(x,y,334,186,54,49) ? CYAN : 0xff385166);
        if (!chest.isEmpty()) icon(g, chest, 345, 193, 2);
        g.drawString(font, name(chest), 214, 192, TEXT, false);
        String load = info.size() > 1 ? info.get(1) : "0";
        g.drawString(font, load.equals("0") ? "일하는 펫 없음" : "5초마다 " + load + "개", 400, 192, load.equals("0") ? MUTED : CYAN, false);
        g.drawCenteredString(font, load.equals("0") ? "운반 적성 펫을 배치하세요" : paused ? "작업 대기 중" : info.size() > 2 ? info.get(2) : "", 361, 241, MUTED);
        button(g, 282, 256, 158, 24, "상자 열기", x, y, true);
        button(g, 282, 311, 158, 24, name(item(32)), x, y, !item(32).isEmpty());
    }

    private static long[] ranchProgress(ItemStack out) {
        long[] values = new long[4];
        var lines = lore(out);
        if (lines.isEmpty()) return values;
        String[] fields = lines.getFirst().split(",");
        if (fields.length == 4) try { for (int i = 0; i < 4; i++) values[i] = Long.parseLong(fields[i]); } catch (NumberFormatException ignored) { return new long[4]; }
        return values;
    }

    private long[] lumberProgress() {
        long[] values = new long[4];
        var lines = lore(item(34));
        if (!lines.isEmpty()) {
            String[] fields = lines.getFirst().split(",");
            if (fields.length == values.length) try {
                for (int i = 0; i < values.length; i++) values[i] = Long.parseLong(fields[i]);
            } catch (NumberFormatException ignored) { return new long[4]; }
        }
        return values;
    }

    // ---- 기본 작업대: 목록(휠) → 수량(화살표·막대) → 제작 / 다시 선택 → 진행 → 제작 완료(받기) → 제작 완료(초기화)
    private static final int RED = 0xffff8f8f, BODY_Y = 137, BODY_H = 166, BTN_Y = 320;

    private void drawCraft(GuiGraphics g, int x, int y) {
        ItemStack worker = item(13);
        boolean assigned = !worker.isEmpty() && !worker.is(Items.BARRIER);
        g.fillGradient(202, 79, 519, 133, 0xff203549, 0xff101c29);
        boolean over = hit(x, y, 202, 79, 317, 54);
        panel(g, 342, 81, 38, 36, 0xff0b1520, draggedPet >= 0 && over ? CYAN : 0xff405a70);
        if (assigned) {
            icon(g, worker, 348, 86, 1.6f);
            g.blit(task("craft"), 347, 118, 0, 0, 14, 14, 14, 14);
            g.drawString(font, "Lv." + workerLevel(worker), 363, 121, TEXT, false);
            g.drawString(font, font.plainSubstrByWidth(name(worker), 125), 212, 89, TEXT, false);
            int line = 103;
            for (String text : lore(worker)) {
                if (text.startsWith("제작 적성") || line > 118) continue;
                g.drawString(font, font.plainSubstrByWidth(text, 125), 212, line, MUTED, false);
                line += 12;
            }
        } else {
            g.drawCenteredString(font, "+", 361, 95, MUTED);
            g.drawCenteredString(font, "제작 적성 펫을 여기로 끌어 놓으세요", 361, 121, MUTED);
        }
        panel(g, 205, BODY_Y, 311, BODY_H, 0xff0d1925, 0xff2d455a);
        if (!item(34).isEmpty()) { drawProgress(g, item(34), x, y); return; }
        cancelSure = false;
        if (recipe < 0) drawRecipes(g, x, y); else drawOrder(g, x, y, worker, assigned);
    }

    private static net.minecraft.resources.ResourceLocation task(String name) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("pipitravel", "textures/gui/task_" + name + ".png");
    }

    private static final int ROW = 39, BAR_TOP = BODY_Y + 5, BAR_H = BODY_H - 10;
    private int maxScroll() { return Math.max(0, (shelf.length + 1) / 2 - 4); }
    private int thumb() { return Math.max(20, BAR_H * 4 / Math.max(4, (shelf.length + 1) / 2)); }
    private void dragBar(double y) { scrollTo = Math.clamp((y - BAR_TOP - thumb() / 2.0) / (BAR_H - thumb()), 0, 1) * maxScroll(); }
    /** Recipe of the whole list under the mouse, or -1. */
    private int recipeAt(double x, double y) {
        if (!hit(x, y, 205, BODY_Y + 1, 304, BODY_H - 2)) return -1;
        for (int i = Math.max(0, (int) scrolled * 2); i < Math.min(shelf.length, (int) scrolled * 2 + 12); i++)
            if (hit(x, y, 209 + i % 2 * 150, (int) Math.round(BODY_Y + 5 + (i / 2 - scrolled) * ROW), 146, 36)) return i;
        return -1;
    }

    private void drawRecipes(GuiGraphics g, int x, int y) {
        shelve();
        int max = maxScroll();
        long now = System.currentTimeMillis();
        scrollTo = Math.clamp(scrollTo, 0, max);
        scrolled += (scrollTo - scrolled) * (1 - Math.exp(-Math.min(100, now - drawnAt) / 55.0));
        if (Math.abs(scrollTo - scrolled) < .01) scrolled = scrollTo;
        drawnAt = now;
        int over = dragBar ? -1 : recipeAt(x, y);
        g.enableScissor((int) (left + 246 * scale), (int) Math.ceil(top + (BODY_Y + 1) * scale), (int) (left + 555 * scale), (int) (top + (BODY_Y + BODY_H - 1) * scale));
        for (int i = Math.max(0, (int) scrolled * 2); i < Math.min(shelf.length, (int) scrolled * 2 + 12); i++) {
            int px = 209 + i % 2 * 150, py = (int) Math.round(BODY_Y + 5 + (i / 2 - scrolled) * ROW);
            ItemStack option = shelf[i];
            panel(g, px, py, 146, 36, i == over ? 0xff1d3347 : 0xff121f2d, i == over || i == wanted ? CYAN : 0xff243648);
            panel(g, px + 3, py + 3, 30, 30, 0xff0b1520, 0xff3a5166);
            if (option.isEmpty()) continue;
            icon(g, option, px + 7, py + 7, 1.4f);
            g.drawString(font, font.plainSubstrByWidth(name(option), 104), px + 39, py + 14, TEXT, false);
        }
        g.disableScissor();
        if (max > 0) {
            int at = BAR_TOP + (int) Math.round((BAR_H - thumb()) * scrolled / max);
            g.fill(510, BAR_TOP, 513, BAR_TOP + BAR_H, 0xff24374a);
            g.fill(510, at, 513, at + thumb(), dragBar || hit(x, y, 507, BAR_TOP, 9, BAR_H) ? 0xffb8f0ec : CYAN);
        }
        g.drawCenteredString(font, "제작할 아이템을 선택해 주세요.", 361, 314, 0xffe39aa6);
        if (max > 0) g.drawCenteredString(font, "휠을 돌리거나 막대를 끌어 목록을 넘깁니다", 361, 328, 0xff6f859a);
    }

    private void drawOrder(GuiGraphics g, int x, int y, ItemStack worker, boolean assigned) {
        ItemStack target = item(RECIPES[recipe]);
        if (target.isEmpty()) { recipe = -1; return; }
        panel(g, 213, 145, 38, 38, 0xff0b1520, 0xff45637b);
        icon(g, target, 218, 150, 1.75f);
        int line = 152;
        for (var row : font.split(Component.literal(name(target)), 92)) { g.drawString(font, row, 258, line, TEXT, false); line += 11; }
        int at = 145, perMillis = 0;
        boolean enough = true;
        line = Math.max(190, line + 4);
        for (String text : lore(target)) {
            var ingredient = INGREDIENT.matcher(text);
            if (ingredient.matches()) {
                int have = Integer.parseInt(ingredient.group(2)), need = Integer.parseInt(ingredient.group(3)) * count;
                enough &= have >= need;
                panel(g, 354, at, 154, 18, 0xff142334, 0xff2d455a);
                String amount = have + "/" + need;
                g.drawString(font, amount, 503 - font.width(amount), at + 5, have >= need ? CYAN : RED, false);
                g.drawString(font, font.plainSubstrByWidth(ingredient.group(1), 138 - font.width(amount)), 360, at + 5, TEXT, false);
                at += 21;
            } else if (text.startsWith("제작 시간 ")) {
                try { perMillis = (int) Math.round(Double.parseDouble(text.substring("제작 시간 ".length()).replace("초", "").trim()) * 1000); } catch (NumberFormatException ignored) { }
            } else if (line < 240) {
                for (var row : font.split(Component.literal(text), 132)) { g.drawString(font, row, 213, line, RED, false); line += 11; }
            }
        }
        // 수량: « ‹ 37 › » 와 막대
        arrow(g, "«", 366, x, y); arrow(g, "‹", 390, x, y); arrow(g, "›", 452, x, y); arrow(g, "»", 476, x, y);
        g.pose().pushPose(); g.pose().translate(433, 265, 0); g.pose().scale(1.4f, 1.4f, 1);
        g.drawCenteredString(font, Integer.toString(count), 0, 0, TEXT);
        g.pose().popPose();
        g.fill(BAR_X, 289, BAR_X + BAR_W, 291, 0xff466074);
        int knob = BAR_X + (count - 1) * BAR_W / (MAX_BATCH - 1);
        g.fill(BAR_X, 289, knob, 291, CYAN);
        for (int i = 0; i <= 4; i++) g.fill(knob - 4 + i, 290 - i, knob + 5 - i, 291 + i, 0xff49e0dc);
        String timing = !assigned ? "제작 적성 펫을 먼저 배치하세요" : !enough ? "재료가 부족합니다" : "제작 예상 시간: " + clock((long) perMillis * count);
        g.drawCenteredString(font, timing, 361, 307, assigned && enough ? CYAN : RED);
        button(g, 212, BTN_Y, 144, 22, "다시 선택", x, y, true);
        button(g, 366, BTN_Y, 144, 22, "제작", x, y, assigned && enough);
    }

    private static final int BAR_X = 362, BAR_W = 142;
    private void arrow(GuiGraphics g, String label, int x, int mx, int my) {
        boolean hover = hit(mx, my, x, 261, 22, 18);
        g.pose().pushPose(); g.pose().translate(x + 11, 264, 0); g.pose().scale(1.5f, 1.5f, 1);
        g.drawCenteredString(font, label, 0, 0, hover ? CYAN : TEXT);
        g.pose().popPose();
    }

    /** 02분 38.6초 */
    private static String clock(long millis) {
        double seconds = millis % 60_000 / 1000.0;
        return millis >= 60_000 ? String.format(java.util.Locale.ROOT, "%02d분 %04.1f초", millis / 60_000, seconds) : String.format(java.util.Locale.ROOT, "%.1f초", seconds);
    }

    private void drawPetInfo(GuiGraphics g, int x, int y) {
        ItemStack pet=item(16);
        if(pet.isEmpty()||pet.is(Items.BARRIER)){wrapped(g,"펫을 선택하세요.",587,91,109,MUTED,3);return;}
        panel(g,616,91,50,50,0xff0d1926,0xff45637b);
        icon(g,pet,625,100,2);
        int lineY=152;
        for(var text:font.split(Component.literal(name(pet)),109)){g.drawCenteredString(font,text,641,lineY,TEXT);lineY+=12;}
        lineY=Math.max(176,lineY+8);
        String apt=null;
        for(String text:lore(pet)){
            if(text.startsWith("APT:")){apt=text.substring(4);continue;}
            if(text.equals("탑승 적성")){if(lineY>265)break;g.blit(SADDLE,587,lineY-2,0,0,11,11,11,11);g.drawString(font,text,601,lineY,0xffffd27a,false);lineY+=12;continue;}
            for(var row:font.split(Component.literal(text),109)){if(lineY>265)break;g.drawString(font,row,587,lineY,MUTED,false);lineY+=12;}
        }
        if(!item(25).isEmpty())wrapped(g,name(item(25)),587,278,109,CYAN,1);
        if(apt!=null)drawAptitudes(g,apt,x,y);
    }
    private static final String[][] APTITUDES={{"farm","농사"},{"lumber","벌목"},{"mine","채광"},{"craft","제작"},{"transport","운반"},{"ranch","방목"},{"mount","탑승"}};
    /** Aptitude row under 먹이: every aptitude icon in order, the pet's own lit (level below), the others dimmed. Data: APT:farm=L,...,mount=L (0 none, -1 no level). */
    private void drawAptitudes(GuiGraphics g,String data,int mx,int my){
        java.util.Map<String,Integer> lv=new java.util.HashMap<>();
        for(String kv:data.split(",")){String[] p=kv.split("=");if(p.length==2)try{lv.put(p[0],Integer.parseInt(p[1].trim()));}catch(NumberFormatException ignored){}}
        g.fill(583,296,700,297,0xff2c4256);
        String hover=null;
        for(int i=0;i<APTITUDES.length;i++){
            int ix=584+i*17,iy=303;int level=lv.getOrDefault(APTITUDES[i][0],0);boolean own=level!=0;
            var tex=APTITUDES[i][0].equals("mount")?SADDLE:net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("pipitravel","textures/gui/task_"+APTITUDES[i][0]+".png");
            if(own)g.fill(ix-1,iy-1,ix+15,iy+15,0xff1f3a4c);
            if(!own)com.mojang.blaze3d.systems.RenderSystem.setShaderColor(.28f,.3f,.34f,1f);
            g.blit(tex,ix,iy,0,0,14,14,14,14);
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f,1f,1f,1f);
            if(level>0){g.pose().pushPose();g.pose().translate(ix+7,iy+17,0);g.pose().scale(.75f,.75f,1);g.drawCenteredString(font,"Lv"+level,0,0,0xffffd27a);g.pose().popPose();}
            if(hit(mx,my,ix-1,iy-1,16,16))hover=APTITUDES[i][1]+" 적성"+(level>0?" Lv."+level:level<0?"":" 없음");
        }
        if(hover!=null)g.drawCenteredString(font,hover,641,330,TEXT);
    }
    private void wrapped(GuiGraphics g,String text,int x,int y,int width,int color,int maxLines){int n=0;for(var line:font.split(Component.literal(text),width)){if(n++>=maxLines)break;g.drawString(font,line,x,y,color,false);y+=12;}}

    private void drawBag(GuiGraphics g) {}
    private void drawAssignment(GuiGraphics g,ItemStack pet,int x,int y){String status=String.join(" ",lore(pet));String task=null;if(status.contains("배치 중")||status.contains("작업 대기 중")){task=status.contains("벌목")?"lumber":status.contains("목장")?"ranch":status.contains("농장")?"farm":status.contains("채석장")?"mine":status.contains("벌목")?"lumber":status.contains("기본 작업대")?"craft":status.contains("운반상자")?"transport":null;}if(task!=null){g.pose().pushPose();g.pose().translate(0,0,260);g.blit(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("pipitravel","textures/gui/task_"+task+".png"),x,y,0,0,14,14,14,14);g.pose().popPose();}}
    private static double inputX(double x){if(x>=234&&x<=567)return x-40;return x;}

    private static int workerLevel(ItemStack item) {
        for (String line : lore(item)) if (line.startsWith("제작 적성 Lv.")) {
            try { return Math.clamp(Integer.parseInt(line.substring("제작 적성 Lv.".length())), 1, 3); }
            catch (NumberFormatException ignored) { return 0; }
        }
        return 0;
    }

    private record Progress(long ready, int total, long interval, int claimed, long paused) {
        int completed(long now) {
            if (paused > 0) now = paused;
            if (now >= ready) return total;
            return interval == 0 ? 0 : (int) Math.clamp(total - 1L - (ready - now - 1) / interval, 0, total);
        }
    }

    private static Progress progress(ItemStack job) {
        var lines = lore(job);
        if (lines.isEmpty()) return new Progress(Long.MAX_VALUE, 1, 0, 0, 0);
        String[] fields = lines.getFirst().split(",");
        try {
            return fields.length >= 4 ? new Progress(Long.parseLong(fields[0]), Integer.parseInt(fields[1]),
                Long.parseLong(fields[2]), Integer.parseInt(fields[3]), fields.length == 5 ? Long.parseLong(fields[4]) : 0) : new Progress(Long.parseLong(fields[0]), 1, 0, 0, 0);
        } catch (NumberFormatException ignored) { return new Progress(Long.MAX_VALUE, 1, 0, 0, 0); }
    }

    private void drawProgress(GuiGraphics g, ItemStack job, int x, int y) {
        Progress progress = progress(job);
        long now = progress.paused() > 0 ? progress.paused() : System.currentTimeMillis();
        int complete = progress.completed(now), available = Math.max(0, complete - progress.claimed());
        boolean done = complete >= progress.total();
        // 마름모 틀 안의 완성품
        int cx = 361, cy = 196, r = 50;
        for (int i = 0; i < r; i++) {
            int edge = available > 0 ? 0xff4f8fa8 : 0xff34506a;
            g.fill(cx - i - 1, cy - r + i, cx - i, cy - r + i + 1, edge); g.fill(cx + i, cy - r + i, cx + i + 1, cy - r + i + 1, edge);
            g.fill(cx - i - 1, cy + r - i - 1, cx - i, cy + r - i, edge); g.fill(cx + i, cy + r - i - 1, cx + i + 1, cy + r - i, edge);
        }
        icon(g, job, cx - 24, cy - 24, 3);
        if (available > 0 || done) {
            g.pose().pushPose(); g.pose().translate(0, 0, 400); g.pose().translate(cx + 8, cy + 10, 0); g.pose().scale(1.5f, 1.5f, 1);
            g.drawString(font, Integer.toString(available), 0, 0, TEXT);
            g.pose().popPose();
        }
        g.drawCenteredString(font, complete + "/" + progress.total() + "개 완료", cx, 256, TEXT);
        double part = 0;
        long next = progress.ready() - Math.max(0, progress.total() - complete - 1L) * progress.interval();
        if (!done && progress.interval() > 0) part = Math.clamp((now - (next - progress.interval())) / (double) progress.interval(), 0, 1);
        g.fill(216, 271, 506, 274, 0xff5a6672);
        g.fill(216, 271, 216 + (int) (290 * (complete + part) / progress.total()), 274, 0xff43a5e0);
        if (!done) g.drawCenteredString(font, progress.paused() > 0 ? "멈춤 · 펫이 식사 중이거나 작업을 중단했습니다" : "남은 시간 " + clock(Math.max(0, progress.ready() - now)), cx, 283, MUTED);
        else g.drawCenteredString(font, available > 0 ? "제작 완료를 누르면 모두 가방에 들어옵니다" : "한 번 더 누르면 제작 목록으로 돌아갑니다", cx, 283, MUTED);
        if (!done && available > 0) g.drawCenteredString(font, "아이템을 누르면 완성된 만큼 먼저 받습니다", cx, 307, 0xff6f859a);
        if (done) { cancelSure = false; button(g, 284, BTN_Y, 154, 22, "제작 완료", x, y, true); }
        else if (progress.paused() > 0) {
            button(g, 212, BTN_Y, 144, 22, "이어서 제작", x, y, true);
            button(g, 366, BTN_Y, 144, 22, cancelLabel(), x, y, true);
        } else button(g, 284, BTN_Y, 154, 22, cancelLabel(), x, y, true);
    }
    private String cancelLabel() { return cancelSure ? "정말 취소 (재료 반환)" : "제작 취소"; }

    private ItemStack item(int slot) { return menu.getSlot(slot).getItem(); }
    private static String name(ItemStack item) { return ChatFormatting.stripFormatting(item.getHoverName().getString()); }
    private static java.util.List<String> lore(ItemStack item) {
        return item.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream()
            .map(line -> ChatFormatting.stripFormatting(line.getString())).toList();
    }

    private static void icon(GuiGraphics g, ItemStack item, int x, int y, float scale) {
        g.pose().pushPose();
        try { g.pose().translate(x,y,0); g.pose().scale(scale,scale,1); g.renderItem(item,0,0); }
        finally { g.pose().popPose(); }
    }
    private static void panel(GuiGraphics g,int x,int y,int w,int h,int fill,int border) {
        g.fill(x,y,x+w,y+h,border); g.fill(x+1,y+1,x+w-1,y+h-1,fill);
    }
    private void button(GuiGraphics g,int x,int y,int w,int h,String label,int mx,int my,boolean enabled) {
        panel(g,x,y,w,h,enabled && hit(mx,my,x,y,w,h) ? 0xff34586a : 0xff1b3043,enabled ? 0xff507287 : 0xff324353);
        g.drawCenteredString(font,label,x+w/2,y+(h-8)/2,enabled ? TEXT : MUTED);
    }
    private static boolean hit(double x,double y,int bx,int by,int w,int h) {
        return x>=bx && y>=by && x<bx+w && y<by+h;
    }

    @Override public boolean mouseClicked(double sx, double sy, int button) {
        double rawX=(sx-left)/scale;double x=inputX(rawX), y=(sy-top)/scale; if(button==0 && hit(rawX,y,681,8,24,23)){onClose();return true;}
        if (button == 1 && lumber) {
            for (int i=0;i<5;i++) if (hit(x,y,212+i*61,105,54,58)) command("remove " + (i+1));
            return true;
        }
        if (button == 1 && !lumber && (item(34).isEmpty() || taken())) {
            ItemStack placed = item(13);
            if (!placed.isEmpty() && !placed.is(Items.BARRIER)) {
                boolean onHeader = hit(x,y,202,79,317,54);
                boolean onPlacedPet = false;
                for (int i=0;i<PETS.length;i++)
                    if (hit(x,y,23+i%4*51,103+i/4*74,46,52) && item(PETS[i]).getItem() instanceof net.minecraft.world.item.SpawnEggItem) {
                        String status = String.join(" ", lore(item(PETS[i])));
                        if ((status.contains("배치 중") || status.contains("작업 대기 중")) && status.contains("기본 작업대")) onPlacedPet = true;
                    }
                if (onHeader || onPlacedPet) command("release");
            }
            return true;
        }
        if (button != 0) return true;
        if (hit(x,y,681,8,24,23)) { onClose(); return true; }
        for (int i=0;i<PETS.length;i++) if (hit(x,y,23+i%4*51,103+i/4*74,46,52) && item(PETS[i]).getItem() instanceof net.minecraft.world.item.SpawnEggItem) {
            draggedPet=PETS[i];
            return true;
        }
        if (lumber) {
            if (!ranch && !box && hit(x,y,435,53,81,19)) command("upgrade");
            else if (box && (hit(x,y,282,256,158,24) || hit(x,y,334,186,54,49))) command("box");
            else if (hit(x,y,282,311,158,24)) command("toggle");
            else if (ranch && hit(x,y,424,256,86,22)) sendSlot(34, ClickType.QUICK_MOVE);
            else if (hit(x,y,334,186,54,49) && lumberProgress()[0] > 0)
                { if (hasShiftDown()) sendSlot(34, ClickType.QUICK_MOVE); }

            return true;
        }
        if (!item(34).isEmpty()) {
            Progress progress = progress(item(34));
            long now = progress.paused() > 0 ? progress.paused() : System.currentTimeMillis();
            boolean done = progress.completed(now) >= progress.total(), paused = !done && progress.paused() > 0;
            if (done && hit(x,y,284,BTN_Y,154,22)) {
                if (progress.claimed() >= progress.total()) { recipe = -1; count = 1; }
                command("claim");
            } else if (paused && hit(x,y,212,BTN_Y,144,22)) command("toggle");
            else if (!done && (paused ? hit(x,y,366,BTN_Y,144,22) : hit(x,y,284,BTN_Y,154,22))) {
                if (cancelSure) { command("cancel"); cancelSure = false; } else cancelSure = true;
                return true;
            } else if (hit(x,y,331,166,60,60) && progress.completed(now) > progress.claimed()) command("claim");
            cancelSure = false;
            return true;
        }
        if (recipe < 0) {
            if (maxScroll() > 0 && hit(x, y, 507, BAR_TOP, 9, BAR_H)) { dragBar = true; dragBar(y); return true; }
            int picked = recipeAt(x, y);
            if (picked >= 0 && !shelf[picked].isEmpty()) { wanted = picked; shelve(); }
            return true;
        }
        if (hit(x,y,212,BTN_Y,144,22)) { recipe = -1; return true; }
        if (hit(x,y,BAR_X-8,282,BAR_W+16,16)) { sliding=true; slider(x); return true; }
        if (hit(x,y,366,261,22,18)) change(-10);
        else if (hit(x,y,390,261,22,18)) change(-1);
        else if (hit(x,y,452,261,22,18)) change(1);
        else if (hit(x,y,476,261,22,18)) change(10);
        else if (hit(x,y,366,BTN_Y,144,22) && workerLevel(item(13)) > 0 && enough() && request())
            minecraft.getConnection().sendCommand("pipilife process batch " + RECIPES[recipe] + " " + count);
        return true;
    }
    /** Every ingredient line "이름 보유/필요" covers the chosen count. */
    private boolean enough() {
        ItemStack target = item(RECIPES[recipe]);
        if (target.isEmpty()) return false;
        for (String text : lore(target)) {
            var m = INGREDIENT.matcher(text);
            if (m.matches() && Integer.parseInt(m.group(2)) < Integer.parseInt(m.group(3)) * count) return false;
        }
        return true;
    }
    /** The finished order was emptied and only waits for the reset. */
    private boolean taken() { Progress p = progress(item(34)); return p.claimed() >= p.total(); }
    private void change(int amount) { count=Math.clamp(count+amount,1,MAX_BATCH); }
    private void slider(double x) { count=1+(int)Math.round(Math.clamp((x-BAR_X)/BAR_W,0,1)*(MAX_BATCH-1)); }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        if (button==0 && dragBar) dragBar((y-top)/scale);
        else if (button==0 && sliding) slider(inputX((x-left)/scale));
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        sliding=false; dragBar=false;
        if (button != 0 || draggedPet < 0) return true;
        int source=draggedPet;
        draggedPet=-1;
        double mx=inputX((x-left)/scale), my=(y-top)/scale;
        if (lumber) {
            for (int i=0;i<5;i++) if (hit(mx,my,212+i*61,105,54,58)) {
                command("assign " + source + " " + (i+1));
                return true;
            }
        } else if (hit(mx,my,202,79,317,54) && (item(34).isEmpty() || taken())) {
            command("assign " + source + " 1");
            return true;
        }
        for (int i=0;i<PETS.length;i++) if (PETS[i]==source && hit(mx,my,23+i%4*51,103+i/4*74,46,52)) { command("select " + source); }
        return true;
    }

    private void command(String action) {
        if (request()) minecraft.getConnection().sendCommand("pipilife workstation " + action);
    }
    private java.util.List<Integer> availableRecipes() {
        var choices = new java.util.ArrayList<Integer>();
        for (int i = 0; i < RECIPES.length; i++) if (item(RECIPES[i]).getOrDefault(DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getCompound("PublicBukkitValues").contains("pipilife:craft_recipe")) choices.add(i);
        return choices;
    }

    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        double mx = inputX((x-left)/scale), my = (y-top)/scale;
        if (lumber || !item(34).isEmpty() || !hit(mx,my,205,BODY_Y,311,BODY_H)) return true;
        int step = (int)Math.signum(vertical);
        if (recipe >= 0) { change(step); return true; }
        scrollTo = Math.clamp(Math.round(scrollTo) - step, 0, maxScroll());
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (key==GLFW.GLFW_KEY_ESCAPE) onClose();
        else if (key==GLFW.GLFW_KEY_Q || key==GLFW.GLFW_KEY_E) {
            int[] pages=craftPages();
            int next=pages[0]+(key==GLFW.GLFW_KEY_Q?-1:1);
            if(next>=1 && next<=pages[1]) command("page "+(next-1));
        }
        return true;
    }
    private boolean request() {
        if (minecraft==null || minecraft.getConnection()==null || System.currentTimeMillis()<pendingUntil || !allow()) return false;
        pendingUntil=System.currentTimeMillis()+250;
        return true;
    }
    private static double tokens = 6;
    private static long refilled;
    /** Up to 6 quick commands, then one per second: stays under the vanilla command-spam kick for non-op players. */
    static boolean allow() {
        long now = System.currentTimeMillis();
        tokens = Math.min(6, tokens + (now - refilled) / 1000.0);
        refilled = now;
        if (tokens < 1) return false;
        tokens--;
        return true;
    }
    private void click(int slot) {
        if (!item(slot).isEmpty()) sendSlot(slot, ClickType.PICKUP);
    }
    private void sendSlot(int slot, ClickType type) {
        if (request()) minecraft.getConnection().send(new ServerboundContainerClickPacket(
            menu.containerId,menu.getStateId(),slot,0,type,menu.getCarried().copy(),Int2ObjectMaps.emptyMap()));
    }
}


